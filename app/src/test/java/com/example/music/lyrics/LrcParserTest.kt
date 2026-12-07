package com.example.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesTimestampsAndMultipleTags() {
        val lyrics = LrcParser.parse(
            """
            [ti:测试]
            [00:01.50]第一句
            [00:03.00][00:05.00]重复的一句
            [00:10.2]第三句
            """.trimIndent(),
        )!!
        assertTrue(lyrics.synced)
        assertEquals(4, lyrics.lines.size)
        assertEquals(1500L, lyrics.lines[0].timeMs)
        assertEquals("重复的一句", lyrics.lines[1].text)
        assertEquals(5000L, lyrics.lines[2].timeMs)
        assertEquals(10200L, lyrics.lines[3].timeMs)
    }

    @Test
    fun appliesOffset() {
        val lyrics = LrcParser.parse("[offset:500]\n[00:02.00]第一句")!!
        assertEquals(1500L, lyrics.lines.first().timeMs)
    }

    @Test
    fun parsesHourTimestamps() {
        val lyrics = LrcParser.parse("[1:02:03.45]长音频")!!
        assertEquals(3_723_450L, lyrics.lines.first().timeMs)
    }

    @Test
    fun treatsPlainTextAsUnsynced() {
        val lyrics = LrcParser.parse("[ti:标题]\n第一段\n\n第二段")!!
        assertFalse(lyrics.synced)
        assertEquals(2, lyrics.lines.size)
        assertNull(lyrics.lines[0].timeMs)
        assertEquals(-1, lyrics.indexAt(10_000))
    }

    @Test
    fun findsCurrentLine() {
        val lyrics = LrcParser.parse("[00:00.00]一\n[00:10.00]二\n[00:20.00]三")!!
        assertEquals(0, lyrics.indexAt(5_000))
        assertEquals(1, lyrics.indexAt(10_000))
        assertEquals(1, lyrics.indexAt(19_999))
        assertEquals(2, lyrics.indexAt(60_000))
        assertEquals(-1, LrcParser.parse("[00:10.00]二")!!.indexAt(5_000))
    }
}
