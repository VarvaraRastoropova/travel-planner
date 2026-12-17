package ru.travelplanner.routes.application

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import ru.travelplanner.errors.ConflictException
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteProvider
import ru.travelplanner.routes.domain.RouteRepository
import ru.travelplanner.routes.domain.SavedRoute
import ru.travelplanner.trips.domain.TripRepository
import java.time.Instant
import java.util.UUID

@Service
class RouteService(
    private val routeProvider: RouteProvider,
    private val routeRepository: RouteRepository,
    private val tripRepository: TripRepository,
) {
    private val logger = LoggerFactory.getLogger(RouteService::class.java)

    fun calculate(points: List<RoutePoint>): CalculatedRoute {
        require(points.size in 2..30) {
            "Error: Route must contain between 2 and 30 points."
        }

        points.forEach { point -> RouteHelper.validateCoordinates(point.latitude, point.longitude) }

        return routeProvider.buildWalkingRoute(points)
    }

    fun create(tripId: UUID, name: String, points: List<RoutePoint>, userId: UUID): SavedRoute {
        val preparedName = name.trim()

        require(preparedName.length in 1..120) {
            "Error: Route name must contain between 1 and 120 characters."
        }

        checkTripExists(tripId, userId)

        val calculatedRoute = calculate(points)

        val route = SavedRoute(
            id = UUID.randomUUID(),
            tripId = tripId,
            name = preparedName,
            points = points,
            preview = calculatedRoute,
            createdAt = Instant.now(),
        )

        val savedRoute = routeRepository.save(route)

        logger.info(
            "Route saved: routeId={}, tripId={}, points={}, distanceMeters={}",
            savedRoute.id,
            savedRoute.tripId,
            savedRoute.points.size,
            savedRoute.preview.distanceMeters,
        )

        return savedRoute
    }

    fun findAll(tripId: UUID, userId: UUID): List<SavedRoute> {
        checkTripExists(tripId, userId)
        return routeRepository.findAll(tripId)
    }

    fun get(tripId: UUID, routeId: UUID, userId: UUID): SavedRoute {
        checkTripExists(tripId, userId)
        return routeRepository.findById(tripId, routeId) ?: throw NotFoundException("Error: Route not found.")
    }

    fun update(tripId: UUID, routeId: UUID, name: String, points: List<RoutePoint>, version: Long, userId: UUID): SavedRoute {
        require(name.trim().length in 1..120) { "Error: Route name must contain between 1 and 120 characters." }
        require(version >= 0) { "Error: Route version must not be negative." }
        val existing = get(tripId, routeId, userId)
        if (existing.version != version) {
            throw ConflictException("Error: Route has already been modified. Please reload it.")
        }
        val calculated = calculate(points)
        return routeRepository.update(existing.copy(name = name.trim(), points = points, preview = calculated), version)
    }

    fun rename(tripId: UUID, routeId: UUID, name: String, version: Long, userId: UUID): SavedRoute {
        require(name.trim().length in 1..120) { "Error: Route name must contain between 1 and 120 characters." }
        require(version >= 0) { "Error: Route version must not be negative." }
        val existing = get(tripId, routeId, userId)
        return routeRepository.update(existing.copy(name = name.trim()), version)
    }

    fun delete(tripId: UUID, routeId: UUID, userId: UUID) {
        checkTripExists(tripId, userId)
        routeRepository.delete(tripId, routeId)
    }

    private fun checkTripExists(tripId: UUID, userId: UUID) {
        if (tripRepository.findById(tripId, userId) == null) {
            throw NotFoundException("Error: Trip not found.")
        }
    }
}
