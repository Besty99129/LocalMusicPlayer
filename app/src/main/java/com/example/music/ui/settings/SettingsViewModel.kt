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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    /** 用户额外指定要扫描的文件夹 */
    val scanFolders: StateFlow<List<String>> = settings.scanFolders
        .stateIn(viewModelScope, WhileUiSubscribed, emptyList())

    /** 上一次"收录指定文件夹"的结果：提交给系统扫描器的文件数；null 表示还没扫过 */
    private val _indexedCount = MutableStateFlow<Int?>(null)
    val indexedCount: StateFlow<Int?> = _indexedCount.asStateFlow()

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

    /** 添加一个要扫描的文件夹，并立刻收录一次 */
    fun addScanFolder(path: String) {
        viewModelScope.launch {
            settings.addScanFolder(path)
            val count = library.indexCustomFolders()
            _indexedCount.value = count
            library.refresh()
        }
    }

    fun removeScanFolder(path: String) {
        viewModelScope.launch {
            settings.removeScanFolder(path)
            library.rescan()
        }
    }
}
