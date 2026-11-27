package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = OnForestPrimaryContainer,
    secondary = MossSecondary,
    onSecondary = OnMossSecondary,
    secondaryContainer = MossSecondaryContainer,
    onSecondaryContainer = OnMossSecondaryContainer,
    tertiary = TerracottaTertiary,
    onTertiary = OnTerracottaTertiary,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = ParchmentBackground,
    onBackground = InkOnBackground,
    surface = ParchmentSurface,
    onSurface = InkOnBackground,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = InkOnSurfaceVariant,
    outline = LedgerOutline,
    outlineVariant = LedgerOutlineVariant,
    error = AuditCrimson,
    onError = OnForestPrimary,
    errorContainer = AuditCrimsonBg,
    onErrorContainer = AuditCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkOnForestPrimary,
    primaryContainer = DarkForestPrimaryContainer,
    onPrimaryContainer = DarkOnForestPrimaryContainer,
    secondary = DarkMossSecondary,
    onSecondary = DarkOnMossSecondary,
    secondaryContainer = DarkMossSecondaryContainer,
    onSecondaryContainer = DarkOnMossSecondaryContainer,
    tertiary = DarkTerracottaTertiary,
    onTertiary = DarkOnTerracottaTertiary,
    tertiaryContainer = DarkTerracottaContainer,
    onTertiaryContainer = DarkOnTerracottaContainer,
    background = DarkCanopyBackground,
    onBackground = DarkInkOnBackground,
    surface = DarkCanopySurface,
    onSurface = DarkInkOnBackground,
    surfaceVariant = DarkCanopySurfaceVariant,
    onSurfaceVariant = DarkInkOnSurfaceVariant,
    outline = DarkLedgerOutline,
    outlineVariant = DarkCanopySurfaceVariant
)

val CanopyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CanopyLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CanopyTypography,
        shapes = CanopyShapes,
        content = content
    )
}
