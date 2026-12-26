package com.example.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricOffsetTest {

    private val lyrics = LrcParser.parse(
        "[ti:偏移测试]\n[00:00.00]零\n[00:10.00]十\n[00:20.00]二十",
    )!!

    @Test
    fun positiveOffsetAdvancesUpcomingLine() {
        // 原始时间轴：9.5s 时还在第一句，10.0s 才到第二句。
        assertEquals(0, lyrics.indexAt(lyricPositionForDisplay(9_500, 0)))

        // 快进 0.5s：播放到 9.5s 时按 10.0s 的歌词进度显示，第二句提前出现。
        assertEquals(1, lyrics.indexAt(lyricPositionForDisplay(9_500, LYRIC_OFFSET_STEP_MS)))
        assertEquals(1, lyrics.indexAt(lyricPositionForDisplay(9_999, 500)))
        assertEquals(0, lyrics.indexAt(lyricPositionForDisplay(9_499, 500)))
        assertEquals(2, lyrics.indexAt(lyricPositionForDisplay(19_500, 500)))
    }

    @Test
    fun negativeOffsetDelaysLinesIncludingZeroTimestamp() {
        // 0ms 的第一句也要真正等到 0.5s 才高亮，所以换算后的位置允许为负。
        assertEquals(-500L, lyricPositionForDisplay(0, -500))
        assertEquals(-1, lyrics.indexAt(lyricPositionForDisplay(0, -500)))
        assertEquals(-1, lyrics.indexAt(lyricPositionForDisplay(499, -500)))
        assertEquals(0, lyrics.indexAt(lyricPositionForDisplay(500, -500)))

        // 减慢 0.5s：第二句从 10.0s 延后到 10.5s。
        assertEquals(0, lyrics.indexAt(lyricPositionForDisplay(10_000, -500)))
        assertEquals(0, lyrics.indexAt(lyricPositionForDisplay(10_499, -500)))
        assertEquals(1, lyrics.indexAt(lyricPositionForDisplay(10_500, -500)))
    }

    @Test
    fun offsetAccumulatesInHalfSecondStepsAndIsClamped() {
        assertEquals(500, LYRIC_OFFSET_DEFAULT_MS)
        assertEquals(1_000, adjustLyricOffset(LYRIC_OFFSET_DEFAULT_MS, 500))
        assertEquals(0, adjustLyricOffset(LYRIC_OFFSET_DEFAULT_MS, -500))
        assertEquals(500, LYRIC_OFFSET_STEP_MS)
        assertEquals(1_000, adjustLyricOffset(500, 500))
        assertEquals(0, adjustLyricOffset(500, -500))
        assertEquals(-500, adjustLyricOffset(0, -500))

        var value = 0
        repeat(20) { value = adjustLyricOffset(value, 500) }
        assertEquals(LYRIC_OFFSET_MAX_MS, value)
        assertEquals(5_000, value)
        repeat(5) { value = adjustLyricOffset(value, -500) }
        assertEquals(2_500, value)

        var negative = 0
        repeat(20) { negative = adjustLyricOffset(negative, -500) }
        assertEquals(-LYRIC_OFFSET_MAX_MS, negative)
        assertEquals(4_500, adjustLyricOffset(5_000, -500))
        assertEquals(-4_500, adjustLyricOffset(-5_000, 500))
    }

    @Test
    fun defaultZeroPointIsAlreadyHalfSecondAhead() {
        // 归零/默认基准不是原来的 0ms，而是整体提前 0.5s。
        assertEquals(500, LYRIC_OFFSET_DEFAULT_MS)
        assertEquals(500L, lyricPositionForDisplay(0, LYRIC_OFFSET_DEFAULT_MS))
        assertEquals(1, lyrics.indexAt(lyricPositionForDisplay(9_500, LYRIC_OFFSET_DEFAULT_MS)))

        // 从新基准再快进 0.5s → 实际提前 1.0s；从新基准减慢 0.5s → 回到原始同步。
        val faster = adjustLyricOffset(LYRIC_OFFSET_DEFAULT_MS, 500)
        val slower = adjustLyricOffset(LYRIC_OFFSET_DEFAULT_MS, -500)
        assertEquals(1_000, faster)
        assertEquals(0, slower)
        assertEquals(2, lyrics.indexAt(lyricPositionForDisplay(19_500, faster)))
        assertEquals(0, lyrics.indexAt(lyricPositionForDisplay(9_500, slower)))
    }

    @Test
    fun clickingLineCompensatesForOffset() {
        // 偏移生效时点某句，seek 位置要抵消偏移，高亮仍落在点的那句。
        assertEquals(9_500L, lyricSeekForLine(10_000, 500))
        assertEquals(10_500L, lyricSeekForLine(10_000, -500))
        assertEquals(10_000L, lyricSeekForLine(10_000, 0))
        // 不能 seek 到负数。
        assertEquals(0L, lyricSeekForLine(100, 500))
    }

    @Test
    fun offsetOnlyChangesDisplayPositionNotOriginalTimestamps() {
        val before = lyrics.lines.map { it.timeMs }
        lyricPositionForDisplay(1234, 500)
        lyricSeekForLine(10_000, 500)
        assertEquals(before, lyrics.lines.map { it.timeMs })
        assertEquals(1_734L, lyricPositionForDisplay(1234, 500))
    }
}
