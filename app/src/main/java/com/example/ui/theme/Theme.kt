package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SkillgrahLightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = SoftSurface,
    primaryContainer = BrandPurpleSoft,
    onPrimaryContainer = BrandPurplePressed,
    secondary = BrandPurple,
    onSecondary = Color.White,
    secondaryContainer = BrandPurpleSoft,
    onSecondaryContainer = DeepNavy,
    tertiary = BrandGold,
    onTertiary = DeepNavy,
    tertiaryContainer = BrandGoldSoft,
    onTertiaryContainer = DeepNavy,
    background = WarmPaper,
    onBackground = DeepNavy,
    surface = SoftSurface,
    onSurface = DeepNavy,
    surfaceVariant = SubtleSurface,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = SoftSurface,
    surfaceContainerLow = WarmPaper,
    surfaceContainer = SubtleSurface,
    surfaceContainerHigh = Color(0xFFEAE7DF),
    surfaceContainerHighest = Color(0xFFE3DFE8),
    outline = BorderLine,
    outlineVariant = StrongLine,
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

val SkillgrahShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun SkillgrahTheme(
    content: @Composable () -> Unit
) {
    // Intentionally locked to the approved light warm-paper SKILLGRAH website theme.
    MaterialTheme(
        colorScheme = SkillgrahLightColorScheme,
        typography = SkillgrahTypography,
        shapes = SkillgrahShapes,
        content = content
    )
}
