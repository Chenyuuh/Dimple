package com.dimple.journal.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 颜色：一层雾白底、白色卡片、墨色字，绿色是主色，珊瑚只在需要被看见的地方出现。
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
    val sageSoft: Color,
    val butter: Color,
    val sky: Color,
    val mauve: Color,
    val tape: Color,
    val shadow: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val isDark: Boolean,
    val bubbles: List<Color>,
    val bubbleInk: List<Color>,
)

val LightDimpleColors = DimpleColors(
    paper = Color(0xFFF3F1F6),
    paperRaised = Color(0xFFFFFFFF),
    ink = Color(0xFF1A1A1F),
    inkSoft = Color(0xFF706C76),
    hairline = Color(0x171A1A1F),
    coral = Color(0xFFC25B41),
    coralSoft = Color(0xFFF3DCD3),
    jade = Color(0xFF46685A),
    sageSoft = Color(0xFFDEE8E0),
    butter = Color(0xFFE6D6AB),
    sky = Color(0xFFA3BBCB),
    mauve = Color(0xFFBBA3B3),
    tape = Color(0xFFE9E4DA),
    shadow = Color(0x141A1A1F),
    bgTop = Color(0xFFF7F5FA),
    bgBottom = Color(0xFFF1EEE9),
    isDark = false,
    bubbles = listOf(
        Color(0xFFF2E7D1),
        Color(0xFFF5DAD2),
        Color(0xFFDFE9E1),
        Color(0xFFDFE8F0),
        Color(0xFFE9DFEE),
    ),
    bubbleInk = listOf(
        Color(0xFF3A3020),
        Color(0xFF40251D),
        Color(0xFF22352B),
        Color(0xFF22323D),
        Color(0xFF3A2836),
    ),
)

val DarkDimpleColors = DimpleColors(
    paper = Color(0xFF141417),
    paperRaised = Color(0xFF1E1E23),
    ink = Color(0xFFF1EFF3),
    inkSoft = Color(0xFFA29DA8),
    hairline = Color(0x1FF1EFF3),
    coral = Color(0xFFE08168),
    coralSoft = Color(0xFF4A2A22),
    jade = Color(0xFF9ABEAC),
    sageSoft = Color(0xFF2A3A32),
    butter = Color(0xFFD8C08A),
    sky = Color(0xFF9FB6C4),
    mauve = Color(0xFFBFA5B6),
    tape = Color(0xFF2B2A26),
    shadow = Color(0x66000000),
    bgTop = Color(0xFF17171B),
    bgBottom = Color(0xFF121214),
    isDark = true,
    bubbles = listOf(
        Color(0xFF3B3326),
        Color(0xFF472C26),
        Color(0xFF2C3B32),
        Color(0xFF2B3742),
        Color(0xFF3A2E3C),
    ),
    bubbleInk = listOf(
        Color(0xFFF2E7D2),
        Color(0xFFF7DCD3),
        Color(0xFFE1EDE4),
        Color(0xFFE0ECF5),
        Color(0xFFF0E2F2),
    ),
)

val LocalDimpleColors = staticCompositionLocalOf { LightDimpleColors }

val dimple: DimpleColors
    @Composable
    @ReadOnlyComposable
    get() = LocalDimpleColors.current
