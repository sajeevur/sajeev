package com.sajeev.chess.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThemeId { AURORA, MATERIAL, SIMPLE, STONE, NEON, MARBLE, PIXEL }

enum class PieceStyle { GLASS, STONE, NEON, TONAL, FLAT, MARBLE, PIXEL }

enum class MarkerShape { GLOW_DOT, DOT, DIAMOND, SQUARE }

enum class BoardFrame { GLASS, SOFT, LINE, RAISED, NEON, GOLD, PIXEL }

enum class Motion { GLIDE, DROP, SNAP, SMOOTH, PLAIN, SETTLE, HOP }

enum class SoundSet { CRYSTAL, SOFT, CLICK, STONE, SYNTH, MARBLE, CHIP }

/** Everything that makes a theme look, move and sound different. */
@Immutable
data class ChessTheme(
    val id: ThemeId,
    val name: String,
    val description: String,
    val soundLabel: String,
    val dark: Boolean,
    // Screen
    val bg: Color,
    val bgGlow1: Color,
    val bgGlow2: Color,
    val bgGlow3: Color,
    val panel: Color,
    val panelBorder: Color,
    val panelStrong: Color,
    val surfaceSolid: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentAlt: Color,
    val onAccent: Color,
    val danger: Color,
    // Board
    val lightSq: Color,
    val darkSq: Color,
    val lastLight: Color,
    val lastDark: Color,
    val lastOutline: Boolean,
    val selected: Color,
    val marker: Color,
    val markerShape: MarkerShape,
    val check: Color,
    val tileGap: Float,
    val tileRadius: Float,
    val frame: BoardFrame,
    val coordLight: Color,
    val coordDark: Color,
    // Pieces
    val pieceStyle: PieceStyle,
    val whiteFill: List<Color>,
    val blackFill: List<Color>,
    val whiteStroke: Color,
    val blackStroke: Color,
    val whiteDetail: Color,
    val blackDetail: Color,
    val whiteGlow: Color,
    val blackGlow: Color,
    // Type and shape
    val heading: FontFamily,
    val body: FontFamily,
    val numbers: FontFamily,
    val uppercase: Boolean,
    val corner: Dp,
    val borderWidth: Dp,
    val hardShadow: Boolean,
    // Feel
    val motion: Motion,
    val sound: SoundSet,
    val whiteName: String,
    val blackName: String,
)

object Themes {
    val ids: List<ThemeId> = ThemeId.entries

    fun build(id: ThemeId, systemDark: Boolean, dynamic: ColorScheme): ChessTheme = when (id) {
        ThemeId.AURORA -> aurora
        ThemeId.MATERIAL -> material(dynamic, systemDark)
        ThemeId.SIMPLE -> if (systemDark) simpleDark else simpleLight
        ThemeId.STONE -> stone
        ThemeId.NEON -> neon
        ThemeId.MARBLE -> marble
        ThemeId.PIXEL -> pixel
    }

