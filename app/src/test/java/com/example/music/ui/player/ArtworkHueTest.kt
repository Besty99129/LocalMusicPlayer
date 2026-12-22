package com.example.music.ui.player

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkHueTest {

    @Test
    fun oldFormulaOverflowHueThrowsAndNewFormulaIsValid() {
        // 62 位哈希 id，旧公式 (id * 37) % 360 溢出成负数（-352）
        val id = 5376942455718421912L
        val oldHue = ((id * 37) % 360).toFloat()
        assertTrue("expected negative hue, got $oldHue", oldHue < 0f)
        var threw = false
        try {
            Color.hsv(oldHue, 0.32f, 0.2f)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Color.hsv should reject negative hue", threw)
        // 新公式必须能构造颜色
        Color.hsv(artworkHue(id), 0.32f, 0.2f)
    }

    @Test
    fun hueStaysInRangeForLargeHashIds() {
        val ids = listOf(
            0L, 1L, 37L, 359L, 360L, 361L,
            -1L, -360L, -361L,
            Long.MIN_VALUE, Long.MAX_VALUE,
            3084281667844767359L, 601375543135963501L,
            1246150958357108849L, 5376942455718421912L,
        )
        for (id in ids) {
            val hue = artworkHue(id)
            assertTrue("hue=$hue for id=$id", hue >= 0f && hue < 360f)
        }
    }

    @Test
    fun hueMatchesSimpleArithmeticForSmallPositiveIds() {
        // 以前对 MediaStore 小 id 的结果：id*37 % 360
        assertEquals(0f, artworkHue(0L), 0f)
        assertEquals(37f, artworkHue(1L), 0f)
        assertEquals((37L * 37L % 360L).toFloat(), artworkHue(37L), 0f)
        assertEquals((100L * 37L % 360L).toFloat(), artworkHue(100L), 0f)
    }
}
