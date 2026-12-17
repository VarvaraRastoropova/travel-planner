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
    fun startsAtRequestedVenueTypeAndVisitsOnlyTheDestination() {
        val job = awaitJob(
            request(
                "POST",
                "/api/trips/$tripId/generations",
                mapOf(
                    "name" to "Store to a restaurant",
                    "text" to "хочу попасть из строительного магазина в теремок в питере",
                    "latitude" to 37.785834,
                    "longitude" to -122.406417,
                ),
                202,
            ).path("id").asString(),
        )
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val points = route.path("points")
        assertEquals(2, points.size(), route.toString())
        val stores = request(
            "POST",
            "/api/locations/nearby",
            mapOf("latitude" to 59.938732, "longitude" to 30.316229, "radiusMeters" to 5000, "tags" to mapOf("shop" to "doityourself")),
            200,
        )
        val origin = points.path(0)
        assertTrue(
            stores.any {
                kotlin.math.abs(it.path("latitude").asDouble() - origin.path("latitude").asDouble()) < 0.00001 &&
                    kotlin.math.abs(it.path("longitude").asDouble() - origin.path("longitude").asDouble()) < 0.00001
            },
            "The route must start at a real hardware store",
        )
        assertTrue(points.path(1).path("name").asString().contains("Теремок", ignoreCase = true), route.toString())
        assertTrue(route.path("preview").path("durationSeconds").asDouble() <= 1800)
        assertTrue(route.path("preview").path("distanceMeters").asDouble() <= 5000)
    }

    @Test
    fun choosesNearestStartingLandmarkAndFindsBrandWithDifferentPunctuation() {
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf(
                "name" to "Cathedral to a restaurant",
                "text" to "хочу дойти от казанского собора до вкусно и точка в Питере",
                "latitude" to 37.785834,
                "longitude" to -122.406417,
            ),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val points = route.path("points")
        assertEquals(2, points.size(), route.toString())
        assertTrue(points.path(0).path("name").asString().contains("Казанск", ignoreCase = true), route.toString())
        val name = points.last().path("name").asString().lowercase().filter { it.isLetterOrDigit() }
        assertTrue(name.contains("вкусноиточка"), route.toString())
        assertTrue(points.all { it.path("latitude").asDouble() in 59.7..60.1 && it.path("longitude").asDouble() in 30.0..30.6 })
    }

    @Test
    fun createsAHalfHourWalkWhenTimeIsNotSpecified() {
        val text = "хочу погулять по Питеру"
        val job = awaitJob(
            request(
                "POST",
                "/api/trips/$tripId/generations",
                mapOf("name" to "Half-hour walk", "text" to text),
                202,
            ).path("id").asString(),
        )
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val seconds = route.path("preview").path("durationSeconds").asDouble()
        assertTrue(seconds in 1620.0..1800.0, "Actual walking time: $seconds seconds")
        assertTrue(route.path("preview").path("distanceMeters").asDouble() <= 5000)
    }

    @Test
    fun generatesRouteToStripClubInSaintPetersburg() {
        val job = awaitJob(
            request(
                "POST",
                "/api/trips/$tripId/generations",
                mapOf("name" to "Venue visit in Saint Petersburg", "text" to "хочу зайти в стрип-клуб в Питере"),
                202,
            ).path("id").asString(),
        )
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val start = route.path("points").path(0)
        val venues = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to start.path("latitude").asDouble(),
                "longitude" to start.path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("amenity" to "stripclub"),
            ),
            200,
        )
        val destination = route.path("points").last()
        assertTrue(
            venues.any {
                kotlin.math.abs(it.path("latitude").asDouble() - destination.path("latitude").asDouble()) < 0.00001 &&
                    kotlin.math.abs(it.path("longitude").asDouble() - destination.path("longitude").asDouble()) < 0.00001
            },
            "The destination must match the requested venue type in Saint Petersburg",
        )
        assertTrue(route.path("preview").path("durationSeconds").asDouble() <= 1800)
    }

    @Test
    fun walksThroughPalaceSquareThenRestaurantAndSauna() {
        assertSaunaRoute("хочу погулять по дворцовой площади в Питере и потом зайти в ресторан а после него в сауну", true)
    }

    @Test
    fun walksThroughParkThenRestaurantAndSauna() {
        assertSaunaRoute("хочу погулять по парку в Питере и потом зайти в ресторан а после него в сауну", false)
    }

    private fun assertSaunaRoute(text: String, includesSquare: Boolean) {
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf("name" to "Walk and sauna", "text" to text),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val points = route.path("points")
        if (includesSquare) assertTrue(points.any { it.path("name").asString().contains("Дворцовая площадь") }, route.toString())
        val saunas = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to points.path(0).path("latitude").asDouble(),
                "longitude" to points.path(0).path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("leisure" to "sauna"),
            ),
            200,
        )
        val last = points.last()
        assertTrue(
            saunas.any {
                kotlin.math.abs(it.path("latitude").asDouble() - last.path("latitude").asDouble()) < 0.00001 &&
                    kotlin.math.abs(it.path("longitude").asDouble() - last.path("longitude").asDouble()) < 0.00001
            },
            "The last stop must be a real sauna",
        )
        val restaurants = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to points.path(0).path("latitude").asDouble(),
                "longitude" to points.path(0).path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("amenity" to "restaurant"),
            ),
            200,
        )
        val restaurant = points.path(points.size() - 2)
        assertTrue(
            restaurants.any {
                kotlin.math.abs(it.path("latitude").asDouble() - restaurant.path("latitude").asDouble()) < 0.00001 &&
                    kotlin.math.abs(it.path("longitude").asDouble() - restaurant.path("longitude").asDouble()) < 0.00001
            },
            "The restaurant must be visited before the sauna",
        )
        assertTrue(route.path("preview").path("distanceMeters").asDouble() <= 5000)
        assertTrue(route.path("preview").path("durationSeconds").asDouble() <= 1800)
    }

    @Test
    fun visitsParkThenTeremokThenAquarium() {
        val text = "Хочу погулять по парку в Питере а потом сходить перекусить в Теремок а после него а океанариум. На маршрут есть 2 часа."
        val context = request("POST", "/api/recommendations/context", mapOf("text" to text), 200)
        val preferences = context.path("preferences")
        assertEquals(0, preferences.path("requiredPlaces").size(), preferences.toString())
        val searches = preferences.path("searches")
        assertEquals(3, searches.size(), preferences.toString())
        assertEquals("park", searches.path(0).path("tags").path("leisure").asString())
        assertEquals("Теремок", searches.path(1).path("name").asString())
        assertEquals("aquarium", searches.path(2).path("tags").path("tourism").asString())
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf("name" to "Park, Teremok and aquarium", "text" to text),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        assertEquals(4, route.path("points").size(), route.toString())
        val points = route.path("points")
        assertTrue(points.path(2).path("name").asString().contains("Теремок", ignoreCase = true), route.toString())
        assertTrue(points.path(3).path("name").asString().contains("океанариум", ignoreCase = true), route.toString())
        val park = points.path(1)
        val parks = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to points.path(0).path("latitude").asDouble(),
                "longitude" to points.path(0).path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("leisure" to "park"),
            ),
            200,
        )
        assertTrue(
            parks.any {
                kotlin.math.abs(it.path("latitude").asDouble() - park.path("latitude").asDouble()) < 0.00001 &&
                    kotlin.math.abs(it.path("longitude").asDouble() - park.path("longitude").asDouble()) < 0.00001
            },
            "The first stop must be a park returned by Overpass",
        )
        assertTrue(route.path("preview").path("distanceMeters").asDouble() <= 5000)
        assertTrue(route.path("preview").path("durationSeconds").asDouble() + 3 * 1200 <= 7200)
    }

    @Test
    fun generatesAndSavesWalkingRouteThroughRealHookahLounge() {
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf(
                "name" to "Hookah walk",
                "text" to "Хочу погулять в Санкт-Петербурге 3 часа, зайти в кальянную и перекусить, пройти не больше 5 км",
            ),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val start = route.path("points").path(0)
        val lounges = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to start.path("latitude").asDouble(),
                "longitude" to start.path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("amenity" to "hookah_lounge"),
            ),
            200,
        )
        assertTrue(lounges.size() > 0)
        assertTrue(
            route.path("points").any { point ->
                lounges.any { lounge ->
                    kotlin.math.abs(point.path("latitude").asDouble() - lounge.path("latitude").asDouble()) < 0.00001 &&
                        kotlin.math.abs(point.path("longitude").asDouble() - lounge.path("longitude").asDouble()) < 0.00001
                }
            },
            "The saved route does not contain a real hookah lounge",
        )
        assertTrue(route.path("preview").path("distanceMeters").asDouble() in 1.0..5000.0)
        assertTrue(route.path("preview").path("paths").size() > 0)
    }

    @Test
    fun includesRealBookshopAndPyshkiInGeneratedRoute() {
        val created = request(
            "POST",
            "/api/trips/$tripId/generations",
            mapOf(
                "name" to "Bookshop and pyshki",
                "text" to "Хочу в Питере поесть пышки и зайти в книжный, погулять 3 часа и пройти до 5 км",
            ),
            202,
        )
        val job = awaitJob(created.path("id").asString())
        assertEquals("COMPLETED", job.path("status").asString(), job.toString())
        val route = request("GET", "/api/trips/$tripId/routes/${job.path("routeId").asString()}", null, 200)
        val start = route.path("points").path(0)
        val books = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to start.path("latitude").asDouble(),
                "longitude" to start.path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("shop" to "books"),
            ),
            200,
        )
        val pyshki = request(
            "POST",
            "/api/locations/nearby",
            mapOf(
                "latitude" to start.path("latitude").asDouble(),
                "longitude" to start.path("longitude").asDouble(),
                "radiusMeters" to 5000,
                "tags" to mapOf("amenity" to "fast_food"),
                "name" to "Пышеч",
            ),
            200,
        )
        assertTrue(
            route.path("points").any { point ->
                pyshki.any { place ->
                    kotlin.math.abs(point.path("latitude").asDouble() - place.path("latitude").asDouble()) < 0.00001 &&
                        kotlin.math.abs(point.path("longitude").asDouble() - place.path("longitude").asDouble()) < 0.00001
                }
            },
            "The route does not contain a pyshki venue returned by Overpass",
        )
        assertTrue(
            route.path("points").any { point ->
                books.any { book ->
                    kotlin.math.abs(point.path("latitude").asDouble() - book.path("latitude").asDouble()) < 0.00001 &&
                        kotlin.math.abs(point.path("longitude").asDouble() - book.path("longitude").asDouble()) < 0.00001
                }
            },
            "The route does not contain a bookshop returned by Overpass",
        )
        assertTrue(route.path("preview").path("distanceMeters").asDouble() <= 5000)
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
