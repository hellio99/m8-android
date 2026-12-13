package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.ControlAccent

/**
 * Precision Dark Hardware Studio Console palette inspired by the
 * M-VAVE FM-1, Dirtywave M8 Tracker, and M-VAVE SMK-37.
 */
object RigColors {
    val ObsidianBg = Color(0xFF06080B)
    val ChassisPanel = Color(0xFF0C0E12)
    val SurfaceDark = Color(0xFF10141B)
    val SurfaceCard = Color(0xFF12161D)
    val SurfaceWell = Color(0xFF151921)
    val BorderHairline = Color(0xFF27272A)
    val BorderBright = Color(0xFF3F3F46)

    // Device-coded high-contrast accents
    val FmCyan = Color(0xFF22D3EE)
    val FmCyanDim = Color(0xFF0891B2)
    val FmCyanGlow = Color(0x3322D3EE)

    val M8Amber = Color(0xFFFBBF24)
    val M8AmberDim = Color(0xFFD97706)
    val M8AmberGlow = Color(0x33FBBF24)

    val SmkEmerald = Color(0xFF34D399)
    val SmkEmeraldDim = Color(0xFF059669)
    val SmkEmeraldGlow = Color(0x3334D399)

    val DangerRed = Color(0xFFF87171)
    val DangerRedGlow = Color(0x33EF4444)

    // Text hierarchy
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val TextInactiveHex = Color(0xFF52525B)

    fun accentColor(accent: ControlAccent): Color = when (accent) {
        ControlAccent.CYAN -> FmCyan
        ControlAccent.AMBER -> M8Amber
        ControlAccent.EMERALD -> SmkEmerald
    }
}
