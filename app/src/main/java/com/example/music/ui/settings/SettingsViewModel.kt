package com.example.music.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.prefs.AccentColor
import com.example.music.core.prefs.Appearance
import com.example.music.core.prefs.SettingsRepository
import com.example.music.core.prefs.ThemeMode
import com.example.music.library.LibraryRepository
import com.example.music.library.ScanStatus
import com.example.music.ui.common.WhileUiSubscribed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val scanStatus: StateFlow<ScanStatus> = library.scanStatus

    val songCount: StateFlow<Int> =
        library.songCount().stateIn(viewModelScope, WhileUiSubscribed, 0)

    val minDurationSec: StateFlow<Int> = settings.minDurationSec
        .stateIn(viewModelScope, WhileUiSubscribed, SettingsRepository.DEFAULT_MIN_DURATION_SEC)

    val appearance: StateFlow<Appearance> = settings.appearance
        .stateIn(viewModelScope, WhileUiSubscribed, Appearance())

    /** 用户添加的扫描文件夹（SAF 树 URI） */
    val scanFolders: StateFlow<List<String>> = settings.scanFolders
        .stateIn(viewModelScope, WhileUiSubscribed, emptyList())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setAccent(accent: AccentColor) {
        viewModelScope.launch { settings.setAccent(accent) }
    }

    fun rescan() {
        viewModelScope.launch { library.rescan() }
    }

    /** 修改后 LibraryRepository 会自动重新扫描 */
    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch { settings.setMinDurationSec(seconds) }
    }

    /** 添加一个要扫描的文件夹；LibraryRepository 会监听列表变化自动重扫 */
    fun addScanFolder(path: String) {
        viewModelScope.launch { settings.addScanFolder(path) }
    }

    /** 移除后 LibraryRepository 会监听列表变化自动重扫（不在列表里的歌曲会被清掉） */
    fun removeScanFolder(path: String) {
        viewModelScope.launch { settings.removeScanFolder(path) }
    }
}
