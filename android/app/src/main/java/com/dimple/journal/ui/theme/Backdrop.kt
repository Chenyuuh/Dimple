package com.dimple.journal.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class Speck(
    val x: Float,
    val y: Float,
    val r: Float,
    val alpha: Float,
    val vertical: Boolean,
)

/**
 * 纸张底：米白、细颗粒、四角一点很淡的彩。
 * 颗粒用固定种子生成，所以每次打开都是同一张纸，不会闪。
 */
@Composable
fun PaperBackdrop(
    modifier: Modifier = Modifier,
    blobs: Boolean = true,
    children: @Composable BoxScope.() -> Unit,
) {
    val c = dimple
    val specks = remember {
        val random = Random(20261202)
        List(520) {
            Speck(
                x = random.nextFloat(),
                y = random.nextFloat(),
                r = 0.5f + random.nextFloat() * 1.4f,
                alpha = 0.012f + random.nextFloat() * 0.04f,
                vertical = random.nextInt(7) == 0,
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "paper")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Box(modifier = modifier.background(c.paper)) {
        if (blobs) {
            Canvas(Modifier.fillMaxSize()) {
                drawBlobs(phase.value, c)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            specks.forEach { s ->
                val color = c.ink.copy(alpha = s.alpha)
                if (s.vertical) {
                    drawLine(
                        color = color,
                        start = Offset(s.x * size.width, s.y * size.height),
                        end = Offset(s.x * size.width + 0.8f, (s.y + 0.02f) * size.height),
                        strokeWidth = 0.8f,
                    )
                } else {
                    drawCircle(
                        color = color,
                        radius = s.r,
                        center = Offset(s.x * size.width, s.y * size.height),
                    )
                }
            }
        }
        children()
    }
}

private fun DrawScope.drawBlobs(phase: Float, c: DimpleColors) {
    val w = size.width
    val h = size.height
    val drift = sin(phase) * 18f
    val drift2 = sin(phase + 1.7f) * 22f

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(c.coral.copy(alpha = if (c.isDark) 0.12f else 0.10f), Color.Transparent),
            center = Offset(w * 0.06f + drift, h * 0.10f),
            radius = w * 0.75f,
        ),
        size = Size(w, h),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(c.jade.copy(alpha = if (c.isDark) 0.14f else 0.09f), Color.Transparent),
            center = Offset(w * 0.96f - drift2, h * 0.72f + drift2 * 0.4f),
            radius = w * 0.85f,
        ),
        size = Size(w, h),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(c.butter.copy(alpha = if (c.isDark) 0.10f else 0.13f), Color.Transparent),
            center = Offset(w * 0.78f + drift2 * 0.5f, h * 0.06f),
            radius = w * 0.55f,
        ),
        size = Size(w, h),
    )
}
