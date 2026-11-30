package com.kpa.piremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CropDin
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kpa.piremote.config.AppConfig
import com.kpa.piremote.config.AppConfigRepository
import com.kpa.piremote.config.CutoutMode
import com.kpa.piremote.config.SshAuth
import com.kpa.piremote.net.SshResult
import com.kpa.piremote.net.SshSuspend
import com.kpa.piremote.net.WakeOnLan
import kotlinx.coroutines.launch

/**
 * 分组卡片式设置页：
 * 网页地址 / 显示与挖孔屏适配（即时生效）/ 局域网唤醒 (WoL) / SSH 挂起（含测试连接）
 */
@Composable
fun SettingsScreen(
    repo: AppConfigRepository,
    onBack: () -> Unit,
    showToast: (String) -> Unit
) {
    val cfg = repo.current()
    val scope = rememberCoroutineScope()

    // ── 草稿状态（点“保存并应用”落盘；挖孔模式除外，选中即生效）──
    var webUrl by remember { mutableStateOf(cfg.webUrl) }
    var keepScreenOn by remember { mutableStateOf(cfg.keepScreenOn) }
    var pillSize by remember { mutableStateOf(cfg.pillSizeDp) }
    var wolEnabled by remember { mutableStateOf(cfg.wolEnabled) }
    var wolMac by remember { mutableStateOf(cfg.wolMac) }
    var wolBroadcast by remember { mutableStateOf(cfg.wolBroadcast) }
    var wolPortText by remember { mutableStateOf(cfg.wolPort.toString()) }
    var wolAutoWait by remember { mutableStateOf(cfg.wolAutoWait) }
    var sshFollow by remember { mutableStateOf(cfg.sshHostFollowWeb) }
    var sshHost by remember { mutableStateOf(cfg.sshHost) }
    var sshPortText by remember { mutableStateOf(cfg.sshPort.toString()) }
    var sshUser by remember { mutableStateOf(cfg.sshUser) }
    var sshAuth by remember { mutableStateOf(cfg.sshAuth) }
    var sshPassword by remember { mutableStateOf(cfg.sshPassword) }
    var sshPwdVisible by remember { mutableStateOf(false) }
    var sshKey by remember { mutableStateOf(cfg.sshPrivateKey) }
    var sshKeyPass by remember { mutableStateOf(cfg.sshKeyPassphrase) }
    var sshCmd by remember { mutableStateOf(cfg.suspendCommand) }

    var testState by remember { mutableStateOf<TestState>(TestState.Idle) }

    val urlKeyboard = KeyboardOptions(
        keyboardType = KeyboardType.Uri,
        capitalization = KeyboardCapitalization.None,
        autoCorrect = false
    )
    val numberKeyboard = KeyboardOptions(
        keyboardType = KeyboardType.Number,
        capitalization = KeyboardCapitalization.None,
        autoCorrect = false
    )

    fun draftConfig(): AppConfig = cfg.copy(
        webUrl = webUrl,
        keepScreenOn = keepScreenOn,
        pillSizeDp = pillSize,
        wolEnabled = wolEnabled,
        wolMac = wolMac,
        wolBroadcast = wolBroadcast,
        wolPort = wolPortText.toIntOrNull() ?: cfg.wolPort,
        wolAutoWait = wolAutoWait,
        sshHostFollowWeb = sshFollow,
        sshHost = sshHost,
        sshPort = sshPortText.toIntOrNull() ?: cfg.sshPort,
        sshUser = sshUser,
        sshAuth = sshAuth,
        sshPassword = sshPassword,
        sshPrivateKey = sshKey,
        sshKeyPassphrase = sshKeyPass,
        suspendCommand = sshCmd
    )

    fun save() {
        repo.update { draftConfig() }
        showToast("已保存并应用")
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ── 顶栏 ──────────────────────────────────────
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = "设置",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { save() }) {
                Text("保存并应用")
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── 1. 网页地址 ─────────────────────────────
            item {
                GroupCard(icon = Icons.Filled.Language, title = "网页地址") {
                    TextField(
                        value = webUrl,
                        onValueChange = { webUrl = it },
                        label = { Text("内网 Web 地址") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = urlKeyboard
                    )
                    Text(
                        text = "打开 App 即直达该地址；建议格式 http://IP:端口",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── 2. 显示与挖孔屏适配 ─────────────────────
            item {
                GroupCard(icon = Icons.Filled.CropDin, title = "显示与挖孔屏适配（即时生效）") {
                    ModeRow(
                        selected = cfg.cutoutMode == CutoutMode.IMMERSIVE_SAFE,
                        label = CutoutMode.IMMERSIVE_SAFE.label
                    ) { repo.update { it.copy(cutoutMode = CutoutMode.IMMERSIVE_SAFE) } }
                    ModeRow(
                        selected = cfg.cutoutMode == CutoutMode.FULL_BLEED,
                        label = CutoutMode.FULL_BLEED.label
                    ) { repo.update { it.copy(cutoutMode = CutoutMode.FULL_BLEED) } }
                    ModeRow(
                        selected = cfg.cutoutMode == CutoutMode.KEEP_STATUS_BAR,
                        label = CutoutMode.KEEP_STATUS_BAR.label
                    ) { repo.update { it.copy(cutoutMode = CutoutMode.KEEP_STATUS_BAR) } }

                    Text(
                        text = "悬浮球大小：${pillSize}dp",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = pillSize.toFloat(),
                        onValueChange = { pillSize = it.toInt() },
                        valueRange = 32f..64f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToggleRow(
                        label = "保持屏幕常亮",
                        checked = keepScreenOn,
                        onCheckedChange = { keepScreenOn = it }
                    )
                }
            }

            // ── 3. 局域网唤醒 (WoL) ─────────────────────
            item {
                GroupCard(icon = Icons.Filled.Power, title = "局域网唤醒 (WoL)") {
                    ToggleRow(
                        label = "启用 Wake-on-LAN",
                        checked = wolEnabled,
                        onCheckedChange = { wolEnabled = it }
                    )
                    TextField(
                        value = wolMac,
                        onValueChange = { wolMac = it },
                        label = { Text("目标 MAC 地址") },
                        placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (wolMac.isNotBlank() && !WakeOnLan.isValidMac(wolMac)) {
                        Text(
                            text = "MAC 格式不正确（12 位十六进制）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextField(
                        value = wolBroadcast,
                        onValueChange = { wolBroadcast = it },
                        label = { Text("广播地址") },
                        placeholder = {
                            Text(
                                if (cfg.effectiveWolBroadcast.isBlank())
                                    "留空 = 自动同网段 .255"
                                else "留空 = 自动 ${cfg.effectiveWolBroadcast}"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextField(
                        value = wolPortText,
                        onValueChange = { wolPortText = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("UDP 端口") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = numberKeyboard
                    )
                    ToggleRow(
                        label = "唤醒后自动轮询等待上线（45 秒）",
                        checked = wolAutoWait,
                        onCheckedChange = { wolAutoWait = it }
                    )
                }
            }

            // ── 4. SSH 挂起 ─────────────────────────────
            item {
                GroupCard(icon = Icons.Filled.Terminal, title = "SSH 挂起设置") {
                    ToggleRow(
                        label = "主机跟随 Web 地址 IP（${cfg.webHost ?: "未解析"}）",
                        checked = sshFollow,
                        onCheckedChange = { sshFollow = it }
                    )
                    TextField(
                        value = sshHost,
                        onValueChange = { sshHost = it },
                        label = { Text("SSH 主机 IP（不跟随时填写）") },
                        singleLine = true,
                        enabled = !sshFollow,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextField(
                        value = sshPortText,
                        onValueChange = { sshPortText = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("SSH 端口") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = numberKeyboard
                    )
                    TextField(
                        value = sshUser,
                        onValueChange = { sshUser = it },
                        label = { Text("用户名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AuthOption("密码", sshAuth == SshAuth.PASSWORD) { sshAuth = SshAuth.PASSWORD }
                        AuthOption("私钥", sshAuth == SshAuth.PRIVATE_KEY) { sshAuth = SshAuth.PRIVATE_KEY }
                    }
                    if (sshAuth == SshAuth.PASSWORD) {
                        TextField(
                            value = sshPassword,
                            onValueChange = { sshPassword = it },
                            label = { Text("密码") },
                            singleLine = true,
                            visualTransformation = if (sshPwdVisible) VisualTransformation.None
                            else PasswordVisualTransformation(),
                            trailingIcon = {
                                Icon(
                                    imageVector = if (sshPwdVisible) Icons.Filled.VisibilityOff
                                    else Icons.Filled.Visibility,
                                    contentDescription = "显示/隐藏",
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .clickable { sshPwdVisible = !sshPwdVisible }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        TextField(
                            value = sshKey,
                            onValueChange = { sshKey = it },
                            label = { Text("OpenSSH 私钥（粘贴整个文件内容）") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextField(
                            value = sshKeyPass,
                            onValueChange = { sshKeyPass = it },
                            label = { Text("私钥 Passphrase（可选）") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TextField(
                        value = sshCmd,
                        onValueChange = { sshCmd = it },
                        label = { Text("挂起命令") },
                        placeholder = { Text("systemctl suspend / sudo -n systemctl suspend") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            testState = TestState.Busy
                            scope.launch {
                                val r = SshSuspend.testConnection(draftConfig())
                                testState = TestState.Done(r)
                                showToast(if (r.success) "SSH 连接成功" else "SSH 连接失败")
                            }
                        },
                        enabled = testState !is TestState.Busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (testState is TestState.Busy) "测试中…" else "测试 SSH 连接")
                    }
                    if (testState is TestState.Done) {
                        val done = testState as? TestState.Done
                        if (done != null) {
                            Text(
                                text = "结果：${done.result.message}" +
                                    (done.result.exitCode?.let { "（exit=$it）" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (done.result.success) Color(0xFF4ADE80)
                                else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

// ── 小组件 ─────────────────────────────────────────────────────

@Composable
private fun GroupCard(
    icon: ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        content()
    }
}

@Composable
private fun ModeRow(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(20.dp)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else Color.Transparent,
                    shape = CircleShape
                )
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .align(Alignment.Center)
                        .background(MaterialTheme.colorScheme.onPrimary, shape = CircleShape)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AuthOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(999)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private sealed class TestState {
    object Idle : TestState()
    object Busy : TestState()
    data class Done(val result: SshResult) : TestState()
}
