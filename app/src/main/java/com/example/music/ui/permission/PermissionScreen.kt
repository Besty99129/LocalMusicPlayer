package com.example.music.ui.permission

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme

/** 权限引导页。被永久拒绝后，按钮改为跳转系统设置。 */
@Composable
fun PermissionScreen(
    permanentlyDenied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding()
            .padding(horizontal = 32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFF5E73), colors.accent))),
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.permission_title), style = AppTheme.typography.title1, color = colors.label)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.permission_message),
            style = AppTheme.typography.body,
            color = colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        if (permanentlyDenied) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.permission_denied_hint),
                style = AppTheme.typography.footnote,
                color = colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(36.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .bounceClick(pressedScale = 0.97f, onClick = if (permanentlyDenied) onOpenSettings else onRequest)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accent),
        ) {
            Text(
                text = stringResource(if (permanentlyDenied) R.string.permission_open_settings else R.string.permission_grant),
                style = AppTheme.typography.headline,
                color = Color.White,
            )
        }
    }
}
