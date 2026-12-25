package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SecretRoomDarkColorScheme = darkColorScheme(
    primary = RosePrimary,
    onPrimary = MidnightDeep,
    primaryContainer = RoseContainer,
    onPrimaryContainer = RoseSoft,
    secondary = LavenderSecondary,
    onSecondary = MidnightDeep,
    secondaryContainer = LavenderContainer,
    onSecondaryContainer = MoonlightText,
    tertiary = StarlightGold,
    onTertiary = MidnightDeep,
    tertiaryContainer = StarlightContainer,
    onTertiaryContainer = StarlightGold,
    background = MidnightNavy,
    onBackground = MoonlightText,
    surface = TwilightSurface,
    onSurface = MoonlightText,
    surfaceVariant = TwilightSurfaceElevated,
    onSurfaceVariant = StarDustMuted,
    outline = TwilightBorderStrong,
    outlineVariant = TwilightBorder,
    error = ErrorSoft,
    onError = MidnightDeep,
    errorContainer = ErrorContainerDark,
    onErrorContainer = RoseSoft,
)

private val SecretRoomShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SecretRoomTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SecretRoomDarkColorScheme,
        typography = SecretRoomTypography,
        shapes = SecretRoomShapes,
        content = content,
    )
}
