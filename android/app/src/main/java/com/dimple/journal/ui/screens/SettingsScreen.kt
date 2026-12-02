package com.dimple.journal.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.dimple.journal.AppContainer
import com.dimple.journal.BuildConfig
import com.dimple.journal.data.AppSettings
import com.dimple.journal.data.DimpleRepository.LibraryStats
import com.dimple.journal.ui.theme.dimple
import com.dimple.journal.ui.components.PillAction
import com.dimple.journal.ui.components.RoundIcon
import com.dimple.journal.ui.components.SectionCaption
import com.dimple.journal.ui.components.Segmented
import com.dimple.journal.ui.components.SettingDivider
import com.dimple.journal.ui.components.SettingRow
import com.dimple.journal.ui.components.SoftCard
import com.dimple.journal.ui.components.SoftChevron
import com.dimple.journal.ui.components.SoftDialog
import com.dimple.journal.ui.components.SoftSheet
import com.dimple.journal.ui.components.PageTitle
import com.dimple.journal.update.UpdateInfo
import com.dimple.journal.update.Updater
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = container.repository
    val settingsFlow = container.settings.flow
    val settings by settingsFlow.collectAsState(initial = AppSettings())

    var busy by remember { mutableStateOf(false) }
    var busyText by remember { mutableStateOf("正在处理") }
    var stats by remember { mutableStateOf<LibraryStats?>(null) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicense by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    suspend fun refreshStats() {
        stats = repository.stats()
    }

    LaunchedEffect(Unit) { refreshStats() }

    fun toast(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun applyReminder(enabled: Boolean) {
        scope.launch {
            container.settings.setReminderEnabled(enabled)
            if (enabled) {
                container.reminder.schedule(settings.reminderHour, settings.reminderMinute, replace = true)
            } else {
                container.reminder.cancel()
            }
        }
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) applyReminder(true) else toast("没有通知权限，提醒不会响")
    }

    fun toggleReminder(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            applyReminder(enabled)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) pendingExport = uri }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestore = uri
            confirmRestore = true
        }
    }

    LaunchedEffect(pendingExport) {
        val uri = pendingExport ?: return@LaunchedEffect
        busy = true
        busyText = "正在打包"
        runCatching { container.backup.export(uri) }
            .onSuccess {
                stats = repository.stats()
                toast("已导出 ${it.photos} 张照片")
            }
            .onFailure { toast("导出失败：${it.message ?: "未知错误"}") }
        busy = false
        pendingExport = null
    }

    fun doRestore() {
        val uri = pendingRestore ?: return
        confirmRestore = false
        scope.launch {
            busy = true
            busyText = "正在恢复"
            runCatching { container.backup.restore(uri) }
                .onSuccess {
                    stats = repository.stats()
                    toast("已恢复 ${it.photos} 张照片、${it.notes} 条留言")
                }
                .onFailure { toast("恢复失败：${it.message ?: "文件可能已损坏"}") }
            busy = false
            pendingRestore = null
        }
    }

    fun checkUpdate() {
        if (checking) return
        checking = true
        scope.launch {
            val info = runCatching { Updater.check(BuildConfig.VERSION_CODE) }.getOrNull()
            checking = false
            if (info == null) toast("已经是最新版本") else update = info
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 150.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            PageTitle("设置")

            AppearanceCard(
                mode = settings.themeMode,
                onMode = { mode -> scope.launch { container.settings.setThemeMode(mode) } },
            )

            Spacer(Modifier.height(26.dp))
            SectionCaption("提醒")
            ReminderCard(
                enabled = settings.reminderEnabled,
                hour = settings.reminderHour,
                minute = settings.reminderMinute,
                onToggle = ::toggleReminder,
                onTime = { showTime = true },
            )

            Spacer(Modifier.height(26.dp))
            SectionCaption("数据")
            DataCard(
                stats = stats,
                onExport = { exportLauncher.launch(container.backup.suggestedFileName()) },
                onRestore = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                onClear = { confirmClear = true },
            )

            Spacer(Modifier.height(26.dp))
            SectionCaption("关于")
            AboutCard(
                checking = checking,
                onCheck = ::checkUpdate,
                onPrivacy = { showPrivacy = true },
                onLicense = { showLicense = true },
            )

            Spacer(Modifier.height(22.dp))
            Text(
                text = "照片和记录只存在这台手机上",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = dimple.inkSoft.copy(alpha = 0.6f),
            )
        }

        if (busy) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(dimple.paper.copy(alpha = 0.7f))
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = dimple.jade, strokeWidth = 2.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(busyText, style = MaterialTheme.typography.bodyMedium, color = dimple.inkSoft)
                }
            }
        }
    }

    if (confirmRestore) {
        SoftDialog(
            title = "恢复这份备份？",
            onDismiss = { confirmRestore = false; pendingRestore = null },
            confirmLabel = "恢复",
            onConfirm = ::doRestore,
            text = "当前的照片、留言和愿望会被备份里的内容替换，建议先导出一次。",
        )
    }

    if (confirmClear) {
        SoftDialog(
            title = "清空所有记录？",
            onDismiss = { confirmClear = false },
            confirmLabel = "清空",
            destructive = true,
            onConfirm = {
                confirmClear = false
                scope.launch {
                    busy = true
                    busyText = "正在清空"
                    repository.clearAll()
                    stats = repository.stats()
                    busy = false
                    toast("已经清空")
                }
            },
            text = "照片、留言、愿望都会被删除，无法找回。",
        )
    }

    if (showPrivacy) {
        SoftDialog(
            title = "隐私",
            onDismiss = { showPrivacy = false },
            confirmLabel = "知道了",
            onConfirm = { showPrivacy = false },
            text = PRIVACY,
        )
    }

    if (showLicense) {
        val license = remember {
            runCatching {
                context.assets.open("LICENSE.txt").bufferedReader().use { it.readText() }
            }.getOrDefault("许可文件缺失")
        }
        SoftDialog(
            title = "开源许可",
            onDismiss = { showLicense = false },
            confirmLabel = "关闭",
            onConfirm = { showLicense = false },
            text = license,
        )
    }

    if (showTime) {
        TimeSheet(
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            onDismiss = { showTime = false },
            onConfirm = { h, m ->
                showTime = false
                scope.launch {
                    container.settings.setReminderTime(h, m)
                    if (settings.reminderEnabled) {
                        container.reminder.schedule(h, m, replace = true)
                    }
                }
            },
        )
    }

    update?.let { info ->
        UpdateDialog(info = info, onDismiss = { update = null })
    }
}

