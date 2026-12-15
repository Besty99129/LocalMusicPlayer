package com.example.music.ui.player

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** 从封面里取出的种子色（ARGB）：[surface] 是面积最大的颜色，[accent] 是最鲜艳的颜色，封面太灰时为 null */
data class CoverSeeds(val surface: Int, val accent: Int?)

/** 播放页的整套配色。两个面板色带透明度，叠在背景上用；其余颜色都不透明。 */
@Immutable
data class PlayerPalette(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val panelTop: Color,
    val panelBottom: Color,
    /** 播放列表抽屉的底色 */
    val sheet: Color,
    val accent: Color,
    /** 强调色上的图标颜色（播放键） */
    val onAccent: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
)

/**
 * 按封面种子色生成播放页配色：色相和彩度来自封面，明度按深浅色模式固定（CIELAB 明度），
 * 所以不管封面是什么颜色，文字和背景的对比度都稳定；不达标时继续调整明度直到达标。
 *
 * @param seeds 为 null 表示没有封面或加载失败
 * @param fallbackAccent 封面太灰时用的强调色（用户选的主题色）
 */
fun playerPaletteOf(seeds: CoverSeeds?, fallbackAccent: Color, dark: Boolean): PlayerPalette {
    val t = if (dark) DarkTones else LightTones

    // 强调色：优先用封面里最鲜艳的颜色，其次是面积最大的颜色，都太灰就用主题色
    val accentSeed = seeds?.accent?.takeIf { ColorMath.chroma(it) >= MinSeedChroma }
        ?: seeds?.surface?.takeIf { ColorMath.chroma(it) >= MinSeedChroma }
        ?: fallbackAccent.toArgb()
    val (_, accentSeedChroma, accentHue) = ColorMath.okLch(accentSeed)
    val accentChroma = accentSeedChroma.coerceIn(MinAccentChroma, MaxAccentChroma)

    // 背景和面板的色相跟随封面主色；封面几乎是灰的，就只沾一点强调色的色相
    val surface = seeds?.surface?.takeIf { ColorMath.chroma(it) >= NeutralChroma }?.let(ColorMath::okLch)
    val hue = surface?.get(2) ?: accentHue
    val chroma = surface?.let { min(it[1] * t.backgroundChromaFactor, t.backgroundChromaMax) } ?: NeutralTint

    val backgroundTop = ColorMath.tone(t.backgroundTop, chroma, hue)
    val backgroundBottom = ColorMath.tone(t.backgroundBottom, chroma * 0.6, hue)
    val panelTop = Color(ColorMath.tone(t.panelTop, chroma * t.panelTopChroma, hue)).copy(alpha = t.panelTopAlpha)
    val panelBottom = Color(ColorMath.tone(t.panelBottom, chroma * 1.2, hue)).copy(alpha = t.panelBottomAlpha)
    val sheet = ColorMath.tone(t.sheet, chroma * 0.6, hue)
    val panelOverBackground = panelTop.compositeOver(Color(backgroundTop)).toArgb()

    // 文字几乎不带彩度，只沾一点背景的色相；正文要在背景、面板、抽屉上都清楚
    val textSurfaces = listOf(backgroundTop, panelOverBackground, sheet)
    val textChroma = min(chroma * 0.4, 0.018)
    val label = withContrast(t.label, min(chroma * 0.15, 0.006), hue, textSurfaces, TextContrast, lighter = dark)
    val secondaryLabel = withContrast(t.secondaryLabel, textChroma, hue, textSurfaces, TextContrast, lighter = dark)
    val tertiaryLabel = ColorMath.tone(t.tertiaryLabel, textChroma, hue)
    val accent = withContrast(
        t.accent, accentChroma, accentHue, listOf(backgroundTop, panelOverBackground), IconContrast, lighter = dark,
    )
    val onAccent = withContrast(t.onAccent, min(accentChroma * 0.2, 0.02), accentHue, listOf(accent), IconContrast, lighter = !dark)

    return PlayerPalette(
        backgroundTop = Color(backgroundTop),
        backgroundBottom = Color(backgroundBottom),
        panelTop = panelTop,
        panelBottom = panelBottom,
        sheet = Color(sheet),
        accent = Color(accent),
        onAccent = Color(onAccent),
        label = Color(label),
        secondaryLabel = Color(secondaryLabel),
        tertiaryLabel = Color(tertiaryLabel),
    )
}

