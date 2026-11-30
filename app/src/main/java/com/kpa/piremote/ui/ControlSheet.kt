package com.kpa.piremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlSheet(
    onDismiss: () -> Unit,
    statusText: String,
    online: Boolean?,
    onWake: () -> Unit,
    onSuspendRequest: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onToggleMode: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onHome: () -> Unit,
    onOpenSettings: () -> Unit,
    canGoBack: Boolean,
    canGoForward: Boolean,
    keepScreenOn: Boolean,
    wakeState: WakeState,
    suspendBusy: Boolean
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(width = 34.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 顶部状态行：地址 + 实时连通状态 ─────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dotColor = when (online) {
                    true -> Color(0xFF4ADE80)
                    false -> Color(0xFFF87171)
                    null -> Color(0xFF94A3B8)
                }
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = when (online) {
                        true -> "在线"
                        false -> "离线"
                        null -> "检测中"
                    },
                    color = dotColor,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            // ── 电源控制区：唤醒 / 挂起 两张大卡片 ─────────────
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PowerCard(
                    icon = Icons.Filled.Power,
                    title = "唤醒电脑",
                    subtitle = when (val w = wakeState) {
                        is WakeState.Waking -> "正在唤醒… ${w.elapsedSec}s"
                        WakeState.WakeFailed -> "未检测到上线"
                        WakeState.Idle -> "发送 Magic Packet"
                    },
                    containerColor = Color(0xFF0E3A46),
                    contentColor = Color(0xFF7FDCEA),
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp),
                    onClick = onWake
                )
                PowerCard(
                    icon = Icons.Filled.Bedtime,
                    title = "挂起电脑",
                    subtitle = if (suspendBusy) "执行中…" else "SSH 远程挂起",
                    containerColor = Color(0xFF4A3A14),
                    contentColor = Color(0xFFF5C979),
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp),
                    onClick = onSuspendRequest
                )
            }

            // ── 网页与显示快捷操作行 ─────────────────────────
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip(Icons.Filled.Refresh, "刷新", Modifier.weight(1f), onClick = onRefresh)
                ActionChip(
                    Icons.Filled.ArrowBack, "后退", Modifier.weight(1f),
                    enabled = canGoBack,
                    onClick = onBack
                )
                ActionChip(
                    Icons.Filled.ArrowForward, "前进", Modifier.weight(1f),
                    enabled = canGoForward,
                    onClick = onForward
                )
                ActionChip(Icons.Filled.ScreenShare, "全屏", Modifier.weight(1f), onClick = onToggleMode)
                ActionChip(
                    Icons.Filled.LightMode, "常亮", Modifier.weight(1f),
                    active = keepScreenOn,
                    onClick = onToggleKeepScreenOn
                )
                ActionChip(Icons.Filled.Home, "首页", Modifier.weight(1f), onClick = onHome)
            }

            // ── 底部入口：设置 ───────────────────────────────
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .clickable { onOpenSettings() }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PowerCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(containerColor)
            .clickable { onClick() }
            .padding(14.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = contentColor
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                }
            )
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier.alpha(0.45f)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 10.dp)
                .size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .padding(bottom = 8.dp)
        )
    }
}
