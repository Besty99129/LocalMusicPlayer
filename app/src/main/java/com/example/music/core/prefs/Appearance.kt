package com.example.music.core.prefs

/** 深色模式 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** 主题色（具体色值在 ui/theme/AccentPalette.kt） */
enum class AccentColor { PINK, RED, ORANGE, GREEN, TEAL, BLUE, INDIGO, PURPLE }

data class Appearance(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentColor = AccentColor.PINK,
)
