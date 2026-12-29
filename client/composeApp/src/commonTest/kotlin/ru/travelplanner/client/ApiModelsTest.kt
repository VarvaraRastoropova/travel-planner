package ru.travelplanner.client

import kotlinx.serialization.json.Json
import kotlin.test.*
import ru.travelplanner.client.data.*

class ApiModelsTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun readsBackendGenerationResponse() {
        val job = json.decodeFromString<GenerationJob>("""{"id":"job","tripId":"trip","status":"FAILED","routeId":null,"name":"Прогулка","text":"Хочу погулять","latitude":55.75,"longitude":37.62,"error":"Error: Groq returned HTTP 403.","createdAt":"2026-12-13"}""")
        assertEquals("FAILED", job.status)
        assertNull(job.routeId)
        assertEquals("Прогулка", job.name)
        assertEquals("Хочу погулять", job.text)
        assertEquals(55.75, job.latitude)
        assertEquals(37.62, job.longitude)
        assertTrue(serverError(job.error.orEmpty()).contains("позже"))
    }

    @Test
    fun keepsRouteGeometryAndVersion() {
        val route = json.decodeFromString<SavedRoute>("""{"id":"route","tripId":"trip","name":"Walk","points":[{"latitude":55.75,"longitude":37.62}],"preview":{"distanceMeters":100,"durationSeconds":90,"paths":[[{"latitude":55.75,"longitude":37.62}]]},"version":3}""")
        assertEquals(3L, route.version)
        assertEquals(55.75, route.preview.paths.single().single().latitude)
    }
}
