package com.dimple.journal.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.ui.components.DimpleDialog
import com.dimple.journal.ui.theme.dimple
import com.dimple.journal.update.UpdateInfo
import com.dimple.journal.update.Updater
import kotlinx.coroutines.launch
import java.io.File

/**
 * 有新版本时弹出来：说明、大小、下载进度，最后交给系统安装器。
 * 安装包和旧版本同包名、同签名，覆盖安装不会动数据库和照片。
 */
@Composable
fun UpdateDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val ready = apk
    DimpleDialog(
        title = "新版本 ${info.versionName}",
        onDismiss = { if (!downloading) onDismiss() },
        confirmLabel = when {
            downloading -> "下载中 $progress%"
            ready != null -> "安装"
            else -> "下载并安装"
        },
        dismissLabel = "以后再说",
        onConfirm = {
            if (!downloading) {
                if (ready != null) {
                    Updater.install(context, ready)
                } else {
                    downloading = true
                    error = null
                    progress = 0
                    scope.launch {
                        runCatching {
                            Updater.download(context, info) { progress = it }
                        }.onSuccess {
                            apk = it
                            downloading = false
                        }.onFailure {
                            error = it.message ?: "下载没有完成"
                            downloading = false
                        }
                    }
                }
            }
        },
    ) {
        if (info.notes.isNotBlank()) {
            Text(
                info.notes.lineSequence()
                    .filterNot { it.trim().startsWith("sha256:", ignoreCase = true) }
                    .joinToString("\n")
                    .trim(),
                fontSize = 13.sp,
                lineHeight = 21.sp,
                color = dimple.inkSoft,
            )
            Spacer(Modifier.height(12.dp))
        }
        Text(
            buildString {
                append(if (info.sizeBytes > 0) formatUpdateSize(info.sizeBytes) else "安装包")
                append(" · 覆盖安装，照片和记录都会留着")
            },
            fontSize = 12.sp,
            color = dimple.inkSoft.copy(alpha = 0.85f),
        )
        if (downloading) {
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = dimple.coral,
                trackColor = dimple.hairline,
            )
        }
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error!!, fontSize = 12.sp, color = dimple.coral)
        }
    }
}

private fun formatUpdateSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
