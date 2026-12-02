package com.dimple.journal.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Dimple 的颜色不放在 Material 的 ColorScheme 里全部表达，
 * 因为纸张、胶带、蜡笔这些「材料色」在 Material 的语义里没有位置。
 * 这里是一套最小的材料盘，MaterialTheme 仍然负责文本与控件的默认色。
 */
data class DimpleColors(
    val paper: Color,
    val paperRaised: Color,
    val ink: Color,
    val inkSoft: Color,
    val hairline: Color,
    val coral: Color,
    val coralSoft: Color,
    val jade: Color,
    val butter: Color,
    val sky: Color,
    val mauve: Color,
    val tape: Color,
    val shadow: Color,
    val isDark: Boolean,
    val bubbles: List<Color>,
    val bubbleInk: List<Color>,
)

val LightDimpleColors = DimpleColors(
    paper = Color(0xFFF5EEDF),
    paperRaised = Color(0xFFFBF6EC),
    ink = Color(0xFF201C18),
    inkSoft = Color(0xFF786D60),
    hairline = Color(0x26201C18),
    coral = Color(0xFFD85F3C),
    coralSoft = Color(0xFFF0C4B2),
    jade = Color(0xFF5C7A66),
    butter = Color(0xFFE7C674),
    sky = Color(0xFF7291A5),
    mauve = Color(0xFFA2748C),
    tape = Color(0x66DFC99C),
    shadow = Color(0x2A1B130B),
    isDark = false,
    bubbles = listOf(
        Color(0xFFF0DBB4),
        Color(0xFFEFC5B2),
        Color(0xFFD6E2D4),
        Color(0xFFD8E2EB),
        Color(0xFFE7D4DE),
    ),
    bubbleInk = listOf(
        Color(0xFF3B2E1E),
        Color(0xFF43251C),
        Color(0xFF233228),
        Color(0xFF22313C),
        Color(0xFF3A2431),
    ),
)

val DarkDimpleColors = DimpleColors(
    paper = Color(0xFF171310),
    paperRaised = Color(0xFF221C16),
    ink = Color(0xFFF3E8D6),
    inkSoft = Color(0xFFB0A390),
    hairline = Color(0x33F3E8D6),
    coral = Color(0xFFE87A52),
    coralSoft = Color(0xFF5A3226),
    jade = Color(0xFF8AAE95),
    butter = Color(0xFFD8B463),
    sky = Color(0xFF93B0C2),
    mauve = Color(0xFFC49AB1),
    tape = Color(0x4DB39A6B),
    shadow = Color(0x66000000),
    isDark = true,
    bubbles = listOf(
        Color(0xFF3B2F24),
        Color(0xFF4A2E26),
        Color(0xFF2C3A31),
        Color(0xFF2B3742),
        Color(0xFF3C2E38),
    ),
    bubbleInk = listOf(
        Color(0xFFF6E7CB),
        Color(0xFFF7D9CC),
        Color(0xFFDDEDDD),
        Color(0xFFDCE9F3),
        Color(0xFFF0DCE7),
    ),
)

val LocalDimpleColors = staticCompositionLocalOf { LightDimpleColors }

val dimple: DimpleColors
    @Composable @ReadOnlyComposable get() = LocalDimpleColors.current
