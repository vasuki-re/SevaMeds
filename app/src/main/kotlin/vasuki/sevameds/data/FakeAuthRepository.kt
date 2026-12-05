package vasuki.sevameds.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import vasuki.sevameds.model.AuthException
import vasuki.sevameds.model.AuthSession
import vasuki.sevameds.model.DemoCredentials
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.UserRole

class FakeAuthRepository : AuthRepository {
    private data class SeededUser(
        val account: OrganisationAccount,
        val password: String
    )

    private val accounts = listOf(
        SeededUser(
            account = OrganisationAccount(
                id = "ngo-sahara",
                name = "Sahara Community Clinic",
                email = "sahara@sevameds.org",
                city = "Bengaluru",
                role = UserRole.NGO,
                verificationLabel = "Verified NGO partner"
            ),
            password = "NgoDemo@2026"
        ),
        SeededUser(
            account = OrganisationAccount(
                id = "ngo-mysuru",
                name = "Mysuru Relief Network",
                email = "mysuru@sevameds.org",
                city = "Mysuru",
                role = UserRole.NGO,
                verificationLabel = "Verified NGO partner"
            ),
            password = "NgoDemo@2026"
        ),
        SeededUser(
            account = OrganisationAccount(
                id = "mfg-kaveri",
                name = "Kaveri Pharma",
                email = "ops@kaveripharma.com",
                city = "Bengaluru",
                role = UserRole.MANUFACTURER,
                verificationLabel = "Verified manufacturer"
            ),
            password = "MfgDemo@2026"
        ),
        SeededUser(
            account = OrganisationAccount(
                id = "mfg-asha",
                name = "Asha Healthworks",
                email = "quality@ashameds.com",
                city = "Mysuru",
                role = UserRole.MANUFACTURER,
                verificationLabel = "Verified manufacturer"
            ),
            password = "MfgDemo@2026"
        )
    )

    override suspend fun signIn(
        role: UserRole,
        email: String,
        password: String
    ): Result<AuthSession> = withContext(Dispatchers.IO) {
        delay(350)
        val normalizedEmail = email.trim().lowercase()
        val matched = accounts.firstOrNull { it.account.email.lowercase() == normalizedEmail }
            ?: return@withContext Result.failure(
                AuthException.InvalidCredentials(
                    "Email or password did not match. Check your details or use the demo credentials."
                )
            )

        if (matched.account.role != role) {
            return@withContext Result.failure(
                AuthException.RoleMismatch(
                    expectedRole = matched.account.role,
                    message = "This email belongs to a ${matched.account.role.label.lowercase()} account. Switch to the ${matched.account.role.label.lowercase()} sign-in page."
                )
            )
        }

        if (matched.password != password) {
            return@withContext Result.failure(
                AuthException.InvalidCredentials(
                    "Email or password did not match. Check your details or use the demo credentials."
                )
            )
        }

        Result.success(
            AuthSession(
                account = matched.account,
                signedInAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun requestPasswordReset(
        role: UserRole,
        email: String
    ): Result<String> = withContext(Dispatchers.IO) {
        delay(250)
        val normalizedEmail = email.trim()
        val target = if (normalizedEmail.isBlank()) {
            "your ${role.label.lowercase()} email"
        } else {
            normalizedEmail
        }
        Result.success("Password reset steps sent to $target")
    }

    override fun demoCredentialsFor(role: UserRole): DemoCredentials {
        val seed = accounts.first { it.account.role == role }
        return DemoCredentials(
            email = seed.account.email,
            password = seed.password,
            organisationName = seed.account.name
        )
    }
}
