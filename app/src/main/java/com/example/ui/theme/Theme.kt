package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val SonoraDarkColorScheme = darkColorScheme(
    primary = AmberPulse,
    onPrimary = ObsidianBg,
    primaryContainer = SmokedCard,
    onPrimaryContainer = AmberGlow,
    secondary = AuroraTeal,
    onSecondary = ObsidianBg,
    secondaryContainer = ElevatedControl,
    onSecondaryContainer = WarmIvory,
    tertiary = CoralNote,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = WarmIvory,
    surface = CharcoalSurface,
    onSurface = WarmIvory,
    surfaceVariant = SmokedCard,
    onSurfaceVariant = MutedSilver,
    outline = SubtleDivider,
    error = ErrorCrimson,
    onError = WarmIvory
)

val SonoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun SonoraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SonoraDarkColorScheme,
        typography = SonoraTypography,
        shapes = SonoraShapes,
        content = content
    )
}