/** 两套配色之间插值（Oklab），切歌时用来做渐变 */
internal fun lerpPalette(start: PlayerPalette, stop: PlayerPalette, fraction: Float) = PlayerPalette(
    backgroundTop = lerp(start.backgroundTop, stop.backgroundTop, fraction),
    backgroundBottom = lerp(start.backgroundBottom, stop.backgroundBottom, fraction),
    panelTop = lerp(start.panelTop, stop.panelTop, fraction),
    panelBottom = lerp(start.panelBottom, stop.panelBottom, fraction),
    sheet = lerp(start.sheet, stop.sheet, fraction),
    accent = lerp(start.accent, stop.accent, fraction),
    onAccent = lerp(start.onAccent, stop.onAccent, fraction),
    label = lerp(start.label, stop.label, fraction),
    secondaryLabel = lerp(start.secondaryLabel, stop.secondaryLabel, fraction),
    tertiaryLabel = lerp(start.tertiaryLabel, stop.tertiaryLabel, fraction),
)

/** 从 [tone] 开始每次调 2 个明度（[lighter] 决定方向），直到和 [backgrounds] 的对比度都不低于 [min] */
private fun withContrast(
    tone: Double,
    chroma: Double,
    hue: Double,
    backgrounds: List<Int>,
    min: Double,
    lighter: Boolean,
): Int {
    var l = tone
    while (true) {
        val argb = ColorMath.tone(l, chroma, hue)
        val next = if (lighter) l + 2 else l - 2
        if (backgrounds.all { ColorMath.contrast(argb, it) >= min } || next !in 0.0..100.0) return argb
        l = next
    }
}

/** 各个颜色的 CIELAB 明度，以及背景彩度相对封面彩度的比例 */
private class Tones(
    val backgroundTop: Double,
    val backgroundBottom: Double,
    val panelTop: Double,
    val panelTopChroma: Double,
    val panelTopAlpha: Float,
    val panelBottom: Double,
    val panelBottomAlpha: Float,
    val sheet: Double,
    val accent: Double,
    val onAccent: Double,
    val label: Double,
    val secondaryLabel: Double,
    val tertiaryLabel: Double,
    val backgroundChromaFactor: Double,
    val backgroundChromaMax: Double,
)

/** 深色：背景明度 18 → 8，面板叠上去约 27，强调色 72，深色图标 */
private val DarkTones = Tones(
    backgroundTop = 18.0,
    backgroundBottom = 8.0,
    panelTop = 34.0,
    panelTopChroma = 1.2,
    panelTopAlpha = 0.6f,
    panelBottom = 26.0,
    panelBottomAlpha = 0.24f,
    sheet = 16.0,
    accent = 72.0,
    onAccent = 16.0,
    label = 98.0,
    secondaryLabel = 75.0,
    tertiaryLabel = 52.0,
    backgroundChromaFactor = 0.45,
    backgroundChromaMax = 0.055,
)

/** 浅色：背景明度 94 → 98.5，面板上半截是白玻璃、下半截带封面色，强调色 42，白色图标 */
private val LightTones = Tones(
    backgroundTop = 94.0,
    backgroundBottom = 98.5,
    panelTop = 99.0,
    panelTopChroma = 0.1,
    panelTopAlpha = 0.62f,
    panelBottom = 86.0,
    panelBottomAlpha = 0.36f,
    sheet = 99.0,
    accent = 42.0,
    onAccent = 100.0,
    label = 10.0,
    secondaryLabel = 40.0,
    tertiaryLabel = 62.0,
    backgroundChromaFactor = 0.35,
    backgroundChromaMax = 0.036,
)

/** 彩度（CIELAB）低于这个值的种子色算"太灰"，不拿来做强调色 */
private const val MinSeedChroma = 20.0

/** 强调色的彩度范围（OkLCh） */
private const val MinAccentChroma = 0.12
private const val MaxAccentChroma = 0.26

/** 封面主色彩度（CIELAB）低于这个值时，背景按中性灰处理，只带 [NeutralTint]（OkLCh）的一点色相 */
private const val NeutralChroma = 6.0
private const val NeutralTint = 0.01

private const val TextContrast = 4.5
private const val IconContrast = 3.0

/** sRGB ↔ CIELAB / OkLCh 换算和 WCAG 对比度。纯 Kotlin，单元测试里也能直接用。 */
internal object ColorMath {
    // D65 白点
    private const val Xn = 0.95047
    private const val Zn = 1.08883
    private const val Delta = 6.0 / 29.0
    private const val Tolerance = 1e-4

