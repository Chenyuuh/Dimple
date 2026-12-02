package com.dimple.journal.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.ui.theme.dimple

@Composable
fun Hairline(
    modifier: Modifier = Modifier,
    color: Color = dimple.hairline,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}

@Composable
fun MonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = dimple.inkSoft,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        maxLines = 1,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonoLabel(text)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) { Hairline() }
    }
}

/** 手账用的硬投影：不是阴影，是一块错位的纸。 */
@Composable
fun ShadowPaper(
    modifier: Modifier = Modifier,
    rotation: Float = 0f,
    offset: Dp = 5.dp,
    background: Color = dimple.paperRaised,
    corner: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.rotate(rotation)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(x = offset, y = offset)
                .background(dimple.shadow, RoundedCornerShape(corner)),
        )
        Box(
            Modifier
                .background(background, RoundedCornerShape(corner))
                .padding(contentPadding),
            content = content,
        )
    }
}

/** 虚线相框：首页展开后的「今天」。 */
@Composable
fun DashedFrame(
    modifier: Modifier = Modifier,
    color: Color = dimple.inkSoft,
    content: @Composable BoxScope.() -> Unit,
) {
    val tick = dimple.coral
    Box(
        modifier = modifier.background(color.copy(alpha = 0.03f), RoundedCornerShape(2.dp)),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .drawDash(color, tick),
        )
        content()
    }
}

private fun Modifier.drawDash(frame: Color, tick: Color): Modifier = this.then(
    Modifier.drawBehind {
        val stroke = 1.2.dp.toPx()
        val dash = PathEffect.dashPathEffect(
            floatArrayOf(9.dp.toPx(), 7.dp.toPx()),
            0f,
        )
        drawRoundRect(
            color = frame,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke, pathEffect = dash),
        )
        // 四角的小十字，像裁切标记
        val mark = 7.dp.toPx()
        val inset = 10.dp.toPx()
        val c = tick.copy(alpha = 0.8f)
        listOf(
            Offset(inset, inset) to Offset(inset, inset),
            Offset(size.width - inset, inset) to Offset(size.width - inset, inset),
            Offset(inset, size.height - inset) to Offset(inset, size.height - inset),
            Offset(size.width - inset, size.height - inset) to Offset(size.width - inset, size.height - inset),
        ).forEach { (p, _) ->
            drawLine(c, Offset(p.x - mark / 2, p.y), Offset(p.x + mark / 2, p.y), 1.dp.toPx())
            drawLine(c, Offset(p.x, p.y - mark / 2), Offset(p.x, p.y + mark / 2), 1.dp.toPx())
        }
    },
)

/** 胶带。半透明，两端略毛。 */
@Composable
fun Tape(
    modifier: Modifier = Modifier,
    rotation: Float = -4f,
    color: Color = dimple.tape,
    width: Dp = 70.dp,
) {
    val paper = dimple.paper
    Box(
        modifier
            .width(width)
            .height(18.dp)
            .rotate(rotation)
            .drawBehind {
                drawRect(color)
                val edge = 1.5.dp.toPx()
                drawRect(color.copy(alpha = 0.35f), size = Size(size.width, edge))
                drawRect(
                    color.copy(alpha = 0.35f),
                    topLeft = Offset(0f, size.height - edge),
                    size = Size(size.width, edge),
                )
                val tooth = 3.dp.toPx()
                val teeth = (size.height / tooth).toInt().coerceAtLeast(1)
                for (i in 0 until teeth) {
                    val y = i * tooth
                    drawRect(
                        paper.copy(alpha = 0.55f),
                        topLeft = Offset(size.width - tooth * 0.6f, y),
                        size = Size(tooth * 0.6f, tooth * 0.5f),
                    )
                    drawRect(
                        paper.copy(alpha = 0.55f),
                        topLeft = Offset(0f, y + tooth * 0.5f),
                        size = Size(tooth * 0.6f, tooth * 0.5f),
                    )
                }
            },
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = dimple.coral,
            contentColor = Color(0xFFFFF8F1),
            disabledContainerColor = dimple.hairline,
            disabledContentColor = dimple.inkSoft,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 17.sp,
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(1.dp, dimple.hairline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = dimple.ink),
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, fontSize = 15.sp)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = dimple.ink,
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .border(1.dp, dimple.hairline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DimpleSheet(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = dimple.paperRaised,
        contentColor = dimple.ink,
        scrimColor = Color.Black.copy(alpha = 0.32f),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .width(34.dp)
                    .height(3.dp)
                    .background(dimple.inkSoft.copy(alpha = 0.35f), RoundedCornerShape(2.dp)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 8.dp)
                .navigationBarsPadding(),
        ) {
            Text(title, style = MaterialTheme.typography.displaySmall, color = dimple.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = dimple.inkSoft)
            }
            Spacer(Modifier.height(20.dp))
            content()
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun DimpleDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String = "取消",
    destructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dimple.paperRaised,
        shape = RoundedCornerShape(3.dp),
        title = {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = dimple.ink,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                content = content,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (destructive) dimple.coral else dimple.ink,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, style = MaterialTheme.typography.titleMedium, color = dimple.inkSoft)
            }
        },
    )
}

@Composable
fun EmptyPhotoTile(
    modifier: Modifier = Modifier,
    caption: String = "还没有照片",
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(dimple.paperRaised),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .border(1.dp, dimple.inkSoft.copy(alpha = 0.45f), CircleShape),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            caption,
            style = MaterialTheme.typography.labelMedium,
            color = dimple.inkSoft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