    private val aurora = ChessTheme(
        id = ThemeId.AURORA, name = "Aurora Glass",
        description = "Glowing pearl vs ember pieces on floating glass tiles.", soundLabel = "Crystal chimes",
        dark = true,
        bg = Color(0xFF0A0D22), bgGlow1 = Color(0xFF3B2A8A), bgGlow2 = Color(0xFF0F6B78), bgGlow3 = Color(0xFF5A1F6E),
        panel = Color.White.copy(alpha = 0.07f), panelBorder = Color.White.copy(alpha = 0.14f),
        panelStrong = Color.White.copy(alpha = 0.12f), surfaceSolid = Color(0xFF1A1D3D),
        text = Color(0xFFEEF0FF), textMuted = Color(0xFFEEF0FF).copy(alpha = 0.62f),
        accent = Color(0xFF7F8CFF), accentAlt = Color(0xFF46D4E6), onAccent = Color(0xFF0A0D22), danger = Color(0xFFFF6B7B),
        lightSq = Color.White.copy(alpha = 0.16f), darkSq = Color.White.copy(alpha = 0.045f),
        lastLight = Color(0xFF46D4E6), lastDark = Color(0xFF46D4E6), lastOutline = true,
        selected = Color(0xFF7F8CFF).copy(alpha = 0.5f), marker = Color(0xFF46D4E6), markerShape = MarkerShape.GLOW_DOT,
        check = Color(0xFFFF3B5C), tileGap = 0.06f, tileRadius = 0.17f, frame = BoardFrame.GLASS,
        coordLight = Color.White.copy(alpha = 0.45f), coordDark = Color.White.copy(alpha = 0.45f),
        pieceStyle = PieceStyle.GLASS,
        whiteFill = listOf(Color(0xFFFFFFFF), Color(0xFFC9D6FF), Color(0xFF7F8CFF)),
        blackFill = listOf(Color(0xFFFFE0B0), Color(0xFFFF9A5A), Color(0xFFD9365F)),
        whiteStroke = Color.White.copy(alpha = 0.55f), blackStroke = Color(0xFFFFE6C8).copy(alpha = 0.55f),
        whiteDetail = Color(0xFF0A0D22).copy(alpha = 0.55f), blackDetail = Color(0xFF0A0D22).copy(alpha = 0.55f),
        whiteGlow = Color(0xFF9FB0FF), blackGlow = Color(0xFFFF6B6B),
        heading = FontFamily.SansSerif, body = FontFamily.SansSerif, numbers = FontFamily.Monospace, uppercase = false,
        corner = 22.dp, borderWidth = 1.dp, hardShadow = false,
        motion = Motion.GLIDE, sound = SoundSet.CRYSTAL, whiteName = "Pearl", blackName = "Ember",
    )

    private fun material(cs: ColorScheme, dark: Boolean): ChessTheme {
        val darkSq = lerp(cs.primary, cs.surface, if (dark) 0.45f else 0.5f)
        return ChessTheme(
            id = ThemeId.MATERIAL, name = "Material You",
            description = "Takes its colours from your wallpaper. Clean Android look.", soundLabel = "Soft taps",
            dark = dark,
            bg = cs.background, bgGlow1 = Color.Transparent, bgGlow2 = Color.Transparent, bgGlow3 = Color.Transparent,
            panel = cs.surfaceContainer, panelBorder = Color.Transparent, panelStrong = cs.secondaryContainer,
            surfaceSolid = cs.surfaceContainerHigh,
            text = cs.onBackground, textMuted = cs.onSurfaceVariant,
            accent = cs.primary, accentAlt = cs.tertiary, onAccent = cs.onPrimary, danger = cs.error,
            lightSq = cs.surfaceContainerHighest, darkSq = darkSq,
            lastLight = lerp(cs.tertiaryContainer, cs.tertiary, 0.15f), lastDark = lerp(cs.tertiary, cs.surface, 0.4f),
            lastOutline = false, selected = cs.primary.copy(alpha = 0.75f), marker = cs.primary.copy(alpha = 0.55f),
            markerShape = MarkerShape.DOT, check = cs.error, tileGap = 0.04f, tileRadius = 0.12f, frame = BoardFrame.SOFT,
            coordLight = darkSq, coordDark = cs.surfaceContainerHighest,
            pieceStyle = PieceStyle.TONAL,
            whiteFill = listOf(lerp(Color.White, cs.primaryContainer, 0.25f)),
            blackFill = listOf(lerp(cs.primary, Color.Black, 0.55f)),
            whiteStroke = lerp(cs.primary, Color.Black, 0.1f), blackStroke = lerp(cs.primary, Color.Black, 0.8f),
            whiteDetail = cs.primary, blackDetail = cs.primaryContainer,
            whiteGlow = Color.Transparent, blackGlow = Color.Transparent,
            heading = FontFamily.SansSerif, body = FontFamily.SansSerif, numbers = FontFamily.Monospace, uppercase = false,
            corner = 24.dp, borderWidth = 0.dp, hardShadow = false,
            motion = Motion.SMOOTH, sound = SoundSet.SOFT, whiteName = "White", blackName = "Black",
        )
    }

