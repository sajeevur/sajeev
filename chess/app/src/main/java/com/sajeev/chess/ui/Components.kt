package com.sajeev.chess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.ui.theme.ChessTheme
import com.sajeev.chess.ui.theme.PieceArt
import com.sajeev.chess.ui.theme.ThemeId
import kotlin.math.roundToInt

val LocalChessTheme = staticCompositionLocalOf<ChessTheme> { error("No theme") }

@Composable
fun theme(): ChessTheme = LocalChessTheme.current

fun ChessTheme.colorScheme(): ColorScheme = if (dark) darkColorScheme(
    primary = accent, onPrimary = onAccent, secondary = accentAlt, onSecondary = onAccent,
    background = bg, onBackground = text, surface = surfaceSolid, onSurface = text,
    surfaceVariant = panelStrong, onSurfaceVariant = textMuted, surfaceContainer = surfaceSolid,
    surfaceContainerHigh = surfaceSolid, surfaceContainerHighest = surfaceSolid, outline = panelBorder, error = danger,
) else lightColorScheme(
    primary = accent, onPrimary = onAccent, secondary = accentAlt, onSecondary = onAccent,
    background = bg, onBackground = text, surface = surfaceSolid, onSurface = text,
    surfaceVariant = panelStrong, onSurfaceVariant = textMuted, surfaceContainer = surfaceSolid,
    surfaceContainerHigh = surfaceSolid, surfaceContainerHighest = surfaceSolid, outline = panelBorder, error = danger,
)

@Composable
fun ProvideChessTheme(t: ChessTheme, dynamic: ColorScheme, content: @Composable () -> Unit) {
    val scheme = if (t.id == ThemeId.MATERIAL) dynamic else remember(t) { t.colorScheme() }
    CompositionLocalProvider(LocalChessTheme provides t) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Full-screen theme background (gradient glows for the themes that have them). */
@Composable
fun ThemedBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val t = theme()
    Box(
        modifier.fillMaxSize().drawBehind {
            drawRect(t.bg)
            val r = maxOf(size.width, size.height)
            if (t.bgGlow1.alpha > 0f) drawCircle(Brush.radialGradient(listOf(t.bgGlow1, Color.Transparent), Offset(size.width * 0.15f, size.height * 0.05f), r * 0.55f), r * 0.55f, Offset(size.width * 0.15f, size.height * 0.05f))
            if (t.bgGlow2.alpha > 0f) drawCircle(Brush.radialGradient(listOf(t.bgGlow2, Color.Transparent), Offset(size.width * 0.95f, size.height * 0.4f), r * 0.45f), r * 0.45f, Offset(size.width * 0.95f, size.height * 0.4f))
            if (t.bgGlow3.alpha > 0f) drawCircle(Brush.radialGradient(listOf(t.bgGlow3, Color.Transparent), Offset(size.width * 0.25f, size.height * 0.98f), r * 0.5f), r * 0.5f, Offset(size.width * 0.25f, size.height * 0.98f))
        },
        content = content,
    )
}

fun ChessTheme.shape(corner: Dp = this.corner): Shape = RoundedCornerShape(corner)

fun String.themed(t: ChessTheme): String = if (t.uppercase) uppercase() else this

