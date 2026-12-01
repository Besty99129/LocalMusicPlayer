package com.example.music.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.music.library.LibraryRepository
import com.example.music.ui.navigation.AppScaffold
import com.example.music.ui.permission.AudioPermission
import com.example.music.ui.permission.PermissionScreen
import com.example.music.ui.permission.hasAudioPermission
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val library: LibraryRepository,
) : ViewModel() {
    /** 有权限后开始扫描并监听媒体库变化 */
    fun onPermissionGranted() = library.start()
}

/** 根界面：没有权限时显示引导页，有权限后进入主界面。 */
@Composable
fun AppRoot(viewModel: MainViewModel = hiltViewModel()) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasAudioPermission(context)) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        // 拒绝后系统不再弹窗（shouldShowRationale 为 false），只能去系统设置里开启
        permanentlyDenied = !ok && (context as? Activity)?.shouldShowRequestPermissionRationale(AudioPermission) == false
    }

    // 用户可能在系统设置里开启或关闭了权限
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = hasAudioPermission(context)
    }
    LaunchedEffect(granted) {
        if (granted) viewModel.onPermissionGranted()
    }

    if (granted) {
        AppScaffold()
    } else {
        PermissionScreen(
            permanentlyDenied = permanentlyDenied,
            onRequest = { launcher.launch(AudioPermission) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
        )
    }
}
