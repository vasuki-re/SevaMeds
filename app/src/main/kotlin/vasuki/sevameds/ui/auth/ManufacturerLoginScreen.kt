package vasuki.sevameds.ui.auth

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import vasuki.sevameds.model.DemoCredentials
import vasuki.sevameds.model.LoginFormState
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens

@Composable
fun ManufacturerLoginScreen(
    formState: LoginFormState,
    demoCredentials: DemoCredentials,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onFillDemo: () -> Unit,
    onSwitchPortal: (UserRole) -> Unit,
    onResetPassword: (String) -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val copy = RoleLoginCopy(
        portalTitle = "Manufacturer sign in",
        badgeLabel = "Manufacturer portal",
        headline = "Sign in to list eligible batches",
        subtitle = "Use your verified manufacturer email and password.",
        emailLabel = "Manufacturer email",
        emailPlaceholder = "ops@kaveripharma.com",
        submitButtonText = "Sign in to manufacturer portal",
        regulatoryNote = "Batches must be sealed and within 1-14 days of expiry before review."
    )

    RoleLoginScaffold(
        copy = copy,
        accentColor = palette.manufacturerAccent,
        onAccentColor = palette.onManufacturerAccent,
        containerTint = palette.manufacturerContainer,
        formState = formState,
        demoCredentials = demoCredentials,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onEmailChange = onEmailChange,
        onPasswordChange = onPasswordChange,
        onTogglePasswordVisibility = onTogglePasswordVisibility,
        onSubmit = onSubmit,
        onFillDemo = onFillDemo,
        onSwitchPortal = onSwitchPortal,
        onResetPassword = onResetPassword
    )
}
