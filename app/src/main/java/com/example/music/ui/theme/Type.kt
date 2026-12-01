package com.example.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.music.R

/** Inter 可变字体（SF 字体的授权不允许在 Android 上使用）。中文会自动回退到系统字体。 */
@OptIn(ExperimentalTextApi::class)
val Inter = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.inter,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/** 字号参照 iOS 的 Dynamic Type 默认档位。 */
@Immutable
data class AppTypography(
    val largeTitle: TextStyle,
    val title1: TextStyle,
    val title2: TextStyle,
    val title3: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val callout: TextStyle,
    val subhead: TextStyle,
    val footnote: TextStyle,
    val caption: TextStyle,
    val tabLabel: TextStyle,
)

private fun style(size: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontSize = size.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
)

val DefaultTypography = AppTypography(
    largeTitle = style(34, FontWeight.Bold, 0.01),
    title1 = style(28, FontWeight.Bold, 0.01),
    title2 = style(22, FontWeight.Bold, 0.01),
    title3 = style(20, FontWeight.SemiBold),
    headline = style(17, FontWeight.SemiBold, -0.02),
    body = style(17, FontWeight.Normal, -0.02),
    callout = style(16, FontWeight.Normal, -0.02),
    subhead = style(15, FontWeight.Normal, -0.01),
    footnote = style(13, FontWeight.Normal, -0.005),
    caption = style(12, FontWeight.Normal),
    tabLabel = style(10, FontWeight.Medium, 0.01),
)

val LocalAppTypography = staticCompositionLocalOf { DefaultTypography }
