package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SteelBlue40,
    onPrimary = OnSteelBlue,
    primaryContainer = SteelBlueContainerLight,
    onPrimaryContainer = OnSteelBlueContainerLight,
    secondary = Copper40,
    onSecondary = OnCopper,
    secondaryContainer = CopperContainerLight,
    onSecondaryContainer = OnCopperContainerLight,
    tertiary = SlateTeal40,
    onTertiary = OnSteelBlue,
    tertiaryContainer = SlateTealContainerLight,
    onTertiaryContainer = OnSlateTealContainerLight,
    background = WorkshopPaper,
    onBackground = WorkshopInk,
    surface = WorkshopCard,
    onSurface = WorkshopInk,
    surfaceVariant = WorkshopSurfaceVar,
    onSurfaceVariant = WorkshopInkMuted,
    outline = WorkshopOutline,
    error = DangerLight,
    errorContainer = DangerContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = SteelBlue80,
    onPrimary = OnSteelBlueDark,
    primaryContainer = SteelBlueContainerDark,
    onPrimaryContainer = OnSteelBlueContainerDark,
    secondary = Copper80,
    onSecondary = OnCopperDark,
    secondaryContainer = CopperContainerDark,
    onSecondaryContainer = OnCopperContainerDark,
    tertiary = SlateTeal80,
    onTertiary = OnSteelBlueDark,
    tertiaryContainer = SlateTealContainerDark,
    onTertiaryContainer = OnSlateTealContainerDark,
    background = CarbonBg,
    onBackground = CarbonInk,
    surface = CarbonSurface,
    onSurface = CarbonInk,
    surfaceVariant = CarbonSurfaceVar,
    onSurfaceVariant = CarbonInkMuted,
    outline = CarbonOutline,
    error = DangerDark,
    errorContainer = DangerContainerDark,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalWorkshopColors = staticCompositionLocalOf { LightWorkshopColors }

@Composable
fun TahiryStockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val workshopColors = if (darkTheme) DarkWorkshopColors else LightWorkshopColors

    CompositionLocalProvider(LocalWorkshopColors provides workshopColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
