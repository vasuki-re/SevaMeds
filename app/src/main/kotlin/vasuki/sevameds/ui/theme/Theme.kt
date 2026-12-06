package vasuki.sevameds.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SevaMedsPalette(
    val warning: Color,
    val verified: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val verifiedContainer: Color,
    val onVerifiedContainer: Color
)

private val LightPalette = SevaMedsPalette(
    SevaMedsColors.Warning, SevaMedsColors.Verified,
    SevaMedsColors.WarningContainer, SevaMedsColors.OnWarningContainer,
    SevaMedsColors.VerifiedContainer, SevaMedsColors.OnVerifiedContainer
)
private val DarkPalette = SevaMedsPalette(
    SevaMedsColors.WarningDark, SevaMedsColors.VerifiedDark,
    SevaMedsColors.WarningContainerDark, SevaMedsColors.OnWarningContainerDark,
    SevaMedsColors.VerifiedContainerDark, SevaMedsColors.OnVerifiedContainerDark
)
private val LocalSevaMedsPalette = staticCompositionLocalOf { LightPalette }

object SevaMedsThemeTokens {
    val palette: SevaMedsPalette
        @Composable get() = LocalSevaMedsPalette.current
}

private val LightColors = lightColorScheme(
    primary = SevaMedsColors.Primary,
    onPrimary = SevaMedsColors.OnPrimary,
    primaryContainer = SevaMedsColors.PrimaryContainer,
    onPrimaryContainer = SevaMedsColors.OnPrimaryContainer,
    secondary = Color(0xFF4A6363),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E7),
    onSecondaryContainer = Color(0xFF051F1F),
    tertiary = Color(0xFF526161),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5E6E5),
    onTertiaryContainer = Color(0xFF0F1E1E),
    background = Color(0xFFF7FAF9),
    onBackground = Color(0xFF191C1C),
    surface = Color(0xFFF7FAF9),
    onSurface = Color(0xFF191C1C),
    surfaceVariant = Color(0xFFDAE5E3),
    onSurfaceVariant = Color(0xFF3F4948),
    surfaceDim = Color(0xFFD7DBDA),
    surfaceBright = Color(0xFFF7FAF9),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F4F3),
    surfaceContainer = Color(0xFFEBEFEE),
    surfaceContainerHigh = Color(0xFFE5E9E8),
    surfaceContainerHighest = Color(0xFFDFE3E2),
    surfaceTint = SevaMedsColors.Primary,
    outline = Color(0xFF6F7978),
    outlineVariant = Color(0xFFBEC9C7),
    inverseSurface = Color(0xFF2D3130),
    inverseOnSurface = Color(0xFFEFF3F2),
    inversePrimary = SevaMedsColors.PrimaryDark,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = SevaMedsColors.PrimaryDark,
    onPrimary = SevaMedsColors.OnPrimaryDark,
    primaryContainer = SevaMedsColors.PrimaryContainerDark,
    onPrimaryContainer = SevaMedsColors.OnPrimaryContainerDark,
    secondary = Color(0xFFB0CCCB),
    onSecondary = Color(0xFF1B3534),
    secondaryContainer = Color(0xFF324B4B),
    onSecondaryContainer = Color(0xFFCCE8E7),
    tertiary = Color(0xFFB9CAC9),
    onTertiary = Color(0xFF243332),
    tertiaryContainer = Color(0xFF3B4A49),
    onTertiaryContainer = Color(0xFFD5E6E5),
    background = Color(0xFF101414),
    onBackground = Color(0xFFE0E3E2),
    surface = Color(0xFF101414),
    onSurface = Color(0xFFE0E3E2),
    surfaceVariant = Color(0xFF3F4948),
    onSurfaceVariant = Color(0xFFBEC9C7),
    surfaceDim = Color(0xFF101414),
    surfaceBright = Color(0xFF353A39),
    surfaceContainerLowest = Color(0xFF0B0F0F),
    surfaceContainerLow = Color(0xFF191D1C),
    surfaceContainer = Color(0xFF1D2120),
    surfaceContainerHigh = Color(0xFF272B2A),
    surfaceContainerHighest = Color(0xFF323635),
    surfaceTint = SevaMedsColors.PrimaryDark,
    outline = Color(0xFF899391),
    outlineVariant = Color(0xFF3F4948),
    inverseSurface = Color(0xFFE0E3E2),
    inverseOnSurface = Color(0xFF2D3130),
    inversePrimary = SevaMedsColors.Primary,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SevamedsTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSevaMedsPalette provides if (darkTheme) DarkPalette else LightPalette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
