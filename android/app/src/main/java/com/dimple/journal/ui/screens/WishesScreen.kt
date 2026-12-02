package com.dimple.journal.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Wish
import com.dimple.journal.domain.Clock
import com.dimple.journal.domain.WishWeight
import com.dimple.journal.ui.components.DimpleDialog
import com.dimple.journal.ui.components.DimpleSheet
import com.dimple.journal.ui.components.GhostButton
import com.dimple.journal.ui.components.MonoLabel
import com.dimple.journal.ui.components.PrimaryButton
import com.dimple.journal.ui.theme.NoteTextStyle
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * 愿望页：一片会呼吸的泡泡场。
 * 最中间那枚最大的，是被想得最多的；四角还有四枚可以点。
 * 其余的退到背景里，变成慢慢漂的小圆。
 */
@Composable
fun WishesScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val repository = container.repository
    val scope = rememberCoroutineScope()
    val wishes by repository.observeWishes().collectAsState(initial = emptyList())

    var adding by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var showAll by remember { mutableStateOf(false) }

    val selected = wishes.firstOrNull { it.id == selectedId }
    val main = remember(wishes) { WishWeight.mainWishes(wishes) }

    val float = rememberInfiniteTransition(label = "wish-float")
    val phase by float.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wish-phase",
    )

    PaperBackdrop(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val fieldTop = 124.dp
            val fieldHeight = (maxHeight - fieldTop - 104.dp).coerceAtLeast(300.dp)
            val baseRadius = min(min(maxWidth.value * 0.245f, fieldHeight.value * 0.185f), 94f)
                .coerceAtLeast(66f)
                .dp
            val satRadius = baseRadius * 0.62f

            AmbientBubbles(
                phase = phase,
                seed = wishes.size * 17 + 5,
                modifier = Modifier.fillMaxSize(),
            )

            Orbit(centerX = maxWidth * 0.5f, centerY = fieldTop + fieldHeight * 0.37f, radius = baseRadius)

            main.forEachIndexed { rank, wish ->
                val slot = SLOTS[rank]
                val r = if (slot.center) baseRadius else satRadius
                val sway = sin((phase + rank * 0.17f) * 2f * PI.toFloat())
                val bob = cos((phase + rank * 0.23f) * 2f * PI.toFloat())
                WishBubble(
                    wish = wish,
                    rank = rank,
                    radius = r,
                    center = slot.center,
                    modifier = Modifier.offset {
                        IntOffset(
                            (maxWidth.toPx() * slot.x - r.toPx() + sway * 3.2f * density).roundToInt(),
                            (fieldTop.toPx() + fieldHeight.toPx() * slot.y - r.toPx() + bob * 3.8f * density).roundToInt(),
                        )
                    },
                    onOpen = { selectedId = wish.id },
                )
            }

            if (main.size < 5) {
                for (index in main.size until 5) {
                    val slot = SLOTS[index]
                    val r = if (slot.center) baseRadius else satRadius
                    EmptyBubble(
                        radius = r,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (maxWidth.toPx() * slot.x - r.toPx()).roundToInt(),
                                    (fieldTop.toPx() + fieldHeight.toPx() * slot.y - r.toPx()).roundToInt(),
                                )
                            }
                            .clickable { adding = true },
                    )
                }
            }

            WishesHeader(
                count = wishes.size,
                onShowAll = { showAll = true },
                showAllEnabled = wishes.size > 5,
            )

            MonoLabel(
                "轻点一个圆 · 看看它被想起过几次",
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 22.dp, bottom = 108.dp),
                color = dimple.inkSoft.copy(alpha = 0.75f),
            )

            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 102.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(58.dp)
                        .shadow(14.dp, CircleShape, ambientColor = dimple.shadow, spotColor = dimple.shadow)
                        .clip(CircleShape)
                        .background(dimple.coral)
                        .clickable { adding = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "许一个愿",
                        tint = Color(0xFFFFF8F0),
                        modifier = Modifier.size(25.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "许愿",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    color = dimple.coral,
                )
            }
        }
    }

    if (adding) {
        DimpleSheet(
            onDismiss = { adding = false },
            title = "许一个愿",
            subtitle = "它会长成一颗泡泡；再许一次，它就会更大一点。",
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 60) draft = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("想要的东西，写短一点", color = dimple.inkSoft) },
                textStyle = NoteTextStyle,
                minLines = 2,
                maxLines = 3,
                colors = fieldColors(),
            )
            Spacer(Modifier.height(6.dp))
            MonoLabel("${draft.length} / 60", color = dimple.inkSoft)
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = "放进去",
                enabled = draft.isNotBlank(),
                onClick = {
                    val text = draft
                    scope.launch {
                        repository.addWish(text)
                        draft = ""
                        adding = false
                    }
                },
            )
        }
    }

    selected?.let { wish ->
        WishDetailSheet(
            wish = wish,
            rank = main.indexOfFirst { it.id == wish.id },
            onDismiss = { selectedId = null },
            onAgain = {
                scope.launch { repository.wishAgain(wish.id) }
            },
            onPin = {
                scope.launch { repository.setPinned(wish.id, !wish.pinned) }
            },
            onAchieve = {
                scope.launch {
                    repository.setAchieved(wish.id, true)
                    selectedId = null
                }
            },
            onDelete = {
                scope.launch {
                    repository.deleteWish(wish.id)
                    selectedId = null
                }
            },
        )
    }

    if (showAll) {
        AllWishesSheet(
            wishes = remember(wishes) { wishes.sortedWith(WishWeight.rankComparator()) },
            onDismiss = { showAll = false },
            onPick = {
                showAll = false
                selectedId = it.id
            },
        )
    }
}

