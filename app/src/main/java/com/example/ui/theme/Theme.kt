package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KanakifyLightScheme = lightColorScheme(
    primary = KanakRoyalBlue,
    onPrimary = SurfaceWhite,
    primaryContainer = KanakSkyContainer,
    onPrimaryContainer = KanakNavy,
    secondary = KanakOrange,
    onSecondary = SurfaceWhite,
    secondaryContainer = KanakPeachContainer,
    onSecondaryContainer = KanakOnPeach,
    tertiary = LavenderPurple,
    onTertiary = SurfaceWhite,
    tertiaryContainer = LavenderContainer,
    onTertiaryContainer = OnIndigoContainer,
    background = KanakIcyBackground,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = TextSecondary,
    outline = OutlineLight,
    outlineVariant = SurfaceVariantLight,
    error = DangerRed,
    onError = SurfaceWhite,
    errorContainer = DangerContainer,
    onErrorContainer = OnDangerContainer
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KanakifyTheme(
    isTamil: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KanakifyLightScheme,
        typography = buildTypography(isTamil),
        shapes = AppShapes,
        content = content
    )
}

@Composable
fun VehicleLedgerTheme(
    isTamil: Boolean = false,
    content: @Composable () -> Unit
) = KanakifyTheme(isTamil = isTamil, content = content)
