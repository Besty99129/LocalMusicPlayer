package com.example.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** iOS 风格的语义色。命名参照 UIKit：label / secondaryLabel / separator 等。 */
@Immutable
data class AppColors(
    val isDark: Boolean,
    val accent: Color,
    /** 普通列表页背景 */
    val background: Color,
    /** 分组列表页（设置页）背景 */
    val groupedBackground: Color,
    /** 分组列表里的卡片背景 */
    val card: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    /** 按钮、按下高亮等的浅色填充 */
    val fill: Color,
    /** 玻璃效果的着色层 */
    val glassTint: Color,
    val glassBorder: Color,
    /** 无封面时的占位渐变 */
    val artworkPlaceholder: List<Color>,
    val tabInactive: Color,
)

val Accent = Color(0xFFFA2D48)

/** 删除等危险操作用的红色（iOS systemRed） */
val DestructiveRed = Color(0xFFFF3B30)

val LightColors = AppColors(
    isDark = false,
    accent = Accent,
    background = Color.White,
    groupedBackground = Color(0xFFF2F2F7),
    card = Color.White,
    label = Color.Black,
    secondaryLabel = Color(0x993C3C43),
    tertiaryLabel = Color(0x4D3C3C43),
    separator = Color(0x4A3C3C43),
    fill = Color(0x1F787880),
    glassTint = Color(0xB8F9F9F9),
    glassBorder = Color(0x14000000),
    artworkPlaceholder = listOf(Color(0xFFE3E3E8), Color(0xFFC7C7CC)),
    tabInactive = Color(0xFF999999),
)

val DarkColors = AppColors(
    isDark = true,
    accent = Color(0xFFFC3C53),
    background = Color.Black,
    groupedBackground = Color.Black,
    card = Color(0xFF1C1C1E),
    label = Color.White,
    secondaryLabel = Color(0x99EBEBF5),
    tertiaryLabel = Color(0x4DEBEBF5),
    separator = Color(0x99545458),
    fill = Color(0x3D787880),
    glassTint = Color(0xB81C1C1E),
    glassBorder = Color(0x1AFFFFFF),
    artworkPlaceholder = listOf(Color(0xFF3A3A3C), Color(0xFF2C2C2E)),
    tabInactive = Color(0xFF8E8E93),
)

val LocalAppColors = staticCompositionLocalOf { LightColors }
