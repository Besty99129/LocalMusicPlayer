package com.example.music.library.search

import com.example.music.core.model.Artist
import com.example.music.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSearchTest {

    // 排序键格式与 SortKeys 在 Android 10+ 上的输出一致：拼音小写，按字以空格分隔
    private val qingtian = song(1, "晴天", "周杰伦", "qing tian", "zhou jie lun")
    private val daoxiang = song(2, "稻香", "周杰伦", "dao xiang", "zhou jie lun")
    private val hello = song(3, "Hello", "Adele", "hello", "adele")
    private val tian = song(4, "天下", "张杰", "tian xia", "zhang jie")

    private val songs = listOf(daoxiang, hello, qingtian, tian)

    private fun search(q: String, artists: List<Artist> = emptyList()) =
        LocalSearch.search(q, songs, artists, emptyList(), emptyList())

    @Test
    fun matchesChineseText() {
        assertEquals(listOf(qingtian), search("晴天").songs)
    }

    @Test
    fun matchesFullPinyin() {
        assertEquals(listOf(qingtian), search("qingtian").songs)
        assertEquals(listOf(qingtian), search("qing tian").songs)
    }

    @Test
    fun matchesInitials() {
        assertEquals(listOf(qingtian), search("qt").songs)
        // zjl 匹配艺人"周杰伦"，两首歌都应出现
        assertEquals(setOf(qingtian, daoxiang), search("zjl").songs.toSet())
    }

    @Test
    fun prefixMatchesComeFirst() {
        // "天下"以"天"开头排第一，"晴天"只是包含
        assertEquals(listOf(tian, qingtian), search("天").songs)
    }

    @Test
    fun isCaseInsensitive() {
        assertEquals(listOf(hello), search("HEL").songs)
    }

    @Test
    fun matchesArtists() {
        val jay = Artist("周杰伦", 2, "zhou jie lun", null)
        val adele = Artist("Adele", 1, "adele", null)
        assertEquals(listOf(jay), search("zjl", listOf(adele, jay)).artists)
    }

    @Test
    fun blankQueryReturnsNothing() {
        assertTrue(search("   ").isEmpty)
    }

    private fun song(id: Long, title: String, artist: String, titleKey: String, artistKey: String) = Song(
        id = id,
        uri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = "",
        albumId = 0,
        durationMs = 200_000,
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        fileName = "$title.mp3",
        mimeType = "audio/mpeg",
        size = 1,
        dateAdded = 0,
        titleSortKey = titleKey,
        artistSortKey = artistKey,
        folderSortKey = "music",
    )
}
