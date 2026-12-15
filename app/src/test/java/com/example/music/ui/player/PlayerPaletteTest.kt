package com.example.music.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPaletteTest {

    private val fallback = Color(0xFFFA2D48)

    private val seeds = listOf(
        "红" to CoverSeeds(surface = 0xFFB71C1C.toInt(), accent = 0xFFE53935.toInt()),
        "黄" to CoverSeeds(surface = 0xFFF9A825.toInt(), accent = 0xFFFFEB3B.toInt()),
        "蓝" to CoverSeeds(surface = 0xFF0D47A1.toInt(), accent = 0xFF1E88E5.toInt()),
        "绿" to CoverSeeds(surface = 0xFF1B5E20.toInt(), accent = 0xFF00E676.toInt()),
        "灰" to CoverSeeds(surface = 0xFF808080.toInt(), accent = null),
        "黑" to CoverSeeds(surface = 0xFF050505.toInt(), accent = null),
        "白" to CoverSeeds(surface = 0xFFFAFAFA.toInt(), accent = null),
        "无封面" to null,
    )

    @Test
    fun textStaysReadableOnEveryCover() {
        for (dark in listOf(true, false)) {
            for ((name, seed) in seeds) {
                val p = playerPaletteOf(seed, fallback, dark)
                val mode = if (dark) "深色" else "浅色"
                val panel = p.panelTop.compositeOver(p.backgroundTop)
                assertContrast("$mode/$name 正文-背景", p.label, p.backgroundTop, 4.5)
                assertContrast("$mode/$name 正文-面板", p.label, panel, 4.5)
                assertContrast("$mode/$name 次要文字-背景", p.secondaryLabel, p.backgroundTop, 4.5)
                assertContrast("$mode/$name 次要文字-面板", p.secondaryLabel, panel, 4.5)
                assertContrast("$mode/$name 正文-抽屉", p.label, p.sheet, 4.5)
                assertContrast("$mode/$name 播放键图标", p.onAccent, p.accent, 3.0)
                assertContrast("$mode/$name 强调色-背景", p.accent, p.backgroundTop, 3.0)
            }
        }
    }

    @Test
    fun grayCoverFallsBackToThemeAccent() {
        for (dark in listOf(true, false)) {
            val gray = playerPaletteOf(CoverSeeds(0xFF808080.toInt(), null), fallback, dark)
            assertTrue("灰色封面的强调色不应是灰色", ColorMath.chroma(gray.accent.toArgb()) > 25.0)
        }
    }

    @Test
    fun colorfulCoverTintsTheSurfaces() {
        val blue = playerPaletteOf(CoverSeeds(0xFF0D47A1.toInt(), 0xFF1E88E5.toInt()), fallback, dark = true)
        assertTrue("彩色封面的背景应带封面色", ColorMath.chroma(blue.backgroundTop.toArgb()) > 8.0)
    }

    private fun assertContrast(what: String, a: Color, b: Color, min: Double) {
        val ratio = ColorMath.contrast(a.toArgb(), b.toArgb())
        assertTrue("$what 对比度 ${"%.2f".format(ratio)} < $min", ratio >= min)
    }
}
