package ru.travelplanner.users.domain

import java.time.Instant
import java.util.UUID

interface UserRepository {
    fun create(email: String, passwordHash: String): User
    fun findByEmail(email: String): Pair<User, String>?
    fun findById(id: UUID): User?
    fun saveToken(userId: UUID, tokenHash: String, expiresAt: Instant)
    fun findUserByToken(tokenHash: String): User?
    fun deleteToken(tokenHash: String)
}
