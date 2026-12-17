package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.context.WebApplicationContext
import ru.travelplanner.generation.application.GenerationService
import ru.travelplanner.generation.domain.GenerationRepository
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteRepository
import ru.travelplanner.routes.domain.SavedRoute
import ru.travelplanner.trips.domain.TripRepository
import ru.travelplanner.users.application.AuthService
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DatabaseIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: JsonMapper

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    private lateinit var tripRepository: TripRepository

    @Autowired
    private lateinit var routeRepository: RouteRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Autowired
    private lateinit var context: WebApplicationContext

    @Autowired
    private lateinit var authService: AuthService

    @Autowired
    private lateinit var generations: GenerationService

    @Autowired
    private lateinit var jobs: GenerationRepository
    private lateinit var ownerId: UUID

    @BeforeEach
    fun clearDatabase() {
        jdbcTemplate.update("DELETE FROM trips")
        jdbcTemplate.update("DELETE FROM users")
        ownerId = authService.register("owner@example.com", "password123").id
        val builder = MockMvcBuilders.webAppContextSetup(context)
        builder.apply<org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder>(springSecurity())
        builder.defaultRequest<org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder>(get("/").with(user(ownerId.toString())))
        mockMvc = builder.build()
    }

    @Test
    fun renamesRouteWithoutCallingRoutingAndRejectsStaleVersion() {
        val trip = tripRepository.create("Rename trip", ownerId)
        val points = listOf(RoutePoint(55.7535908, 37.6215013), RoutePoint(55.752523, 37.623086))
        val preview = CalculatedRoute(187.0, 170.0, listOf(points))
        val route = routeRepository.save(SavedRoute(UUID.randomUUID(), trip.id, "Original", points, preview, Instant.now()))
        mockMvc.perform(
            patch("/api/trips/${trip.id}/routes/${route.id}/name").with(user(ownerId.toString()))
                .contentType(MediaType.APPLICATION_JSON).content("""{"name":"Renamed","version":0}"""),
        )
            .andExpect(status().isOk).andExpect(jsonPath("$.name").value("Renamed")).andExpect(jsonPath("$.version").value(1))
        val saved = requireNotNull(routeRepository.findById(trip.id, route.id))
        assertEquals(points, saved.points)
        assertEquals(preview, saved.preview)
        mockMvc.perform(
            patch("/api/trips/${trip.id}/routes/${route.id}/name").with(user(ownerId.toString()))
                .contentType(MediaType.APPLICATION_JSON).content("""{"name":"Outdated","version":0}"""),
        )
            .andExpect(status().isConflict)
        mockMvc.perform(
            patch("/api/trips/${trip.id}/routes/${route.id}/name").with(user(UUID.randomUUID().toString()))
                .contentType(MediaType.APPLICATION_JSON).content("""{"name":"Other owner","version":1}"""),
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun createsAndReadsTripThroughApi() {
        val response = mockMvc.perform(
            post("/api/trips")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(mapOf("name" to "Moscow trip"))),
        )
            .andExpect(status().isCreated)
            .andReturn()

        val tripId = objectMapper.readTree(
            response.response.contentAsString,
        ).path("id").asString()

        mockMvc.perform(get("/api/trips/$tripId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Moscow trip"))

        assertEquals(
            "Moscow trip",
            tripRepository.findById(UUID.fromString(tripId), ownerId)?.name,
        )
    }

    @Test
    fun rejectsBlankTripNameThroughApi() {
        mockMvc.perform(
            post("/api/trips")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(mapOf("name" to "   "))),
        )
            .andExpect(status().isBadRequest)

        assertTrue(tripRepository.findAll(ownerId).isEmpty())
    }

    @Test
    fun rejectsOutdatedTripVersion() {
        val trip = tripRepository.create("Original name", ownerId)

        mockMvc.perform(
            put("/api/trips/${trip.id}")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf("name" to "Updated name", "version" to trip.version),
                    ),
                ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.version").value(1))

        mockMvc.perform(
            put("/api/trips/${trip.id}")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf("name" to "Outdated update", "version" to trip.version),
                    ),
                ),
        )
            .andExpect(status().isConflict)

        assertEquals("Updated name", tripRepository.findById(trip.id, ownerId)?.name)
        assertEquals(1L, tripRepository.findById(trip.id, ownerId)?.version)
    }

    @Test
    fun savesRouteAndReadsItOnlyWithinItsTrip() {
        val trip = tripRepository.create("First trip", ownerId)
        val otherTrip = tripRepository.create("Second trip", ownerId)
        val route = createSavedRoute(trip.id)

        assertEquals(route, routeRepository.findById(trip.id, route.id))

        mockMvc.perform(get("/api/trips/${trip.id}/routes/${route.id}"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("City walk"))
            .andExpect(jsonPath("$.preview.distanceMeters").value(187.0))

        mockMvc.perform(get("/api/trips/${otherTrip.id}/routes/${route.id}"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun deletingTripAlsoDeletesItsRoutes() {
        val trip = tripRepository.create("Trip to delete", ownerId)
        createSavedRoute(trip.id)

        mockMvc.perform(delete("/api/trips/${trip.id}"))
            .andExpect(status().isNoContent)

        assertNull(tripRepository.findById(trip.id, ownerId))
        assertTrue(routeRepository.findAll(trip.id).isEmpty())
    }

    @Test
    fun rollsBackDatabaseChangesWhenTransactionFails() {
        var tripId: UUID? = null
        val transaction = TransactionTemplate(transactionManager)

        assertThrows(IllegalStateException::class.java) {
            transaction.executeWithoutResult {
                tripId = tripRepository.create("Temporary trip", ownerId).id
                throw IllegalStateException("Error: Test transaction failed.")
            }
        }

        assertNull(tripRepository.findById(requireNotNull(tripId), ownerId))
    }

    @Test
    fun rejectsRouteWithOnePoint() {
        val request = mapOf(
            "points" to listOf(
                RoutePoint(latitude = 55.7535908, longitude = 37.6215013),
            ),
        )

        mockMvc.perform(
            post("/api/routes/calculate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)),
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun rejectsInvalidRouteLatitude() {
        val request = mapOf(
            "points" to listOf(
                RoutePoint(latitude = 100.0, longitude = 37.6215013),
                RoutePoint(latitude = 55.752523, longitude = 37.623086),
            ),
        )

        mockMvc.perform(
            post("/api/routes/calculate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)),
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun rejectsBlankRouteName() {
        val trip = tripRepository.create("Moscow trip", ownerId)

        val request = mapOf(
            "name" to "   ",
            "points" to listOf(
                RoutePoint(latitude = 55.7535908, longitude = 37.6215013),
                RoutePoint(latitude = 55.752523, longitude = 37.623086),
            ),
        )

        mockMvc.perform(
            post("/api/trips/${trip.id}/routes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)),
        )
            .andExpect(status().isBadRequest)

        assertTrue(routeRepository.findAll(trip.id).isEmpty())
    }

    @Test
    fun rejectsRouteForMissingTrip() {
        val tripId = UUID.randomUUID()

        val request = mapOf(
            "name" to "City walk",
            "points" to listOf(
                RoutePoint(latitude = 55.7535908, longitude = 37.6215013),
                RoutePoint(latitude = 55.752523, longitude = 37.623086),
            ),
        )

        mockMvc.perform(
            post("/api/trips/$tripId/routes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)),
        )
            .andExpect(status().isNotFound)

        assertTrue(routeRepository.findAll(tripId).isEmpty())
    }

    @Test
    fun hidesTripsAndRoutesFromAnotherUser() {
        val other = authService.register("other@example.com", "password123")
        val trip = tripRepository.create("Private trip", ownerId)
        val route = createSavedRoute(trip.id)
        mockMvc.perform(get("/api/trips/${trip.id}").with(user(other.id.toString()))).andExpect(status().isNotFound)
        mockMvc.perform(get("/api/trips/${trip.id}/routes/${route.id}").with(user(other.id.toString()))).andExpect(status().isNotFound)
        mockMvc.perform(delete("/api/trips/${trip.id}").with(user(other.id.toString()))).andExpect(status().isNotFound)
        assertEquals(1, tripRepository.findAll(ownerId).size)
    }

    @Test
    fun generationCannotBeClaimedOrCompletedTwice() {
        val trip = tripRepository.create("Generation trip", ownerId)
        val job = generations.create(trip.id, ownerId, "Walk", "Walk in Moscow", null, null)
        assertEquals("PENDING", jobs.findById(job.id)?.status)
        val claimed = requireNotNull(jobs.claim(job.id))
        assertNull(jobs.claim(job.id))
        val route = createSavedRoute(trip.id)
        jobs.complete(claimed, route)
        jobs.complete(claimed, route)
        assertEquals("COMPLETED", jobs.findById(job.id)?.status)
        assertEquals(1, routeRepository.findAll(trip.id).size)
    }

    @Test
    fun recordsGenerationFailureAndProtectsItsOwner() {
        val trip = tripRepository.create("Generation trip", ownerId)
        val job = generations.create(trip.id, ownerId, "Walk", "Walk in Moscow", null, null)
        jobs.claim(job.id)
        jobs.fail(job.id, "Error: Service is unavailable.")
        assertEquals("FAILED", generations.get(job.id, ownerId).status)
        assertEquals("Error: Service is unavailable.", generations.get(job.id, ownerId).error)
        assertThrows(ru.travelplanner.errors.NotFoundException::class.java) { generations.get(job.id, UUID.randomUUID()) }
    }

    @Test
    fun rejectsOutdatedRouteUpdateWithoutChangingStoredData() {
        val trip = tripRepository.create("Route trip", ownerId)
        val route = createSavedRoute(trip.id)
        routeRepository.update(route.copy(name = "Updated route"), 0)
        assertThrows(ru.travelplanner.errors.ConflictException::class.java) { routeRepository.update(route.copy(name = "Outdated"), 0) }
        assertEquals("Updated route", routeRepository.findById(trip.id, route.id)?.name)
        assertEquals(1L, routeRepository.findById(trip.id, route.id)?.version)
    }

    @Test
    fun onlyOneConcurrentTripUpdateSucceeds() {
        val trip = tripRepository.create("Concurrent trip", ownerId)
        val start = java.util.concurrent.CountDownLatch(1)
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val updates = (1..2).map { number ->
                executor.submit<Boolean> {
                    start.await()
                    try {
                        tripRepository.rename(trip.id, "Update $number", trip.version, ownerId)
                        true
                    } catch (_: ru.travelplanner.errors.ConflictException) {
                        false
                    }
                }
            }
            start.countDown()
            assertEquals(1, updates.count { it.get(10, java.util.concurrent.TimeUnit.SECONDS) })
            assertEquals(1L, tripRepository.findById(trip.id, ownerId)?.version)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun preservesHttpStatusForMissingRequestParameter() {
        mockMvc.perform(get("/api/locations/cities")).andExpect(status().isBadRequest)
    }

    @Test
    fun recoversExpiredGenerationLease() {
        val trip = tripRepository.create("Recovery trip", ownerId)
        val job = generations.create(trip.id, ownerId, "Walk", "Walk in Moscow", null, null)
        jobs.claim(job.id)
        jobs.markPublished(job.id)
        jdbcTemplate.update("UPDATE generation_jobs SET updated_at = CURRENT_TIMESTAMP - INTERVAL '20 minutes' WHERE id = ?", job.id)
        jobs.recoverExpired(600)
        assertEquals("PENDING", jobs.findById(job.id)?.status)
        assertTrue(jobs.pending().contains(job.id))
        assertEquals("PROCESSING", jobs.claim(job.id)?.status)
    }

    private fun createSavedRoute(tripId: UUID): SavedRoute {
        val points = listOf(
            RoutePoint(latitude = 55.7535908, longitude = 37.6215013),
            RoutePoint(latitude = 55.752523, longitude = 37.623086),
        )

        val route = SavedRoute(
            id = UUID.randomUUID(),
            tripId = tripId,
            name = "City walk",
            points = points,
            preview = CalculatedRoute(
                distanceMeters = 187.0,
                durationSeconds = 169.476,
                paths = listOf(points),
            ),
            createdAt = Instant.parse("2026-01-01T10:00:00Z"),
        )

        return routeRepository.save(route)
    }
}
