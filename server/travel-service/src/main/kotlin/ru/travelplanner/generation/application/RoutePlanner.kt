package ru.travelplanner.generation.application

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.domain.GenerationJob
import ru.travelplanner.generation.domain.RequiredPlaceResolver
import ru.travelplanner.generation.domain.RouteStopSelector
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.recommendations.application.RecommendationService
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteProvider
import kotlin.coroutines.coroutineContext

@Service
class RoutePlanner(
    private val recommendations: RecommendationService,
    private val locations: LocationProvider,
    private val routes: RouteProvider,
    @Value("\${generation.max-stops}") private val maxStops: Int,
    @Value("\${generation.visit-minutes}") private val visitMinutes: Int,
) {
    suspend fun plan(job: GenerationJob): Pair<List<RoutePoint>, CalculatedRoute> {
        val context = withContext(Dispatchers.IO) { recommendations.prepare(job.text, job.latitude, job.longitude) }
        require(context.cityCandidates.size == 1) { "Error: City is ambiguous. Specify its full name." }
        val city = context.cityCandidates.single()
        val preferences = context.preferences
        require(preferences.categories.isNotEmpty() || preferences.requiredPlaces.isNotEmpty()) {
            "Error: No supported place categories match your interests. Please clarify your wishes."
        }
        val start = if (!preferences.locationQuery.isNullOrBlank()) {
            if (context.placeCandidates.isEmpty()) throw NotFoundException("Error: Requested starting place was not found.")
            val unique = context.placeCandidates.distinctBy { it.name to it.address }
            require(unique.size == 1) { "Error: Starting place is ambiguous. Please specify its address." }
            RoutePoint(unique.single().latitude, unique.single().longitude, unique.single().name, unique.single().address)
        } else if (job.latitude != null && job.longitude != null && preferences.city.isNullOrBlank()) {
            RoutePoint(job.latitude, job.longitude)
        } else {
            RoutePoint(city.latitude, city.longitude)
        }
        val requiredPlaces = coroutineScope {
            preferences.requiredPlaces.map { query ->
                async(Dispatchers.IO) {
                    val candidates = locations.findPlaces(query, city)
                    RequiredPlaceResolver.resolve(query, candidates, start, preferences.maxDistanceKm * 1000)
                }
            }.awaitAll()
        }.distinctBy { it.id }
        val radius = (preferences.maxDistanceKm * 1000).toInt().coerceIn(100, 10000)
        val groups = coroutineScope {
            preferences.categories.distinct().map { category ->
                async(Dispatchers.IO) {
                    locations.findNearby(start.latitude, start.longitude, radius, listOf(category))
                }
            }.awaitAll()
        }
        val count = maxStops.coerceAtMost((preferences.durationMinutes / visitMinutes).coerceAtLeast(1))
        val selected = RouteStopSelector.select(start, requiredPlaces, groups, count)
        val points = mutableListOf(start)
        points.addAll(selected.places.map { RoutePoint(it.latitude, it.longitude, it.name, it.address) })
        val minimumStops = selected.minimumCount
        require(points.size >= 2) { "Error: At least one destination is required to build a walking route." }
        while (points.size >= minimumStops + 1) {
            coroutineContext.ensureActive()
            val route = withContext(Dispatchers.IO) { routes.buildWalkingRoute(points.toList()) }
            val totalSeconds = route.durationSeconds + (points.size - 1) * visitMinutes * 60
            if (route.distanceMeters <= preferences.maxDistanceKm * 1000 && totalSeconds <= preferences.durationMinutes * 60) {
                return points.toList() to route
            }
            points.removeLast()
        }
        throw NotFoundException("Error: No route fits the requested time and distance. Increase your limits or change the starting point.")
    }
}
