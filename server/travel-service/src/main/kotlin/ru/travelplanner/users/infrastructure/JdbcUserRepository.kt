package ru.travelplanner.users.infrastructure

import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import ru.travelplanner.errors.ConflictException
import ru.travelplanner.users.domain.User
import ru.travelplanner.users.domain.UserRepository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Repository
class JdbcUserRepository(private val jdbc: JdbcTemplate) : UserRepository {
    override fun create(email: String, passwordHash: String): User {
        val user = User(UUID.randomUUID(), email, Instant.now())
        try {
            jdbc.update(
                "INSERT INTO users (id, email, password_hash, created_at) VALUES (?, ?, ?, ?)",
                user.id,
                email,
                passwordHash,
                Timestamp.from(user.createdAt),
            )
        } catch (_: DuplicateKeyException) {
            throw ConflictException("Error: Email is already registered.")
        }
        return user
    }

    override fun findByEmail(email: String): Pair<User, String>? = jdbc.query("SELECT * FROM users WHERE email = ?", { row, _ ->
        user(row) to row.getString("password_hash")
    }, email).firstOrNull()

    override fun findById(id: UUID): User? = jdbc.query("SELECT * FROM users WHERE id = ?", { row, _ -> user(row) }, id).firstOrNull()

    override fun saveToken(userId: UUID, tokenHash: String, expiresAt: Instant) {
        jdbc.update("DELETE FROM access_tokens WHERE expires_at <= CURRENT_TIMESTAMP")
        jdbc.update(
            "INSERT INTO access_tokens (token_hash, user_id, expires_at) VALUES (?, ?, ?)",
            tokenHash,
            userId,
            Timestamp.from(expiresAt),
        )
    }

    override fun findUserByToken(tokenHash: String): User? = jdbc.query(
        "SELECT u.* FROM users u JOIN access_tokens t ON t.user_id = u.id WHERE t.token_hash = ? AND t.expires_at > CURRENT_TIMESTAMP",
        { row, _ -> user(row) },
        tokenHash,
    ).firstOrNull()

    override fun deleteToken(tokenHash: String) {
        jdbc.update("DELETE FROM access_tokens WHERE token_hash = ?", tokenHash)
    }

    private fun user(row: ResultSet): User =
        User(row.getObject("id", UUID::class.java), row.getString("email"), row.getTimestamp("created_at").toInstant())
}
