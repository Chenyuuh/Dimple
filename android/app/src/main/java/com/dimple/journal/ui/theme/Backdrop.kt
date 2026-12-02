package com.dimple.journal.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

/**
 * 背景是一层雾：上面偏冷、下面偏暖，左上有一团很大的浅色光，
 * 不画颗粒、不画纸纹，让卡片自己浮着。
 */
@Composable
fun PaperBackdrop(
    modifier: Modifier = Modifier,
    blobs: Boolean = true,
    children: @Composable BoxScope.() -> Unit,
) {
    val c = dimple
    val transition = rememberInfiniteTransition(label = "backdrop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 42_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.linearGradient(
                    colors = listOf(c.bgTop, c.paper, c.bgBottom),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.7f, size.height),
                ),
            )
            if (!blobs) return@Canvas

            val driftX = cos(phase) * size.width * 0.015f
            val driftY = sin(phase) * size.width * 0.012f

            // 左上很大的一团冷光
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (c.isDark) c.jade else Color(0xFFD9DEF0)).copy(alpha = if (c.isDark) 0.16f else 0.55f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.28f + driftX, size.height * 0.24f + driftY),
                    radius = size.width * 0.86f,
                ),
                radius = size.width * 0.86f,
                center = Offset(size.width * 0.28f + driftX, size.height * 0.24f + driftY),
            )

            // 右下一团很淡的暖光
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (c.isDark) c.coral else Color(0xFFF3E2CE)).copy(alpha = if (c.isDark) 0.10f else 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 1.02f, size.height * 0.82f),
                    radius = size.width * 0.62f,
                ),
                radius = size.width * 0.62f,
                center = Offset(size.width * 1.02f, size.height * 0.82f),
            )
        }
        children()
    }
}
