package vasuki.sevameds.model

enum class UserRole(val label: String) {
    NGO("NGO partner"),
    MANUFACTURER("Manufacturer")
}

data class OrganisationAccount(
    val id: String,
    val name: String,
    val email: String,
    val city: String,
    val role: UserRole,
    val verificationLabel: String
)

data class AuthSession(
    val account: OrganisationAccount,
    val signedInAtEpochMs: Long
)

data class DemoCredentials(
    val email: String,
    val password: String,
    val organisationName: String
)

data class LoginFormState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val formError: String? = null,
    val mismatchRole: UserRole? = null,
    val isSubmitting: Boolean = false
)

sealed class AuthException(message: String) : Exception(message) {
    class InvalidCredentials(message: String) : AuthException(message)
    class RoleMismatch(val expectedRole: UserRole, message: String) : AuthException(message)
}
