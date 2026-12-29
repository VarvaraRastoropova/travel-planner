package ru.travelplanner.client.data

import kotlinx.serialization.Serializable

@Serializable
data class User(val id: String, val email: String)

@Serializable
data class AuthRequest(val email: String, val password: String)

@Serializable
data class AuthResponse(val accessToken: String)

@Serializable
data class Trip(val id: String, val name: String, val version: Long, val createdAt: String)

@Serializable
data class TripRequest(val name: String, val version: Long? = null)

@Serializable
data class RoutePoint(val latitude: Double, val longitude: Double, val name: String? = null, val address: String? = null)

@Serializable
data class CalculatedRoute(val distanceMeters: Double, val durationSeconds: Double, val paths: List<List<RoutePoint>>)

@Serializable
data class SavedRoute(val id: String, val tripId: String, val name: String, val points: List<RoutePoint>, val preview: CalculatedRoute, val version: Long = 0, val createdAt: String = "")

@Serializable
data class RouteRequest(val name: String, val points: List<RoutePoint>, val version: Long? = null)

@Serializable
data class GenerationRequest(val name: String, val text: String, val latitude: Double? = null, val longitude: Double? = null)

@Serializable
data class GenerationJob(
    val id: String,
    val tripId: String,
    val status: String,
    val routeId: String? = null,
    val error: String? = null,
    val name: String = "",
    val text: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class FoundLocation(val id: String, val name: String, val address: String, val latitude: Double, val longitude: Double)

@Serializable
data class ApiError(val message: String)
