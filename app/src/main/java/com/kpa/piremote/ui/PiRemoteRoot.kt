package com.kpa.piremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Power
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kpa.piremote.config.AppConfigRepository
import com.kpa.piremote.net.HostProbe
import com.kpa.piremote.net.SshSuspend
import com.kpa.piremote.net.WakeOnLan
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 唤醒流程状态 */
sealed interface WakeState {
    data object Idle : WakeState
    data class Waking(val elapsedSec: Int) : WakeState
    data object WakeFailed : WakeState
}

/**
 * 单页面 App：
 * 顶栏 / 在线状态 / [唤醒] [挂起] 两张卡片 / 配置输入区（改动即时生效）/ 最近操作
 */
@Composable
fun PiRemoteRoot(repo: AppConfigRepository) {
    val cfg by repo.config.collectAsState()
    val scope = rememberCoroutineScope()

    var online by remember { mutableStateOf<Boolean?>(null) }
    var wakeState by remember { mutableStateOf<WakeState>(WakeState.Idle) }
    var wakeJob by remember { mutableStateOf<Job?>(null) }
    var suspendConfirm by remember { mutableStateOf(false) }
    var suspendBusy by remember { mutableStateOf(false) }
    var lastMsg by remember { mutableStateOf<String?>(null) }

    val numberKeyboard = KeyboardOptions(
        keyboardType = KeyboardType.Number,
        capitalization = KeyboardCapitalization.None,
        autoCorrect = false
    )

    // ── 在线探测：每 3 秒一次（ping 优先，TCP 兜底）────────
    LaunchedEffect(cfg.host, cfg.probePort) {
        online = null
        if (!cfg.probeConfigured) return@LaunchedEffect
        while (true) {
            online = HostProbe.isAlive(cfg.host, cfg.probePort)
            delay(3_000)
        }
    }

    // ── 一键唤醒：Magic Packet → 每 2s 轮询 → 45s 超时 ──
    fun startWake() {
        val c = repo.current()
        if (!c.wolConfigured) {
            lastMsg = "未配置唤醒 MAC，请在下方填写"
            return
        }
        if (wakeJob?.isActive == true) return
        wakeJob = scope.launch {
            wakeState = WakeState.Waking(0)
            lastMsg = null
            // 依次发往：受限广播（AP 必转发）→ 子网广播 → 目标主机 IP（单播兜底）
            val targets = buildList {
                add("255.255.255.255")
                if (c.effectiveWolBroadcast.isNotBlank()) add(c.effectiveWolBroadcast)
                if (c.host.isNotBlank()) add(c.host)
            }
            val sent = WakeOnLan.send(c.wolMac, targets, c.wolPort)
            if (sent.isFailure) {
                wakeState = WakeState.WakeFailed
                lastMsg = "唤醒包发送失败：${sent.exceptionOrNull()?.message}"
                return@launch
            }
            if (!c.wolAutoWait || !c.probeConfigured) {
                wakeState = WakeState.Idle
                lastMsg = "唤醒包已发送"
                return@launch
            }
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 45_000L) {
                delay(2_000)
                wakeState = WakeState.Waking(((System.currentTimeMillis() - start) / 1000).toInt())
                if (HostProbe.isAlive(c.host, c.probePort)) {
                    wakeState = WakeState.Idle
                    lastMsg = "电脑已上线"
                    return@launch
                }
            }
            wakeState = WakeState.WakeFailed
            lastMsg = "45 秒内未检测到上线，请重试"
        }
    }

    // ── SSH 挂起 ─────────────────────────────────────
    val doSuspend: () -> Unit = {
        suspendConfirm = false
        suspendBusy = true
        scope.launch {
            val c = repo.current()
            val r = SshSuspend.exec(c, c.suspendCommand)
            suspendBusy = false
            lastMsg = if (r.success) r.message else "挂起失败：${r.message}"
        }
    }

    val waking = wakeState is WakeState.Waking
    val isOffline = online == false

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(12.dp))

            // ── 顶栏 ──────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Power,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "PiRemote",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (cfg.host.isBlank()) "未设置主机" else cfg.host,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── 在线状态 ──────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dotColor = when (online) {
                    true -> Color(0xFF4ADE80)
                    false -> Color(0xFFF87171)
                    null -> Color(0xFF94A3B8)
                }
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = when (online) {
                        true -> "在线"
                        false -> "离线"
                        null -> "探测中…"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when (online) {
                        true -> Color(0xFF4ADE80)
                        false -> Color(0xFFF87171)
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            // ── 唤醒 ─────────────────────────────────
            ActionCard(
                icon = Icons.Filled.Power,
                title = "唤醒电脑",
                subtitle = when {
                    waking -> "正在唤醒… ${((wakeState as WakeState.Waking).elapsedSec)} 秒"
                    wakeState == WakeState.WakeFailed -> "上次唤醒未成功，点击重试"
                    !cfg.wolConfigured -> "未配置 MAC，请在下方填写"
                    else -> "发送 Magic Packet 并等待启动"
                },
                enabled = !waking,
                highlighted = isOffline && !waking,
                busy = waking,
                onClick = { startWake() }
            )

            // ── 挂起 ─────────────────────────────────
            ActionCard(
                icon = Icons.Filled.Bedtime,
                title = "挂起电脑",
                subtitle = when {
                    suspendBusy -> "执行中…"
                    !cfg.sshConfigured -> "未配置 SSH 用户/密码"
                    online == true -> cfg.suspendCommand
                    else -> "主机离线，操作不可用"
                },
                enabled = cfg.sshConfigured && !suspendBusy && online == true,
                highlighted = false,
                busy = suspendBusy,
                onClick = { suspendConfirm = true }
            )

            // ── 配置区（改动即时保存生效）──────────────
            Text(
                text = "配置（改动即时生效）",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Field(
                label = "主机 IP",
                value = cfg.hostIp,
                onValueChange = { v -> repo.update { c -> c.copy(hostIp = v) } }
            )
            Field(
                label = "在线探测端口（TCP 兜底，默认 22）",
                value = cfg.probePort.toString(),
                keyboard = numberKeyboard,
                onValueChange = { v ->
                    val p = v.toIntOrNull()
                    if (p != null && p in 1..65535) repo.update { c -> c.copy(probePort = p) }
                }
            )
            Field(
                label = "唤醒 MAC 地址",
                value = cfg.wolMac,
                onValueChange = { v -> repo.update { c -> c.copy(wolMac = v) } }
            )
            Field(
                label = "WoL 广播地址（留空 = 自动同网段 .255）",
                value = cfg.wolBroadcast,
                onValueChange = { v -> repo.update { c -> c.copy(wolBroadcast = v) } }
            )
            Field(
                label = "SSH 用户名",
                value = cfg.sshUser,
                onValueChange = { v -> repo.update { c -> c.copy(sshUser = v) } }
            )
            Field(
                label = "SSH 密码",
                value = cfg.sshPassword,
                onValueChange = { v -> repo.update { c -> c.copy(sshPassword = v) } }
            )
            Field(
                label = "挂起命令",
                value = cfg.suspendCommand,
                onValueChange = { v -> repo.update { c -> c.copy(suspendCommand = v) } }
            )

            // ── 最近操作 ──────────────────────────────
            lastMsg?.let { msg ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { lastMsg = null }) {
                        Text("清除")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    // ── 挂起二次确认 ──────────────────────────────────
    if (suspendConfirm) {
        AlertDialog(
            onDismissRequest = { suspendConfirm = false },
            title = { Text("挂起电脑？") },
            text = {
                Text("将通过 SSH 在 ${cfg.effectiveSshHost} 执行：\n${cfg.suspendCommand}")
            },
            confirmButton = {
                Button(onClick = { doSuspend() }, enabled = !suspendBusy) {
                    Text(if (suspendBusy) "执行中…" else "确认挂起")
                }
            },
            dismissButton = {
                TextButton(onClick = { suspendConfirm = false }, enabled = !suspendBusy) {
                    Text("取消")
                }
            }
        )
    }
}

/** 单行输入框 */
@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboard: KeyboardOptions = KeyboardOptions.Default
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboard,
        modifier = Modifier.fillMaxWidth()
    )
}

/** 主操作卡片：图标 + 标题 + 副标题（+ 进行中进度环） */
@Composable
private fun ActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    highlighted: Boolean,
    busy: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (highlighted)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted)
                        MaterialTheme.colorScheme.onPrimary
                    else
                        MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.size(16.dp))
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    strokeWidth = 3.dp
                )
            }
        }
    }
}
