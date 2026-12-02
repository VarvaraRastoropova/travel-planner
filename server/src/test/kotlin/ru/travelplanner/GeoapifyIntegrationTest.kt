package ru.travelplanner

import tools.jackson.databind.json.JsonMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.test.web.servlet.client.RestTestClient
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RouteRepository
import ru.travelplanner.routes.domain.SavedRoute
import ru.travelplanner.trips.domain.TripRepository

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["geoapify.api-key=\${GEOAPIFY_API_KEY}"]
)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Tag("external")
class GeoapifyIntegrationTest {
    @Autowired
    private lateinit var client: RestTestClient

    @Autowired
    private lateinit var objectMapper: JsonMapper

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    private lateinit var tripRepository: TripRepository

    @Autowired
    private lateinit var routeRepository: RouteRepository

    private val points = listOf(
        RoutePoint(latitude = 55.7535908, longitude = 37.6215013),
        RoutePoint(latitude = 55.752523, longitude = 37.623086)
    )

    @BeforeEach
    fun clearDatabase() {
        jdbcTemplate.update("DELETE FROM trips")
    }

    @Test
    fun calculatesRealWalkingRouteWithoutSaving() {
        val response = client.post()
            .uri("/api/routes/calculate")
            .body(mapOf("points" to points))
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()

        val preview = objectMapper.readValue(
            requireNotNull(response.responseBody),
            CalculatedRoute::class.java
        )

        assertTrue(preview.distanceMeters > 0)
        assertTrue(preview.durationSeconds > 0)
        assertTrue(preview.paths.isNotEmpty())
        assertTrue(preview.paths.all { it.size >= 2 })

        val savedRoutesCount = requireNotNull(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM routes",
                Long::class.java
            )
        )

        assertEquals(0L, savedRoutesCount)
    }

    @Test
    fun calculatesSavesAndReadsRealRoute() {
        val trip = tripRepository.create("Moscow trip")

        val request = mapOf(
            "name" to "City walk",
            "points" to points
        )

        val response = client.post()
            .uri("/api/trips/${trip.id}/routes")
            .body(request)
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()

        val createdRoute = objectMapper.readValue(
            requireNotNull(response.responseBody),
            SavedRoute::class.java
        )

        assertEquals(trip.id, createdRoute.tripId)
        assertEquals(points, createdRoute.points)
        assertTrue(createdRoute.preview.distanceMeters > 0)
        assertTrue(createdRoute.preview.durationSeconds > 0)
        assertTrue(createdRoute.preview.paths.isNotEmpty())

        assertNotNull(
            routeRepository.findById(trip.id, createdRoute.id)
        )

        val readResponse = client.get()
            .uri("/api/trips/${trip.id}/routes/${createdRoute.id}")
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()

        val loadedRoute = objectMapper.readValue(
            requireNotNull(readResponse.responseBody),
            SavedRoute::class.java
        )

        assertEquals(createdRoute.id, loadedRoute.id)
        assertEquals(createdRoute.tripId, loadedRoute.tripId)
        assertEquals(createdRoute.name, loadedRoute.name)
        assertEquals(createdRoute.points, loadedRoute.points)
        assertEquals(createdRoute.preview, loadedRoute.preview)
    }
}
