package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// --- Paper Light Palette (Minimalist Tactile Monochrome + Telegram Blue) ---
val PaperBackground = Color(0xFFF4F4EF)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurfaceLow = Color(0xFFFAF9F6)
val PaperSurfaceVariant = Color(0xFFECECE6)
val PaperSurfaceHighest = Color(0xFFE0E0D9)
val PaperOutline = Color(0xFFE6E6DF)
val PaperOutlineBright = Color(0xFFD2D2CA)
val InkBlack = Color(0xFF0E0E0E)
val InkHeroTile = Color(0xFF1E1E1E)
val TextPrimaryLight = Color(0xFF111111)
val TextSecondaryLight = Color(0xFF72726D)

// Brand Telegram & Category Accents
val TelegramBlue = Color(0xFF4A80F5)
val TelegramBlueSoft = Color(0xFFEDF2FF)
val OnlineGreen = Color(0xFF22C55E)
val CategoryImagesGreen = Color(0xFF22C55E)
val CategoryVideosPurple = Color(0xFF8B5CF6)
val CategoryAudioOrange = Color(0xFFF97316)
val CategoryDocsBlue = Color(0xFF3B82F6)
val CategoryArchivesPink = Color(0xFFEC4899)
val WarmNoticeTint = Color(0xFFECEBE4)
val WarmShieldBg = Color(0xFFF2E2C9)
val WarmShieldTint = Color(0xFFD97706)

// --- Deep Navy / Obsidian Dark Palette ---
val DeepNavyBackground = Color(0xFF070B14)
val MidnightSurface = Color(0xFF0C1220)
val DarkCharcoalCard = Color(0xFF131B2B)
val ElevatedCharcoal = Color(0xFF1A2538)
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
val LightBackground = PaperBackground
val LightSurface = PaperSurface
val LightSurfaceVariant = PaperSurfaceVariant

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
