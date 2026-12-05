package vasuki.sevameds.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SevaMedsPalette(
    val ngoAccent: Color,
    val onNgoAccent: Color,
    val ngoContainer: Color,
    val manufacturerAccent: Color,
    val onManufacturerAccent: Color,
    val manufacturerContainer: Color,
    val mutedText: Color,
    val warning: Color,
    val verified: Color,
    val subtleDivider: Color
)

private val LightPalette = SevaMedsPalette(
    ngoAccent = SevaMedsColors.Teal,
    onNgoAccent = Color.White,
    ngoContainer = SevaMedsColors.PaleTeal,
    manufacturerAccent = SevaMedsColors.Coral,
    onManufacturerAccent = Color.White,
    manufacturerContainer = SevaMedsColors.PaleCoral,
    mutedText = SevaMedsColors.Muted,
    warning = SevaMedsColors.Warning,
    verified = SevaMedsColors.Verified,
    subtleDivider = SevaMedsColors.OutlineLight
)

private val DarkPalette = SevaMedsPalette(
    ngoAccent = SevaMedsColors.TealDark,
    onNgoAccent = Color(0xFF042F2E),
    ngoContainer = SevaMedsColors.PaleTealDark,
    manufacturerAccent = SevaMedsColors.CoralDark,
    onManufacturerAccent = Color(0xFF3F0004),
    manufacturerContainer = SevaMedsColors.PaleCoralDark,
    mutedText = SevaMedsColors.NightMuted,
    warning = SevaMedsColors.WarningDark,
    verified = SevaMedsColors.VerifiedDark,
    subtleDivider = SevaMedsColors.OutlineDark
)

val LocalSevaMedsPalette = staticCompositionLocalOf { LightPalette }

object SevaMedsThemeTokens {
    val palette: SevaMedsPalette
        @Composable
        get() = LocalSevaMedsPalette.current
}

private val LightColors = lightColorScheme(
    primary = SevaMedsColors.Coral,
    onPrimary = SevaMedsColors.Surface,
    secondary = SevaMedsColors.Teal,
    onSecondary = SevaMedsColors.Surface,
    tertiary = SevaMedsColors.Orange,
    background = SevaMedsColors.Canvas,
    onBackground = SevaMedsColors.Ink,
    surface = SevaMedsColors.Surface,
    onSurface = SevaMedsColors.Ink,
    surfaceVariant = SevaMedsColors.SurfaceVariantLight,
    onSurfaceVariant = SevaMedsColors.Muted,
    outline = SevaMedsColors.OutlineLight,
    outlineVariant = SevaMedsColors.OutlineLight,
    error = SevaMedsColors.ErrorLight,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = SevaMedsColors.CoralDark,
    onPrimary = Color(0xFF3F0004),
    secondary = SevaMedsColors.TealDark,
    onSecondary = Color(0xFF042F2E),
    tertiary = Color(0xFFFFB59D),
    background = SevaMedsColors.Night,
    onBackground = SevaMedsColors.NightInk,
    surface = SevaMedsColors.NightSurface,
    onSurface = SevaMedsColors.NightInk,
    surfaceVariant = SevaMedsColors.SurfaceVariantDark,
    onSurfaceVariant = SevaMedsColors.NightMuted,
    outline = SevaMedsColors.OutlineDark,
    outlineVariant = SevaMedsColors.OutlineDark,
    error = SevaMedsColors.ErrorDark,
    onError = SevaMedsColors.OnErrorDark
)

@Composable
fun SevamedsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalSevaMedsPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = Typography,
            content = content
        )
    }
}
