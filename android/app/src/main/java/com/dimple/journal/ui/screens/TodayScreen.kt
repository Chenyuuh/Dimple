package com.dimple.journal.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ExpandMore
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Photo
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.rememberPhotoBitmap
import com.dimple.journal.ui.components.DashedFrame
import com.dimple.journal.ui.components.DimpleSheet
import com.dimple.journal.ui.components.MonoLabel
import com.dimple.journal.ui.components.ShadowPaper
import com.dimple.journal.ui.components.Tape
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * 首页：一句今天的句子，摊在一张纸上。
 * 点开句子，纸上才出现虚线框；框里放今天的第一张照片。
 * 页面按「天」重来：过了零点，日期、句子、照片全部换新。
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
                .padding(bottom = 126.dp),
        ) {
            Masthead(day = day, photoCount = photos.size)

            Spacer(Modifier.height(22.dp))

            QuoteCard(
                quote = meta?.quoteText ?: "日子是一张还没有写字的白纸。",
                revealed = revealed,
                onReveal = { revealed = true },
                onReroll = { scope.launch { repository.rerollQuote(day) } },
            )

            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Spacer(Modifier.height(20.dp))
                    TodayFrame(
                        photos = photos,
                        onAdd = { sourceOpen = true },
                        onOpen = { viewer = it },
                    )
                }
            }

            if (!revealed) {
                Spacer(Modifier.height(18.dp))
                FoldedFrame(onOpen = { revealed = true })
            }

            Spacer(Modifier.height(22.dp))

            TodayFootline(
                photoCount = photos.size,
                onAdd = { sourceOpen = true },
            )

            Spacer(Modifier.height(26.dp))

            Text(
                "— DIMPLE · 每天换一页 —",
                modifier = Modifier.fillMaxWidth(),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 2.sp,
                color = dimple.inkSoft.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
            )
        }

        if (importing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(dimple.paper.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = dimple.coral,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    MonoLabel("正在把今天收好", color = dimple.inkSoft)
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
private fun Masthead(day: Long, photoCount: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DimpleSeal(size = 22.dp)
                Spacer(Modifier.width(9.dp))
                Text(
                    "DIMPLE · 每日一页",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 1.6.sp,
                    color = dimple.inkSoft,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    Clock.monthDotDay(day),
                    fontFamily = FontFamily.Serif,
                    fontSize = 48.sp,
                    lineHeight = 50.sp,
                    letterSpacing = (-1.5).sp,
                    color = dimple.ink,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.padding(bottom = 7.dp)) {
                    Text(
                        Clock.weekdayCn(day),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = dimple.coral,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (photoCount == 0) "第 0 张" else "第 $photoCount 张",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 1.sp,
                        color = dimple.inkSoft.copy(alpha = 0.8f),
                    )
                }
            }
        }
        Stamp(text = "今天", size = 54.dp)
    }
}

@Composable
private fun DimpleSeal(size: androidx.compose.ui.unit.Dp) {
    val ink = dimple.ink
    val coral = dimple.coral
    Canvas(Modifier.size(size)) {
        val stroke = 1.dp.toPx()
        drawCircle(color = ink.copy(alpha = 0.55f), style = Stroke(width = stroke))
        drawArc(
            color = ink,
            startAngle = 24f,
            sweepAngle = 112f,
            useCenter = false,
            topLeft = Offset(this.size.width * 0.24f, this.size.height * 0.34f),
            size = Size(this.size.width * 0.52f, this.size.height * 0.34f),
            style = Stroke(width = stroke * 1.6f, cap = StrokeCap.Round),
        )
        drawCircle(
            color = coral,
            radius = this.size.width * 0.075f,
            center = Offset(this.size.width * 0.70f, this.size.height * 0.56f),
        )
    }
}

@Composable
private fun Stamp(text: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .size(size)
            .rotate(7f)
            .border(1.dp, dimple.coral.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val ring = dimple.coral.copy(alpha = 0.18f)
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = ring,
                radius = this.size.minDimension * 0.40f,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        Text(
            text,
            fontFamily = FontFamily.Serif,
            fontSize = 13.sp,
            letterSpacing = 2.sp,
            color = dimple.coral,
        )
    }
}

@Composable
private fun QuoteCard(
    quote: String,
    revealed: Boolean,
    onReveal: () -> Unit,
    onReroll: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        ShadowPaper(
            modifier = Modifier.fillMaxWidth(),
            rotation = -0.6f,
            offset = 6.dp,
            contentPadding = PaddingValues(0.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onReveal,
                    )
                    .padding(horizontal = 22.dp, vertical = 20.dp),
            ) {
                Text(
                    "\u201C",
                    modifier = Modifier.offset(x = (-6).dp, y = (-16).dp),
                    fontFamily = FontFamily.Serif,
                    fontSize = 64.sp,
                    lineHeight = 64.sp,
                    color = dimple.coral.copy(alpha = 0.22f),
                )
                Column(Modifier.padding(top = 30.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MonoLabel("今日一句", color = dimple.coral)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "ONE LINE A DAY",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp,
                            letterSpacing = 1.4.sp,
                            color = dimple.inkSoft.copy(alpha = 0.55f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        quote,
                        fontFamily = FontFamily.Serif,
                        fontSize = 23.sp,
                        lineHeight = 34.sp,
                        color = dimple.ink,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(dimple.coral)
                                .clickable(onClick = onReveal)
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                if (revealed) "今天已翻开" else "翻开今天",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                letterSpacing = 1.sp,
                                color = Color(0xFFFFF8F1),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (revealed) "记录框在下面" else "轻触展开记录框",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.6.sp,
                            color = dimple.inkSoft.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .clickable(onClick = onReroll)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = dimple.inkSoft,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "换一句",
                                fontSize = 10.sp,
                                color = dimple.inkSoft,
                            )
                        }
                    }
                }
            }

            Tape(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-9).dp),
                rotation = -3.5f,
                width = 66.dp,
            )
        }
    }
}