private data class BubbleSlot(
    val x: Float,
    val y: Float,
    val center: Boolean = false,
)

private val SLOTS = listOf(
    BubbleSlot(0.50f, 0.37f, center = true),
    BubbleSlot(0.17f, 0.13f),
    BubbleSlot(0.83f, 0.15f),
    BubbleSlot(0.16f, 0.73f),
    BubbleSlot(0.84f, 0.71f),
)

@Composable
private fun WishesHeader(count: Int, onShowAll: () -> Unit, showAllEnabled: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 22.dp)
            .padding(top = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoLabel("WISH FIELD", color = dimple.coral)
            Spacer(Modifier.weight(1f))
            if (showAllEnabled) {
                TextButton(onClick = onShowAll, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(
                        "全部 $count ›",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 0.6.sp,
                        color = dimple.inkSoft,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "愿望",
                fontFamily = FontFamily.Serif,
                fontSize = 34.sp,
                lineHeight = 38.sp,
                color = dimple.ink,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "$count",
                fontFamily = FontFamily.Serif,
                fontSize = 21.sp,
                color = dimple.coral,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (count == 0) "写下一个愿望，它会浮起来。"
            else "想得越多，圆就越大。中间那枚是最近的答案。",
            fontSize = 11.sp,
            lineHeight = 18.sp,
            color = dimple.inkSoft,
        )
    }
}

@Composable
private fun Orbit(centerX: Dp, centerY: Dp, radius: Dp) {
    val ink = dimple.inkSoft
    val dot = dimple.coral.copy(alpha = 0.45f)
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(centerX.toPx(), centerY.toPx())
        drawCircle(
            color = ink.copy(alpha = 0.16f),
            radius = radius.toPx() * 1.5f,
            center = center,
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 7.dp.toPx())),
            ),
        )
        drawCircle(
            color = ink.copy(alpha = 0.07f),
            radius = radius.toPx() * 1.92f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = dot,
            radius = 2.dp.toPx(),
            center = Offset(center.x + radius.toPx() * 1.5f, center.y),
        )
    }
}