/** Card in the theme's style. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    color: Color? = null,
    corner: Dp? = null,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    fill: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = theme()
    val shape = t.shape(corner ?: t.corner)
    val bg = color ?: if (strong) t.panelStrong else t.panel
    Box(modifier) {
        if (t.hardShadow) Box(Modifier.matchParentSize().offset(4.dp, 4.dp).background(Color.Black, shape))
        Column(
            Modifier
                .then(if (fill) Modifier.fillMaxWidth() else Modifier)
                .clip(shape)
                .background(bg)
                .then(if (t.borderWidth > 0.dp && t.panelBorder.alpha > 0f) Modifier.border(BorderStroke(t.borderWidth, t.panelBorder), shape) else Modifier)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(padding),
            content = content,
        )
    }
}

@Composable
fun TText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    color: Color? = null,
    weight: FontWeight = FontWeight.Normal,
    heading: Boolean = false,
    mono: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    style: TextStyle = TextStyle.Default,
) {
    val t = theme()
    Text(
        text = text.themed(t),
        modifier = modifier,
        color = color ?: t.text,
        fontSize = size,
        fontWeight = weight,
        fontFamily = when { mono -> t.numbers; heading -> t.heading; else -> t.body },
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        letterSpacing = if (t.uppercase) 1.sp else 0.sp,
        style = style,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val t = theme()
    TText(text.uppercase(), modifier, size = 12.sp, color = t.textMuted, weight = FontWeight.Bold, style = TextStyle(letterSpacing = 1.2.sp))
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) else Spacer(Modifier.width(4.dp))
        TText(title, Modifier.weight(1f).padding(horizontal = 12.dp), size = 20.sp, weight = FontWeight.Bold, heading = true, maxLines = 1)
        actions()
    }
}

@Composable
fun RoundIcon(icon: ImageVector, desc: String, onClick: () -> Unit, highlighted: Boolean = false, enabled: Boolean = true, size: Dp = 42.dp) {
    val t = theme()
    val shape = if (t.corner <= 6.dp) RoundedCornerShape(t.corner) else CircleShape
    val bg = if (highlighted) t.accent else t.panel
    Box(
        Modifier.size(size).clip(shape).background(bg)
            .then(if (t.borderWidth > 0.dp && t.panelBorder.alpha > 0f) Modifier.border(t.borderWidth.coerceAtMost(2.dp), t.panelBorder, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = (if (highlighted) t.onAccent else t.text).copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = theme()
    val shape = RoundedCornerShape((t.corner * 0.7f).coerceAtMost(16.dp))
    Box(
        modifier.clip(shape)
            .background(if (selected) t.accent else t.panelStrong)
            .then(if (t.borderWidth > 0.dp && !selected && t.panelBorder.alpha > 0f) Modifier.border(t.borderWidth.coerceAtMost(2.dp), t.panelBorder.copy(alpha = 0.6f), shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        TText(label, size = 14.sp, color = if (selected) t.onAccent else t.text, weight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipGroup(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = theme()
    val shape = t.shape(if (t.corner > 20.dp) 26.dp else t.corner)
    Box(modifier) {
        if (t.hardShadow) Box(Modifier.matchParentSize().offset(4.dp, 4.dp).background(Color.Black, shape))
        Box(
            Modifier.fillMaxWidth().height(56.dp).clip(shape)
                .background(
                    when (t.id) {
                        ThemeId.AURORA -> Brush.linearGradient(listOf(t.accent, t.accentAlt))
                        ThemeId.MARBLE -> Brush.linearGradient(listOf(Color(0xFFFFF1B8), Color(0xFFD4A73C), Color(0xFF8A6414)))
                        else -> Brush.linearGradient(listOf(t.accent, t.accent))
                    },
                    alpha = if (enabled) 1f else 0.4f,
                )
                .then(if (t.id == ThemeId.PIXEL) Modifier.border(3.dp, t.panelBorder, shape) else Modifier)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            TText(text, size = 17.sp, color = t.onAccent, weight = FontWeight.Bold)
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null) {
    val t = theme()
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            TText(label, size = 15.sp)
            if (sub != null) TText(sub, size = 12.sp, color = t.textMuted)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = t.onAccent, checkedTrackColor = t.accent,
                uncheckedThumbColor = t.textMuted, uncheckedTrackColor = t.panelStrong, uncheckedBorderColor = t.panelBorder,
            ),
        )
    }
}

/** A piece sprite as a small image. */
@Composable
fun PieceImage(piece: Int, size: Dp, modifier: Modifier = Modifier) {
    val t = theme()
    val px = with(LocalDensity.current) { size.toPx() }.roundToInt().coerceAtLeast(8)
    val sprites = remember(t, px) { PieceArt.sprites(t, px) }
    val img = sprites[piece] ?: return
    Image(img, null, modifier.size(size), filterQuality = if (t.id == ThemeId.PIXEL) FilterQuality.None else FilterQuality.Low)
}

/** Small orb / badge avatar per theme. */
@Composable
fun Avatar(label: String, color: Int, glowing: Boolean, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val t = theme()
    if (t.id == ThemeId.AURORA) {
        val c = if (color == 0) listOf(Color.White, Color(0xFFBFE6FF), Color(0xFF7F8CFF), Color(0xFF2A2F7A)) else listOf(Color.White, Color(0xFFFFB36B), Color(0xFFFF4F7B), Color(0xFF6B1D5C))
        val glow = if (color == 0) Color(0xFF8EA0FF) else Color(0xFFFF6B7B)
        Canvas(modifier.size(size)) {
            if (glowing) drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.7f), Color.Transparent)), this.size.minDimension * 0.75f)
            drawCircle(Brush.radialGradient(c, center = Offset(this.size.width * 0.35f, this.size.height * 0.3f), radius = this.size.minDimension * 0.7f), this.size.minDimension / 2)
        }
        return
    }
    val shape = if (t.corner <= 6.dp) RoundedCornerShape(t.corner) else CircleShape
    Box(
        modifier.size(size).clip(shape)
            .background(if (glowing) t.accent else t.panelStrong)
            .then(if (t.id == ThemeId.MARBLE) Modifier.border(2.dp, t.accent, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        TText(label, size = 16.sp, weight = FontWeight.Bold, color = if (glowing) t.onAccent else t.text, heading = true)
    }
}
