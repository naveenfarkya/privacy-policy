package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudySpaceLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = PureWhite,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = PurpleAccent,
    onSecondary = PureWhite,
    secondaryContainer = PurpleContainer,
    onSecondaryContainer = OnPurpleContainer,
    tertiary = TealTertiary,
    onTertiary = PureWhite,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = OnTealContainer,
    background = MistBackground,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight,
    outlineVariant = OutlineSubtle,
    error = StatusError,
    onError = PureWhite,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError
)

private val StudySpaceDarkColorScheme = darkColorScheme(
    primary = IndigoLightDark,
    onPrimary = OnIndigoContainer,
    primaryContainer = IndigoDark,
    onPrimaryContainer = IndigoContainer,
    secondary = PurpleLightDark,
    onSecondary = OnPurpleContainer,
    secondaryContainer = OnPurpleContainer,
    onSecondaryContainer = PurpleContainer,
    tertiary = TealContainer,
    onTertiary = OnTealContainer,
    background = DarkBackground,
    onBackground = PureWhite,
    surface = DarkSurface,
    onSurface = PureWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = OutlineLight,
    outline = DarkSurfaceVariant,
    error = StatusErrorBg,
    onError = StatusError
)

val StudySpaceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudySpaceTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudySpaceDarkColorScheme else StudySpaceLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudySpaceTypography,
        shapes = StudySpaceShapes,
        content = content
    )
}
