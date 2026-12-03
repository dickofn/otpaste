package io.github.dickofn.otpaste.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/*
 * Fixed scheme seeded from cobalt #1C49CF (no dynamic colour, so every phone looks the same).
 * Values come from Material's SchemeFidelity for that seed (hue 275.7, chroma 67.6, tone 37),
 * computed once offline. The primary roles use the seed's own tonal palette: light primary is
 * the seed itself (tone 37, 7.2:1 on white), dark primary is tone 80.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF1C49CF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF0038B8),
    inversePrimary = Color(0xFFB7C4FF),
    secondary = Color(0xFF4F5B91),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB4C1FE),
    onSecondaryContainer = Color(0xFF414E83),
    tertiary = Color(0xFF772300),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF9F3100),
    onTertiaryContainer = Color(0xFFFFBFAA),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1A1B23),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1A1B23),
    surfaceVariant = Color(0xFFE0E1F3),
    onSurfaceVariant = Color(0xFF444654),
    surfaceTint = Color(0xFF1C49CF),
    inverseSurface = Color(0xFF2F3038),
    inverseOnSurface = Color(0xFFF0F0FB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF747686),
    outlineVariant = Color(0xFFC4C5D7),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFBF8FF),
    surfaceContainer = Color(0xFFEEEDF8),
    surfaceContainerHigh = Color(0xFFE8E7F2),
    surfaceContainerHighest = Color(0xFFE2E1ED),
    surfaceContainerLow = Color(0xFFF3F2FE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDAD9E4),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB7C4FF),
    onPrimary = Color(0xFF002583),
    primaryContainer = Color(0xFF0038B8),
    onPrimaryContainer = Color(0xFFDDE1FF),
    inversePrimary = Color(0xFF1C49CF),
    secondary = Color(0xFFB7C4FF),
    onSecondary = Color(0xFF1F2D60),
    secondaryContainer = Color(0xFF39467A),
    onSecondaryContainer = Color(0xFFA9B6F2),
    tertiary = Color(0xFFFFB59C),
    onTertiary = Color(0xFF5C1900),
    tertiaryContainer = Color(0xFF9F3100),
    onTertiaryContainer = Color(0xFFFFBFAA),
    background = Color(0xFF11131B),
    onBackground = Color(0xFFE2E1ED),
    surface = Color(0xFF11131B),
    onSurface = Color(0xFFE2E1ED),
    surfaceVariant = Color(0xFF444654),
    onSurfaceVariant = Color(0xFFC4C5D7),
    surfaceTint = Color(0xFFB7C4FF),
    inverseSurface = Color(0xFFE2E1ED),
    inverseOnSurface = Color(0xFF2F3038),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8E90A0),
    outlineVariant = Color(0xFF444654),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF373941),
    surfaceContainer = Color(0xFF1E1F27),
    surfaceContainerHigh = Color(0xFF282932),
    surfaceContainerHighest = Color(0xFF33343D),
    surfaceContainerLow = Color(0xFF1A1B23),
    surfaceContainerLowest = Color(0xFF0C0E15),
    surfaceDim = Color(0xFF11131B),
)

/** How a code is set wherever the app shows one: monospace with tabular digits. */
val CodeStyle = SpanStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
    fontWeight = FontWeight.SemiBold,
)

@Composable
fun OtpasteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