    private val simpleLight = ChessTheme(
        id = ThemeId.SIMPLE, name = "Simple",
        description = "Flat, high contrast, no effects. Pure focus.", soundLabel = "Quiet clicks",
        dark = false,
        bg = Color.White, bgGlow1 = Color.Transparent, bgGlow2 = Color.Transparent, bgGlow3 = Color.Transparent,
        panel = Color(0xFFF2F2F2), panelBorder = Color(0xFFDDDDDD), panelStrong = Color(0xFFE6E6E6), surfaceSolid = Color.White,
        text = Color(0xFF111111), textMuted = Color(0xFF666666),
        accent = Color(0xFF111111), accentAlt = Color(0xFFFFC400), onAccent = Color.White, danger = Color(0xFFD32F2F),
        lightSq = Color(0xFFF2F2F2), darkSq = Color(0xFFC4C4C4), lastLight = Color(0xFFFFF3B0), lastDark = Color(0xFFE6D77A),
        lastOutline = false, selected = Color(0xFFFFE066), marker = Color.Black.copy(alpha = 0.28f), markerShape = MarkerShape.DOT,
        check = Color(0xFFFF4D4D), tileGap = 0f, tileRadius = 0f, frame = BoardFrame.LINE,
        coordLight = Color(0xFF888888), coordDark = Color(0xFF666666),
        pieceStyle = PieceStyle.FLAT,
        whiteFill = listOf(Color.White), blackFill = listOf(Color(0xFF222222)),
        whiteStroke = Color(0xFF222222), blackStroke = Color(0xFF222222),
        whiteDetail = Color(0xFF222222), blackDetail = Color.White,
        whiteGlow = Color.Transparent, blackGlow = Color.Transparent,
        heading = FontFamily.SansSerif, body = FontFamily.SansSerif, numbers = FontFamily.Monospace, uppercase = false,
        corner = 6.dp, borderWidth = 1.dp, hardShadow = false,
        motion = Motion.PLAIN, sound = SoundSet.CLICK, whiteName = "White", blackName = "Black",
    )

    private val simpleDark = simpleLight.copy(
        dark = true,
        bg = Color(0xFF111111), panel = Color(0xFF1E1E1E), panelBorder = Color(0xFF333333), panelStrong = Color(0xFF2A2A2A),
        surfaceSolid = Color(0xFF1E1E1E), text = Color(0xFFEEEEEE), textMuted = Color(0xFF9E9E9E),
        accent = Color(0xFFEEEEEE), onAccent = Color(0xFF111111),
        lightSq = Color(0xFFA7A7A7), darkSq = Color(0xFF6F6F6F), lastLight = Color(0xFFD8C76A), lastDark = Color(0xFFAA9B45),
        selected = Color(0xFFE0C04A), marker = Color.Black.copy(alpha = 0.35f),
        coordLight = Color(0xFF555555), coordDark = Color(0xFFBBBBBB),
        whiteStroke = Color(0xFF111111), blackStroke = Color(0xFF111111),
    )

