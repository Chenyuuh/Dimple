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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Photo
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.rememberPhotoBitmap
import com.dimple.journal.ui.components.PillAction
import com.dimple.journal.ui.components.RoundIcon
import com.dimple.journal.ui.components.SettingDivider
import com.dimple.journal.ui.components.SoftCard
import com.dimple.journal.ui.components.SoftSheet
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * 今天：日期、一句话、一个可以放照片的框。
 * 页面按天重来，过了零点自动换新。
 */
@Composable
fun TodayScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
    onOpenTimeline: () -> Unit = {},
) {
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 118.dp),
        ) {
            com.dimple.journal.ui.components.PageTitle(
                title = Clock.monthDotDay(day),
                badge = photos.size.takeIf { it > 0 }?.toString(),
                trailing = {
                    RoundIcon(
                        icon = Icons.Outlined.PhotoLibrary,
                        contentDescription = "时间轴",
                        onClick = onOpenTimeline,
                    )
                },
            )

            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(10.dp))

                QuoteCard(
                    quote = meta?.quoteText ?: "日子是一张还没有写字的白纸。",
                    onReveal = { revealed = true },
                    onReroll = { scope.launch { repository.rerollQuote(day) } },
                )

                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        TodayFrame(
                            photos = photos,
                            onAdd = { sourceOpen = true },
                            onOpen = { viewer = it },
                        )
                    }
                }

                if (!revealed) {
                    Spacer(Modifier.height(16.dp))
                    EmptyHint(onOpen = { revealed = true })
                }

                Spacer(Modifier.height(20.dp))

                if (photos.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${Clock.weekdayCn(day)} · ${photos.size} 张",
                            fontSize = 12.sp,
                            color = dimple.inkSoft,
                        )
                        Spacer(Modifier.weight(1f))
                        PillAction(
                            text = "再记一张",
                            onClick = { sourceOpen = true },
                            filled = false,
                        )
                    }
                }
            }
        }

        if (importing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(dimple.paper.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                SoftCard(padding = androidx.compose.foundation.layout.PaddingValues(26.dp)) {
                    CircularProgressIndicator(
                        color = dimple.jade,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("正在导入", fontSize = 14.sp, color = dimple.inkSoft)
                }
            }
        }
    }

    if (sourceOpen) {
        SourceSheet(
            onDismiss = { sourceOpen = false },
            onCamera = {
                sourceOpen = false
                openCamera()
            },
            onGallery = {
                sourceOpen = false
                gallery.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
        )
    }

    viewer?.let { photo ->
        PhotoViewer(container, photo) { viewer = null }
    }
}

@Composable
private fun QuoteCard(
    quote: String,
    onReveal: () -> Unit,
    onReroll: () -> Unit,
) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        color = if (dimple.isDark) dimple.paperRaised else Color(0xFFFBF6EC),
        padding = androidx.compose.foundation.layout.PaddingValues(22.dp),
        onClick = onReveal,
    ) {
        Text(
            text = "“",
            fontFamily = FontFamily.Serif,
            fontSize = 46.sp,
            lineHeight = 38.sp,
            color = dimple.coral.copy(alpha = 0.55f),
        )
        Text(
            text = quote,
            fontFamily = FontFamily.Serif,
            fontSize = 22.sp,
            lineHeight = 34.sp,
            color = dimple.ink,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dimple.coral),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = Clock.monthDotDay(Clock.todayEpochDay()),
                fontSize = 11.sp,
                color = dimple.inkSoft,
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(dimple.paper.copy(alpha = 0.9f))
                    .clickable(onClick = onReroll),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = "换一句",
                    tint = dimple.inkSoft,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyHint(onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(dimple.paperRaised.copy(alpha = 0.55f))
            .clickable(onClick = onOpen)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("今天还空着", fontSize = 14.sp, color = dimple.inkSoft)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Add, contentDescription = null, tint = dimple.jade, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TodayFrame(
    photos: List<Photo>,
    onAdd: () -> Unit,
    onOpen: (Photo) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val dashColor = if (dimple.isDark) Color(0x33FFFFFF) else Color(0x331A1A1F)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                val stroke = 1.4.dp.toPx()
                val radius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                drawRoundRect(
                    color = dashColor,
                    topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = radius,
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 7.dp.toPx())),
                    ),
                )
            }
            .padding(14.dp),
    ) {
        if (photos.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 230.dp)
                    .clickable(onClick = onAdd),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(dimple.jade),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "添加照片",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillAction("拍照", onAdd, icon = Icons.Outlined.PhotoCamera)
                    PillAction("相册", onAdd, icon = Icons.Outlined.PhotoLibrary, filled = false)
                }
            }
        } else {
            Column {
                Collage(photos = photos, onOpen = onOpen, onAdd = onAdd)
            }
        }
    }
}

@Composable
private fun Collage(
    photos: List<Photo>,
    onOpen: (Photo) -> Unit,
    onAdd: () -> Unit,
) {
    val main = photos.first()
    PhotoTile(
        photo = main,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (photos.size == 1) 330.dp else 280.dp),
        shape = RoundedCornerShape(18.dp),
        onClick = { onOpen(main) },
    )

    if (photos.size > 1) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            photos.drop(1).take(2).forEach { photo ->
                PhotoTile(
                    photo = photo,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { onOpen(photo) },
                )
            }
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(dimple.sageSoft)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "继续添加", tint = dimple.jade)
            }
        }
    }

    if (photos.size > 3) {
        Spacer(Modifier.height(8.dp))
        Text(
            "还有 ${photos.size - 3} 张",
            fontSize = 12.sp,
            color = dimple.inkSoft,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAdd),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

@Composable
private fun PhotoTile(
    photo: Photo,
    modifier: Modifier,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val bitmap = rememberPhotoBitmap(photo.path, 1200)
    Box(
        modifier
            .clip(shape)
            .background(dimple.sageSoft.copy(alpha = 0.5f))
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
private fun SourceSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
) {
    SoftSheet(onDismiss = onDismiss, title = "记下今天") {
        SourceRow(
            icon = Icons.Outlined.PhotoCamera,
            label = "拍照",
            onClick = onCamera,
        )
        SettingDivider()
        SourceRow(
            icon = Icons.Outlined.PhotoLibrary,
            label = "从相册选",
            onClick = onGallery,
        )
    }
}

@Composable
private fun SourceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(dimple.sageSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = dimple.jade, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 16.sp, color = dimple.ink)
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Outlined.Add,
            contentDescription = null,
            tint = dimple.inkSoft,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun rememberToday(): Long {
    var day by remember { mutableLongStateOf(Clock.todayEpochDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            val now = Clock.todayEpochDay()
            if (now != day) day = now
        }
    }
    return day
}
