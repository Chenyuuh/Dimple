package com.dimple.journal.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.dimple.journal.AppContainer
import com.dimple.journal.BuildConfig
import com.dimple.journal.data.AppSettings
import com.dimple.journal.data.Photo
import com.dimple.journal.ui.screens.PhotoViewer
import com.dimple.journal.ui.screens.SettingsScreen
import com.dimple.journal.ui.screens.TimelineScreen
import com.dimple.journal.ui.screens.TodayScreen
import com.dimple.journal.ui.screens.UpdateDialog
import com.dimple.journal.ui.screens.WishesScreen
import com.dimple.journal.ui.theme.DimpleTheme
import com.dimple.journal.ui.theme.dimple
import com.dimple.journal.update.UpdateInfo
import com.dimple.journal.update.Updater
import kotlinx.coroutines.delay

/**
 * 四个页面 + 一条浮在纸面上的导航条。
 * 不做 windowInsets 的「避让」——内容铺满全屏，只在需要的地方自己加 padding，
 * 这样纸张和导航条的边缘可以一直延伸到系统栏底下。
 */
@Composable
fun DimpleRoot(container: AppContainer) {
    val settings by container.settings.flow.collectAsState(initial = AppSettings())

    DimpleTheme(mode = settings.themeMode) {
        SystemBarIcons(dark = dimple.isDark)

        var tab by rememberSaveable { mutableIntStateOf(0) }
        var viewerPhoto by remember { mutableStateOf<Photo?>(null) }
        var update by remember { mutableStateOf<UpdateInfo?>(null) }

        LaunchedEffect(Unit) {
            delay(1_800)
            update = runCatching { Updater.check(BuildConfig.VERSION_CODE) }.getOrNull()
        }

        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> TodayScreen(container)
                1 -> TimelineScreen(
                    container = container,
                    onOpenPhoto = { viewerPhoto = it },
                    onGoToday = { tab = 0 },
                )
                2 -> WishesScreen(container)
                else -> SettingsScreen(container)
            }

            DimpleNavBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                selected = tab,
                onSelect = { tab = it },
            )
        }

        viewerPhoto?.let { photo ->
            PhotoViewer(container, photo) { viewerPhoto = null }
        }

        update?.let { info ->
            UpdateDialog(info) { update = null }
        }
    }
}

@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

@Composable
private fun DimpleNavBar(
    modifier: Modifier = Modifier,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val tabs = listOf(
        NavTab("今天", Icons.Outlined.WbSunny),
        NavTab("时间轴", Icons.Outlined.PhotoLibrary),
        NavTab("愿望", Icons.Outlined.AutoAwesome),
        NavTab("设置", Icons.Outlined.Settings),
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp)
            .shadow(20.dp, shape)
            .clip(shape)
            .background(dimple.paperRaised.copy(alpha = 0.97f))
            .border(1.dp, dimple.hairline, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, tab ->
            val active = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .clickable { onSelect(index) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (active) dimple.coral else dimple.inkSoft.copy(alpha = 0.75f),
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) dimple.ink else dimple.inkSoft.copy(alpha = 0.75f),
                )
            }
        }
    }
}
