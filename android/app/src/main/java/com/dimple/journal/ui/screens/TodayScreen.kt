package com.dimple.journal.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Photo
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.rememberPhotoBitmap
import com.dimple.journal.ui.components.DimpleSheet
import com.dimple.journal.ui.components.DashedFrame
import com.dimple.journal.ui.components.GhostButton
import com.dimple.journal.ui.components.MonoLabel
import com.dimple.journal.ui.components.ShadowPaper
import com.dimple.journal.ui.components.Tape
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * 首页：一句话 → 一个虚线框 → 今天的第一张照片。
 * 页面按「天」重来：过了零点，句子、相框、照片全部换成新的一天。
 */
@Composable
fun TodayScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val day = rememberToday()
    val repository = container.repository
    val photoStore = container.photoStore

    var revealed by rememberSaveable(day) { mutableStateOf(false) }
    var sourceOpen by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Photo?>(null) }
    var pendingCapture by remember { mutableStateOf<File?>(null) }

    val meta by repository.observeDay(day).collectAsState(initial = null)
    val photos by repository.observePhotosOfDay(day).collectAsState(initial = emptyList())

    LaunchedEffect(day) { repository.ensureDay(day) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCapture
        pendingCapture = null
        if (!ok || file == null) {
            file?.delete()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            importing = true
            val imported = photoStore.normalizeCapture(file)
            if (imported != null) repository.recordPhotos(day, listOf(imported))
            importing = false
            revealed = true
        }
    }

    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(9),
    ) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            val imported = uris.mapNotNull { photoStore.importUri(it) }
            if (imported.isNotEmpty()) {
                repository.recordPhotos(day, imported)
                revealed = true
            }
            importing = false
        }
    }

    fun openCamera() {
        val file = photoStore.createCaptureFile()
        pendingCapture = file
        runCatching { camera.launch(photoStore.uriFor(file)) }
            .onFailure { file.delete() }
    }

    PaperBackdrop(modifier = modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 118.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 18.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f)) {
                    MonoLabel("${Clock.yearMonthCn(day)} · ${Clock.weekdayCn(day)}")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "今天",
                        style = MaterialTheme.typography.displayMedium,
                        color = dimple.ink,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    MonoLabel("DIMPLE")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        Clock.monthDotDay(day),
                        style = MaterialTheme.typography.displaySmall,
                        color = dimple.coral,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            QuoteBlock(
                quote = meta?.quoteText ?: "日子是一张还没有写字的白纸。",
                revealed = revealed,
                onReveal = {
                    if (!revealed) revealed = true
                },
                onReroll = { scope.launch { repository.rerollQuote(day) } },
            )

            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Spacer(Modifier.height(22.dp))
                    TodayFrame(
                        photos = photos,
                        onAdd = { sourceOpen = true },
                        onOpen = { viewer = it },
                    )
                }
            }

            if (!revealed) {
                Spacer(Modifier.height(22.dp))
                Text(
                    "点一下那句话，会出现一个框。\n框里放今天的一张照片。",
                    modifier = Modifier.padding(horizontal = 26.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimple.inkSoft.copy(alpha = 0.85f),
                    lineHeight = 24.sp,
                )
            }

            Spacer(Modifier.height(26.dp))

            if (photos.isNotEmpty() || revealed) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoLabel(
                        if (photos.isEmpty()) "今天还空着" else "${photos.size} 张 · 今天",
                        color = dimple.inkSoft,
                    )
                    Spacer(Modifier.weight(1f))
                    if (photos.isNotEmpty()) {
                        TextButton(onClick = { sourceOpen = true }) {
                            Text(
                                "再记一张",
                                style = MaterialTheme.typography.labelLarge,
                                color = dimple.coral,
                            )
                        }
                    }
                }
            }
        }

        if (importing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .background(dimple.paperRaised, RoundedCornerShape(3.dp))
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = dimple.coral,
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    MonoLabel("正在收好照片")
                }
            }
        }
    }

    if (sourceOpen) {
        DimpleSheet(
            onDismiss = { sourceOpen = false },
            title = "记下今天",
            subtitle = "照片会复制进 Dimple 的私有目录，原图删掉也不影响。",
        ) {
            SourceRow(
                icon = Icons.Outlined.PhotoCamera,
                title = "拍一张",
                subtitle = "打开相机，拍下此刻",
            ) {
                sourceOpen = false
                openCamera()
            }
            Spacer(Modifier.height(10.dp))
            SourceRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = "从相册选",
                subtitle = "最多 9 张，可重复选",
            ) {
                sourceOpen = false
                gallery.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            }
            Spacer(Modifier.height(18.dp))
            GhostButton("先不记了", { sourceOpen = false })
        }
    }

    viewer?.let { photo ->
        PhotoViewer(container, photo) { viewer = null }
    }
}

