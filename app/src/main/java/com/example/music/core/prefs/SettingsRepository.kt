package com.example.music.core.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
) {
    private val store = context.settingsDataStore

    /** 扫描时忽略短于该秒数的音频 */
    val minDurationSec: Flow<Int> = store.data
        .map { it[KEY_MIN_DURATION] ?: DEFAULT_MIN_DURATION_SEC }
        .distinctUntilChanged()

    val appearance: Flow<Appearance> = store.data
        .map { prefs ->
            Appearance(
                themeMode = prefs[KEY_THEME_MODE].toEnum(ThemeMode.SYSTEM),
                accent = prefs[KEY_ACCENT].toEnum(AccentColor.PINK),
            )
        }
        .distinctUntilChanged()

    suspend fun setMinDurationSec(seconds: Int) {
        store.edit { it[KEY_MIN_DURATION] = seconds }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setAccent(accent: AccentColor) {
        store.edit { it[KEY_ACCENT] = accent.name }
    }

    companion object {
        const val DEFAULT_MIN_DURATION_SEC = 30
        val MIN_DURATION_OPTIONS = listOf(0, 15, 30, 60, 90)

        private val KEY_MIN_DURATION = intPreferencesKey("min_duration_sec")
        private val KEY_THEME_MODE: Preferences.Key<String> = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT: Preferences.Key<String> = stringPreferencesKey("accent")
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
