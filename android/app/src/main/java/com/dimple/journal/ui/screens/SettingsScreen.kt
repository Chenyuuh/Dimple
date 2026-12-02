package com.dimple.journal.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.dimple.journal.AppContainer
import com.dimple.journal.BuildConfig
import com.dimple.journal.data.AppSettings
import com.dimple.journal.data.DimpleRepository.LibraryStats
import com.dimple.journal.ui.components.DimpleDialog
import com.dimple.journal.ui.components.Hairline
import com.dimple.journal.ui.components.MonoLabel
import com.dimple.journal.ui.theme.PaperBackdrop
import com.dimple.journal.ui.theme.dimple
import com.dimple.journal.update.UpdateInfo
import com.dimple.journal.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun SettingsScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.flow.collectAsState(initial = AppSettings())

    var stats by remember { mutableStateOf(LibraryStats()) }
    var busy by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicense by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var licenseText by remember { mutableStateOf("") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) { stats = container.repository.stats() }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val result = runCatching { container.backup.export(uri) }
            busy = false
            result
                .onSuccess { toast("导出好了：${it.photos} 张照片、${it.notes} 条留言") }
                .onFailure { toast("导出没成功：${it.message ?: "未知原因"}") }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingImport = uri
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch { container.settings.setReminderEnabled(true) }
            container.reminder.schedule(
                settings.reminderHour,
                settings.reminderMinute,
                replace = true,
            )
        } else {
            toast("没拿到通知权限，提醒暂时开不了")
        }
    }

    val onToggleReminder: (Boolean) -> Unit = { on ->
        if (!on) {
            scope.launch { container.settings.setReminderEnabled(false) }
            container.reminder.cancel()
        } else if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            scope.launch { container.settings.setReminderEnabled(true) }
            container.reminder.schedule(
                settings.reminderHour,
                settings.reminderMinute,
                replace = true,
            )
        }
    }

    LaunchedEffect(showLicense) {
        if (showLicense && licenseText.isEmpty()) {
            licenseText = withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("LICENSE.txt")
                        .bufferedReader()
                        .use { it.readText() }
                }.getOrDefault("没找到 LICENSE.txt，请查看项目根目录的 LICENSE 文件。")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PaperBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 8.dp, bottom = 148.dp),
            ) {
                Text(
                    text = "设置",
                    style = androidx.compose.material3.MaterialTheme.typography.displayMedium,
                    color = dimple.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "把 Dimple 调成你喜欢的样子。",
                    fontSize = 13.5.sp,
                    color = dimple.inkSoft,
                )

                GroupLabel("外观")
                Group {
                    Column(Modifier.padding(vertical = 16.dp)) {
                        Text("主题", fontSize = 15.sp, color = dimple.ink)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "跟随系统，或固定浅色/深色。",
                            fontSize = 12.sp,
                            color = dimple.inkSoft,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (mode, label) ->
                                ModeChip(label, settings.themeMode == mode) {
                                    scope.launch { container.settings.setThemeMode(mode) }
                                }
                            }
                        }
                    }
                }

                GroupLabel("每天提醒")
                Group {
                    SettingsRow(
                        title = "提醒我记下今天",
                        subtitle = if (settings.reminderEnabled) {
                            "每天 ${twoDigits(settings.reminderHour)}:${twoDigits(settings.reminderMinute)} 提醒一次"
                        } else {
                            "关着。打开后每天只提醒一次，有照片就不打扰。"
                        },
                        icon = Icons.Outlined.NotificationsNone,
                        trailing = {
                            Switch(
                                checked = settings.reminderEnabled,
                                onCheckedChange = onToggleReminder,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = dimple.paperRaised,
                                    checkedTrackColor = dimple.coral,
                                    uncheckedThumbColor = dimple.inkSoft.copy(alpha = 0.7f),
                                    uncheckedTrackColor = dimple.hairline,
                                    uncheckedBorderColor = dimple.hairline,
                                ),
                            )
                        },
                    )
                    Hairline()
                    SettingsRow(
                        title = "提醒时间",
                        subtitle = if (settings.reminderEnabled) "点一下换时间" else "先打开提醒",
                        onClick = if (settings.reminderEnabled) {
                            { showTimePicker = true }
                        } else {
                            null
                        },
                        trailing = {
                            MonoLabel(
                                "${twoDigits(settings.reminderHour)}:${twoDigits(settings.reminderMinute)}",
                                color = if (settings.reminderEnabled) dimple.ink else dimple.inkSoft.copy(alpha = 0.55f),
                            )
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "国产系统常把后台提醒掐掉。收不到时，去系统设置里允许 Dimple 自启动和通知。",
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = dimple.inkSoft.copy(alpha = 0.85f),
                )

                GroupLabel("数据")
                Group {
                    SettingsRow(
                        title = "导出备份",
                        subtitle = "照片、留言、愿望打包成一个 zip。",
                        icon = Icons.Outlined.Download,
                        onClick = { exportLauncher.launch(container.backup.suggestedFileName()) },
                    )
                    Hairline()
                    SettingsRow(
                        title = "从备份恢复",
                        subtitle = "会替换掉这台手机上现在的全部记录。",
                        icon = Icons.Outlined.Upload,
                        onClick = {
                            importLauncher.launch(
                                arrayOf("application/zip", "application/octet-stream"),
                            )
                        },
                    )
                    Hairline()
                    SettingsRow(
                        title = "清空全部记录",
                        subtitle = "照片、留言、愿望都会删掉，不能撤销。",
                        icon = Icons.Outlined.DeleteForever,
                        tint = dimple.coral,
                        onClick = { confirmClear = true },
                    )
                }
                Spacer(Modifier.height(12.dp))
                MonoLabel(
                    "${stats.photos} 张照片 · ${stats.days} 天 · ${formatBytes(stats.bytes)} · ${stats.wishes} 个愿望",
                    color = dimple.inkSoft.copy(alpha = 0.8f),
                )

                GroupLabel("关于")
                Group {
                    SettingsRow(
                        title = "版本",
                        subtitle = "本地版，没有账号，没有服务器。",
                        trailing = {
                            MonoLabel("v${BuildConfig.APP_VERSION_NAME}", color = dimple.inkSoft)
                        },
                    )
                    Hairline()
                    SettingsRow(
                        title = "检查更新",
                        subtitle = if (checkingUpdate) {
                            "正在看 GitHub 上有没有新版本…"
                        } else {
                            "有新版本时自动提醒，覆盖安装，记录不丢。"
                        },
                        icon = Icons.Outlined.Refresh,
                        onClick = {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                scope.launch {
                                    val found = runCatching {
                                        Updater.check(BuildConfig.VERSION_CODE)
                                    }.getOrNull()
                                    checkingUpdate = false
                                    if (found != null) updateInfo = found else toast("已经是最新版本")
                                }
                            }
                        },
                        trailing = {
                            MonoLabel("v${BuildConfig.APP_VERSION_NAME}", color = dimple.inkSoft)
                        },
                    )
                    Hairline()
                    SettingsRow(
                        title = "隐私与免责声明",
                        subtitle = "照片去哪了，以及出了事谁负责。",
                        icon = Icons.Outlined.Lock,
                        onClick = { showPrivacy = true },
                    )
                    Hairline()
                    SettingsRow(
                        title = "开源许可",
                        subtitle = "PolyForm Noncommercial 1.0.0 · 禁止商用。",
                        icon = Icons.Outlined.Description,
                        onClick = { showLicense = true },
                    )
                }

                Spacer(Modifier.height(34.dp))
                Text(
                    "Dimple · 只存在这台手机里",
                    fontSize = 11.5.sp,
                    color = dimple.inkSoft.copy(alpha = 0.75f),
                )
            }
        }

        if (busy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(dimple.paperRaised)
                        .border(1.dp, dimple.hairline, RoundedCornerShape(4.dp))
                        .padding(horizontal = 30.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = dimple.coral,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("正在整理…", fontSize = 13.sp, color = dimple.inkSoft)
                }
            }
        }
    }

    if (showTimePicker) {
        TimeDialog(
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                showTimePicker = false
                scope.launch {
                    container.settings.setReminderTime(hour, minute)
                    container.reminder.schedule(hour, minute, replace = true)
                }
            },
        )
    }

    pendingImport?.let { uri ->
        DimpleDialog(
            title = "恢复这份备份？",
            onDismiss = { pendingImport = null },
            confirmLabel = "恢复",
            destructive = true,
            onConfirm = {
                pendingImport = null
                busy = true
                scope.launch {
                    val result = runCatching { container.backup.restore(uri) }
                    busy = false
                    result
                        .onSuccess {
                            stats = container.repository.stats()
                            toast("恢复了 ${it.photos} 张照片、${it.notes} 条留言")
                        }
                        .onFailure { toast("恢复失败：${it.message ?: "备份文件可能坏了"}") }
                }
            },
        ) {
            Text(
                "恢复会先清掉这台手机上现有的照片、留言和愿望，再换成备份里的。这一步不能撤销。",
                fontSize = 14.sp,
                lineHeight = 23.sp,
                color = dimple.inkSoft,
            )
        }
    }

    if (confirmClear) {
        DimpleDialog(
            title = "清空全部记录？",
            onDismiss = { confirmClear = false },
            confirmLabel = "清空",
            destructive = true,
            onConfirm = {
                confirmClear = false
                busy = true
                scope.launch {
                    runCatching { container.repository.clearAll() }
                        .onSuccess {
                            stats = container.repository.stats()
                            toast("都清掉了")
                        }
                        .onFailure { toast("没清干净：${it.message ?: "未知原因"}") }
                    busy = false
                }
            },
        ) {
            Text(
                "照片文件、留言、愿望会一起删掉，不能恢复。建议先导出一份备份。",
                fontSize = 14.sp,
                lineHeight = 23.sp,
                color = dimple.inkSoft,
            )
        }
    }

    updateInfo?.let { info ->
        UpdateDialog(info) { updateInfo = null }
    }

    if (showPrivacy) {
        DimpleDialog(
            title = "隐私与免责",
            onDismiss = { showPrivacy = false },
            confirmLabel = "知道了",
            dismissLabel = "关闭",
            onConfirm = { showPrivacy = false },
        ) {
            Text(
                PRIVACY,
                fontSize = 13.sp,
                lineHeight = 22.sp,
                color = dimple.inkSoft,
            )
        }
    }

    if (showLicense) {
        DimpleDialog(
            title = "开源许可",
            onDismiss = { showLicense = false },
            confirmLabel = "知道了",
            dismissLabel = "关闭",
            onConfirm = { showLicense = false },
        ) {
            Text(
                text = licenseText.ifBlank { "正在读取…" },
                fontSize = 10.5.sp,
                lineHeight = 16.sp,
                fontFamily = FontFamily.Monospace,
                color = dimple.inkSoft,
            )
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Spacer(Modifier.height(28.dp))
    Text(text, fontSize = 12.sp, color = dimple.coral)
    Spacer(Modifier.height(9.dp))
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(dimple.paperRaised)
            .border(1.dp, dimple.hairline, RoundedCornerShape(4.dp))
            .padding(horizontal = 16.dp),
        content = content,
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tint: Color = dimple.ink,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = tint)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, fontSize = 11.5.sp, lineHeight = 17.sp, color = dimple.inkSoft)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        } else if (onClick != null) {
            Text("›", fontSize = 18.sp, color = dimple.inkSoft.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) dimple.coral else Color.Transparent)
            .border(
                1.dp,
                if (selected) dimple.coral else dimple.hairline,
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            fontSize = 12.5.sp,
            color = if (selected) Color.White else dimple.ink,
        )
    }
}

