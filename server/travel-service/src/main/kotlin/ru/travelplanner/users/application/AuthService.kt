package ru.travelplanner.users.application

import org.springframework.beans.factory.annotation.Value
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import ru.travelplanner.errors.UnauthorizedException
import ru.travelplanner.users.domain.User
import ru.travelplanner.users.domain.UserRepository
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.Locale

@Service
class AuthService(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    @Value("\${auth.token-hours}") private val tokenHours: Long,
) {
    private val random = SecureRandom()
    private val dummyHash = requireNotNull(encoder.encode("unavailable-account-password"))

    fun register(email: String, password: String): User {
        validate(email, password)
        return users.create(email.trim().lowercase(Locale.ROOT), requireNotNull(encoder.encode(password)))
    }

    fun login(email: String, password: String): Pair<String, Instant> {
        validate(email, password)
        val account = users.findByEmail(email.trim().lowercase(Locale.ROOT))
        val matches = encoder.matches(password, account?.second ?: dummyHash)
        if (account == null || !matches) throw UnauthorizedException("Error: Invalid email or password.")
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        val expiresAt = Instant.now().plusSeconds(tokenHours * 3600)
        users.saveToken(account.first.id, hash(token), expiresAt)
        return token to expiresAt
    }

    fun authenticate(token: String): User? = users.findUserByToken(hash(token))
    fun logout(token: String) {
        users.deleteToken(hash(token))
    }

    private fun hash(token: String): String =
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray(StandardCharsets.UTF_8)).joinToString("") {
            "%02x".format(it)
        }

    private fun validate(email: String, password: String) {
        require(email.trim().length <= 254 && email.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) { "Error: Invalid email." }
        require(password.length >= 8 && password.toByteArray(StandardCharsets.UTF_8).size <= 72) {
            "Error: Password must contain at least 8 characters and at most 72 bytes."
        }
    }
}
