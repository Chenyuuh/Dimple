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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import kotlin.math.sin
import kotlin.random.Random

/**
 * 愿望页：一片会呼吸的泡泡场。
 * 被想得最多的五个待在亮处，点开能看它被想起过几次；
 * 其它的退到背景里，变成慢慢漂的小圆。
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
            animation = tween(13_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wish-phase",
    )

    PaperBackdrop(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val width = maxWidth
            val height = maxHeight
            val shortSide = min(width.value, height.value)
            val baseRadius = (shortSide * 0.17f).coerceIn(52f, 86f)

            DecorativeBubbles(
                phase = phase,
                seed = wishes.size * 17 + 5,
                modifier = Modifier.fillMaxSize(),
            )

            main.forEachIndexed { rank, wish ->
                val r = (baseRadius * WishWeight.radiusScale(rank)).dp
                val fx = MAIN_X[rank]
                val fy = MAIN_Y[rank]
                val dx = sin((phase + rank * 0.19f) * 2f * PI.toFloat()) * 5f
                val dy = cos((phase + rank * 0.23f) * 2f * PI.toFloat()) * 6f
                MainBubble(
                    wish = wish,
                    rank = rank,
                    radius = r,
                    modifier = Modifier
                        .offset(
                            x = width * fx - r + dx.dp,
                            y = height * fy - r + dy.dp,
                        ),
                    onOpen = { selectedId = wish.id },
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 18.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        MonoLabel("WISH FIELD · 点一个泡泡")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "愿望",
                            style = MaterialTheme.typography.displayMedium,
                            color = dimple.ink,
                        )
                    }
                    Text(
                        "${wishes.size} 个",
                        style = MaterialTheme.typography.displaySmall,
                        color = dimple.coral,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (wishes.isEmpty()) "许一个愿，它会变成一颗泡泡。\n想得越多，泡泡越大。"
                    else "最大的五个浮在中间，\n都是被你想得最多的。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimple.inkSoft,
                    lineHeight = 23.sp,
                )
            }

            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 116.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoLabel("轻点泡泡 · 看它被想起过几次", color = dimple.inkSoft.copy(alpha = 0.8f))
            }
            if (wishes.isNotEmpty()) {
                TextButton(
                    onClick = { showAll = true },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 82.dp),
                ) {
                    Text(
                        "全部愿望 ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = dimple.coral,
                    )
                }
            }

            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 114.dp)
                    .size(60.dp)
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
                    modifier = Modifier.size(26.dp),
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

@Composable
private fun DecorativeBubbles(phase: Float, seed: Int, modifier: Modifier = Modifier) {
    val palette = dimple.bubbles
    val ink = dimple.inkSoft
    val alpha = if (dimple.isDark) 0.30f else 0.42f
    val bubbles = remember(seed) {
        val random = Random(seed)
        List(15) {
            BackgroundBubble(
                x = 0.06f + random.nextFloat() * 0.88f,
                y = 0.08f + random.nextFloat() * 0.84f,
                radius = 0.025f + random.nextFloat() * 0.055f,
                colorIndex = random.nextInt(palette.size),
                speed = 0.6f + random.nextFloat() * 0.9f,
                phase = random.nextFloat() * 2f * PI.toFloat(),
            )
        }
    }
    Canvas(modifier) {
        val minSide = min(size.width, size.height)
        bubbles.forEach { bubble ->
            val sway = sin(phase * 2f * PI.toFloat() * bubble.speed + bubble.phase)
            val cx = size.width * bubble.x + sway * 10.dp.toPx()
            val cy = size.height * bubble.y + cos(phase * 2f * PI.toFloat() * bubble.speed + bubble.phase) * 12.dp.toPx()
            val radius = minSide * bubble.radius
            drawCircle(
                color = palette[bubble.colorIndex].copy(alpha = alpha),
                radius = radius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = ink.copy(alpha = 0.10f),
                radius = radius,
                center = Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = radius * 0.22f,
                center = Offset(cx - radius * 0.34f, cy - radius * 0.36f),
            )
        }
    }
}

@Composable
private fun MainBubble(
    wish: Wish,
    rank: Int,
    radius: Dp,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val fill = dimple.bubbles[rank % dimple.bubbles.size]
    val textColor = dimple.bubbleInk[rank % dimple.bubbleInk.size]
    val center = rank == 0

    Box(
        modifier = modifier
            .size(radius * 2)
            .shadow(
                elevation = if (center) 22.dp else 12.dp,
                shape = CircleShape,
                ambientColor = dimple.shadow,
                spotColor = dimple.shadow,
            )
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, dimple.ink.copy(alpha = 0.10f), CircleShape)
            .clickable(onClick = onOpen)
            .padding(horizontal = radius * 0.30f, vertical = radius * 0.24f),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (wish.pinned) {
                Text(
                    "◆ 置顶",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = textColor.copy(alpha = 0.75f),
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                wish.text,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = if (center) 20.sp else 14.sp,
                    lineHeight = if (center) 27.sp else 19.sp,
                ),
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = if (center) 5 else 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (center) 8.dp else 4.dp))
            Text(
                "× ${wish.count}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (center) 10.sp else 9.sp,
                color = textColor.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun WishDetailSheet(
    wish: Wish,
    onDismiss: () -> Unit,
    onAgain: () -> Unit,
    onPin: () -> Unit,
    onAchieve: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }

    DimpleSheet(
        onDismiss = onDismiss,
        title = if (wish.pinned) "置顶的愿望" else "一个愿望",
        subtitle = "被想起 ${wish.count} 次 · 最近 ${Clock.monthDotDay(
            Clock.epochDayOf(wish.lastWishedAt),
        )}",
    ) {
        Text(
            wish.text,
            style = MaterialTheme.typography.displaySmall,
            color = dimple.ink,
            lineHeight = 38.sp,
        )
        Spacer(Modifier.height(12.dp))
        MonoLabel(
            "从 ${Clock.monthDotDay(Clock.epochDayOf(wish.createdAt))} 开始，一直还在",
            color = dimple.inkSoft,
        )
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
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                "从愿望里删掉",
                style = MaterialTheme.typography.labelMedium,
                color = dimple.inkSoft.copy(alpha = 0.8f),
            )
        }
    }

    if (confirm) {
        DimpleDialog(
            title = "删掉这个愿望？",
            onDismiss = { confirm = false },
            confirmLabel = "删掉",
            destructive = true,
            onConfirm = {
                confirm = false
                onDelete()
            },
            content = {
                Text(
                    "它被想起过 ${wish.count} 次。删掉之后，这些次数也会一起消失。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimple.inkSoft,
                )
            },
        )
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
        subtitle = "${wishes.size} 个 · 按被想起的次数排列",
    ) {
        if (wishes.isEmpty()) {
            Text("还没有愿望。", style = NoteTextStyle, color = dimple.inkSoft)
        } else {
            LazyColumn(Modifier.heightIn(max = 430.dp)) {
                items(wishes, key = { it.id }) { wish ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(wish) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dimple.bubbles[wish.tint % dimple.bubbles.size]),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            wish.text,
                            style = NoteTextStyle,
                            color = dimple.ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (wish.pinned) {
                            Text(
                                "置顶",
                                style = MaterialTheme.typography.labelSmall,
                                color = dimple.coral,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        MonoLabel("×${wish.count}", color = dimple.inkSoft)
                    }
                }
            }
        }
    }
}

private data class BackgroundBubble(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorIndex: Int,
    val speed: Float,
    val phase: Float,
)

private val MAIN_X = floatArrayOf(0.50f, 0.20f, 0.80f, 0.19f, 0.81f)
private val MAIN_Y = floatArrayOf(0.46f, 0.27f, 0.24f, 0.71f, 0.69f)
