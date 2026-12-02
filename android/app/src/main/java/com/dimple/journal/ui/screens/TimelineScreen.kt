package com.dimple.journal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Note
import com.dimple.journal.data.Photo
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.rememberPhotoBitmap
import com.dimple.journal.ui.components.PageTitle
import com.dimple.journal.ui.components.PillAction
import com.dimple.journal.ui.components.RoundIcon
import com.dimple.journal.ui.components.SoftCard
import com.dimple.journal.ui.components.SoftChevron
import com.dimple.journal.ui.components.SoftSheet
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.launch

private data class DayGroup(
    val epochDay: Long,
    val photos: List<Photo>,
    val notes: List<Note>,
)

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

    val days = remember(photos, notes) {
        val byDay = (photos.map { it.epochDay } + notes.map { it.epochDay }).distinct().sortedDescending()
        byDay.map { day ->
            DayGroup(
                epochDay = day,
                photos = photos.filter { it.epochDay == day }.sortedBy { it.takenAt },
                notes = notes.filter { it.epochDay == day }.sortedBy { it.createdAt },
            )
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var noteDay by remember { mutableStateOf<Long?>(null) }

    PaperBackdrop(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 124.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            item {
                PageTitle(
                    title = "时间轴",
                    badge = photos.size.takeIf { it > 0 }?.toString(),
                    trailing = {
                        RoundIcon(
                            icon = Icons.Outlined.Shuffle,
                            contentDescription = "随便看看",
                            onClick = {
                                if (days.isNotEmpty()) {
                                    scope.launch {
                                        val index = (0 until days.size).random() + 1
                                        listState.animateScrollToItem(index)
                                    }
                                }
                            },
                        )
                    },
                )
            }

            if (days.isEmpty()) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("还没有照片", fontSize = 16.sp, color = dimple.inkSoft)
                        Spacer(Modifier.height(16.dp))
                        PillAction("去记录", onGoToday)
                    }
                }
            } else {
                items(count = days.size, key = { days[it].epochDay }) { index ->
                    DaySection(
                        group = days[index],
                        index = index,
                        onOpen = onOpenPhoto,
                        onAddNote = { noteDay = days[index].epochDay },
                    )
                }
            }
        }
    }

    noteDay?.let { day ->
        NoteSheet(
            day = day,
            onDismiss = { noteDay = null },
            onSave = { text ->
                noteDay = null
                scope.launch { repository.addNote(day, null, text) }
            },
        )
    }
}

@Composable
private fun DaySection(
    group: DayGroup,
    index: Int,
    onOpen: (Photo) -> Unit,
    onAddNote: () -> Unit,
) {
    val dark = dimple.isDark
    val dot = dimple.coral
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Column(
            Modifier
                .width(20.dp)
                .drawBehind {
                    val x = 4.dp.toPx()
                    drawLine(
                        color = if (dark) Color(0x22FFFFFF) else Color(0x161A1A1F),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawCircle(color = dot, radius = 3.dp.toPx(), center = Offset(x, 12.dp.toPx()))
                }
                .padding(top = 2.dp),
        ) {}
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Clock.monthDotDay(group.epochDay),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 23.sp,
                    letterSpacing = (-0.3).sp,
                    color = dimple.ink,
                )
                Spacer(Modifier.width(8.dp))
                Text(Clock.weekdayCn(group.epochDay), fontSize = 12.sp, color = dimple.inkSoft)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(dimple.sageSoft)
                        .clickable(onClick = onAddNote),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "留言", tint = dimple.jade, modifier = Modifier.size(17.dp))
                }
            }

            if (group.notes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                group.notes.forEach { note ->
                    NoteCard(note)
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (group.photos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                PhotosGrid(group.photos, onOpen)
            }
        }
    }
}

@Composable
private fun PhotosGrid(photos: List<Photo>, onOpen: (Photo) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { photo ->
                    PhotoCard(
                        photo = photo,
                        modifier = Modifier
                            .weight(1f)
                            .height(if ((rowIndex + pair.indexOf(photo)) % 2 == 0) 208.dp else 240.dp),
                        onClick = { onOpen(photo) },
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PhotoCard(photo: Photo, modifier: Modifier, onClick: () -> Unit) {
    val bitmap = rememberPhotoBitmap(photo.path, 900)
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(dimple.sageSoft.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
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
}

@Composable
private fun NoteCard(note: Note) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(dimple.paperRaised.copy(alpha = 0.92f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = note.text,
            modifier = Modifier.weight(1f),
            fontFamily = FontFamily.Serif,
            fontSize = 15.sp,
            lineHeight = 24.sp,
            color = dimple.ink,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = Clock.hourMinute(note.createdAt),
            fontSize = 10.sp,
            color = dimple.inkSoft,
        )
    }
}

@Composable
private fun NoteSheet(
    day: Long,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    SoftSheet(
        onDismiss = onDismiss,
        title = Clock.monthDayCn(day),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { if (it.length <= 280) text = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            placeholder = { Text("留一句", color = dimple.inkSoft.copy(alpha = 0.7f)) },
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PillAction(
                text = "留下",
                onClick = { if (text.isNotBlank()) onSave(text.trim()) },
                enabled = text.isNotBlank(),
            )
        }
    }
}
