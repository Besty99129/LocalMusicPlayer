package com.example.music.core.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.searchHistoryDataStore by preferencesDataStore(name = "search_history")

/** 最近搜索，最新的在前，最多保留 [MAX] 条。 */
@Singleton
class SearchHistoryRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val store = context.searchHistoryDataStore

    val terms: Flow<List<String>> = store.data.map { prefs ->
        prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun add(term: String) {
        val clean = term.trim().replace(SEPARATOR, " ")
        if (clean.isEmpty()) return
        store.edit { prefs ->
            val current = prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
            prefs[KEY] = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) })
                .take(MAX)
                .joinToString(SEPARATOR)
        }
    }

    suspend fun remove(term: String) {
        store.edit { prefs ->
            val current = prefs[KEY]?.split(SEPARATOR).orEmpty()
            prefs[KEY] = current.filterNot { it == term }.joinToString(SEPARATOR)
        }
    }

    suspend fun clear() {
        store.edit { it.remove(KEY) }
    }

    private companion object {
        const val MAX = 10
        const val SEPARATOR = "\n"
        val KEY = stringPreferencesKey("terms")
    }
}