    private val stone = ChessTheme(
        id = ThemeId.STONE, name = "Sand & Stone",
        description = "Warm clay tiles and matte stone pieces.", soundLabel = "Stone on wood",
        dark = false,
        bg = Color(0xFFECE4D8), bgGlow1 = Color(0xFFF7F0E5), bgGlow2 = Color.Transparent, bgGlow3 = Color.Transparent,
        panel = Color(0xFFE2D7C7), panelBorder = Color(0xFFD3C5B1), panelStrong = Color(0xFFD9CAB5), surfaceSolid = Color(0xFFF1EADF),
        text = Color(0xFF3A2F28), textMuted = Color(0xFF3A2F28).copy(alpha = 0.62f),
        accent = Color(0xFFC4553B), accentAlt = Color(0xFFE9B872), onAccent = Color(0xFFFFF8EF), danger = Color(0xFFB8402A),
        lightSq = Color(0xFFF5EEE3), darkSq = Color(0xFFD9CAB5), lastLight = Color(0xFFF1D9B8), lastDark = Color(0xFFD9B98F),
        lastOutline = false, selected = Color(0xFFE7B48F), marker = Color(0xFFC4553B).copy(alpha = 0.75f), markerShape = MarkerShape.DOT,
        check = Color(0xFFD0452C), tileGap = 0.07f, tileRadius = 0.2f, frame = BoardFrame.RAISED,
        coordLight = Color(0xFFB09D84), coordDark = Color(0xFF9C8870),
        pieceStyle = PieceStyle.STONE,
        whiteFill = listOf(Color(0xFFFFFDF8), Color(0xFFC9B393)), blackFill = listOf(Color(0xFF4A5A62), Color(0xFF26323A)),
        whiteStroke = Color(0xFF8A7457), blackStroke = Color(0xFF1B252B),
        whiteDetail = Color(0xFFC4553B), blackDetail = Color(0xFFE9B872),
        whiteGlow = Color(0x59503720), blackGlow = Color(0x59503720),
        heading = FontFamily.Serif, body = FontFamily.SansSerif, numbers = FontFamily.Monospace, uppercase = false,
        corner = 20.dp, borderWidth = 0.dp, hardShadow = false,
        motion = Motion.DROP, sound = SoundSet.STONE, whiteName = "Ivory", blackName = "Slate",
    )

    private val neon = ChessTheme(
        id = ThemeId.NEON, name = "Neon Line",
        description = "Black screen and glowing line-art pieces.", soundLabel = "Synth blips",
        dark = true,
        bg = Color(0xFF05070A), bgGlow1 = Color(0xFF0B1A22), bgGlow2 = Color.Transparent, bgGlow3 = Color.Transparent,
        panel = Color(0xFF0A1117), panelBorder = Color(0xFF1D3F4A), panelStrong = Color(0xFF0F1D24), surfaceSolid = Color(0xFF0A1117),
        text = Color(0xFFD8F6FF), textMuted = Color(0xFFD8F6FF).copy(alpha = 0.55f),
        accent = Color(0xFF22E1FF), accentAlt = Color(0xFFFF3EA5), onAccent = Color(0xFF05070A), danger = Color(0xFFFF3EA5),
        lightSq = Color(0xFF0A1117), darkSq = Color(0xFF05070A), lastLight = Color(0x1722E1FF), lastDark = Color(0x1722E1FF),
        lastOutline = false, selected = Color(0x3322E1FF), marker = Color(0xFF22E1FF), markerShape = MarkerShape.DIAMOND,
        check = Color(0xFFFF3EA5), tileGap = 0f, tileRadius = 0f, frame = BoardFrame.NEON,
        coordLight = Color(0xFF2B5563), coordDark = Color(0xFF2B5563),
        pieceStyle = PieceStyle.NEON,
        whiteFill = listOf(Color(0xFF22E1FF)), blackFill = listOf(Color(0xFFFF3EA5)),
        whiteStroke = Color(0xFF22E1FF), blackStroke = Color(0xFFFF3EA5),
        whiteDetail = Color(0xFF22E1FF), blackDetail = Color(0xFFFF3EA5),
        whiteGlow = Color(0xFF22E1FF), blackGlow = Color(0xFFFF3EA5),
        heading = FontFamily.Monospace, body = FontFamily.Monospace, numbers = FontFamily.Monospace, uppercase = true,
        corner = 3.dp, borderWidth = 1.dp, hardShadow = false,
        motion = Motion.SNAP, sound = SoundSet.SYNTH, whiteName = "Cyan", blackName = "Magenta",
    )