@Composable
private fun FoldedFrame(onOpen: () -> Unit) {
    DashedFrame(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(80.dp)
            .clickable(onClick = onOpen),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .border(1.dp, dimple.inkSoft.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = dimple.inkSoft,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "今天的框还合着",
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    color = dimple.ink,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "点开 · 放一张照片进去",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.4.sp,
                    color = dimple.inkSoft.copy(alpha = 0.8f),
                )
            }
            Icon(
                Icons.Outlined.ArrowForward,
                contentDescription = null,
                tint = dimple.coral,
                modifier = Modifier.size(17.dp),
            )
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
            .padding(horizontal = 18.dp)
            .height(348.dp)
            .clickable(enabled = empty, onClick = onAdd),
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
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(dimple.coral.copy(alpha = 0.10f))
                        .border(1.dp, dimple.coral.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        tint = dimple.coral,
                        modifier = Modifier.size(29.dp),
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "把今天放进来",
                    fontFamily = FontFamily.Serif,
                    fontSize = 22.sp,
                    color = dimple.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    "拍一张，或者从相册里挑一张",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    color = dimple.inkSoft,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniTag(text = "拍照", icon = Icons.Outlined.PhotoCamera)
                    MiniTag(text = "相册", icon = Icons.Outlined.PhotoLibrary)
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "TAP TO ADD · 每日一页",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    letterSpacing = 1.6.sp,
                    color = dimple.inkSoft.copy(alpha = 0.55f),
                )
            }
        } else {
            TodayCollage(photos = photos, onAdd = onAdd, onOpen = onOpen)
        }
    }
}

@Composable
private fun MiniTag(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        Modifier
            .border(1.dp, dimple.inkSoft.copy(alpha = 0.3f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = dimple.inkSoft, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 0.6.sp,
            color = dimple.inkSoft,
        )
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
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        PhotoCard(
            photo = photos[0],
            rotation = -2.4f,
            width = 202.dp,
            imageHeight = 192.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 2.dp, y = 2.dp)
                .clickable { onOpen(photos[0]) },
        )

        if (photos.size > 1) {
            PhotoCard(
                photo = photos[1],
                rotation = 3.6f,
                width = 114.dp,
                imageHeight = 104.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = 26.dp)
                    .clickable { onOpen(photos[1]) },
            )
        }

        if (photos.size > 2) {
            PhotoCard(
                photo = photos[2],
                rotation = -1.6f,
                width = 106.dp,
                imageHeight = 96.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-4).dp, y = (-4).dp)
                    .clickable { onOpen(photos[2]) },
            )
        }

        Column(Modifier.align(Alignment.BottomStart)) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(dimple.coral)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "再添一张",
                    tint = Color(0xFFFFF8F1),
                    modifier = Modifier.size(19.dp),
                )
            }
            if (photos.size > 3) {
                Spacer(Modifier.height(7.dp))
                MonoLabel("还有 ${photos.size - 3} 张", color = dimple.inkSoft)
            }
        }
    }
}

@Composable
private fun PhotoCard(
    photo: Photo,
    rotation: Float,
    width: androidx.compose.ui.unit.Dp,
    imageHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberPhotoBitmap(photo.path, 640)
    ShadowPaper(
        modifier = modifier.width(width),
        rotation = rotation,
        offset = 4.dp,
        contentPadding = PaddingValues(6.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(imageHeight)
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
                    Box(Modifier.fillMaxSize().background(dimple.hairline))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                photo.caption.ifBlank { Clock.hourMinute(photo.takenAt) },
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                letterSpacing = 0.4.sp,
                color = dimple.inkSoft,
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
        Tape(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-12).dp),
            rotation = 3f,
            width = 52.dp,
        )
    }
}

@Composable
private fun TodayFootline(photoCount: Int, onAdd: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (photoCount == 0) dimple.inkSoft.copy(alpha = 0.4f) else dimple.coral),
        )
        Spacer(Modifier.width(9.dp))
        MonoLabel(
            if (photoCount == 0) "今天还空着" else "今天 · $photoCount 张",
            color = dimple.inkSoft,
        )
        Spacer(Modifier.weight(1f))
        if (photoCount > 0) {
            TextButton(onClick = onAdd) {
                Text(
                    "再记一张",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = dimple.coral,
                )
            }
        }
    }
}

@Composable
private fun SourceSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
) {
    DimpleSheet(
        onDismiss = onDismiss,
        title = "记下今天",
        subtitle = "照片会复制进 Dimple 的私有目录，原图删掉也不影响。",
    ) {
        SourceRow(
            icon = Icons.Outlined.PhotoCamera,
            title = "拍一张",
            subtitle = "用系统相机，随手拍下眼前的光",
            onClick = onCamera,
        )
        SourceRow(
            icon = Icons.Outlined.PhotoLibrary,
            title = "从相册挑",
            subtitle = "最多一次 9 张，慢慢挑也可以",
            onClick = onGallery,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "先不记了",
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(2.dp))
                .clickable(onClick = onDismiss)
                .padding(vertical = 12.dp),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            color = dimple.inkSoft,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun SourceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(dimple.coral.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = dimple.coral, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(15.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = FontFamily.Serif, fontSize = 18.sp, color = dimple.ink)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = dimple.inkSoft)
        }
        Text("›", fontSize = 20.sp, color = dimple.inkSoft)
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
