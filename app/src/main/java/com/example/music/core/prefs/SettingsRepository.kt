package com.example.music.core.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.music.lyrics.LYRIC_OFFSET_DEFAULT_MS
import com.example.music.lyrics.LYRIC_OFFSET_MAX_MS
import com.example.music.lyrics.adjustLyricOffset
import com.example.music.update.RemoteConfigStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** 用户设置。 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val remote: RemoteConfigStore,
) {
    private val store = context.settingsDataStore

    /**
     * 扫描时忽略短于该秒数的音频。
     * 没设置过时的默认值可以被远程配置改（update.json 里的 numbers.min_duration_sec），
     * 这样调默认阈值不用发版。
     */
    val minDurationSec: Flow<Int> = store.data
        .map { it[KEY_MIN_DURATION] ?: remote.peek().number("min_duration_sec", DEFAULT_MIN_DURATION_SEC) }
        .distinctUntilChanged()

    val appearance: Flow<Appearance> = store.data
        .map { prefs ->
            Appearance(
                themeMode = prefs[KEY_THEME_MODE].toEnum(ThemeMode.SYSTEM),
                accent = prefs[KEY_ACCENT].toEnum(AccentColor.PINK),
            )
        }
        .distinctUntilChanged()

    /** 全局歌词偏移（毫秒）。正值提前、负值延后；默认基准为提前 0.5s，换歌/重启 App 都保持。 */
    val lyricOffsetMs: Flow<Int> = store.data
        .map { prefs ->
            (prefs[KEY_LYRIC_OFFSET_MS] ?: LYRIC_OFFSET_DEFAULT_MS)
                .coerceIn(-LYRIC_OFFSET_MAX_MS, LYRIC_OFFSET_MAX_MS)
        }
        .distinctUntilChanged()

    /**
     * 用户额外指定要扫描的文件夹（绝对路径）。
     * 系统媒体库只收录它自己扫过的目录，用户自建的文件夹往往不在其中，
     * 所以这些目录由 App 主动遍历、再逐个交给系统媒体扫描器收录。
     */
    val scanFolders: Flow<List<String>> = store.data
        .map { prefs ->
            prefs[KEY_SCAN_FOLDERS]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?: emptyList()
        }
        .distinctUntilChanged()

    suspend fun addScanFolder(path: String) {
        val normalized = path.trim().trimEnd('/')
        if (normalized.isEmpty()) return
        store.edit { prefs ->
            val current = prefs[KEY_SCAN_FOLDERS].toPathList()
            if (normalized !in current) prefs[KEY_SCAN_FOLDERS] = (current + normalized).joinToString("\n")
        }
    }

    suspend fun removeScanFolder(path: String) {
        store.edit { prefs ->
            val next = prefs[KEY_SCAN_FOLDERS].toPathList() - path
            if (next.isEmpty()) prefs.remove(KEY_SCAN_FOLDERS) else prefs[KEY_SCAN_FOLDERS] = next.joinToString("\n")
        }
    }

    suspend fun setMinDurationSec(seconds: Int) {
        store.edit { it[KEY_MIN_DURATION] = seconds }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setAccent(accent: AccentColor) {
        store.edit { it[KEY_ACCENT] = accent.name }
    }

    /** 累加一步歌词偏移；读改写在同一次 edit 里完成，连续点按不会互相覆盖。 */
    suspend fun adjustLyricOffsetMs(deltaMs: Int) {
        store.edit { prefs ->
            prefs[KEY_LYRIC_OFFSET_MS] = adjustLyricOffset(
                prefs[KEY_LYRIC_OFFSET_MS] ?: LYRIC_OFFSET_DEFAULT_MS,
                deltaMs,
            )
        }
    }

    suspend fun setLyricOffsetMs(offsetMs: Int) {
        val value = offsetMs.coerceIn(-LYRIC_OFFSET_MAX_MS, LYRIC_OFFSET_MAX_MS)
        store.edit { prefs ->
            // 默认基准存成“未设置”，以后调默认值时还能跟着走；旧版存下的 +500 读出来同样是 +500。
            if (value == LYRIC_OFFSET_DEFAULT_MS) prefs.remove(KEY_LYRIC_OFFSET_MS)
            else prefs[KEY_LYRIC_OFFSET_MS] = value
        }
    }

    companion object {
        const val DEFAULT_MIN_DURATION_SEC = 30
        val MIN_DURATION_OPTIONS = listOf(0, 15, 30, 60, 90)

        private val KEY_MIN_DURATION = intPreferencesKey("min_duration_sec")
        private val KEY_THEME_MODE: Preferences.Key<String> = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT: Preferences.Key<String> = stringPreferencesKey("accent")
        private val KEY_SCAN_FOLDERS: Preferences.Key<String> = stringPreferencesKey("scan_folders")
        private val KEY_LYRIC_OFFSET_MS = intPreferencesKey("lyric_offset_ms")
    }
}

private fun String?.toPathList(): List<String> =
    this?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