@Composable
private fun AmbientBubbles(phase: Float, seed: Int, modifier: Modifier = Modifier) {
    val palette = dimple.bubbles
    val random = remember(seed) { Random(seed) }
    val spots = remember(seed) {
        List(11) {
            Triple(
                0.04f + random.nextFloat() * 0.92f,
                0.10f + random.nextFloat() * 0.80f,
                7f + random.nextFloat() * 17f,
            )
        }
    }
    val alpha = if (dimple.isDark) 0.16f else 0.26f
    Canvas(modifier) {
        spots.forEachIndexed { index, (x, y, r) ->
            val sway = sin(phase * 2f * PI.toFloat() * (0.5f + index % 3 * 0.24f) + index)
            drawCircle(
                color = palette[index % palette.size].copy(alpha = alpha),
                radius = r.dp.toPx(),
                center = Offset(
                    size.width * x + sway * 6.dp.toPx(),
                    size.height * y + cos(phase * 2f * PI.toFloat() * 0.8f + index) * 7.dp.toPx(),
                ),
            )
        }
    }
}

@Composable
private fun WishBubble(
    wish: Wish,
    rank: Int,
    radius: Dp,
    center: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val fill = dimple.bubbles[rank % dimple.bubbles.size]
    val ink = dimple.bubbleInk[rank % dimple.bubbleInk.size]
    val highlight = lerp(fill, Color.White, if (dimple.isDark) 0.14f else 0.36f)
    val pinnedColor = dimple.coral
    val border = dimple.ink.copy(alpha = if (dimple.isDark) 0.22f else 0.12f)
    val dark = dimple.isDark
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.28f else 0.09f)
    val pinnedRing = pinnedColor.copy(alpha = if (dark) 0.85f else 0.75f)

    Box(
        modifier = modifier
            .size(radius * 2)
            .clickable(onClick = onOpen),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = size.minDimension
            val r = d / 2f
            drawCircle(
                color = shadowColor,
                radius = r,
                center = Offset(r, r + 6.dp.toPx()),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(highlight, fill),
                    center = Offset(d * 0.32f, d * 0.26f),
                    radius = d * 0.85f,
                ),
                radius = r,
                center = Offset(r, r),
            )
            drawCircle(color = border, radius = r, center = Offset(r, r), style = Stroke(1.dp.toPx()))
            if (wish.pinned) {
                drawCircle(
                    color = pinnedRing,
                    radius = r + 5.dp.toPx(),
                    center = Offset(r, r),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 4.dp.toPx()),
                        ),
                        cap = StrokeCap.Round,
                    ),
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = radius * 0.31f, vertical = radius * 0.25f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (wish.pinned) {
                Text(
                    "◆ 置顶",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    letterSpacing = 0.4.sp,
                    color = pinnedColor,
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                wish.text,
                fontFamily = FontFamily.Serif,
                fontSize = if (center) 19.sp else 13.sp,
                lineHeight = if (center) 26.sp else 18.sp,
                fontWeight = if (center) androidx.compose.ui.text.font.FontWeight.Medium
                else androidx.compose.ui.text.font.FontWeight.Normal,
                color = ink,
                textAlign = TextAlign.Center,
                maxLines = if (center) 4 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (center) 8.dp else 5.dp))
            Text(
                "× ${wish.count}",
                fontFamily = FontFamily.Monospace,
                fontSize = if (center) 9.sp else 8.sp,
                letterSpacing = 0.5.sp,
                color = ink.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun EmptyBubble(radius: Dp, modifier: Modifier = Modifier) {
    val outline = dimple.inkSoft.copy(alpha = 0.18f)
    Box(modifier.size(radius * 2), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(
                color = outline,
                radius = r - 1.dp.toPx(),
                center = Offset(r, r),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(3.dp.toPx(), 6.dp.toPx()),
                    ),
                ),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("+", fontFamily = FontFamily.Serif, fontSize = 20.sp, color = dimple.inkSoft.copy(alpha = 0.7f))
            Text(
                "写一个",
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                letterSpacing = 0.5.sp,
                color = dimple.inkSoft.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun WishDetailSheet(
    wish: Wish,
    rank: Int,
    onDismiss: () -> Unit,
    onAgain: () -> Unit,
    onPin: () -> Unit,
    onAchieve: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }

    DimpleSheet(
        onDismiss = onDismiss,
        title = when {
            rank == 0 -> "最大的那个愿望"
            rank in 1..4 -> "第 ${rank + 1} 大的愿望"
            else -> "一个愿望"
        },
        subtitle = "被想起 ${wish.count} 次 · 最近 ${Clock.monthDotDay(Clock.epochDayOf(wish.lastWishedAt))}",
    ) {
        Box(Modifier.padding(top = 4.dp)) {
            Text(
                "\u201C",
                modifier = Modifier.offset(x = (-4).dp, y = (-14).dp),
                fontFamily = FontFamily.Serif,
                fontSize = 52.sp,
                lineHeight = 52.sp,
                color = dimple.coral.copy(alpha = 0.22f),
            )
            Text(
                wish.text,
                modifier = Modifier.padding(top = 26.dp),
                fontFamily = FontFamily.Serif,
                fontSize = 25.sp,
                lineHeight = 38.sp,
                color = dimple.ink,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RepeatDots(count = wish.count)
            Spacer(Modifier.width(9.dp))
            MonoLabel(
                "从 ${Clock.monthDotDay(Clock.epochDayOf(wish.createdAt))} 一直还在",
                color = dimple.inkSoft,
            )
        }
        Spacer(Modifier.height(22.dp))
        PrimaryButton(text = "再想一次", onClick = onAgain)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                text = if (wish.pinned) "取消置顶" else "置顶",
                onClick = onPin,
                modifier = Modifier.weight(1f),
            )
            GhostButton(text = "完成了", onClick = onAchieve, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "把它删掉",
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(2.dp))
                .clickable { confirm = true }
                .padding(vertical = 12.dp),
            textAlign = TextAlign.Center,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            color = dimple.inkSoft,
        )
    }

    if (confirm) {
        DimpleDialog(
            title = "删掉这个愿望？",
            onDismiss = { confirm = false },
            confirmLabel = "删掉",
            onConfirm = {
                confirm = false
                onDelete()
            },
            destructive = true,
        ) {
            Text(
                wish.text,
                fontFamily = FontFamily.Serif,
                fontSize = 17.sp,
                lineHeight = 26.sp,
                color = dimple.ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "删掉就找不回来了。",
                fontSize = 12.sp,
                color = dimple.inkSoft,
            )
        }
    }
}


@Composable
private fun RepeatDots(count: Int) {
    val shown = count.coerceIn(1, 10)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(shown) {
            Box(
                Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(dimple.coral.copy(alpha = if (it == shown - 1) 0.9f else 0.4f)),
            )
        }
        if (count > 10) {
            Text(
                "…",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = dimple.inkSoft,
            )
        }
    }
}

@Composable
private fun AllWishesSheet(
    wishes: List<Wish>,
    onDismiss: () -> Unit,
    onPick: (Wish) -> Unit,
) {
    DimpleSheet(
        onDismiss = onDismiss,
        title = "全部愿望",
        subtitle = "按想得多少排。点一条，回到它的圆。",
    ) {
        LazyColumn(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 430.dp),
        ) {
            items(wishes, key = { it.id }) { wish ->
                val index = wishes.indexOf(wish)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .clickable { onPick(wish) }
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "%02d".format(index + 1),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = dimple.inkSoft.copy(alpha = 0.7f),
                        modifier = Modifier.width(26.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (wish.pinned) {
                                Icon(
                                    Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = dimple.coral,
                                    modifier = Modifier.size(11.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                wish.text,
                                fontFamily = FontFamily.Serif,
                                fontSize = 15.sp,
                                color = dimple.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        "× ${wish.count}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = dimple.inkSoft,
                    )
                }
            }
        }
    }
}
