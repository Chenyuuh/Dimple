package com.dimple.journal.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shuffle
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Note
import com.dimple.journal.data.Photo
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.rememberPhotoBitmap
import com.dimple.journal.ui.components.DashedFrame
import com.dimple.journal.ui.components.DimpleSheet
import com.dimple.journal.ui.components.GhostButton
import com.dimple.journal.ui.components.MonoLabel
import com.dimple.journal.ui.components.PrimaryButton
import com.dimple.journal.ui.components.ShadowPaper
import com.dimple.journal.ui.components.Tape
import com.dimple.journal.ui.theme.NoteTextStyle
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * 时间轴：照片不是排成一行行表格，而是像冲洗出来的相纸，
 * 用一条起伏的点线串起来，边上是随手贴下的留言。
 */
@Composable
fun TimelineScreen(
    container: AppContainer,
    onOpenPhoto: (Photo) -> Unit,
    onGoToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = container.repository
    val photos by repository.observeAllPhotos().collectAsState(initial = emptyList())
    val notes by repository.observeAllNotes().collectAsState(initial = emptyList())
    val days = remember(photos, notes) { groupDays(photos, notes) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val flow = rememberInfiniteTransition(label = "timeline-flow")
    val phase by flow.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flow-phase",
    )

    var noteDay by remember { mutableStateOf<Long?>(null) }

    PaperBackdrop(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 132.dp),
        ) {
            item(key = "timeline-header") {
                TimelineHeader(
                    dayCount = days.size,
                    photoCount = photos.size,
                    noteCount = notes.size,
                    onShuffle = {
                        if (days.isNotEmpty()) {
                            val target = (0 until days.size).random() + 1
                            scope.launch { listState.animateScrollToItem(target) }
                        }
                    },
                )
            }

            if (days.isEmpty()) {
                item(key = "timeline-empty") { EmptyTimeline(onGoToday) }
            } else {
                itemsIndexed(days, key = { _, day -> day.epochDay }) { index, day ->
                    DayBlock(
                        day = day,
                        index = index,
                        phase = phase,
                        onOpenPhoto = onOpenPhoto,
                        onAddNote = { noteDay = day.epochDay },
                    )
                }
            }
        }
    }

    noteDay?.let { day ->
        var draft by remember(day) { mutableStateOf("") }
        DimpleSheet(
            onDismiss = { noteDay = null },
            title = "给 ${Clock.monthDotDay(day)} 留一句",
            subtitle = "会贴在这一天的末尾，像一张便签。",
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 280) draft = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("那天发生了什么？", color = dimple.inkSoft) },
                textStyle = NoteTextStyle,
                minLines = 4,
                maxLines = 7,
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
            )
            Spacer(Modifier.height(6.dp))
            MonoLabel("${draft.length} / 280", color = dimple.inkSoft)
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = "贴上去",
                enabled = draft.isNotBlank(),
                onClick = {
                    val text = draft
                    scope.launch {
                        repository.addNote(day, null, text)
                        draft = ""
                        noteDay = null
                    }
                },
            )
        }
    }
}

@Composable
private fun TimelineHeader(
    dayCount: Int,
    photoCount: Int,
    noteCount: Int,
    onShuffle: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 18.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                MonoLabel("PHOTO LOG · 只在这台手机上")
                Spacer(Modifier.height(6.dp))
                Text(
                    "时间轴",
                    style = MaterialTheme.typography.displayMedium,
                    color = dimple.ink,
                )
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(dimple.paperRaised)
                    .clickable(onClick = onShuffle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Shuffle,
                    contentDescription = "随便看看",
                    tint = dimple.inkSoft,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "$dayCount 天 · $photoCount 张照片 · $noteCount 条留言",
            style = MaterialTheme.typography.labelMedium,
            color = dimple.inkSoft,
        )
        Spacer(Modifier.height(22.dp))
        Text(
            "日子被照片切成一段一段，\n留言是缝在边上的线。",
            style = MaterialTheme.typography.bodyMedium,
            color = dimple.inkSoft.copy(alpha = 0.9f),
            lineHeight = 23.sp,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EmptyTimeline(onGoToday: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DashedFrame(Modifier.fillMaxWidth().height(300.dp)) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "还没有照片",
                    style = MaterialTheme.typography.displaySmall,
                    color = dimple.ink,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "首页今天的那张照片，\n会最先出现在这里。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimple.inkSoft,
                    lineHeight = 23.sp,
                )
                Spacer(Modifier.height(22.dp))
                GhostButton("去记下今天", onGoToday)
            }
        }
    }
}

