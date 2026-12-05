package vasuki.sevameds.ui.auth

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import vasuki.sevameds.model.DemoCredentials
import vasuki.sevameds.model.LoginFormState
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens

@Composable
fun NgoLoginScreen(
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
        portalTitle = "NGO partner sign in",
        badgeLabel = "NGO portal",
        headline = "Sign in to request medicine",
        subtitle = "Use your verified clinic or NGO account email and password.",
        emailLabel = "NGO email",
        emailPlaceholder = "sahara@sevameds.org",
        submitButtonText = "Sign in to NGO portal",
        regulatoryNote = "Only verified NGO partners can request near-expiry sealed batches."
    )

    RoleLoginScaffold(
        copy = copy,
        accentColor = palette.ngoAccent,
        onAccentColor = palette.onNgoAccent,
        containerTint = palette.ngoContainer,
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
