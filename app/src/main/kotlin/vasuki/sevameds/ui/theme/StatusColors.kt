package vasuki.sevameds.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

internal enum class StatusTone { Primary, Warning, Verified, Error }

@Immutable
internal data class StatusColors(val container: Color, val content: Color)

@Composable
internal fun StatusTone.colors(): StatusColors {
    val scheme = MaterialTheme.colorScheme
    val palette = SevaMedsThemeTokens.palette
    return when (this) {
        StatusTone.Primary -> StatusColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        StatusTone.Warning -> StatusColors(palette.warningContainer, palette.onWarningContainer)
        StatusTone.Verified -> StatusColors(palette.verifiedContainer, palette.onVerifiedContainer)
        StatusTone.Error -> StatusColors(scheme.errorContainer, scheme.onErrorContainer)
    }
}
