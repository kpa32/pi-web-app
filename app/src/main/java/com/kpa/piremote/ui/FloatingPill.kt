package com.kpa.piremote.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * 可拖动边缘悬浮球：
 * - 默认吸附在屏幕右侧边缘，记住上次停靠位置（左/右 + 纵向比例）
 * - 3 秒不操作自动淡化到 0.35 透明度，点击即唤醒
 * - 拖动松手后平滑贴边
 */
@Composable
fun FloatingPill(
    sizeDp: Int,
    edgeRight: Boolean,
    yFrac: Float,
    onDocked: (edgeRight: Boolean, yFrac: Float) -> Unit,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val pillPx = with(density) { sizeDp.dp.toPx() }
    val marginPx = with(density) { 10.dp.toPx() }
    val pillDp = sizeDp.dp

    var screenW by remember { mutableStateOf(0f) }
    var screenH by remember { mutableStateOf(0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var movedPx by remember { mutableStateOf(0f) }
    var downTime by remember { mutableStateOf(0L) }
    var lastInteract by remember { mutableStateOf(System.currentTimeMillis()) }
    var idle by remember { mutableStateOf(true) }

    // 尺寸就绪后按记忆位置初始化
    LaunchedEffect(screenW, screenH) {
        if (screenW > 0f && screenH > 0f) {
            val x = if (edgeRight) screenW - pillPx - marginPx else marginPx
            val y = (yFrac * screenH).coerceIn(marginPx, screenH - pillPx - marginPx)
            offset = Offset(x, y)
        }
    }

    // 闲置 3 秒淡化
    val alphaTarget by animateFloatAsState(
        targetValue = if (idle) 0.35f else 1f,
        label = "pillAlpha"
    )
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(600)
            idle = !dragging && System.currentTimeMillis() - lastInteract > 3000L
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                screenW = coords.size.width.toFloat()
                screenH = coords.size.height.toFloat()
            }
    ) {
        Box(
            Modifier
                .size(pillDp)
                .offset { IntOffset(offset.x.toInt(), offset.y.toInt()) }
                .alpha(alphaTarget)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Press -> {
                                    dragging = true
                                    movedPx = 0f
                                    downTime = event.changes.firstOrNull()?.uptimeMillis ?: 0L
                                    lastInteract = System.currentTimeMillis()
                                    idle = false
                                }

                                PointerEventType.Move -> {
                                    if (!dragging) continue
                                    val ch = event.changes.firstOrNull()
                                    if (ch != null && (ch.pressed || ch.previousPressed)) {
                                        val delta = ch.positionChange()
                                        movedPx += hypot(delta.x.toDouble(), delta.y.toDouble()).toFloat()
                                        val nx = (offset.x + delta.x)
                                            .coerceIn(marginPx, (screenW - pillPx - marginPx).coerceAtLeast(marginPx))
                                        val ny = (offset.y + delta.y)
                                            .coerceIn(marginPx, (screenH - pillPx - marginPx).coerceAtLeast(marginPx))
                                        offset = Offset(nx, ny)
                                        lastInteract = System.currentTimeMillis()
                                    }
                                }

                                PointerEventType.Release -> {
                                    if (dragging) {
                                        dragging = false
                                        // 贴边吸附
                                        val snapX = if (offset.x + pillPx / 2 > screenW / 2) {
                                            screenW - pillPx - marginPx
                                        } else {
                                            marginPx
                                        }
                                        offset = Offset(snapX, offset.y)
                                        onDocked(snapX > screenW / 2, (offset.y + pillPx / 2) / screenH)
                                        lastInteract = System.currentTimeMillis()
                                        idle = false
                                        // 轻点（时间短 + 位移小）= 打开控制面板
                                        if ((event.changes.firstOrNull()?.uptimeMillis ?: 0L) - downTime < 350 && movedPx < 24f) {
                                            onClick()
                                        }
                                    }
                                }

                                else -> Unit
                            }
                        }
                    }
                }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Filled.Menu,
                contentDescription = "控制面板",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxSize()
                    .padding((sizeDp * 0.24).dp)
            )
        }
    }
}
