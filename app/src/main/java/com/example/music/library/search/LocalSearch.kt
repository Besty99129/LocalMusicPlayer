package com.example.music.library.search

import com.example.music.core.model.Artist
import com.example.music.core.model.Folder
import com.example.music.core.model.Playlist
import com.example.music.core.model.Song
import com.example.music.core.util.SortKeys
import java.util.Locale

data class SearchResults(
    val query: String,
    val songs: List<Song>,
    val artists: List<Artist>,
    val playlists: List<Playlist>,
    val folders: List<Folder>,
) {
    val isEmpty: Boolean get() = songs.isEmpty() && artists.isEmpty() && playlists.isEmpty() && folders.isEmpty()
}

/**
 * 本地搜索：在内存里匹配，支持
 * - 原文包含：晴天、jay
 * - 全拼：qingtian
 * - 拼音首字母：qt、zjl
 * 以关键词开头的结果排在前面。
 */
object LocalSearch {

    private const val MAX_SONGS = 200

    fun search(
        query: String,
        songs: List<Song>,
        artists: List<Artist>,
        playlists: List<Playlist>,
        folders: List<Folder>,
    ): SearchResults {
        val matcher = Matcher(query)
        if (!matcher.isValid) return SearchResults(query, emptyList(), emptyList(), emptyList(), emptyList())

        val matchedSongs = songs
            .mapNotNull { song ->
                listOfNotNull(
                    matcher.score(song.title, song.titleSortKey),
                    matcher.score(song.artist, song.artistSortKey),
                    matcher.score(song.album, null),
                ).minOrNull()?.let { it to song }
            }
            .sortedBy { it.first }
            .take(MAX_SONGS)
            .map { it.second }

        return SearchResults(
            query = query,
            songs = matchedSongs,
            artists = artists.rank { matcher.score(it.name, it.sortKey) },
            playlists = playlists.rank { matcher.score(it.name, SortKeys.of(it.name)) },
            folders = folders.rank { matcher.score(it.name, it.sortKey) },
        )
    }

    private inline fun <T> List<T>.rank(score: (T) -> Int?): List<T> =
        mapNotNull { item -> score(item)?.let { it to item } }.sortedBy { it.first }.map { it.second }

    /** 打分：0 = 以关键词开头，1 = 包含关键词，null = 不匹配 */
    private class Matcher(raw: String) {
        private val q = raw.trim().lowercase(Locale.ROOT)
        private val compact = q.filterNot { it.isWhitespace() }
        private val latinOnly = compact.isNotEmpty() && compact.all { it in 'a'..'z' || it in '0'..'9' }
        val isValid = compact.isNotEmpty()

        fun score(text: String, sortKey: String?): Int? {
            val t = text.lowercase(Locale.ROOT)
            if (t.startsWith(q)) return 0
            if (t.contains(q)) return 1
            if (!latinOnly || sortKey == null) return null

            val words = sortKey.removePrefix("~").split(' ').filter { it.isNotEmpty() }
            val full = words.joinToString("")
            val initials = words.joinToString("") { it.first().toString() }
            return when {
                full.startsWith(compact) || initials.startsWith(compact) -> 0
                full.contains(compact) || initials.contains(compact) -> 1
                else -> null
            }
        }
    }
}
