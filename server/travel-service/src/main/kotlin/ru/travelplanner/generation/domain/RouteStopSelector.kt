package ru.travelplanner.generation.domain

import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint

object RouteStopSelector {
    fun select(start: RoutePoint, requiredPlaces: List<FoundLocation>, groups: List<List<FoundLocation>>, limit: Int): SelectedStops {
        val selected = requiredPlaces.distinctBy { it.id }.toMutableList()
        var current = selected.lastOrNull()?.let { RoutePoint(it.latitude, it.longitude) } ?: start
        groups.forEach { group ->
            if (group.none { place -> selected.any { it.id == place.id } }) {
                val nearby = group.filter { RouteHelper.distanceBetween(start, RoutePoint(it.latitude, it.longitude)) > 20 }
                val next = nearby.minByOrNull { RouteHelper.distanceBetween(current, RoutePoint(it.latitude, it.longitude)) }
                    ?: throw NotFoundException(
                        "Error: Some requested types of places were not found nearby. Change the starting point or interests.",
                    )
                selected.add(next)
                current = RoutePoint(next.latitude, next.longitude)
            }
        }
        require(selected.size <= limit) { "Error: Required places and interests exceed the allowed number of stops or visit time." }
        val minimumCount = selected.size
        val remaining = groups.flatten().distinctBy { it.id }.filter { place ->
            selected.none { it.id == place.id } && RouteHelper.distanceBetween(start, RoutePoint(place.latitude, place.longitude)) > 20
        }.toMutableList()
        while (selected.size < limit && remaining.isNotEmpty()) {
            val next = requireNotNull(remaining.minByOrNull { RouteHelper.distanceBetween(current, RoutePoint(it.latitude, it.longitude)) })
            selected.add(next)
            remaining.remove(next)
            current = RoutePoint(next.latitude, next.longitude)
        }
        return SelectedStops(selected, minimumCount)
    }
}