@Composable
private fun QuoteBlock(
    quote: String,
    revealed: Boolean,
    onReveal: () -> Unit,
    onReroll: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onReveal,
                )
                .padding(horizontal = 24.dp),
        ) {
            Text(
                "“",
                modifier = Modifier.offset(x = (-4).dp, y = (-18).dp),
                style = MaterialTheme.typography.displayLarge,
                fontSize = 92.sp,
                color = dimple.coral.copy(alpha = 0.22f),
            )
            Text(
                text = quote,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 34.dp),
                style = MaterialTheme.typography.displaySmall,
                color = dimple.ink,
                lineHeight = 42.sp,
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel(
                if (revealed) "今天" else "轻点这句话 · 记下今天",
                color = if (revealed) dimple.inkSoft else dimple.coral,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onReroll) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = dimple.inkSoft,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("换一句", style = MaterialTheme.typography.labelMedium, color = dimple.inkSoft)
            }
        }
    }
}

@Composable
private fun TodayFrame(
    photos: List<Photo>,
    onAdd: () -> Unit,
    onOpen: (Photo) -> Unit,
) {
    val empty = photos.isEmpty()
    DashedFrame(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(if (empty) 330.dp else 382.dp)
            .clickable(enabled = empty) { onAdd() },
    ) {
        if (empty) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .border(1.dp, dimple.inkSoft.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        tint = dimple.inkSoft,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "拍下今天",
                    style = MaterialTheme.typography.displaySmall,
                    color = dimple.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "或者从相册里挑一张\n日子就从这里开始有形状",
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimple.inkSoft,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(20.dp))
                MonoLabel("TAP TO ADD · 每日清空")
            }
        } else {
            TodayCollage(photos = photos, onAdd = onAdd, onOpen = onOpen)
        }
    }
}

@Composable
private fun TodayCollage(
    photos: List<Photo>,
    onAdd: () -> Unit,
    onOpen: (Photo) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        photos.take(3).forEachIndexed { index, photo ->
            val placement = when (index) {
                0 -> Triple(Alignment.TopStart, 18.dp to 10.dp, -4.5f)
                1 -> Triple(Alignment.TopEnd, (-6).dp to 34.dp, 5f)
                else -> Triple(Alignment.Center, 26.dp to 96.dp, -2f)
            }
            PhotoCard(
                photo = photo,
                rotation = placement.third,
                modifier = Modifier
                    .align(placement.first)
                    .offset(x = placement.second.first, y = placement.second.second)
                    .clickable { onOpen(photo) },
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(dimple.coral)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "再添一张",
                    tint = Color(0xFFFFF8F1),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (photos.size > 3) {
                Spacer(Modifier.height(6.dp))
                MonoLabel("还有 ${photos.size - 3} 张", color = dimple.inkSoft)
            }
        }
    }
}

@Composable
private fun PhotoCard(
    photo: Photo,
    rotation: Float,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberPhotoBitmap(photo.path, 640)
    ShadowPaper(
        modifier = modifier.width(152.dp),
        rotation = rotation,
        contentPadding = PaddingValues(7.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(158.dp)
                    .background(dimple.paper),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(dimple.hairline),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                photo.caption.ifBlank { Clock.hourMinute(photo.takenAt) },
                style = MaterialTheme.typography.labelSmall,
                color = dimple.inkSoft,
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
        Tape(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp),
            rotation = 3f,
            width = 54.dp,
        )
    }
}

@Composable
private fun SourceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(dimple.coral.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = dimple.coral, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = dimple.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = dimple.inkSoft)
        }
        Text("›", style = MaterialTheme.typography.headlineSmall, color = dimple.inkSoft)
    }
}

@Composable
private fun rememberToday(): Long {
    var today by remember { mutableStateOf(Clock.todayEpochDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            today = Clock.todayEpochDay()
        }
    }
    return today
}
