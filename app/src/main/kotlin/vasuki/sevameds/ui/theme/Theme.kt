package vasuki.sevameds.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = SevaMedsColors.Coral,
    onPrimary = SevaMedsColors.Surface,
    secondary = SevaMedsColors.Teal,
    onSecondary = SevaMedsColors.Surface,
    tertiary = SevaMedsColors.Orange,
    background = SevaMedsColors.Canvas,
    onBackground = SevaMedsColors.Ink,
    surface = SevaMedsColors.Surface,
    onSurface = SevaMedsColors.Ink
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A8E),
    onPrimary = Color(0xFF3F0004),
    secondary = Color(0xFF73D7D7),
    onSecondary = Color(0xFF003738),
    tertiary = Color(0xFFFFB59D),
    background = SevaMedsColors.Night,
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF1F2937),
    onSurface = Color(0xFFF3F4F6)
)

@Composable
fun SevamedsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
