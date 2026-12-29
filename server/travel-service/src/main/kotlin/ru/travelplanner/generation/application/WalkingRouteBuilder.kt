package ru.travelplanner.generation.application

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.domain.WalkingStopSelector
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteProvider
import kotlin.coroutines.coroutineContext

@Component
class WalkingRouteBuilder(private val routes: RouteProvider, @Value("\${generation.max-stops}") private val maxStops: Int) {
    suspend fun build(
        initialPoints: List<RoutePoint>,
        candidates: List<FoundLocation>,
        durationMinutes: Int,
        maxDistanceMeters: Double,
        finishAtLastStop: Boolean = false,
        spaceStops: Boolean = false,
        requireTargetDuration: Boolean = true,
    ): Pair<List<RoutePoint>, CalculatedRoute> {
        val targetSeconds = durationMinutes * 60.0
        var points = initialPoints.toList()
        var route = withContext(Dispatchers.IO) { routes.buildWalkingRoute(points) }
        if (route.distanceMeters > maxDistanceMeters || route.durationSeconds > targetSeconds) {
            throw NotFoundException(
                "Error: No route fits the requested time and distance. Increase your limits or change the starting point.",
            )
        }
        val tried = mutableSetOf<String>()
        val rejectedInsertions = mutableSetOf<Pair<String, Int>>()
        val desiredStops = (durationMinutes / MINUTES_PER_STOP).coerceIn(2, maxStops)
        val reachableSeconds = if (requireTargetDuration) {
            targetSeconds
        } else {
            minOf(
                targetSeconds,
                maxDistanceMeters / WALKING_METERS_PER_SECOND,
            )
        }
        val minimumSeconds = reachableSeconds * MIN_DURATION_RATIO
        var remainingSeconds = reachableSeconds * TARGET_DURATION_RATIO - route.durationSeconds
        var attempts = 0
        while (
            (route.durationSeconds < minimumSeconds || spaceStops && points.size - 1 < desiredStops) &&
            points.size < maxStops + 1 &&
            attempts < MAX_ROUTE_ATTEMPTS
        ) {
            coroutineContext.ensureActive()
            val (next, index) = if (spaceStops) {
                val remainingStops = (desiredStops - (points.size - 1)).coerceAtLeast(1)
                val addedSeconds = if (route.durationSeconds < minimumSeconds) remainingSeconds / remainingStops else 0.0
                WalkingStopSelector.insertion(points, candidates, rejectedInsertions, addedSeconds, finishAtLastStop) ?: break
            } else {
                val next = WalkingStopSelector.next(points, candidates, tried, remainingSeconds) ?: break
                next to points.size
            }
            attempts++
            val point = RoutePoint(next.latitude, next.longitude, next.name, next.address)
            val nextPoints = points.toMutableList().apply { add(index, point) }
            val nextRoute = try {
                withContext(Dispatchers.IO) { routes.buildWalkingRoute(nextPoints) }
            } catch (_: NotFoundException) {
                rejectedInsertions.add(next.id to index)
                tried.add(next.id)
                continue
            }
            val minimumNextSeconds = if (route.durationSeconds >= minimumSeconds) minimumSeconds else route.durationSeconds
            if (nextRoute.distanceMeters <= maxDistanceMeters && nextRoute.durationSeconds in minimumNextSeconds..targetSeconds) {
                points = nextPoints
                route = nextRoute
                remainingSeconds = reachableSeconds * TARGET_DURATION_RATIO - route.durationSeconds
                rejectedInsertions.clear()
            } else {
                rejectedInsertions.add(next.id to index)
                tried.add(next.id)
                remainingSeconds *= SHORTER_STEP_RATIO
            }
        }
        if (!requireTargetDuration || route.durationSeconds >= minimumSeconds) return points to route
        throw NotFoundException("Error: No walking route is close to the requested duration. Change the starting point, time or distance.")
    }

    private companion object {
        const val WALKING_METERS_PER_SECOND = 1.1
        const val MAX_ROUTE_ATTEMPTS = 18
        const val MINUTES_PER_STOP = 25
        const val MIN_DURATION_RATIO = 0.9
        const val TARGET_DURATION_RATIO = 0.95
        const val SHORTER_STEP_RATIO = 0.8
    }
}
