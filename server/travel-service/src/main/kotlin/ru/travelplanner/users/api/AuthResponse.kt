package ru.travelplanner.users.api

import java.time.Instant

data class AuthResponse(val accessToken: String, val expiresAt: Instant, val tokenType: String = "Bearer")
