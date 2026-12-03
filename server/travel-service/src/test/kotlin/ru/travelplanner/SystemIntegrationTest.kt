package ru.travelplanner

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit

@Tag("system")
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class SystemIntegrationTest {
    private val mapper = JsonMapper.builder().findAndAddModules().build()
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
    private val baseUrl = System.getenv("SYSTEM_BASE_URL") ?: "http://localhost:8080"
    private lateinit var token: String
    private lateinit var tripId: String

    @BeforeEach
    fun createAccountAndTrip() {
        val email = "system-${UUID.randomUUID()}@example.com"
        request("POST", "/api/auth/register", mapOf("email" to email, "password" to "password123"), 201, false)
        token =
            request(
                "POST",
                "/api/auth/login",
                mapOf("email" to email, "password" to "password123"),
                200,
                false,
            ).path("accessToken").asString()
        tripId = request("POST", "/api/trips", mapOf("name" to "System test"), 201).path("id").asString()
    }

    @AfterEach
    fun cleanup() {
        if (::tripId.isInitialized) request("DELETE", "/api/trips/$tripId", null, 204)
        if (::token.isInitialized) request("POST", "/api/auth/logout", null, 204)
    }

    @Test
    @Order(1)
    fun generatesSavesUpdatesAndDeletesRouteThroughAllServices() {
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf(
                "name" to "Recommended walk",
                "text" to "Хочу погулять в Москве рядом с Красной площадью 3 часа, посетить кафе и мавзолей, пройти не больше 5 км",
            ),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val routeId = job.path("routeId").asString()
        val route = request("GET", "/api/trips/$tripId/routes/$routeId", null, 200)
        assertTrue(route.path("points").size() >= 3)
        assertTrue(route.path("points").any { isMausoleum(it.path("name").asString("")) }, route.toString())
        assertTrue(route.path("preview").path("distanceMeters").asDouble() <= 5000)
        assertTrue(route.path("preview").path("durationSeconds").asDouble() + (route.path("points").size() - 1) * 1200 <= 10800)
        val points = mapper.convertValue(route.path("points"), List::class.java)
        val updated = request(
            "PUT",
            "/api/trips/$tripId/routes/$routeId",
            mapOf(
                "name" to "Updated walk",
                "points" to points,
                "version" to 0,
            ),
            200,
        )
        assertEquals(1, updated.path("version").asInt())
        request("PUT", "/api/trips/$tripId/routes/$routeId", mapOf("name" to "Outdated", "points" to points, "version" to 0), 409)
        request("DELETE", "/api/trips/$tripId/routes/$routeId", null, 204)
        request("GET", "/api/trips/$tripId/routes/$routeId", null, 404)
    }

    @Test
    @Order(2)
    fun persistsFailureWhenCityAndCoordinatesAreMissing() {
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf(
                "name" to "Missing city",
                "text" to "Walk in a park for two hours",
            ),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("FAILED", job.path("status").asString())
        assertTrue(job.path("error").asString().contains("Specify a city"), job.toString())
    }

    @Test
    @Order(3)
    fun returnsControlledErrorWhenRecommendationServiceIsStopped() {
        compose("stop", "recommendation-service")
        try {
            val error = request("POST", "/api/recommendations/context", mapOf("text" to "Walk in Moscow"), 502)
            assertTrue(error.path("message").asString().contains("unavailable"))
            val created = request(
                "POST",
                "/api/trips/$tripId/generations",
                mapOf(
                    "name" to "Unavailable service",
                    "text" to "Walk in Moscow",
                ),
                202,
            )
            assertEquals("FAILED", awaitJob(created.path("id").asString()).path("status").asString())
        } finally {
            compose("up", "-d", "--wait", "recommendation-service")
        }
    }

    @Test
    @Order(4)
    fun returnsControlledErrorWhenLocationServiceIsStopped() {
        compose("stop", "location-service")
        try {
            val error = request(
                "POST",
                "/api/routes/calculate",
                mapOf(
                    "points" to listOf(
                        mapOf("latitude" to 55.7535908, "longitude" to 37.6215013),
                        mapOf("latitude" to 55.752523, "longitude" to 37.623086),
                    ),
                ),
                502,
            )
            assertTrue(error.path("message").asString().contains("unavailable"))
        } finally {
            compose("up", "-d", "--wait", "location-service")
        }
    }

    @Test
    @Order(5)
    fun retainsPendingRequestWhileKafkaIsStopped() {
        compose("stop", "kafka")
        val id: String
        try {
            id = request(
                "POST",
                "/api/trips/$tripId/generations",
                mapOf(
                    "name" to "Queued walk",
                    "text" to "Хочу погулять в Москве рядом с Красной площадью 3 часа, посетить кафе, не больше 5 км",
                ),
                202,
            ).path("id").asString()
            Thread.sleep(4000)
            assertEquals("PENDING", request("GET", "/api/generations/$id", null, 200).path("status").asString())
        } finally {
            compose("up", "-d", "--wait", "kafka")
        }
        val job = awaitJob(id)
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
    }

    @Test
    @Order(6)
    fun completesActiveGenerationDuringGracefulShutdown() {
        val id = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf(
                "name" to "Shutdown walk",
                "text" to "Хочу погулять в Москве рядом с Красной площадью 3 часа, посетить кафе, не больше 5 км",
            ),
            202,
        ).path("id").asString()
        val deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos()
        while (System.nanoTime() < deadline) {
            val status = request("GET", "/api/generations/$id", null, 200).path("status").asString()
            if (status != "PENDING") break
            Thread.sleep(100)
        }
        compose("stop", "travel-service")
        try {
            compose("up", "-d", "--wait", "travel-service")
            val job = awaitJob(id)
            assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        } finally {
            compose("up", "-d", "--wait", "travel-service")
        }
    }

    @Test
    @Order(7)
    fun generatesRouteWithOnlyRequiredPlace() {
        val text = "Хочу погулять в Москве от Красной площади до мавзолея. " +
            "Посетить только мавзолей, без других мест. 2 часа, не больше 1 км."
        val created = request("POST", "/api/trips/$tripId/generations", mapOf("name" to "Required place only", "text" to text), 202)
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        assertEquals(2, route.path("points").size(), route.toString())
        assertTrue(isMausoleum(route.path("points").path(1).path("name").asString("")), route.toString())
    }

    @Test
    @Order(8)
    fun failsWhenRequiredPlaceCannotFitDistanceLimit() {
        val text = "Хочу погулять в Москве от Красной площади, обязательно посетить мавзолей. 3 часа, пройти не больше 100 метров."
        val created = request("POST", "/api/trips/$tripId/generations", mapOf("name" to "Impossible required place", "text" to text), 202)
        val job = awaitJob(created.path("id").asString())
        assertEquals("FAILED", job.path("status").asString(), job.toString())
        assertTrue(job.path("error").asString().contains("distance"), job.toString())
        assertEquals(0, request("GET", "/api/trips/$tripId/routes", null, 200).size())
    }

    private fun isMausoleum(name: String): Boolean =
        name.contains("mausoleum", ignoreCase = true) || name.contains("мавзолей", ignoreCase = true)

    private fun awaitJob(id: String): JsonNode {
        val deadline = System.nanoTime() + Duration.ofMinutes(4).toNanos()
        while (System.nanoTime() < deadline) {
            val job = request("GET", "/api/generations/$id", null, 200)
            if (job.path("status").asString() in setOf("COMPLETED", "FAILED")) return job
            Thread.sleep(1000)
        }
        fail<Unit>("Generation did not finish within 4 minutes")
        error("Unreachable")
    }

    private fun request(method: String, path: String, body: Any?, expected: Int, authenticated: Boolean = true): JsonNode {
        val builder = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(60))
        if (authenticated) builder.header("Authorization", "Bearer $token")
        val payload = if (body == null) {
            HttpRequest.BodyPublishers.noBody()
        } else {
            builder.header("Content-Type", "application/json")
            HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))
        }
        val response = client.send(builder.method(method, payload).build(), HttpResponse.BodyHandlers.ofString())
        assertEquals(expected, response.statusCode(), "$method $path: ${response.body()}")
        return mapper.readTree(response.body().ifBlank { "{}" })
    }

    private fun compose(vararg arguments: String) {
        val process = ProcessBuilder(listOf("docker", "compose") + arguments).directory(Path.of("../..").toFile())
            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start()
        assertTrue(process.waitFor(120, TimeUnit.SECONDS), "Docker Compose command timed out")
        assertEquals(0, process.exitValue(), "Docker Compose command failed")
    }
}
