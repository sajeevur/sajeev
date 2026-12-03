package com.gridlock.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gridlock.domain.Rarity
import com.gridlock.domain.Suit

/**
 * One of the four colour themes. Suit colours follow the Okabe-Ito colour-blind-safe set, and
 * every suit also has its own shape, so tiles never rely on colour alone.
 */
@Immutable
data class Palette(
    val name: String,
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val cell: Color,
    val line: Color,
    val text: Color,
    val subtle: Color,
    val accent: Color,
    val onAccent: Color,
    val suits: List<Color>,
    val onSuit: Color,
    val good: Color,
    val bad: Color,
    val rare: Color,
    val legendary: Color,
) {
    fun suit(s: Suit) = suits[s.ordinal]
    fun rarity(r: Rarity) = when (r) {
        Rarity.COMMON -> subtle
        Rarity.RARE -> rare
        Rarity.LEGENDARY -> legendary
    }
}

val PALETTES = listOf(
    Palette(
        name = "Paper Daylight", dark = false,
        background = Color(0xFFF6F3EC), surface = Color(0xFFFFFFFF), cell = Color(0xFFE8E3D7), line = Color(0xFFD3CCBC),
        text = Color(0xFF1E1E24), subtle = Color(0xFF5F5B66), accent = Color(0xFF4338CA), onAccent = Color.White,
        suits = listOf(Color(0xFFB84A00), Color(0xFF0067A3), Color(0xFF007A5A), Color(0xFFA8508A)), onSuit = Color.White,
        good = Color(0xFF0F7B3F), bad = Color(0xFFB3261E), rare = Color(0xFF0067A3), legendary = Color(0xFFB06A00),
    ),
    Palette(
        name = "OLED Midnight", dark = true,
        background = Color(0xFF000000), surface = Color(0xFF121216), cell = Color(0xFF1C1C22), line = Color(0xFF2E2E36),
        text = Color(0xFFF2F2F5), subtle = Color(0xFFA0A0AC), accent = Color(0xFF9D96FF), onAccent = Color(0xFF0B0B10),
        suits = listOf(Color(0xFFFF8A4C), Color(0xFF56B4E9), Color(0xFF3DDC97), Color(0xFFE79BD6)), onSuit = Color(0xFF0B0B10),
        good = Color(0xFF3DDC97), bad = Color(0xFFFF6B6B), rare = Color(0xFF56B4E9), legendary = Color(0xFFFFC14D),
    ),
    Palette(
        name = "Solarized Amber", dark = false,
        background = Color(0xFFFDF6E3), surface = Color(0xFFFFFBEE), cell = Color(0xFFEEE8D5), line = Color(0xFFDDD5BC),
        text = Color(0xFF073642), subtle = Color(0xFF586E75), accent = Color(0xFF8A6A00), onAccent = Color.White,
        suits = listOf(Color(0xFFBF4512), Color(0xFF1F6FA8), Color(0xFF1C7A72), Color(0xFFB02E70)), onSuit = Color.White,
        good = Color(0xFF5C7A00), bad = Color(0xFFC0392B), rare = Color(0xFF1F6FA8), legendary = Color(0xFF9A6B00),
    ),
    Palette(
        name = "Phosphor Terminal", dark = true,
        background = Color(0xFF070B07), surface = Color(0xFF0D150D), cell = Color(0xFF132013), line = Color(0xFF1F331F),
        text = Color(0xFFB8FFB8), subtle = Color(0xFF6FAF6F), accent = Color(0xFF5CFF5C), onAccent = Color(0xFF041004),
        suits = listOf(Color(0xFFFFB347), Color(0xFF4DD8FF), Color(0xFF5CFF5C), Color(0xFFFF7AD9)), onSuit = Color(0xFF041004),
        good = Color(0xFF5CFF5C), bad = Color(0xFFFF6B6B), rare = Color(0xFF4DD8FF), legendary = Color(0xFFFFD23F),
    ),
)

val LocalPalette = staticCompositionLocalOf { PALETTES[0] }

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
)

@Composable
fun GridlockTheme(palette: Palette, content: @Composable () -> Unit) {
    val p = palette
    val scheme = if (p.dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, secondary = p.accent, onSecondary = p.onAccent,
            background = p.background, onBackground = p.text, surface = p.surface, onSurface = p.text,
            surfaceVariant = p.cell, onSurfaceVariant = p.subtle, outline = p.line, outlineVariant = p.line,
            error = p.bad, surfaceContainerLowest = p.surface, surfaceContainerLow = p.surface,
            surfaceContainer = p.surface, surfaceContainerHigh = p.surface, surfaceContainerHighest = p.cell,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, secondary = p.accent, onSecondary = p.onAccent,
            background = p.background, onBackground = p.text, surface = p.surface, onSurface = p.text,
            surfaceVariant = p.cell, onSurfaceVariant = p.subtle, outline = p.line, outlineVariant = p.line,
            error = p.bad, surfaceContainerLowest = p.surface, surfaceContainerLow = p.surface,
            surfaceContainer = p.surface, surfaceContainerHigh = p.surface, surfaceContainerHighest = p.cell,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