    private val marble = ChessTheme(
        id = ThemeId.MARBLE, name = "Marble & Gold",
        description = "Ivory and smoky marble with a gold frame and trim.", soundLabel = "Marble clacks",
        dark = true,
        bg = Color(0xFF0D0C0A), bgGlow1 = Color(0xFF2A2418), bgGlow2 = Color.Transparent, bgGlow3 = Color.Transparent,
        panel = Color(0xFF17140F), panelBorder = Color(0xFF6B5420), panelStrong = Color(0xFF221D14), surfaceSolid = Color(0xFF1A1712),
        text = Color(0xFFF3E7C4), textMuted = Color(0xFFA8925A),
        accent = Color(0xFFD4A73C), accentAlt = Color(0xFFF2CF6B), onAccent = Color(0xFF1A1408), danger = Color(0xFFFF6B5B),
        lightSq = Color(0xFFF3EFE7), darkSq = Color(0xFF505955), lastLight = Color(0xFFD4A73C), lastDark = Color(0xFFD4A73C),
        lastOutline = true, selected = Color(0x66F2CF6B), marker = Color(0xFFD4A73C), markerShape = MarkerShape.DIAMOND,
        check = Color(0xFFFF4D4D), tileGap = 0f, tileRadius = 0f, frame = BoardFrame.GOLD,
        coordLight = Color(0xFF8A7A5A), coordDark = Color(0xFFD9C79A),
        pieceStyle = PieceStyle.MARBLE,
        whiteFill = listOf(Color(0xFFFFFFFF), Color(0xFFE9E6DF), Color(0xFFBDB7AA)),
        blackFill = listOf(Color(0xFF4A4A4A), Color(0xFF1C1C1C), Color(0xFF050505)),
        whiteStroke = Color(0xFFD4A73C), blackStroke = Color(0xFFD4A73C),
        whiteDetail = Color(0xFFD4A73C), blackDetail = Color(0xFFE2C26E),
        whiteGlow = Color(0x73000000), blackGlow = Color(0x73000000),
        heading = FontFamily.Serif, body = FontFamily.Serif, numbers = FontFamily.Serif, uppercase = false,
        corner = 30.dp, borderWidth = 1.dp, hardShadow = false,
        motion = Motion.SETTLE, sound = SoundSet.MARBLE, whiteName = "Ivory", blackName = "Onyx",
    )

    private val pixel = ChessTheme(
        id = ThemeId.PIXEL, name = "Retro Pixel",
        description = "8-bit pixel pieces and arcade colours.", soundLabel = "Chiptune bleeps",
        dark = true,
        bg = Color(0xFF1A1C2C), bgGlow1 = Color.Transparent, bgGlow2 = Color.Transparent, bgGlow3 = Color.Transparent,
        panel = Color(0xFF29366F), panelBorder = Color(0xFFF4E9C4), panelStrong = Color(0xFF3B5DC9), surfaceSolid = Color(0xFF29366F),
        text = Color(0xFFF4E9C4), textMuted = Color(0xFF94B0C2),
        accent = Color(0xFFFF7B54), accentAlt = Color(0xFFFFD56B), onAccent = Color(0xFF1A1C2C), danger = Color(0xFFFF004D),
        lightSq = Color(0xFFF4E9C4), darkSq = Color(0xFF5B8A5A), lastLight = Color(0xFFFFD56B), lastDark = Color(0xFFC9A640),
        lastOutline = false, selected = Color(0xFFFF7B54), marker = Color(0xFF1A1C2C), markerShape = MarkerShape.SQUARE,
        check = Color(0xFFFF004D), tileGap = 0f, tileRadius = 0f, frame = BoardFrame.PIXEL,
        coordLight = Color(0xFF5B8A5A), coordDark = Color(0xFFF4E9C4),
        pieceStyle = PieceStyle.PIXEL,
        whiteFill = listOf(Color(0xFFFFFBE6), Color(0xFFFFFFFF), Color(0xFFC9BF98)),
        blackFill = listOf(Color(0xFF7A2E8E), Color(0xFFB45BC9), Color(0xFF4A1458)),
        whiteStroke = Color(0xFF1A1C2C), blackStroke = Color(0xFF1A1C2C),
        whiteDetail = Color(0xFF1A1C2C), blackDetail = Color(0xFF1A1C2C),
        whiteGlow = Color.Transparent, blackGlow = Color.Transparent,
        heading = FontFamily.Monospace, body = FontFamily.Monospace, numbers = FontFamily.Monospace, uppercase = true,
        corner = 0.dp, borderWidth = 3.dp, hardShadow = true,
        motion = Motion.HOP, sound = SoundSet.CHIP, whiteName = "P1", blackName = "P2",
    )
}
