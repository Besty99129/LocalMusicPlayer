package com.example.music.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.core.prefs.SettingsRepository
import com.example.music.core.prefs.ThemeMode
import com.example.music.playback.PlayerController
import com.example.music.ui.AppRoot
import com.example.music.ui.theme.MusicTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var playerController: PlayerController

    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 同步读一次外观设置（很快），避免启动时先闪一下默认颜色
        val initialAppearance = runBlocking { settings.appearance.first() }

        setContent {
            val appearance by settings.appearance.collectAsStateWithLifecycle(initialAppearance)
            val dark = when (appearance.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // 手动选择深浅色时，状态栏和导航栏图标也要跟着变
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            MusicTheme(darkTheme = dark, accent = appearance.accent) {
                AppRoot()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        playerController.connect()
    }

    override fun onStop() {
        playerController.disconnect()
        super.onStop()
    }

    private companion object {
        // 与 androidx.activity 默认的三键导航栏遮罩相同
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
