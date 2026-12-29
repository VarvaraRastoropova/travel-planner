package ru.travelplanner.client.data

import io.ktor.serialization.kotlinx.json.json
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

class ApiException(val status: Int, message: String) : Exception(message)

class TravelApi {
    var serverUrl = ""
    var token: String? = null
    private val client = HttpClient {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 60_000
            socketTimeoutMillis = 60_000
        }
    }

    private suspend inline fun <reified T> call(path: String, method: HttpMethod = HttpMethod.Get, body: Any? = null): T {
        val response = client.request("${serverUrl.trimEnd('/')}/api/$path") {
            this.method = method
            token?.let { header("Authorization", "Bearer $it") }
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        if (response.status.value !in 200..299) {
            val message = try {
                response.body<ApiError>().message
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                "Error: Request failed."
            }
            throw ApiException(response.status.value, message)
        }
        return response.body()
    }

    suspend fun login(email: String, password: String): AuthResponse = call("auth/login", HttpMethod.Post, AuthRequest(email, password))
    suspend fun register(email: String, password: String): User = call("auth/register", HttpMethod.Post, AuthRequest(email, password))
    suspend fun me(): User = call("auth/me")
    suspend fun logout() { call<Unit>("auth/logout", HttpMethod.Post) }
    suspend fun trips(): List<Trip> = call("trips")
    suspend fun createTrip(name: String): Trip = call("trips", HttpMethod.Post, TripRequest(name))
    suspend fun renameTrip(trip: Trip, name: String): Trip = call("trips/${trip.id}", HttpMethod.Put, TripRequest(name, trip.version))
    suspend fun deleteTrip(id: String) { call<Unit>("trips/$id", HttpMethod.Delete) }
    suspend fun routes(tripId: String): List<SavedRoute> = call("trips/$tripId/routes")
    suspend fun route(tripId: String, id: String): SavedRoute = call("trips/$tripId/routes/$id")
    suspend fun saveRoute(tripId: String, request: RouteRequest, routeId: String?): SavedRoute =
        call("trips/$tripId/routes${routeId?.let { "/$it" } ?: ""}", if (routeId == null) HttpMethod.Post else HttpMethod.Put, request)
    suspend fun renameRoute(route: SavedRoute, name: String): SavedRoute =
        call("trips/${route.tripId}/routes/${route.id}/name", HttpMethod.Patch, TripRequest(name, route.version))
    suspend fun deleteRoute(tripId: String, id: String) { call<Unit>("trips/$tripId/routes/$id", HttpMethod.Delete) }
    suspend fun generate(tripId: String, request: GenerationRequest): GenerationJob = call("trips/$tripId/generations", HttpMethod.Post, request)
    suspend fun generation(id: String): GenerationJob = call("generations/$id")
    suspend fun describePoint(point: RoutePoint): FoundLocation {
        val response = client.request("${serverUrl.trimEnd('/')}/api/locations/point") {
            token?.let { header("Authorization", "Bearer $it") }
            parameter("latitude", point.latitude)
            parameter("longitude", point.longitude)
        }
        if (response.status.value !in 200..299) throw ApiException(response.status.value, response.body<ApiError>().message)
        return response.body()
    }

    suspend fun places(city: String?, query: String, reference: RoutePoint?): List<FoundLocation> {
        val response = client.request("${serverUrl.trimEnd('/')}/api/locations/places") {
            token?.let { header("Authorization", "Bearer $it") }
            parameter("city", city)
            parameter("query", query)
            parameter("latitude", reference?.latitude)
            parameter("longitude", reference?.longitude)
        }
        if (response.status.value !in 200..299) throw ApiException(response.status.value, response.body<ApiError>().message)
        return response.body()
    }

    fun close() { client.close() }
}
