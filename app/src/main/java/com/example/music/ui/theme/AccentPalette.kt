package com.example.music.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.music.R
import com.example.music.core.prefs.AccentColor

/** 主题色的色值，参照 iOS 系统色；深色模式下用更亮一点的版本。 */
data class AccentSwatch(val light: Color, val dark: Color, @StringRes val labelRes: Int)

val AccentColor.swatch: AccentSwatch
    get() = when (this) {
        AccentColor.PINK -> AccentSwatch(Color(0xFFFA2D48), Color(0xFFFC3C53), R.string.accent_pink)
        AccentColor.RED -> AccentSwatch(Color(0xFFFF3B30), Color(0xFFFF453A), R.string.accent_red)
        AccentColor.ORANGE -> AccentSwatch(Color(0xFFFF9500), Color(0xFFFF9F0A), R.string.accent_orange)
        AccentColor.GREEN -> AccentSwatch(Color(0xFF34C759), Color(0xFF30D158), R.string.accent_green)
        AccentColor.TEAL -> AccentSwatch(Color(0xFF30B0C7), Color(0xFF40C8E0), R.string.accent_teal)
        AccentColor.BLUE -> AccentSwatch(Color(0xFF007AFF), Color(0xFF0A84FF), R.string.accent_blue)
        AccentColor.INDIGO -> AccentSwatch(Color(0xFF5856D6), Color(0xFF5E5CE6), R.string.accent_indigo)
        AccentColor.PURPLE -> AccentSwatch(Color(0xFFAF52DE), Color(0xFFBF5AF2), R.string.accent_purple)
    }

fun AccentColor.color(dark: Boolean): Color = if (dark) swatch.dark else swatch.light
