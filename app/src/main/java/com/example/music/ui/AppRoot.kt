package com.example.music.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.music.core.prefs.SettingsRepository
import com.example.music.library.LibraryRepository
import com.example.music.scanner.persistTreePermission
import com.example.music.ui.navigation.AppScaffold
import com.example.music.ui.onboarding.ScanFolderOnboardingScreen
import com.example.music.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    /** null = 设置还没读出来；emptyList = 还没添加音乐文件夹（显示引导页） */
    val scanFolders: StateFlow<List<String>?> = settings.scanFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun start() = library.start()

    fun addScanFolder(uri: String) {
        viewModelScope.launch { settings.addScanFolder(uri) }
    }
}

/**
 * 根界面：
 * - 还没添加音乐文件夹 → 引导页，让用户用系统文件选择器手动选一个（含子文件夹都会被扫描）
 * - 已添加 → 主界面；媒体库只包含这些文件夹里的歌曲，不读取 Download / Music 等其它目录
 */
@Composable
fun AppRoot(viewModel: MainViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val folders by viewModel.scanFolders.collectAsStateWithLifecycle()
    val colors = AppTheme.colors

    LaunchedEffect(Unit) { viewModel.start() }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            persistTreePermission(context, uri)
            viewModel.addScanFolder(uri.toString())
        }
    }

    when {
        folders == null -> Box(Modifier.fillMaxSize().background(colors.background))
        folders.isNullOrEmpty() -> ScanFolderOnboardingScreen(onPickFolder = { folderPicker.launch(null) })
        else -> AppScaffold()
    }
}
