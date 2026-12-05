package vasuki.sevameds.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vasuki.sevameds.data.AuthRepository
import vasuki.sevameds.data.FakeAuthRepository
import vasuki.sevameds.domain.ValidateLoginInputUseCase
import vasuki.sevameds.model.AuthException
import vasuki.sevameds.model.AuthSession
import vasuki.sevameds.model.DemoCredentials
import vasuki.sevameds.model.LoginFormState
import vasuki.sevameds.model.UserRole

data class AuthUiState(
    val selectedPortal: UserRole? = null,
    val session: AuthSession? = null,
    val ngoForm: LoginFormState = LoginFormState(),
    val manufacturerForm: LoginFormState = LoginFormState(),
    val statusMessage: String? = null
) {
    fun formFor(role: UserRole): LoginFormState = when (role) {
        UserRole.NGO -> ngoForm
        UserRole.MANUFACTURER -> manufacturerForm
    }
}

class AuthViewModel(
    private val repository: AuthRepository = FakeAuthRepository(),
    private val validateLoginInput: ValidateLoginInputUseCase = ValidateLoginInputUseCase()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun selectPortal(role: UserRole?) {
        _uiState.update { it.copy(selectedPortal = role) }
    }

    fun demoCredentials(role: UserRole): DemoCredentials = repository.demoCredentialsFor(role)

    fun onEmailChanged(role: UserRole, email: String) {
        updateForm(role) {
            it.copy(
                email = email,
                emailError = null,
                formError = null,
                mismatchRole = null
            )
        }
    }

    fun onPasswordChanged(role: UserRole, password: String) {
        updateForm(role) {
            it.copy(
                password = password,
                passwordError = null,
                formError = null,
                mismatchRole = null
            )
        }
    }

    fun togglePasswordVisibility(role: UserRole) {
        updateForm(role) { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun fillDemoCredentials(role: UserRole) {
        val demo = repository.demoCredentialsFor(role)
        updateForm(role) {
            it.copy(
                email = demo.email,
                password = demo.password,
                emailError = null,
                passwordError = null,
                formError = null,
                mismatchRole = null
            )
        }
    }

    fun submitLogin(role: UserRole) {
        val currentForm = _uiState.value.formFor(role)
        if (currentForm.isSubmitting) return

        val validation = validateLoginInput(currentForm.email, currentForm.password)
        if (!validation.isValid) {
            updateForm(role) {
                it.copy(
                    emailError = validation.emailError,
                    passwordError = validation.passwordError,
                    formError = null,
                    mismatchRole = null
                )
            }
            return
        }

        updateForm(role) {
            it.copy(
                isSubmitting = true,
                emailError = null,
                passwordError = null,
                formError = null,
                mismatchRole = null
            )
        }

        viewModelScope.launch {
            val result = repository.signIn(role, currentForm.email, currentForm.password)
            result
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            session = session,
                            selectedPortal = null,
                            ngoForm = LoginFormState(),
                            manufacturerForm = LoginFormState(),
                            statusMessage = null
                        )
                    }
                }
                .onFailure { error ->
                    val mismatchRole = (error as? AuthException.RoleMismatch)?.expectedRole
                    updateForm(role) {
                        it.copy(
                            isSubmitting = false,
                            formError = error.message ?: "Sign in failed. Please try again.",
                            mismatchRole = mismatchRole
                        )
                    }
                }
        }
    }

    fun switchPortalForMismatch(fromRole: UserRole, targetRole: UserRole) {
        val sourceEmail = _uiState.value.formFor(fromRole).email.trim()
        _uiState.update { state ->
            val targetForm = state.formFor(targetRole)
            val updatedTarget = if (targetForm.email.isBlank() && sourceEmail.isNotBlank()) {
                targetForm.copy(email = sourceEmail, formError = null, mismatchRole = null)
            } else {
                targetForm.copy(formError = null, mismatchRole = null)
            }
            val clearedSource = state.formFor(fromRole).copy(formError = null, mismatchRole = null)
            when (targetRole) {
                UserRole.NGO -> state.copy(
                    selectedPortal = UserRole.NGO,
                    ngoForm = updatedTarget,
                    manufacturerForm = clearedSource
                )
                UserRole.MANUFACTURER -> state.copy(
                    selectedPortal = UserRole.MANUFACTURER,
                    manufacturerForm = updatedTarget,
                    ngoForm = clearedSource
                )
            }
        }
    }

    fun requestPasswordReset(role: UserRole, email: String) {
        viewModelScope.launch {
            repository.requestPasswordReset(role, email)
                .onSuccess { message ->
                    _uiState.update { it.copy(statusMessage = message) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(statusMessage = error.message ?: "Could not send reset instructions.")
                    }
                }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun signOut() {
        _uiState.update {
            AuthUiState(
                statusMessage = "Signed out"
            )
        }
    }

    private fun updateForm(role: UserRole, transform: (LoginFormState) -> LoginFormState) {
        _uiState.update { state ->
            when (role) {
                UserRole.NGO -> state.copy(ngoForm = transform(state.ngoForm))
                UserRole.MANUFACTURER -> state.copy(manufacturerForm = transform(state.manufacturerForm))
            }
        }
    }
}
