package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// --- Cool Icy-Slate Minimalist Palette (Light Mode) ---
val IceSlateBackground = Color(0xFFECEFF3)
val IceSurface = Color(0xFFFFFFFF)
val IceSurfaceLow = Color(0xFFF6F8FA)
val IceSurfaceVariant = Color(0xFFF1F3F6)
val IceSurfaceHighest = Color(0xFFE2E8F0)
val IceOutline = Color(0xFFD8DEE6)
val IceOutlineBright = Color(0xFFC7D0DC)

val InkBlack = Color(0xFF0E1116)
val HeroCharcoalCard = Color(0xFF181D24)
val HeroCharcoalTile = Color(0xFF252D38)
val InkHeroTile = HeroCharcoalTile
val TextPrimaryLight = Color(0xFF0E1116)
val TextSecondaryLight = Color(0xFF6B7280)

// Backwards-compatible Light Palette aliases
val PaperBackground = IceSlateBackground
val PaperSurface = IceSurface
val PaperSurfaceLow = IceSurfaceLow
val PaperSurfaceVariant = IceSurfaceVariant
val PaperSurfaceHighest = IceSurfaceHighest
val PaperOutline = IceOutline
val PaperOutlineBright = IceOutlineBright

// Brand Telegram & Category Accents
val TelegramBlue = Color(0xFF2B8CEE)
val TelegramBlueSoft = Color(0xFFE8F1FC)
val OnlineGreen = Color(0xFF22C55E)
val CategoryImagesGreen = Color(0xFF166534)
val CategoryVideosPurple = Color(0xFF312E81)
val CategoryAudioOrange = Color(0xFF78350F)
val CategoryDocsBlue = Color(0xFF1F2937)
val CategoryArchivesPink = Color(0xFFEC4899)
val WarmNoticeTint = Color(0xFFE6EBF2)
val WarmShieldBg = Color(0xFFF2E2C9)
val WarmShieldTint = Color(0xFFD97706)

// --- Deep Navy / Obsidian Dark Palette ---
val DeepNavyBackground = Color(0xFF070B14)
val MidnightSurface = Color(0xFF0C1220)
val DarkCharcoalCard = Color(0xFF141923)
val ElevatedCharcoal = Color(0xFF1F2735)
val OutlineSubtle = Color(0xFF25324B)
val OutlineBright = Color(0xFF334769)

// Primary Accents (Dark Mode)
val ElectricCyan = Color(0xFF00E5FF)
val ElectricCyanDim = Color(0xFF00A6C4)
val NeonBlue = Color(0xFF2979FF)
val NeonBlueDim = Color(0xFF1A56C4)

// Additional User-Selectable Accent Presets
val EmeraldMatrix = Color(0xFF10F5A0)
val VioletPulse = Color(0xFFB36BFF)
val AmberVolt = Color(0xFFFFB020)

// Text Hierarchy (Dark Mode)
val TextPrimaryDark = Color(0xFFF1F5F9)
val TextSecondaryDark = Color(0xFF94A3B8)
val TextMutedDark = Color(0xFF64748B)

// Semantic Status Colors
val StatusSuccess = Color(0xFF10B981)
val StatusWarning = Color(0xFFF59E0B)
val StatusDanger = Color(0xFFFF4D6D)
val VaultAccent = Color(0xFFA855F7)

// Backwards-compatible aliases
val LightBackground = IceSlateBackground
val LightSurface = IceSurface
val LightSurfaceVariant = IceSurfaceVariant

enum class AccentPreset(
    val key: String,
    val label: String,
    val primary: Color,
    val secondary: Color
) {
    ELECTRIC_CYAN("cyan", "Electric Cyan", ElectricCyan, NeonBlue),
    NEON_BLUE("blue", "Telegram Blue", TelegramBlue, ElectricCyan),
    EMERALD("emerald", "Emerald Matrix", EmeraldMatrix, ElectricCyan),
    VIOLET("violet", "Violet Pulse", VioletPulse, ElectricCyan);

    companion object {
        fun fromKey(key: String): AccentPreset =
            entries.firstOrNull { it.key == key } ?: ELECTRIC_CYAN
    }
}
