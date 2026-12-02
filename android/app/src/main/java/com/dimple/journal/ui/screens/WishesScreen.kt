package com.dimple.journal.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
 * 愿望页：一团正在冒泡的泡泡簇。
 * 中间最大的一颗是最近想得最多的，周围四颗大的也能点；
 * 其余小泡泡只是气氛，慢慢聚拢、散开。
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
            animation = tween(18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wish-phase",
    )

    PaperBackdrop(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val headerTop = 96.dp
            val fieldHeight = (maxHeight - headerTop - 120.dp).coerceAtLeast(300.dp)
            val centerX = maxWidth * 0.5f
            val centerY = headerTop + fieldHeight * 0.50f
            val baseRadius = min(
                min(maxWidth.value * 0.295f, fieldHeight.value * 0.235f),
                108f,
            ).coerceAtLeast(82f).dp
            val satelliteRadius = baseRadius * 0.64f

            val spots = remember(baseRadius, centerX, centerY, wishes.size) {
                buildCluster(centerX, centerY, baseRadius)
            }

            ClusterHaze(
                centerX = centerX,
                centerY = centerY,
                radius = baseRadius,
                phase = phase,
                modifier = Modifier.fillMaxSize(),
            )

            AmbientBubbles(
                centerX = centerX,
                centerY = centerY,
                radius = baseRadius,
                phase = phase,
                seed = wishes.size * 31 + 7,
                modifier = Modifier.fillMaxSize(),
            )

            // 大泡泡先画，小泡泡压在上面，团簇才有前后。
            spots.sortedByDescending { it.radius }.forEach { spot ->
                val wish = main.getOrNull(spot.rank)
                val drift = sin((phase + spot.rank * 0.19f) * 2f * PI.toFloat())
                val bob = cos((phase + spot.rank * 0.27f) * 2f * PI.toFloat())
                val dx = spot.radius * (drift * 0.035f)
                val dy = spot.radius * (bob * 0.045f)
                val place = Modifier.offset {
                    IntOffset(
                        (spot.x.toPx() - spot.radius.toPx() + dx.toPx()).roundToInt(),
                        (spot.y.toPx() - spot.radius.toPx() + dy.toPx()).roundToInt(),
                    )
                }
                if (wish == null) {
                    EmptyBubble(
                        radius = spot.radius,
                        modifier = place.clickable { adding = true },
                    )
                } else {
                    ClusterBubble(
                        wish = wish,
                        rank = spot.rank,
                        radius = spot.radius,
                        center = spot.center,
                        modifier = place,
                        onOpen = { selectedId = wish.id },
                    )
                }
            }

            WishesHeader(
                count = wishes.size,
                onShowAll = { showAll = true },
                showAllEnabled = wishes.size > 5,
            )

            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 100.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .shadow(18.dp, CircleShape, ambientColor = dimple.shadow, spotColor = dimple.shadow)
                        .clip(CircleShape)
                        .background(dimple.coral)
                        .clickable { adding = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "许一个愿",
                        tint = Color(0xFFFFF8F0),
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text("许愿", fontSize = 11.sp, color = dimple.coral)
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
            Text("${draft.length} / 60", fontSize = 11.sp, color = dimple.inkSoft)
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

private data class BubbleSpot(
    val rank: Int,
    val x: Dp,
    val y: Dp,
    val radius: Dp,
    val center: Boolean,
)

/**
 * 不是均分的圆环，而是一团：中间一颗最大的，四颗大的半压在它身上，
 * 角度、距离和大小都带一点手摆的偏差。
 */
private fun buildCluster(
    centerX: Dp,
    centerY: Dp,
    baseRadius: Dp,
): List<BubbleSpot> {
    val random = Random(1911)
    val satellites = listOf(
        Triple(-126f, 0.66f, 0.92f),
        Triple(-46f, 0.61f, 1.00f),
        Triple(133f, 0.59f, 0.97f),
        Triple(48f, 0.56f, 1.02f),
    )
    val list = mutableListOf(BubbleSpot(0, centerX, centerY, baseRadius, center = true))
    satellites.forEachIndexed { index, (angleDeg, sizeFactor, distanceFactor) ->
        val radius = baseRadius * sizeFactor
        val angle = Math.toRadians((angleDeg + (random.nextFloat() - 0.5f) * 7f).toDouble())
        val distance = (baseRadius.value + radius.value) * distanceFactor * 0.93f
        val x = centerX + (cos(angle).toFloat() * distance).dp
        val y = centerY + (sin(angle).toFloat() * distance * 0.94f).dp
        list += BubbleSpot(index + 1, x, y, radius, center = false)
    }
    return list
}

@Composable
private fun ClusterHaze(
    centerX: Dp,
    centerY: Dp,
    radius: Dp,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val warm = dimple.coral.copy(alpha = if (dimple.isDark) 0.16f else 0.20f)
    val cool = dimple.butter.copy(alpha = if (dimple.isDark) 0.10f else 0.16f)
    val clear = Color.Transparent
    Canvas(modifier) {
        val c = Offset(centerX.toPx(), centerY.toPx())
        val breathe = 1f + sin(phase * 2f * PI.toFloat()) * 0.02f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(warm, clear),
                center = c,
                radius = radius.toPx() * 2.5f * breathe,
            ),
            radius = radius.toPx() * 2.5f * breathe,
            center = c,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cool, clear),
                center = Offset(c.x + radius.toPx() * 0.55f, c.y - radius.toPx() * 0.5f),
                radius = radius.toPx() * 1.25f,
            ),
            radius = radius.toPx() * 1.3f,
            center = Offset(c.x + radius.toPx() * 0.55f, c.y - radius.toPx() * 0.5f),
        )
    }
}

