package com.kpa.piremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

sealed class WakeState {
    object Idle : WakeState()
    data class Waking(val elapsedSec: Int) : WakeState()
    object WakeFailed : WakeState()
}

/**
 * 智能离线引导页：主机离线/休眠时覆盖在 WebView 上，
 * 提供一键唤醒（自动轮询端口）/ 重试 / 改配置。
 */
@Composable
fun OfflineCard(
    url: String,
    wolReady: Boolean,
    wakeState: WakeState,
    onWake: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    Color(0x000B1014),
                    Color(0xE60B1014),
                    Color(0x000B1014)
                )
            )
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
            padding = PaddingValues(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "主机离线 / 休眠中",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = "无法连接到 $url",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))
            when (val w = wakeState) {
                is WakeState.Waking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "正在唤醒并等待上线… ${w.elapsedSec}s / 45s",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                WakeState.WakeFailed -> {
                    Button(onClick = onWake) {
                        Text("重新唤醒电脑")
                    }
                }

                WakeState.Idle -> {
                    if (wolReady) {
                        Button(onClick = onWake) {
                            Text("一键唤醒电脑")
                        }
                    } else {
                        Button(onClick = onOpenSettings) {
                            Text("配置唤醒 (MAC) 后重试")
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRetry) { Text("重试连接") }
                TextButton(onClick = onOpenSettings) { Text("修改配置") }
            }
        }
    }
}
