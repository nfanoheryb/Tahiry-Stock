package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Palette — Warm Workshop Daylight & Precision Steel
val SteelBlue40 = Color(0xFF1E3A5F)
val OnSteelBlue = Color(0xFFFFFFFF)
val SteelBlueContainerLight = Color(0xFFD6E4F5)
val OnSteelBlueContainerLight = Color(0xFF0B1F38)

val Copper40 = Color(0xFFD96B27)
val OnCopper = Color(0xFFFFFFFF)
val CopperContainerLight = Color(0xFFFFDFCC)
val OnCopperContainerLight = Color(0xFF3E1800)

val SlateTeal40 = Color(0xFF2D6A6A)
val SlateTealContainerLight = Color(0xFFCDECEC)
val OnSlateTealContainerLight = Color(0xFF072626)

val WorkshopPaper = Color(0xFFF7F5F0)
val WorkshopCard = Color(0xFFFFFFFF)
val WorkshopSurfaceVar = Color(0xFFECE8DF)
val WorkshopOutline = Color(0xFFC9C3B8)
val WorkshopInk = Color(0xFF181C22)
val WorkshopInkMuted = Color(0xFF565E69)

// Dark Palette — Carbon Garage & Illuminated Copper
val SteelBlue80 = Color(0xFF9EC5F8)
val OnSteelBlueDark = Color(0xFF092547)
val SteelBlueContainerDark = Color(0xFF152E4D)
val OnSteelBlueContainerDark = Color(0xFFD6E4F5)

val Copper80 = Color(0xFFFFB588)
val OnCopperDark = Color(0xFF4F2000)
val CopperContainerDark = Color(0xFF703107)
val OnCopperContainerDark = Color(0xFFFFDFCC)

val SlateTeal80 = Color(0xFF8CD3D3)
val SlateTealContainerDark = Color(0xFF194444)
val OnSlateTealContainerDark = Color(0xFFCDECEC)

val CarbonBg = Color(0xFF111317)
val CarbonSurface = Color(0xFF191C22)
val CarbonSurfaceVar = Color(0xFF242933)
val CarbonOutline = Color(0xFF3A414E)
val CarbonInk = Color(0xFFECEEF2)
val CarbonInkMuted = Color(0xFFA0A8B5)

// Error tokens
val DangerLight = Color(0xFFC62828)
val DangerContainerLight = Color(0xFFFDE8E8)
val DangerDark = Color(0xFFFF8A80)
val DangerContainerDark = Color(0xFF5C1515)

@Immutable
data class WorkshopColors(
    val healthy: Color,
    val healthyContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
)

val LightWorkshopColors = WorkshopColors(
    healthy = Color(0xFF1B7A43),
    healthyContainer = Color(0xFFDCF5E6),
    warning = Color(0xFFC26A00),
    warningContainer = Color(0xFFFFF0D9),
    danger = Color(0xFFC62828),
    dangerContainer = Color(0xFFFDE8E8),
    heroStart = Color(0xFF1A3252),
    heroEnd = Color(0xFF294D7A),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xFFD2E1F3),
)

val DarkWorkshopColors = WorkshopColors(
    healthy = Color(0xFF66D191),
    healthyContainer = Color(0xFF143D26),
    warning = Color(0xFFFFB74D),
    warningContainer = Color(0xFF472C05),
    danger = Color(0xFFFF8A80),
    dangerContainer = Color(0xFF541414),
    heroStart = Color(0xFF17273D),
    heroEnd = Color(0xFF213A59),
    onHero = Color(0xFFF4F7FB),
    onHeroMuted = Color(0xFFB5CAE3),
)
