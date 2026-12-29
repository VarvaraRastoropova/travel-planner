package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.client.RestTestClient
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.domain.RequiredPlaceResolver
import ru.travelplanner.generation.domain.RouteStopSelector
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.routes.application.RouteService
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteRepository
import ru.travelplanner.routes.domain.SavedRoute
import ru.travelplanner.trips.domain.TripRepository
import tools.jackson.databind.json.JsonMapper

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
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
        RoutePoint(latitude = 55.752523, longitude = 37.623086),
    )

    @Autowired
    private lateinit var authService: ru.travelplanner.users.application.AuthService
    private lateinit var ownerId: java.util.UUID
    private lateinit var token: String

    @Autowired
    private lateinit var locationProvider: LocationProvider

    @Autowired
    private lateinit var routeService: RouteService

    @BeforeEach
    fun clearDatabase() {
        jdbcTemplate.update("DELETE FROM trips")
        jdbcTemplate.update("DELETE FROM users")
        ownerId = authService.register("geo@example.com", "password123").id
        token = authService.login("geo@example.com", "password123").first
    }

    @Test
    fun findsHookahLoungesByTypeWithoutANameFilter() {
        val places = locationProvider.findNearby(59.9387, 30.3162, 5000, mapOf("amenity" to "hookah_lounge"))
        assertTrue(places.isNotEmpty())
        assertTrue(places.all { it.id.startsWith("osm:") && it.name.isNotBlank() })
        assertTrue(places.any { !it.name.contains("кальян", ignoreCase = true) })
    }

    @Test
    fun savesWalkingRouteWithOnlyResolvedRequiredPlace() {
        val start = RoutePoint(55.7535908, 37.6215013)
        val city = locationProvider.findCities("Москва").single()
        val candidates = locationProvider.findPlaces("мавзолей", city)
        val place = RequiredPlaceResolver.resolve("мавзолей", candidates, start, 1000.0)
        val selected = RouteStopSelector.select(start, listOf(place), emptyList(), 6)
        val routePoints = listOf(start) + selected.map { RoutePoint(it.latitude, it.longitude, it.name, it.address) }
        val trip = tripRepository.create("Required place trip", ownerId)
        val route = routeService.create(trip.id, "Mausoleum route", routePoints, ownerId)
        assertEquals(2, route.points.size)
        assertEquals(place.name, route.points[1].name)
        assertTrue(place.name.contains("mausoleum", ignoreCase = true) || place.name.contains("мавзолей", ignoreCase = true))
        assertTrue(route.preview.distanceMeters in 1.0..1000.0)
        val saved = requireNotNull(routeRepository.findById(trip.id, route.id))
        assertEquals(route.points, saved.points)
        assertEquals(route.preview, saved.preview)
    }

    @Test
    fun rejectsRealRequiredPlaceBeyondRequestedDistance() {
        val city = locationProvider.findCities("Москва").single()
        val candidates = locationProvider.findPlaces("мавзолей", city)
        val error = assertThrows(NotFoundException::class.java) {
            RequiredPlaceResolver.resolve("мавзолей", candidates, RoutePoint(55.7535908, 37.6215013), 100.0)
        }
        assertTrue(error.message.orEmpty().contains("outside the requested walking distance"))
    }

    @Test
    fun doesNotReturnCityAsAnUnknownLandmark() {
        val city = locationProvider.findCities("Москва").single()
        assertTrue(locationProvider.findPlaces("zzzzrequiredplace987654321", city).isEmpty())
    }

    @Test
    fun calculatesRealWalkingRouteWithoutSaving() {
        val response = client.post()
            .uri("/api/routes/calculate")
            .header("Authorization", "Bearer $token")
            .body(mapOf("points" to points))
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()

        val preview = objectMapper.readValue(
            requireNotNull(response.responseBody),
            CalculatedRoute::class.java,
        )

        assertTrue(preview.distanceMeters > 0)
        assertTrue(preview.durationSeconds > 0)
        assertTrue(preview.paths.isNotEmpty())
        assertTrue(preview.paths.all { it.size >= 2 })

        val savedRoutesCount = requireNotNull(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM routes",
                Long::class.java,
            ),
        )

        assertEquals(0L, savedRoutesCount)
    }

    @Test
    fun calculatesSavesAndReadsRealRoute() {
        val trip = tripRepository.create("Moscow trip", ownerId)

        val request = mapOf(
            "name" to "City walk",
            "points" to points,
        )

        val response = client.post()
            .uri("/api/trips/${trip.id}/routes")
            .header("Authorization", "Bearer $token")
            .body(request)
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()

        val createdRoute = objectMapper.readValue(
            requireNotNull(response.responseBody),
            SavedRoute::class.java,
        )

        assertEquals(trip.id, createdRoute.tripId)
        assertEquals(points, createdRoute.points)
        assertTrue(createdRoute.preview.distanceMeters > 0)
        assertTrue(createdRoute.preview.durationSeconds > 0)
        assertTrue(createdRoute.preview.paths.isNotEmpty())

        assertNotNull(
            routeRepository.findById(trip.id, createdRoute.id),
        )

        val readResponse = client.get()
            .uri("/api/trips/${trip.id}/routes/${createdRoute.id}")
            .header("Authorization", "Bearer $token")
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()

        val loadedRoute = objectMapper.readValue(
            requireNotNull(readResponse.responseBody),
            SavedRoute::class.java,
        )

        assertEquals(createdRoute.id, loadedRoute.id)
        assertEquals(createdRoute.tripId, loadedRoute.tripId)
        assertEquals(createdRoute.name, loadedRoute.name)
        assertEquals(createdRoute.points, loadedRoute.points)
        assertEquals(createdRoute.preview, loadedRoute.preview)
    }

    @Test
    fun findsNamedBookshopsAndPyshkiVenues() {
        val books = locationProvider.findNearby(59.9387, 30.3162, 5000, mapOf("shop" to "books"))
        val pyshki = locationProvider.findNearby(59.9387, 30.3162, 5000, mapOf("amenity" to "fast_food"), "Пышеч")
        assertTrue(books.isNotEmpty())
        assertTrue(books.all { it.name.isNotBlank() && it.name != "Saint Petersburg" && it.name != "Санкт-Петербург" })
        assertTrue(pyshki.isNotEmpty())
        assertTrue(pyshki.all { it.name.contains("пышеч", ignoreCase = true) })
        val stops = RouteStopSelector.select(RoutePoint(59.9387, 30.3162), emptyList(), listOf(pyshki, books), 6)
        assertEquals(2, stops.size)
        assertTrue(stops.any { place -> pyshki.any { it.id == place.id } })
        assertTrue(stops.any { place -> books.any { it.id == place.id } })
    }

    @Test
    fun resolvesPiterAndNamesCoordinates() {
        val cities = locationProvider.findCities("Питер")
        assertEquals(1, cities.size)
        assertTrue(cities.single().latitude in 59.0..61.0)
        val place = locationProvider.describePoint(59.9387, 30.3162)
        assertTrue(place.name.isNotBlank())
        assertTrue(place.address.isNotBlank())
    }
}
