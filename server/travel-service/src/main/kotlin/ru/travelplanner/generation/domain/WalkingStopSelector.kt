package ru.travelplanner.generation.domain

import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint
import kotlin.math.abs
import kotlin.math.max

object WalkingStopSelector {
    private const val WALKING_METERS_PER_SECOND = 1.1
    private const val STREET_DISTANCE_FACTOR = 1.25
    private const val MIN_STOP_DISTANCE_METERS = 30.0
    private const val MAX_LEG_METERS = 2500.0

    fun next(points: List<RoutePoint>, candidates: List<FoundLocation>, tried: Set<String>, remainingSeconds: Double): FoundLocation? {
        val wantedDistance = remainingSeconds * WALKING_METERS_PER_SECOND / STREET_DISTANCE_FACTOR
        return available(points, candidates, tried).minByOrNull {
            abs(RouteHelper.distanceBetween(points.last(), RoutePoint(it.latitude, it.longitude)) - wantedDistance)
        }
    }

    fun insertion(
        points: List<RoutePoint>,
        candidates: List<FoundLocation>,
        tried: Set<Pair<String, Int>>,
        addedSeconds: Double,
        finishAtLastStop: Boolean,
    ): Pair<FoundLocation, Int>? {
        val wantedDistance = addedSeconds * WALKING_METERS_PER_SECOND / STREET_DISTANCE_FACTOR
        val lastIndex = if (finishAtLastStop) points.lastIndex else points.size
        return available(points, candidates, emptySet()).flatMap { place ->
            val point = RoutePoint(place.latitude, place.longitude)
            (1..lastIndex).mapNotNull { index ->
                if (place.id to index in tried) return@mapNotNull null
                val before = points[index - 1]
                val after = points.getOrNull(index)
                val firstLeg = RouteHelper.distanceBetween(before, point)
                val secondLeg = after?.let { RouteHelper.distanceBetween(point, it) } ?: 0.0
                val longestLeg = max(firstLeg, secondLeg)
                if (longestLeg > MAX_LEG_METERS) return@mapNotNull null
                val oldLeg = after?.let { RouteHelper.distanceBetween(before, it) } ?: 0.0
                val detour = firstLeg + secondLeg - oldLeg
                val score = abs(detour - wantedDistance) + (longestLeg - oldLeg) * 0.5
                (place to index) to score
            }
        }.minByOrNull { it.second }?.first
    }

    private fun available(points: List<RoutePoint>, candidates: List<FoundLocation>, tried: Set<String>): List<FoundLocation> =
        candidates.filter { place ->
            place.id !in tried &&
                points.none {
                    RouteHelper.distanceBetween(it, RoutePoint(place.latitude, place.longitude)) < MIN_STOP_DISTANCE_METERS
                }
        }
}
