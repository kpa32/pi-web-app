package com.kpa.piremote

import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.kpa.piremote.config.CutoutMode
import com.kpa.piremote.ui.PiRemoteRoot
import com.kpa.piremote.ui.theme.PiRemoteTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 单 Activity 容器。
 *
 * 全屏 / 挖孔 / 状态栏的统一控制点：
 * 1. Edge-to-Edge：WindowCompat.setDecorFitsSystemWindows(window, false)
 * 2. 状态栏/导航栏显隐：WindowInsetsControllerCompat + BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
 * 3. 防 ColorOS 状态栏回弹：onResume / onWindowFocusChanged 重新锁定
 * 4. Insets：挂在 decorView 上，按挖孔模式给 content 视图算 padding（挖孔 + 状态栏 + 导航栏）
 */
class MainActivity : ComponentActivity() {

    private val repo get() = (application as PiRemoteApp).configRepo

    private val insetsHandler: (View, WindowInsetsCompat) -> WindowInsetsCompat = { _, insets ->
        val cfg = repo.current()
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        val status = insets.getInsets(WindowInsetsCompat.Type.statusBars())
        val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

        val top = when (cfg.cutoutMode) {
            // B 模式：100% 铺满物理边缘（含挖孔区）
            CutoutMode.FULL_BLEED -> 0
            // A：挖孔安全留白；C：状态栏可见时再让出状态栏高度
            else -> cutout.top + status.top
        }
        val bottom = nav.bottom
        (window.decorView.findViewById<ViewGroup>(android.R.id.content))
            ?.setPadding(0, top, 0, bottom)

        WindowInsetsCompat.Builder(insets)
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
            .build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { v, insets ->
            insetsHandler(v, insets)
        }
        applyCutoutMode()
        reapplySystemBars()

        // 配置变化时实时生效（挖孔模式 / 常亮）
        lifecycleScope.launch {
            repo.config.collectLatest { cfg ->
                applyCutoutMode()
                reapplySystemBars()
                if (cfg.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        setContent {
            PiRemoteTheme {
                PiRemoteRoot(repo = repo)
            }
        }
    }

    /** 挖孔区绘制模式：API 28+ shortEdges；API 35+ 必须显式 ALWAYS（否则默认禁止进入挖孔区） */
    private fun applyCutoutMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val mode = if (Build.VERSION.SDK_INT >= 35) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            val lp = window.attributes
            if (lp.layoutInDisplayCutoutMode != mode) {
                window.attributes = lp.apply { layoutInDisplayCutoutMode = mode }
            }
        }
    }

    /** 按当前挖孔模式锁定状态栏/导航栏显隐 */
    fun reapplySystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        when (repo.current().cutoutMode) {
            CutoutMode.KEEP_STATUS_BAR ->
                controller.show(WindowInsetsCompat.Type.systemBars())
            CutoutMode.IMMERSIVE_SAFE, CutoutMode.FULL_BLEED ->
                controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onResume() {
        super.onResume()
        reapplySystemBars()
    }

    /** ColorOS 防回弹：弹窗关闭 / 输入法收起导致窗口重新获焦时，重新锁定沉浸状态 */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) reapplySystemBars()
    }
}
