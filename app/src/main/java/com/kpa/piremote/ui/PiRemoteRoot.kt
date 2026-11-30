package com.kpa.piremote.ui

import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kpa.piremote.MainActivity
import com.kpa.piremote.config.AppConfigRepository
import com.kpa.piremote.config.CutoutMode
import com.kpa.piremote.net.HostProbe
import com.kpa.piremote.net.SshSuspend
import com.kpa.piremote.net.WakeOnLan
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class WebLoadState { LOADING, READY, OFFLINE }

/**
 * 应用根布局：
 * 全屏 WebView + 顶部细进度条 + 悬浮球 + 离线卡片 + 底部抽屉 + 设置页 + 挂起确认框
 */
@Composable
fun PiRemoteRoot(activity: MainActivity, repo: AppConfigRepository) {
    val cfg by repo.config.collectAsState()
    val scope = rememberCoroutineScope()

    val engine = remember { WebEngine(activity) }

    // ── Web 加载状态 ─────────────────────────────────
    var loadState by remember { mutableStateOf(WebLoadState.LOADING) }
    var progress by remember { mutableStateOf(0) }

    // ── 唤醒状态 ─────────────────────────────────────
    var wakeState by remember { mutableStateOf<WakeState>(WakeState.Idle) }
    var wakeJob by remember { mutableStateOf<Job?>(null) }

    // ── UI 状态 ──────────────────────────────────────
    var sheetOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var suspendConfirm by remember { mutableStateOf(false) }
    var suspendBusy by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf<Boolean?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val showMsg: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    // 文件上传：WebView onShowFileChooser ↔ ActivityResult
    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> FileChooserRouter.handleResult(result) }
    FileChooserRouter.launcher = { intent ->
        runCatching { fileChooserLauncher.launch(intent) }.isSuccess
    }

    // 引擎回调
    engine.onPageReady = {
        loadState = WebLoadState.READY
        online = true
    }
    engine.onPageError = {
        loadState = WebLoadState.OFFLINE
        online = false
    }
    engine.onProgress = { progress = it }

    // 首屏加载 + Web 地址变更时重载 + 12 秒超时保护（主机休眠时快速进入离线卡片）
    LaunchedEffect(cfg.webUrl) {
        loadState = WebLoadState.LOADING
        progress = 0
        engine.load(cfg.webUrl)
        delay(12_000)
        if (loadState == WebLoadState.LOADING) {
            loadState = WebLoadState.OFFLINE
        }
    }

    // 打开抽屉时异步探测连通性（不阻塞 UI）
    LaunchedEffect(sheetOpen) {
        if (sheetOpen) {
            online = null
            val c = repo.current()
            online = c.webHost != null && c.webPort > 0 &&
                HostProbe.isReachable(c.webHost!!, c.webPort)
        }
    }

    val reload = {
        wakeState = WakeState.Idle
        loadState = WebLoadState.LOADING
        progress = 0
        engine.load(repo.current().webUrl)
    }

    // ── 一键唤醒：发 Magic Packet → 每 2s 轮询端口 → 通了立即进网页 ──
    val startWake: () -> Unit = {
        val c = repo.current()
        if (!c.wolEnabled || !WakeOnLan.isValidMac(c.wolMac) || c.effectiveWolBroadcast.isBlank()) {
            showMsg("唤醒未配置：请先在设置里填写 MAC 地址")
            return
        }
        if (wakeJob?.isActive == true) return
        wakeJob = scope.launch {
            wakeState = WakeState.Waking(0)
            val sent = WakeOnLan.send(c.wolMac, c.effectiveWolBroadcast, c.wolPort)
            if (sent.isFailure) {
                wakeState = WakeState.WakeFailed
                showMsg("唤醒包发送失败：${sent.exceptionOrNull()?.message}")
                return@launch
            }
            val host = c.webHost
            val port = c.webPort
            if (host == null || port <= 0) {
                wakeState = WakeState.WakeFailed
                return@launch
            }
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 45_000L) {
                delay(2_000)
                wakeState = WakeState.Waking(((System.currentTimeMillis() - start) / 1000).toInt())
                if (HostProbe.isReachable(host, port)) {
                    wakeState = WakeState.Idle
                    showMsg("电脑已上线，进入网页…")
                    reload()
                    return@launch
                }
            }
            wakeState = WakeState.WakeFailed
            showMsg("45 秒内未检测到上线，请重试")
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
            showMsg(r.message)
        }
    }

    // 悬浮球停靠位置
    var pillEdgeRight by remember { mutableStateOf(repo.pillEdgeRight) }
    var pillYFrac by remember { mutableStateOf(repo.pillYFrac) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ── 全屏 WebView 容器（Insets padding 由 MainActivity 挂在 decorView 上处理）──
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    addView(
                        engine.webView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                    activity.webContainer = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 顶部细加载条
        if (loadState == WebLoadState.LOADING && progress in 1..99) {
            LinearProgressIndicator(
                progress = progress / 100f,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }

        // 离线引导卡片
        if (loadState == WebLoadState.OFFLINE) {
            OfflineCard(
                url = cfg.webUrl,
                wolReady = cfg.wolEnabled &&
                    WakeOnLan.isValidMac(cfg.wolMac) &&
                    cfg.effectiveWolBroadcast.isNotBlank(),
                wakeState = wakeState,
                onWake = startWake,
                onRetry = {
                    wakeState = WakeState.Idle
                    loadState = WebLoadState.LOADING
                    progress = 0
                    engine.reload()
                },
                onOpenSettings = {
                    sheetOpen = false
                    settingsOpen = true
                }
            )
        }

        // 悬浮控制球
        if (!sheetOpen && !settingsOpen) {
            FloatingPill(
                sizeDp = cfg.pillSizeDp,
                edgeRight = pillEdgeRight,
                yFrac = pillYFrac,
                onDocked = { e, y ->
                    pillEdgeRight = e
                    pillYFrac = y
                    repo.pillEdgeRight = e
                    repo.pillYFrac = y
                },
                onClick = { sheetOpen = true }
            )
        }

        // 轻提示
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // ── 底部快捷控制抽屉 ─────────────────────────────
    if (sheetOpen) {
        ControlSheet(
            onDismiss = { sheetOpen = false },
            statusText = cfg.webUrl,
            online = online,
            onWake = { startWake() },
            onSuspendRequest = {
                if (!cfg.sshConfigured) {
                    showMsg("SSH 未配置：请在设置里填写账号信息")
                } else {
                    suspendConfirm = true
                }
            },
            onRefresh = { engine.reload() },
            onBack = { canGoBack = engine.goBack() },
            onForward = { canGoForward = engine.goForward() },
            onToggleMode = {
                val next = when (cfg.cutoutMode) {
                    CutoutMode.IMMERSIVE_SAFE -> CutoutMode.FULL_BLEED
                    CutoutMode.FULL_BLEED -> CutoutMode.KEEP_STATUS_BAR
                    CutoutMode.KEEP_STATUS_BAR -> CutoutMode.IMMERSIVE_SAFE
                }
                repo.update { it.copy(cutoutMode = next) }
                showMsg(next.label)
            },
            onToggleKeepScreenOn = {
                repo.update { it.copy(keepScreenOn = !it.keepScreenOn) }
            },
            onHome = {
                loadState = WebLoadState.LOADING
                progress = 0
                engine.load(cfg.webUrl)
            },
            onOpenSettings = {
                sheetOpen = false
                settingsOpen = true
            },
            canGoBack = canGoBack,
            canGoForward = canGoForward,
            keepScreenOn = cfg.keepScreenOn,
            wakeState = wakeState,
            suspendBusy = suspendBusy
        )
    }

    // ── 设置页 ───────────────────────────────────────
    if (settingsOpen) {
        SettingsScreen(
            repo = repo,
            onBack = { settingsOpen = false },
            showToast = showMsg
        )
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
