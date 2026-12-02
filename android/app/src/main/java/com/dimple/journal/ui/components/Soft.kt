package com.dimple.journal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimple.journal.ui.theme.CaptionTextStyle
import com.dimple.journal.ui.theme.NoteTextStyle
import com.dimple.journal.ui.theme.dimple
import androidx.compose.material3.ExperimentalMaterial3Api

val CardShape = RoundedCornerShape(26.dp)

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    color: Color = dimple.paperRaised,
    shape: Shape = CardShape,
    padding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier
        .shadow(
            elevation = if (dimple.isDark) 6.dp else 16.dp,
            shape = shape,
            ambientColor = dimple.shadow,
            spotColor = dimple.shadow,
        )
        .clip(shape)
        .background(color)
    val clicked = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(modifier = clicked.padding(padding), content = content)
}

@Composable
fun PageTitle(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = dimple.ink,
        )
        if (!badge.isNullOrBlank()) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(dimple.sageSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, fontSize = 12.sp, color = dimple.jade, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

@Composable
fun SectionCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 26.dp, bottom = 8.dp),
        style = NoteTextStyle.copy(fontSize = 14.sp, lineHeight = 20.sp),
        color = dimple.jade,
    )
}

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color = dimple.ink,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val base = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
    val clicked = if (onClick != null) base.clickable(onClick = onClick) else base
    Row(
        modifier = clicked.padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

@Composable
fun SettingDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(start = 20.dp, end = 20.dp)
            .fillMaxWidth()
            .height(0.7.dp)
            .background(dimple.hairline),
    )
}

@Composable
fun SoftChevron() {
    Text("›", fontSize = 20.sp, color = dimple.inkSoft)
}

@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(dimple.paper.copy(alpha = 0.85f))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .then(
                        if (active) {
                            Modifier
                                .shadow(6.dp, RoundedCornerShape(18.dp), ambientColor = dimple.shadow, spotColor = dimple.shadow)
                                .background(dimple.paperRaised)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) dimple.ink else dimple.inkSoft,
                )
            }
        }
    }
}

@Composable
fun RoundIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 46,
    filled: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .shadow(10.dp, CircleShape, ambientColor = dimple.shadow, spotColor = dimple.shadow)
            .clip(CircleShape)
            .background(if (filled) dimple.jade else dimple.paperRaised)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (filled) Color.White else dimple.ink,
            modifier = Modifier.size((size * 0.44f).dp),
        )
    }
}

@Composable
fun PillAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(if (filled) dimple.jade else dimple.paperRaised)
            .then(if (filled) Modifier else Modifier.border(1.dp, dimple.hairline, RoundedCornerShape(23.dp)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) Color.White else dimple.ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (filled) Color.White else dimple.ink,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoftSheet(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = dimple.paperRaised,
        contentColor = dimple.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(dimple.hairline),
            )
        },
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 26.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = dimple.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = CaptionTextStyle, color = dimple.inkSoft)
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun SoftDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String = "取消",
    destructive: Boolean = false,
    text: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dimple.paperRaised,
        shape = RoundedCornerShape(26.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = dimple.ink) },
        text = {
            if (content != null) content() else if (text != null) {
                Text(text, style = MaterialTheme.typography.bodyMedium, color = dimple.inkSoft)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (destructive) dimple.coral else dimple.jade,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, color = dimple.inkSoft)
            }
        },
    )
}
