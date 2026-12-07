package com.example.music.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileNameMetadataTest {

    @Test
    fun splitsArtistTitleWithSpacedDash() {
        val parsed = FileNameMetadata.parse("徐佳莹 - 到此为止.flac")
        assertEquals("徐佳莹", parsed.artist)
        assertEquals("到此为止", parsed.title)
    }

    @Test
    fun splitsTitleArtistWithoutSpaces() {
        val parsed = FileNameMetadata.parse("传奇-李健.flac")
        assertEquals("李健", parsed.artist)
        assertEquals("传奇", parsed.title)
    }

    @Test
    fun stripsQualitySuffixesAndTrackNumbers() {
        val parsed = FileNameMetadata.parse("01. 我怀念的 - 孙燕姿 (臻品母带)(2).flac", setOf("孙燕姿"))
        assertEquals("孙燕姿", parsed.artist)
        assertEquals("我怀念的", parsed.title)
    }

    @Test
    fun leavesPlainFileNameAsTitle() {
        val parsed = FileNameMetadata.parse("得到你的人却得不到你的心.flac")
        assertNull(parsed.artist)
        assertEquals("得到你的人却得不到你的心", parsed.title)
    }

    @Test
    fun usesKnownArtistToDecideOrder() {
        val parsed = FileNameMetadata.parse("遇见-孙燕姿.flac", setOf("孙燕姿"))
        assertEquals("孙燕姿", parsed.artist)
        assertEquals("遇见", parsed.title)
    }
}