@Composable
private fun AppearanceCard(mode: Int, onMode: (Int) -> Unit) {
    SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text("外观", style = MaterialTheme.typography.titleMedium, color = dimple.ink)
            Spacer(Modifier.height(14.dp))
            Segmented(
                options = listOf("跟随系统", "浅色", "深色"),
                selected = mode,
                modifier = Modifier.fillMaxWidth(),
                onSelect = onMode,
            )
        }
    }
}

@Composable
private fun ReminderCard(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onToggle: (Boolean) -> Unit,
    onTime: () -> Unit,
) {
    SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(!enabled) }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("每天提醒我记一下", style = MaterialTheme.typography.bodyLarge, color = dimple.ink)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (enabled) "当天还没有照片时，会在晚上提醒" else "关着，不会打扰你",
                        style = MaterialTheme.typography.bodySmall,
                        color = dimple.inkSoft,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggle(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = dimple.jade,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = dimple.hairline,
                    ),
                )
            }
            if (enabled) {
                SettingDivider()
                SettingRow(
                    title = "提醒时间",
                    onClick = onTime,
                    trailing = {
                        Text("${twoDigits(hour)}:${twoDigits(minute)}", color = dimple.jade, fontWeight = FontWeight.Medium)
                        SoftChevron()
                    },
                )
            }
        }
    }
}

@Composable
private fun DataCard(
    stats: LibraryStats?,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onClear: () -> Unit,
) {
    SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
        Column {
            SettingRow(title = "导出备份", onClick = onExport, trailing = {
                Text("zip", style = MaterialTheme.typography.bodySmall, color = dimple.inkSoft)
                SoftChevron()
            })
            SettingDivider()
            SettingRow(title = "恢复备份", onClick = onRestore, trailing = {
                SoftChevron()
            })
            SettingDivider()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("在这台手机上", style = MaterialTheme.typography.bodySmall, color = dimple.inkSoft)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stats?.let {
                        "${it.photos} 张照片 · ${it.days} 天 · ${formatBytes(it.bytes)} · ${it.wishes} 个愿望"
                    } ?: "统计中…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimple.ink,
                )
            }
            SettingDivider()
            SettingRow(
                title = "清空所有记录",
                titleColor = dimple.coral,
                onClick = onClear,
            )
        }
    }
}

@Composable
private fun AboutCard(
    checking: Boolean,
    onCheck: () -> Unit,
    onPrivacy: () -> Unit,
    onLicense: () -> Unit,
) {
    SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
        Column {
            SettingRow(
                title = "检查更新",
                onClick = onCheck,
                trailing = {
                    Text(
                        if (checking) "检查中…" else "v${BuildConfig.APP_VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = dimple.inkSoft,
                    )
                    SoftChevron()
                },
            )
            SettingDivider()
            SettingRow(title = "隐私说明", onClick = onPrivacy, trailing = { SoftChevron() })
            SettingDivider()
            SettingRow(title = "开源许可", onClick = onLicense, trailing = { SoftChevron() })
        }
    }
}

@Composable
private fun TimeSheet(
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var h by remember { mutableIntStateOf(hour) }
    var m by remember { mutableIntStateOf(minute) }

    SoftSheet(onDismiss = onDismiss, title = "提醒时间", subtitle = "每天这个时间，如果还没有照片，就提醒你一下。") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeUnit(value = h, onChange = { h = (it + 24) % 24 })
            Text(
                ":",
                fontSize = 40.sp,
                color = dimple.ink,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TimeUnit(value = m, onChange = { m = (it + 60) % 60 })
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8 to 0, 12 to 30, 20 to 0, 22 to 0).forEach { (ph, pm) ->
                val selected = h == ph && m == pm
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(
                            if (selected) dimple.jade else dimple.paper,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { h = ph; m = pm },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${twoDigits(ph)}:${twoDigits(pm)}",
                        fontSize = 13.sp,
                        color = if (selected) Color.White else dimple.inkSoft,
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        PillAction("就这个时间", { onConfirm(h, m) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TimeUnit(value: Int, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIcon(Icons.Outlined.Add, "增加", { onChange(value + 1) }, size = 36, filled = false)
        Text(
            text = twoDigits(value),
            fontSize = 44.sp,
            fontWeight = FontWeight.Medium,
            color = dimple.ink,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        RoundIcon(Icons.Outlined.Remove, "减少", { onChange(value - 1) }, size = 36, filled = false)
    }
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 MB"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format("%.1f MB", bytes / 1024f / 1024f)
}

private const val PRIVACY = "Dimple 不联网、没有账号、没有服务器。\n\n" +
    "照片会从系统相机或照片选择器复制一份到应用私有目录，原图删掉也能继续看。" +
    "记录只保存在这台手机上，卸载应用或清除数据后无法找回，请定期在设置里导出备份。\n\n" +
    "应用只在你手动检查更新或启动时请求 GitHub，用来读取有没有新版本；" +
    "不会上传任何照片、文字或使用数据。"