@Composable
private fun AmbientBubbles(
    centerX: Dp,
    centerY: Dp,
    radius: Dp,
    phase: Float,
    seed: Int,
    modifier: Modifier = Modifier,
) {
    val palette = dimple.bubbles
    val alphaBoost = if (dimple.isDark) 0.55f else 1f
    val blobs = remember(seed, centerX, centerY, radius) {
        val random = Random(seed)
        List(26) {
            val angle = random.nextFloat() * 2f * PI.toFloat()
            val spread = 0.55f + random.nextFloat() * 0.95f
            val r = (5f + random.nextFloat() * random.nextFloat() * 26f)
            AmbientBlob(
                x = centerX + (cos(angle) * radius.value * 1.65f * spread).dp,
                y = centerY + (sin(angle) * radius.value * 1.45f * spread).dp,
                radius = r,
                color = palette[it % palette.size],
                alpha = (0.10f + random.nextFloat() * 0.30f) * alphaBoost,
                speed = 0.4f + random.nextFloat() * 0.8f,
                phase = random.nextFloat() * 2f * PI.toFloat(),
            )
        }
    }
    Canvas(modifier) {
        blobs.forEach { blob ->
            val wobble = sin(phase * 2f * PI.toFloat() * blob.speed + blob.phase)
            val cx = blob.x.toPx() + wobble * 4.dp.toPx()
            val cy = blob.y.toPx() + cos(phase * 2f * PI.toFloat() * blob.speed * 0.8f + blob.phase) * 5.dp.toPx()
            val r = blob.radius.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        blob.color.copy(alpha = blob.alpha),
                        blob.color.copy(alpha = blob.alpha * 0.25f),
                        Color.Transparent,
                    ),
                    center = Offset(cx - r * 0.22f, cy - r * 0.28f),
                    radius = r * 1.1f,
                ),
                radius = r,
                center = Offset(cx, cy),
            )
        }
    }
}

