package ru.travelplanner

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.application.WalkingRouteBuilder
import ru.travelplanner.generation.domain.RouteStopSelector
import ru.travelplanner.locations.infrastructure.GrpcLocationProvider
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.infrastructure.GrpcRouteProvider

@Tag("external")
class WalkingRouteIntegrationTest {
    @Test
    fun buildsWalkingRoutesCloseToRequestedDuration() = runBlocking {
        val locations = GrpcLocationProvider("localhost:9091", 75)
        val routes = GrpcRouteProvider("localhost:9091", 75)
        try {
            val city = locations.findCities("Санкт-Петербург").single()
            val start = RoutePoint(city.latitude, city.longitude, city.name, city.address)
            val groups = listOf(
                locations.findNearby(start.latitude, start.longitude, 5000, mapOf("tourism" to "attraction"), null),
                locations.findNearby(start.latitude, start.longitude, 5000, mapOf("leisure" to "park"), null),
            )
            val selected = RouteStopSelector.select(start, emptyList(), groups, 6)
            val initial = listOf(start) + selected.map { RoutePoint(it.latitude, it.longitude, it.name, it.address) }
            for (minutes in listOf(30, 20)) {
                val (points, route) = WalkingRouteBuilder(routes, 6).build(initial, groups.flatten(), minutes, 5000.0)
                assertTrue(route.durationSeconds in minutes * 54.0..minutes * 60.0, "Target: $minutes, actual: ${route.durationSeconds}")
                assertTrue(route.distanceMeters <= 5000.0)
                assertTrue(points.size in 3..7)
            }
        } finally {
            locations.close()
            routes.close()
        }
    }

    @Test
    fun rejectsAShortRouteWhenThereAreNoPlacesToExtendIt() {
        val routes = GrpcRouteProvider("localhost:9091", 75)
        try {
            assertThrows(NotFoundException::class.java) {
                runBlocking {
                    WalkingRouteBuilder(routes, 6).build(
                        listOf(RoutePoint(59.938732, 30.316229), RoutePoint(59.9391464, 30.3157574)),
                        emptyList(),
                        30,
                        5000.0,
                    )
                }
            }
        } finally {
            routes.close()
        }
    }
}