    /** WCAG 相对亮度（0~1） */
    fun luminance(argb: Int): Double =
        0.2126729 * linear(argb shr 16) + 0.7151522 * linear(argb shr 8) + 0.0721750 * linear(argb)

    /** WCAG 对比度。前景色带透明度时先叠到背景上（背景按不透明处理） */
    fun contrast(foreground: Int, background: Int): Double {
        val fg = if ((foreground ushr 24) < 0xFF) compositeOver(foreground, background) else foreground
        val a = luminance(fg)
        val b = luminance(background)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    /** CIELAB：[L, a, b] */
    fun lab(argb: Int): DoubleArray {
        val r = linear(argb shr 16)
        val g = linear(argb shr 8)
        val b = linear(argb)
        val fx = f((0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / Xn)
        val fy = f(0.2126729 * r + 0.7151522 * g + 0.0721750 * b)
        val fz = f((0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / Zn)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    /** 彩度（LCh 的 C），0 为灰色，鲜艳的颜色在 60 以上 */
    fun chroma(argb: Int): Double = lab(argb).let { hypot(it[1], it[2]) }

    /** OkLCh：[L（0~1）, C, 色相角（0~360°）]。色相比 CIELAB 准，蓝色调亮以后不会偏紫 */
    fun okLch(argb: Int): DoubleArray {
        val r = linear(argb shr 16)
        val g = linear(argb shr 8)
        val b = linear(argb)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val okL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val okA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val okB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        return doubleArrayOf(okL, hypot(okA, okB), (Math.toDegrees(atan2(okB, okA)) + 360) % 360)
    }

    /**
     * 生成不透明颜色：亮度按 CIELAB 明度 [lStar] 定（WCAG 对比度只和它有关），色相、彩度按 OkLCh 给；
     * 超出 sRGB 色域时保持亮度和色相，降低彩度。
     */
    fun tone(lStar: Double, chroma: Double, hue: Double): Int {
        val target = yOf(lStar.coerceIn(0.0, 100.0))
        var low = 0.0
        var high = 1.0
        repeat(24) {
            val mid = (low + high) / 2
            if (luminance(okInGamut(mid, chroma, hue)) < target) low = mid else high = mid
        }
        return okInGamut((low + high) / 2, chroma, hue)
    }

    private fun yOf(lStar: Double): Double {
        val fy = (lStar + 16) / 116
        return if (fy > Delta) fy * fy * fy else 3 * Delta * Delta * (fy - 4.0 / 29)
    }

    private fun okInGamut(l: Double, c: Double, h: Double): Int {
        okToArgbOrNull(l, c, h)?.let { return it }
        var low = 0.0
        var high = c
        repeat(18) {
            val mid = (low + high) / 2
            if (okToArgbOrNull(l, mid, h) != null) low = mid else high = mid
        }
        return okToArgbOrNull(l, low, h) ?: okToArgbOrNull(l, 0.0, h, clamp = true)!!
    }

    private fun okToArgbOrNull(l: Double, c: Double, h: Double, clamp: Boolean = false): Int? {
        val rad = Math.toRadians(h)
        val a = c * cos(rad)
        val b = c * sin(rad)
        val l3 = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m3 = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s3 = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val red = 4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3
        val green = -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3
        val blue = -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3
        if (!clamp && listOf(red, green, blue).any { it < -Tolerance || it > 1 + Tolerance }) return null
        return (0xFF shl 24) or (gamma(red) shl 16) or (gamma(green) shl 8) or gamma(blue)
    }

    private fun linear(channel: Int): Double {
        val c = (channel and 0xFF) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun gamma(linear: Double): Int {
        val v = linear.coerceIn(0.0, 1.0)
        val c = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
        return (c * 255).roundToInt().coerceIn(0, 255)
    }

    private fun f(t: Double) = if (t > Delta * Delta * Delta) cbrt(t) else t / (3 * Delta * Delta) + 4.0 / 29

    private fun compositeOver(foreground: Int, background: Int): Int {
        val alpha = (foreground ushr 24) / 255.0
        fun channel(shift: Int): Int {
            val fg = (foreground shr shift) and 0xFF
            val bg = (background shr shift) and 0xFF
            return (fg * alpha + bg * (1 - alpha)).roundToInt()
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
