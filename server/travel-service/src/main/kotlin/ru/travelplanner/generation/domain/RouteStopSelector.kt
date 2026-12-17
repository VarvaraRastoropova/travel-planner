package ru.travelplanner.generation.domain

import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint

object RouteStopSelector {
    fun select(
        start: RoutePoint,
        requiredPlaces: List<FoundLocation>,
        groups: List<List<FoundLocation>>,
        limit: Int,
        visitCounts: List<Int> = groups.map { 1 },
    ): List<FoundLocation> {
        val selected = requiredPlaces.distinctBy { it.id }.toMutableList()
        var current = selected.lastOrNull()?.let { RoutePoint(it.latitude, it.longitude) } ?: start
        groups.zip(visitCounts).forEach { (group, visits) ->
            val matched = selected.count { stop -> group.any { samePlace(stop, it) } }
            repeat((visits - matched).coerceAtLeast(0)) {
                val nearby = group.filter { place ->
                    selected.none { samePlace(it, place) } &&
                        RouteHelper.distanceBetween(start, RoutePoint(place.latitude, place.longitude)) > 20
                }
                val next = nearby.minByOrNull { RouteHelper.distanceBetween(current, RoutePoint(it.latitude, it.longitude)) }
                    ?: throw NotFoundException(
                        "Error: Some requested types of places were not found nearby. Change the starting point or interests.",
                    )
                selected.add(next)
                current = RoutePoint(next.latitude, next.longitude)
            }
        }
        require(selected.size <= limit) { "Error: Required places and interests exceed the allowed number of stops or visit time." }
        return selected
    }

    private fun samePlace(first: FoundLocation, second: FoundLocation): Boolean = first.id == second.id ||
        first.latitude == second.latitude &&
        first.longitude == second.longitude ||
        first.name.equals(second.name, ignoreCase = true) &&
        first.address.equals(second.address, ignoreCase = true)
}