@Composable
private fun DayBlock(
    day: TimelineDay,
    index: Int,
    phase: Float,
    onOpenPhoto: (Photo) -> Unit,
    onAddNote: () -> Unit,
) {
    val paper = dimple.paper
    val spine = dimple.hairline
    val accent = dimple.coral
    val entries = remember(day) { day.entries() }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 11.dp.toPx()
            val amplitude = 11.dp.toPx()
            val shift = phase * step * 6f
            var y = -step + (shift % step)
            var i = 0
            while (y < size.height) {
                val x = size.width / 2f + sin((y / 64f) * PI.toFloat()) * amplitude
                val major = (i + (shift / step).toInt()) % 7 == 0
                drawCircle(
                    color = if (major) accent.copy(alpha = 0.45f) else spine.copy(alpha = 0.65f),
                    radius = if (major) 2.1.dp.toPx() else 1.1.dp.toPx(),
                    center = Offset(x, y),
                )
                y += step
                i++
            }
        }

        Column(Modifier.fillMaxWidth()) {
            DayHeader(day = day, index = index, onAddNote = onAddNote)
            entries.forEachIndexed { entryIndex, entry ->
                TimelineEntry(
                    side = if (entryIndex % 2 == 0) Side.START else Side.END,
                    entry = entry,
                    onOpenPhoto = onOpenPhoto,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DayHeader(day: TimelineDay, index: Int, onAddNote: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(dimple.paper)
            .padding(horizontal = 22.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Clock.monthDotDay(day.epochDay),
            style = MaterialTheme.typography.displaySmall,
            color = dimple.ink,
            fontWeight = FontWeight.Normal,
        )
        Spacer(Modifier.width(12.dp))
        Column {
            MonoLabel("${Clock.weekdayCn(day.epochDay)} · ${day.photos.size} 张", color = dimple.inkSoft)
            Spacer(Modifier.height(3.dp))
            MonoLabel(
                if (day.notes.isEmpty()) "还没有留言" else "${day.notes.size} 条留言",
                color = if (day.notes.isEmpty()) dimple.inkSoft.copy(alpha = 0.6f) else dimple.coral,
            )
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onAddNote) {
            Text(
                "＋ 留言",
                style = MaterialTheme.typography.labelMedium,
                color = dimple.coral,
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            (index + 1).toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelSmall,
            color = dimple.inkSoft.copy(alpha = 0.45f),
        )
    }
}

private enum class Side { START, END }

private sealed interface Entry {
    data class Pic(val photo: Photo) : Entry
    data class Stick(val note: Note, val fromPhoto: Boolean) : Entry
}

@Composable
private fun TimelineEntry(
    side: Side,
    entry: Entry,
    onOpenPhoto: (Photo) -> Unit,
) {
    val nodeColor = when (entry) {
        is Entry.Pic -> dimple.ink
        is Entry.Stick -> dimple.coral
    }
    val dash = dimple.hairline
    val ring = dimple.paper

    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val cy = size.height / 2f
            val cx = size.width / 2f + sin((cy / 64f) * PI.toFloat()) * 11.dp.toPx()
            val edge = if (side == Side.START) {
                12.dp.toPx() + (size.width - 24.dp.toPx() - 58.dp.toPx()) / 2f
            } else {
                size.width - 12.dp.toPx() - (size.width - 24.dp.toPx() - 58.dp.toPx()) / 2f
            }
            drawLine(
                color = dash,
                start = Offset(cx, cy),
                end = Offset(edge, cy),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
                cap = StrokeCap.Round,
            )
            drawCircle(ring, radius = 6.5.dp.toPx(), center = Offset(cx, cy))
            drawCircle(nodeColor, radius = 3.4.dp.toPx(), center = Offset(cx, cy))
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (side == Side.START) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    EntryContent(entry, Side.START, onOpenPhoto)
                }
                Spacer(Modifier.width(58.dp))
                Spacer(Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(58.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    EntryContent(entry, Side.END, onOpenPhoto)
                }
            }
        }
    }
}

