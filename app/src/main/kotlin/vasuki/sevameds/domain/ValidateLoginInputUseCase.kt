package vasuki.sevameds.domain

data class LoginValidationResult(
    val emailError: String? = null,
    val passwordError: String? = null
) {
    val isValid: Boolean
        get() = emailError == null && passwordError == null
}

class ValidateLoginInputUseCase {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    operator fun invoke(email: String, password: String): LoginValidationResult {
        val normalizedEmail = email.trim()
        val emailError = when {
            normalizedEmail.isEmpty() -> "Enter your work email"
            !emailRegex.matches(normalizedEmail) -> "Enter a valid email address"
            else -> null
        }
        val passwordError = when {
            password.isEmpty() -> "Enter your password"
            password.length < 8 -> "Password must be at least 8 characters"
            else -> null
        }
        return LoginValidationResult(
            emailError = emailError,
            passwordError = passwordError
        )
    }
}
