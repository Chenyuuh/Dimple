package com.dimple.journal.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dimple.journal.AppContainer
import com.dimple.journal.data.Note
import com.dimple.journal.data.Photo
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.rememberPhotoBitmap
import com.dimple.journal.ui.components.DimpleDialog
import com.dimple.journal.ui.components.Hairline
import com.dimple.journal.ui.components.MonoLabel
import com.dimple.journal.ui.theme.NoteTextStyle
import com.dimple.journal.ui.theme.dimple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState

@Composable
fun PhotoViewer(
    container: AppContainer,
    photo: Photo,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val bitmap = rememberPhotoBitmap(photo.path, 1600)
    val allNotes by container.repository.observeAllNotes().collectAsState(initial = emptyList())
    val notes = remember(allNotes, photo.id) { allNotes.filter { it.photoId == photo.id } }

    var caption by remember(photo.id) { mutableStateOf(photo.caption) }
    var saved by remember(photo.id) { mutableStateOf(false) }
    var noteText by remember(photo.id) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(saved) {
        if (saved) {
            delay(1600)
            saved = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xF2120F0C)),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, "关闭", tint = Color(0xFFF5EDDF))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${Clock.monthDotDay(photo.epochDay)} · ${Clock.hourMinute(photo.takenAt)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFF5EDDF).copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            "删除照片",
                            tint = Color(0xFFF5EDDF).copy(alpha = 0.7f),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        CircularProgressIndicator(
                            color = dimple.coral,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(dimple.paperRaised)
                        .padding(horizontal = 20.dp)
                        .padding(top = 16.dp)
                        .navigationBarsPadding()
                        .imePadding()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text("给这张照片一句话", fontSize = 12.sp, color = dimple.inkSoft)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 80) caption = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("比如：今天的风很像你", style = MaterialTheme.typography.bodyMedium)
                        },
                        shape = RoundedCornerShape(2.dp),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        colors = fieldColors(),
                        trailingIcon = {
                            TextButton(onClick = {
                                scope.launch {
                                    container.repository.setCaption(photo.id, caption)
                                    saved = true
                                }
                            }) {
                                Text(
                                    if (saved) "已存" else "保存",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = dimple.coral,
                                )
                            }
                        },
                    )

                    Spacer(Modifier.height(20.dp))
                    Hairline()
                    Spacer(Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MonoLabel("留言")
                        Spacer(Modifier.weight(1f))
                        MonoLabel("${notes.size} 条")
                    }
                    Spacer(Modifier.height(10.dp))
                    if (notes.isEmpty()) {
                        Text(
                            "还没有留言。此刻的一句话，几年后会很重要。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = dimple.inkSoft,
                        )
                    } else {
                        notes.forEach { note ->
                            NoteRow(note) {
                                scope.launch { container.repository.deleteNote(note) }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 280) noteText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("写一句此刻想说的……", style = MaterialTheme.typography.bodyMedium) },
                        shape = RoundedCornerShape(2.dp),
                        minLines = 2,
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        colors = fieldColors(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            enabled = noteText.isNotBlank(),
                            onClick = {
                                val text = noteText
                                scope.launch {
                                    if (container.repository.addNote(photo.epochDay, photo.id, text)) {
                                        noteText = ""
                                    }
                                }
                            },
                        ) {
                            Text(
                                "留下这句话",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (noteText.isNotBlank()) dimple.coral else dimple.inkSoft,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (confirmDelete) {
        DimpleDialog(
            title = "删掉这张照片？",
            onDismiss = { confirmDelete = false },
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    container.repository.deletePhoto(photo)
                    onDismiss()
                }
            },
        ) {
            Text(
                "照片和它下面的留言会一起消失，不能恢复。",
                style = MaterialTheme.typography.bodyLarge,
                color = dimple.inkSoft,
            )
        }
    }
}

@Composable
internal fun NoteRow(note: Note, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                note.text,
                style = NoteTextStyle.copy(fontStyle = FontStyle.Italic),
                color = dimple.ink,
            )
            Text(
                Clock.monthDotDay(note.epochDay) + " " + Clock.hourMinute(note.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = dimple.inkSoft,
            )
        }
        TextButton(onClick = onDelete, modifier = Modifier.width(44.dp)) {
            Text("×", style = MaterialTheme.typography.titleLarge, color = dimple.inkSoft, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = dimple.coral,
    unfocusedBorderColor = dimple.inkSoft.copy(alpha = 0.35f),
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = dimple.coral,
    focusedTextColor = dimple.ink,
    unfocusedTextColor = dimple.ink,
    focusedPlaceholderColor = dimple.inkSoft.copy(alpha = 0.7f),
    unfocusedPlaceholderColor = dimple.inkSoft.copy(alpha = 0.7f),
)
