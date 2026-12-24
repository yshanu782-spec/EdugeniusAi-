package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = InkBlue,
    onPrimary = Color.White,
    primaryContainer = InkBlueContainer,
    onPrimaryContainer = OnInkBlueContainer,
    secondary = SaffronAmber,
    onSecondary = Color.White,
    secondaryContainer = SaffronContainer,
    onSecondaryContainer = OnSaffronContainer,
    tertiary = SageEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = OnSageContainer,
    background = PaperIvory,
    onBackground = SlateInk,
    surface = PaperIvory,
    onSurface = SlateInk,
    surfaceVariant = PaperWarm,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = SheetWhite,
    surfaceContainerLow = Color(0xFFFAF9FF),
    surfaceContainer = PaperWarm,
    surfaceContainerHigh = PaperTint,
    surfaceContainerHighest = Color(0xFFD8D2FA),
    outline = OutlineWarm,
    outlineVariant = OutlineHairline,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF63101A)
)

private val DarkColorScheme = darkColorScheme(
    primary = EduElectricBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1A2D66),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = EduRoyalPurple,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF2D1C5B),
    onSecondaryContainer = Color(0xFFEDE6FF),
    tertiary = EduDarkSuccess,
    onTertiary = Color(0xFF042B21),
    tertiaryContainer = EduDarkSuccessContainer,
    onTertiaryContainer = Color(0xFFBDF7E3),
    background = EduDarkBgPrimary,
    onBackground = EduDarkTextPrimary,
    surface = EduDarkBgPrimary,
    onSurface = EduDarkTextPrimary,
    surfaceVariant = EduDarkBgSecondary,
    onSurfaceVariant = EduDarkTextSecondary,
    surfaceContainerLowest = EduDarkBgSecondary,
    surfaceContainerLow = Color(0xFF0E1433),
    surfaceContainer = EduDarkInputBg,
    surfaceContainerHigh = EduDarkSurfaceHigh,
    surfaceContainerHighest = EduDarkSurfaceHighest,
    outline = EduDarkOutline,
    outlineVariant = EduDarkOutlineSubtle,
    error = EduDarkError,
    onError = Color(0xFF470B14),
    errorContainer = EduDarkErrorContainer,
    onErrorContainer = Color(0xFFFFD6DA)
)

val ReviseNoteShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReviseNoteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ReviseNoteTypography,
        shapes = ReviseNoteShapes,
        content = content
    )
}