private data class AmbientBlob(
    val x: Dp,
    val y: Dp,
    val radius: Float,
    val color: Color,
    val alpha: Float,
    val speed: Float,
    val phase: Float,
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
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "愿望",
                fontFamily = FontFamily.Serif,
                fontSize = 34.sp,
                lineHeight = 38.sp,
                color = dimple.ink,
            )
            Spacer(Modifier.width(9.dp))
            Text(
                "$count",
                fontFamily = FontFamily.Serif,
                fontSize = 20.sp,
                color = dimple.coral,
                modifier = Modifier.padding(bottom = 5.dp),
            )
            Spacer(Modifier.weight(1f))
            if (showAllEnabled) {
                TextButton(onClick = onShowAll, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("全部", fontSize = 12.sp, color = dimple.inkSoft)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (count == 0) "写下第一个愿望，它会浮起来。"
            else "越常想起，泡泡越大。",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = dimple.inkSoft.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun ClusterBubble(
    wish: Wish,
    rank: Int,
    radius: Dp,
    center: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val fill = dimple.bubbles[rank % dimple.bubbles.size]
    val ink = dimple.bubbleInk[rank % dimple.bubbleInk.size]
    val glassWhite = Color.White.copy(alpha = if (dimple.isDark) 0.28f else 0.52f)
    val innerRim = Color.White.copy(alpha = if (dimple.isDark) 0.20f else 0.34f)
    val pinned = dimple.coral

    Box(
        modifier = modifier
            .size(radius * 2)
            .clickable(onClick = onOpen),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = size.minDimension
            val r = d / 2f
            val c = Offset(r, r)

            // 外围的光，泡泡才会像浮着。
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fill.copy(alpha = 0.26f), fill.copy(alpha = 0.08f), Color.Transparent),
                    center = c,
                    radius = r * 1.45f,
                ),
                radius = r * 1.45f,
                center = c,
            )

            // 球体：左上高光，边缘微微发暗。
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(fill, Color.White, 0.68f),
                        lerp(fill, Color.White, 0.24f),
                        fill,
                        lerp(fill, Color.Black, 0.12f),
                    ),
                    center = Offset(r * 0.66f, r * 0.56f),
                    radius = r * 1.35f,
                ),
                radius = r,
                center = c,
            )

            drawCircle(
                color = innerRim,
                radius = r - 0.8.dp.toPx(),
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glassWhite, Color.Transparent),
                    center = Offset(r * 0.67f, r * 0.55f),
                    radius = r * 0.30f,
                ),
                radius = r * 0.30f,
                center = Offset(r * 0.67f, r * 0.55f),
            )

            if (wish.pinned) {
                drawCircle(
                    color = pinned,
                    radius = r - 3.dp.toPx(),
                    center = c,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx())),
                    ),
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = radius * 0.29f, vertical = radius * 0.26f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                wish.text,
                fontFamily = FontFamily.Serif,
                fontSize = if (center) 19.sp else 12.5.sp,
                lineHeight = if (center) 26.sp else 17.sp,
                fontWeight = if (center) FontWeight.Medium else FontWeight.Normal,
                color = ink,
                textAlign = TextAlign.Center,
                maxLines = if (center) 4 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (center) 7.dp else 4.dp))
            Text(
                "× ${wish.count}",
                fontFamily = FontFamily.Monospace,
                fontSize = if (center) 9.sp else 8.sp,
                color = ink.copy(alpha = 0.6f),
            )
        }

        if (wish.pinned) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = radius * 0.20f, end = radius * 0.20f)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(pinned),
            )
        }
    }
}

@Composable
private fun EmptyBubble(radius: Dp, modifier: Modifier = Modifier) {
    val outline = dimple.inkSoft.copy(alpha = 0.22f)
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
        Text(
            "+",
            fontFamily = FontFamily.Serif,
            fontSize = 22.sp,
            color = dimple.inkSoft.copy(alpha = 0.7f),
        )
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
            Text(
                "从 ${Clock.monthDotDay(Clock.epochDayOf(wish.createdAt))} 一直还在",
                fontSize = 11.sp,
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
            fontSize = 12.sp,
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
            Text("…", fontSize = 10.sp, color = dimple.inkSoft)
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
