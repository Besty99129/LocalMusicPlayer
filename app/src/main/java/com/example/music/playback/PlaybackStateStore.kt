package com.example.music.playback

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.music.core.model.RepeatMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.playbackDataStore by preferencesDataStore(name = "playback")

/** 上次的播放状态，重启 App 后用来恢复迷你播放条。 */
data class SavedPlayback(
    val songIds: List<Long>,
    val currentSongId: Long,
    val positionMs: Long,
    val repeatMode: RepeatMode,
    val shuffle: Boolean,
)

@Singleton
class PlaybackStateStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val store = context.playbackDataStore

    suspend fun load(): SavedPlayback? {
        val prefs = store.data.first()
        val ids = prefs[KEY_QUEUE]?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()
        val current = prefs[KEY_CURRENT] ?: return null
        if (ids.isEmpty()) return null
        return SavedPlayback(
            songIds = ids,
            currentSongId = current,
            positionMs = prefs[KEY_POSITION] ?: 0L,
            repeatMode = prefs[KEY_REPEAT]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() } ?: RepeatMode.OFF,
            shuffle = prefs[KEY_SHUFFLE] ?: false,
        )
    }

    suspend fun saveQueue(songIds: List<Long>) = edit { it[KEY_QUEUE] = songIds.joinToString(",") }

    suspend fun savePosition(currentSongId: Long, positionMs: Long) = edit {
        it[KEY_CURRENT] = currentSongId
        it[KEY_POSITION] = positionMs
    }

    suspend fun saveModes(repeatMode: RepeatMode, shuffle: Boolean) = edit {
        it[KEY_REPEAT] = repeatMode.name
        it[KEY_SHUFFLE] = shuffle
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    private companion object {
        val KEY_QUEUE: Preferences.Key<String> = stringPreferencesKey("queue")
        val KEY_CURRENT: Preferences.Key<Long> = longPreferencesKey("current")
        val KEY_POSITION: Preferences.Key<Long> = longPreferencesKey("position")
        val KEY_REPEAT: Preferences.Key<String> = stringPreferencesKey("repeat")
        val KEY_SHUFFLE: Preferences.Key<Boolean> = booleanPreferencesKey("shuffle")
    }
}
