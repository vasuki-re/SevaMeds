package vasuki.sevameds.data

import vasuki.sevameds.model.AuthSession
import vasuki.sevameds.model.DemoCredentials
import vasuki.sevameds.model.UserRole

interface AuthRepository {
    suspend fun signIn(role: UserRole, email: String, password: String): Result<AuthSession>
    suspend fun requestPasswordReset(role: UserRole, email: String): Result<String>
    fun demoCredentialsFor(role: UserRole): DemoCredentials
}
