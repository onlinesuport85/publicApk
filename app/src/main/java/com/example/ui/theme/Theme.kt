package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CalcDarkColorScheme = darkColorScheme(
    primary = TactileOrange,
    onPrimary = Color.White,
    primaryContainer = CalcDarkKeyOperator,
    onPrimaryContainer = ElectricCyan,
    secondary = ElectricCyan,
    onSecondary = CalcDarkCanvas,
    secondaryContainer = CalcDarkKeyFunction,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = MintEmerald,
    onTertiary = CalcDarkCanvas,
    background = CalcDarkCanvas,
    onBackground = DarkTextPrimary,
    surface = CalcDarkDeck,
    onSurface = DarkTextPrimary,
    surfaceVariant = CalcDarkKeyDigit,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = CalcDarkCanvas,
    surfaceContainerLow = CalcDarkDeck,
    surfaceContainer = CalcDarkKeyDigit,
    surfaceContainerHigh = CalcDarkKeyFunction,
    outline = CalcDarkOutline,
    outlineVariant = CalcDarkOutline,
    error = ErrorCrimson,
    onError = Color.White
)

private val CalcLightColorScheme = lightColorScheme(
    primary = TactileOrange,
    onPrimary = Color.White,
    primaryContainer = CalcLightKeyOperator,
    onPrimaryContainer = DeepCyan,
    secondary = DeepCyan,
    onSecondary = Color.White,
    secondaryContainer = CalcLightKeyFunction,
    onSecondaryContainer = LightTextPrimary,
    tertiary = MintEmerald,
    onTertiary = Color.White,
    background = CalcLightCanvas,
    onBackground = LightTextPrimary,
    surface = CalcLightDeck,
    onSurface = LightTextPrimary,
    surfaceVariant = CalcLightKeyDigit,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = CalcLightCanvas,
    surfaceContainerLow = CalcLightDeck,
    surfaceContainer = CalcLightKeyDigit,
    surfaceContainerHigh = CalcLightKeyFunction,
    outline = CalcLightOutline,
    outlineVariant = CalcLightOutline,
    error = ErrorCrimson,
    onError = Color.White
)

val CalcShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CalculatorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CalcDarkColorScheme else CalcLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PulseTvTypography,
        shapes = CalcShapes,
        content = content
    )
}