@Composable
private fun TimeDialog(
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var h by remember { mutableStateOf(hour) }
    var m by remember { mutableStateOf(minute) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(dimple.paperRaised)
                .border(1.dp, dimple.hairline, RoundedCornerShape(4.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("几点提醒", fontSize = 19.sp, color = dimple.ink)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeStepper(h, 23) { h = it }
                Text(
                    ":",
                    fontSize = 34.sp,
                    fontFamily = FontFamily.Monospace,
                    color = dimple.inkSoft,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                TimeStepper(m, 59) { m = it }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(8 to 0, 12 to 30, 20 to 0, 22 to 0).forEach { (ph, pm) ->
                    ModeChip(
                        label = "${twoDigits(ph)}:${twoDigits(pm)}",
                        selected = h == ph && m == pm,
                    ) {
                        h = ph
                        m = pm
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("取消", fontSize = 14.sp, color = dimple.inkSoft)
                }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = { onConfirm(h, m) }) {
                    Text("好", fontSize = 15.sp, color = dimple.ink)
                }
            }
        }
    }
}

@Composable
private fun TimeStepper(value: Int, max: Int, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = { onChange((value + 1) % (max + 1)) }) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = "加一",
                tint = dimple.inkSoft,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            twoDigits(value),
            fontSize = 40.sp,
            fontFamily = FontFamily.Monospace,
            color = dimple.ink,
        )
        IconButton(onClick = { onChange((value - 1 + max + 1) % (max + 1)) }) {
            Icon(
                Icons.Outlined.Remove,
                contentDescription = "减一",
                tint = dimple.inkSoft,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 MB"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

private const val PRIVACY = """Dimple 不注册账号、不连服务器，也没有任何统计 SDK。

你的照片会被复制进应用私有目录，原图删掉也不影响；留言和愿望存在本机数据库里。卸载 Dimple、清除应用数据或换手机，这些记录会一起消失——请定期在「设置 → 导出备份」留一份。

Dimple 按「现状」提供，不承诺任何特定用途下的可靠性。因设备损坏、系统清理、误删、备份文件损坏等造成的数据丢失，作者不承担赔偿责任。使用即表示你理解并接受这一点。

Dimple 使用 PolyForm Noncommercial 1.0.0 许可：允许个人、学习、非营利用途；禁止售卖、付费分发或内置进商业产品。详见「开源许可」。"""
