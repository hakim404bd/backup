package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BackupsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BackupsMastersTheme(
    darkTheme: Boolean = true,
    accentPreset: AccentPreset = AccentPreset.ELECTRIC_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentPreset.primary,
            onPrimary = DeepNavyBackground,
            primaryContainer = accentPreset.primary.copy(alpha = 0.16f),
            onPrimaryContainer = accentPreset.primary,
            secondary = accentPreset.secondary,
            onSecondary = Color.White,
            secondaryContainer = accentPreset.secondary.copy(alpha = 0.18f),
            onSecondaryContainer = TextPrimaryDark,
            tertiary = VaultAccent,
            onTertiary = Color.White,
            tertiaryContainer = VaultAccent.copy(alpha = 0.18f),
            onTertiaryContainer = Color(0xFFE9D5FF),
            background = DeepNavyBackground,
            onBackground = TextPrimaryDark,
            surface = MidnightSurface,
            onSurface = TextPrimaryDark,
            surfaceVariant = DarkCharcoalCard,
            onSurfaceVariant = TextSecondaryDark,
            surfaceContainerLowest = DeepNavyBackground,
            surfaceContainerLow = MidnightSurface,
            surfaceContainer = DarkCharcoalCard,
            surfaceContainerHigh = ElevatedCharcoal,
            surfaceContainerHighest = Color(0xFF212E45),
            outline = OutlineSubtle,
            outlineVariant = OutlineBright,
            error = StatusDanger,
            onError = Color.White,
            errorContainer = StatusDanger.copy(alpha = 0.18f),
            onErrorContainer = Color(0xFFFFB3C1)
        )
    } else {
        lightColorScheme(
            primary = NeonBlueDim,
            onPrimary = Color.White,
            primaryContainer = NeonBlue.copy(alpha = 0.12f),
            onPrimaryContainer = NeonBlueDim,
            secondary = ElectricCyanDim,
            onSecondary = Color.White,
            tertiary = VaultAccent,
            onTertiary = Color.White,
            background = LightBackground,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = TextSecondaryLight,
            outline = Color(0xFFCBD5E1),
            error = StatusDanger,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BackupsShapes,
        content = content
    )
}
