package vasuki.sevameds.ui.auth

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import vasuki.sevameds.R
import vasuki.sevameds.model.DemoCredentials
import vasuki.sevameds.model.LoginFormState
import vasuki.sevameds.model.UserRole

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
    val copy = RoleLoginCopy(
        portalTitle = stringResource(R.string.manufacturer_sign_in),
        subtitle = stringResource(R.string.manufacturer_sign_in_description),
        emailLabel = "Manufacturer email",
        emailPlaceholder = "ops@kaveripharma.com",
        submitButtonText = stringResource(R.string.sign_in),
        regulatoryNote = "Batches must be sealed and within 1-14 days of expiry before review."
    )

    RoleLoginScaffold(
        copy = copy,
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