@Composable
private fun EntryContent(entry: Entry, side: Side, onOpenPhoto: (Photo) -> Unit) {
    when (entry) {
        is Entry.Pic -> PhotoEntry(photo = entry.photo, side = side, onOpen = onOpenPhoto)
        is Entry.Stick -> StickyEntry(note = entry.note, fromPhoto = entry.fromPhoto, side = side)
    }
}

@Composable
private fun PhotoEntry(photo: Photo, side: Side, onOpen: (Photo) -> Unit) {
    val bitmap = rememberPhotoBitmap(photo.path, 520)
    val rotation = if (side == Side.START) -2.6f else 2.8f

    ShadowPaper(
        modifier = Modifier
            .width(148.dp)
            .clickable { onOpen(photo) },
        rotation = rotation,
        contentPadding = PaddingValues(6.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .background(dimple.paper),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                photo.caption.ifBlank { Clock.hourMinute(photo.takenAt) },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = MaterialTheme.typography.displaySmall.fontFamily,
                ),
                color = dimple.ink,
                maxLines = 2,
            )
            Spacer(Modifier.height(4.dp))
            MonoLabel(Clock.hourMinute(photo.takenAt), color = dimple.inkSoft.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun StickyEntry(note: Note, fromPhoto: Boolean, side: Side) {
    val background = if (fromPhoto) {
        dimple.jade.copy(alpha = 0.16f)
    } else {
        dimple.butter.copy(alpha = 0.38f)
    }
    val rotation = if (side == Side.START) 2.2f else -2.4f

    ShadowPaper(
        modifier = Modifier.width(148.dp),
        rotation = rotation,
        offset = 4.dp,
        background = background,
        contentPadding = PaddingValues(10.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                note.text,
                style = NoteTextStyle,
                color = dimple.ink,
                maxLines = 7,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonoLabel(
                    Clock.hourMinute(note.createdAt),
                    color = dimple.inkSoft.copy(alpha = 0.8f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (fromPhoto) "关于照片" else "便签",
                    style = MaterialTheme.typography.labelSmall,
                    color = dimple.inkSoft.copy(alpha = 0.65f),
                )
            }
        }
        Tape(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp),
            rotation = if (fromPhoto) 2f else -3f,
            width = 52.dp,
        )
    }
}

private class TimelineDay(
    val epochDay: Long,
    val photos: List<Photo>,
    val notes: List<Note>,
) {
    fun entries(): List<Entry> = buildList {
        notes.filter { it.photoId == null }.forEach { add(Entry.Stick(it, fromPhoto = false)) }
        photos.forEach { photo ->
            add(Entry.Pic(photo))
            notes.filter { it.photoId == photo.id }.forEach { add(Entry.Stick(it, fromPhoto = true)) }
        }
    }
}

private fun groupDays(photos: List<Photo>, notes: List<Note>): List<TimelineDay> {
    val byDay = linkedMapOf<Long, MutableList<Photo>>()
    photos.forEach { byDay.getOrPut(it.epochDay) { mutableListOf() }.add(it) }
    val notesByDay = notes.groupBy { it.epochDay }
    val days = (byDay.keys + notesByDay.keys).toSortedSet(reverseOrder())
    return days.map { day ->
        val pics = byDay[day].orEmpty().sortedBy { it.takenAt }
        val sticks = notesByDay[day].orEmpty().sortedBy { it.createdAt }
        TimelineDay(day, pics, sticks)
    }
}
