package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep Navy / Black Obsidian Core Palette
val DeepNavyBackground = Color(0xFF070B14)
val MidnightSurface = Color(0xFF0C1220)
val DarkCharcoalCard = Color(0xFF131B2B)
val ElevatedCharcoal = Color(0xFF1A2538)
val OutlineSubtle = Color(0xFF25324B)
val OutlineBright = Color(0xFF334769)

// Primary Accents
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

// Light Mode Companion Palette (optional override in Settings -> Appearance)
val LightBackground = Color(0xFFF4F7FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE7EEF8)
val TextPrimaryLight = Color(0xFF0B1220)
val TextSecondaryLight = Color(0xFF475569)

enum class AccentPreset(
    val key: String,
    val label: String,
    val primary: Color,
    val secondary: Color
) {
    ELECTRIC_CYAN("cyan", "Electric Cyan", ElectricCyan, NeonBlue),
    NEON_BLUE("blue", "Neon Blue", NeonBlue, ElectricCyan),
    EMERALD("emerald", "Emerald Matrix", EmeraldMatrix, ElectricCyan),
    VIOLET("violet", "Violet Pulse", VioletPulse, ElectricCyan);

    companion object {
        fun fromKey(key: String): AccentPreset =
            entries.firstOrNull { it.key == key } ?: ELECTRIC_CYAN
    }
}
