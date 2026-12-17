package ru.travelplanner.generation.application

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.domain.GenerationJob
import ru.travelplanner.generation.domain.RequiredPlaceResolver
import ru.travelplanner.generation.domain.RouteStopSelector
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.locations.domain.LocationSelection
import ru.travelplanner.locations.domain.PlaceSearchRules
import ru.travelplanner.recommendations.application.RecommendationService
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.PlaceSearch
import ru.travelplanner.routes.domain.Preferences
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteProvider
import kotlin.math.cos

@Service
class RoutePlanner(
    private val recommendations: RecommendationService,
    private val locations: LocationProvider,
    private val routes: RouteProvider,
    private val walkingRoutes: WalkingRouteBuilder,
    private val foodVenues: WebFoodVenues,
    private val areaWalk: AreaWalk,
    @Value("\${generation.max-stops}") private val maxStops: Int,
) {
    private val logger = LoggerFactory.getLogger(RoutePlanner::class.java)

    suspend fun plan(job: GenerationJob): Pair<List<RoutePoint>, CalculatedRoute> {
        val context = withContext(Dispatchers.IO) { recommendations.prepare(job.text, job.latitude, job.longitude) }
        require(context.cityCandidates.size == 1) { "Error: City is ambiguous. Specify its full name." }
        val city = context.cityCandidates.single()
        val preferences = context.preferences
        logger.info("Route search filters: jobId={}, filters={}", job.id, preferences.searches.map { it.tags })
        require(
            preferences.searches.isNotEmpty() || preferences.requiredPlaces.isNotEmpty() || preferences.walkArea != null,
        ) {
            "Error: No place searches match your interests. Please clarify your wishes."
        }
        val radius = (preferences.maxDistanceKm * 1000).toInt().coerceIn(100, 10000)
        val isDirect = preferences.walkArea == null &&
            !preferences.timedWalk &&
            !preferences.walkingOnly &&
            preferences.requiredPlaces.isEmpty() &&
            !preferences.returnToStart &&
            preferences.searches.distinct().singleOrNull()?.visits == 1
        val reference = LocationSelection.reference(city, job.latitude, job.longitude)
        val gpsStart = if (job.latitude != null && job.longitude != null) {
            RoutePoint(job.latitude, job.longitude).takeIf {
                preferences.city.isNullOrBlank() ||
                    isDirect &&
                    it.latitude == reference.latitude &&
                    it.longitude == reference.longitude
            }
        } else {
            null
        }
        val startingSearch = preferences.startingSearch
        val areaPoints = withContext(Dispatchers.IO) {
            areaWalk.points(preferences.walkArea, city, preferences.locationQuery, context.placeCandidates, radius)
        }
        val start = if (areaPoints.isNotEmpty()) {
            areaPoints.first()
        } else if (startingSearch != null) {
            val candidates = withContext(Dispatchers.IO) {
                val searchRadius = PlaceSearchRules.nearbyRadiusLimit(startingSearch.tags).takeIf { it > 10_000 } ?: radius
                locations.findNearby(reference.latitude, reference.longitude, searchRadius, startingSearch.tags, startingSearch.name)
            }
            val place = LocationSelection.nearest(candidates, reference)
                ?: throw NotFoundException("Error: No places found for '${startingSearch.label}' near the starting point.")
            RoutePoint(place.latitude, place.longitude, place.name, place.address)
        } else if (!preferences.locationQuery.isNullOrBlank()) {
            val place = LocationSelection.nearest(context.placeCandidates, reference)
                ?: throw NotFoundException("Error: Requested starting place was not found.")
            RoutePoint(place.latitude, place.longitude, place.name, place.address)
        } else if (gpsStart != null) {
            val place = withContext(Dispatchers.IO) { locations.describePoint(gpsStart.latitude, gpsStart.longitude) }
            gpsStart.copy(name = place.name, address = place.address)
        } else {
            RoutePoint(city.latitude, city.longitude, city.name, city.address)
        }
        val requiredPlaces = coroutineScope {
            preferences.requiredPlaces.map { query ->
                async(Dispatchers.IO) {
                    val candidates = locations.findPlaces(query, city)
                    val limit = if (preferences.distanceSpecified) preferences.maxDistanceKm * 1000 else Double.POSITIVE_INFINITY
                    RequiredPlaceResolver.resolve(query, candidates, start, limit)
                }
            }.awaitAll()
        }.distinctBy { it.id }
        val searches = preferences.searches.distinct().filterNot { search ->
            preferences.walkArea == "park" && search.tags["leisure"] == "park" && search.name == null
        }
        val searchStart = requiredPlaces.lastOrNull()?.let { RoutePoint(it.latitude, it.longitude) } ?: areaPoints.lastOrNull() ?: start
        val groups = coroutineScope {
            searches.map { search ->
                async(Dispatchers.IO) {
                    val published = if ("cuisine" in search.tags) {
                        foodVenues.find(city, search.foodNameHint ?: search.label, searchStart, radius)
                    } else {
                        emptyList()
                    }
                    val limit = PlaceSearchRules.nearbyRadiusLimit(search.tags)
                    val searchRadius = if (limit > 10_000 || search.name != null && !preferences.distanceSpecified) limit else radius
                    val places = published.ifEmpty { findStops(searchStart, searchRadius, search) }
                    if (places.isEmpty()) throw NotFoundException("Error: No places found for '${search.label}' near the starting point.")
                    places
                }
            }.awaitAll()
        }
        if (isDirect) return fastestDirectRoute(start, groups.single(), preferences)

        val selected = RouteStopSelector.select(start, requiredPlaces, groups, maxStops, searches.map { it.visits })
        val points = areaPoints.ifEmpty { listOf(start) }.toMutableList()
        if (preferences.walkArea == "center" && selected.isEmpty()) points.add(start)
        points.addAll(selected.map { RoutePoint(it.latitude, it.longitude, it.name, it.address) })
        require(points.size >= 2) { "Error: At least one destination is required to build a walking route." }
        if (preferences.returnToStart && points.last() != start) points.add(start)
        if (preferences.timedWalk && preferences.walkArea != "park") {
            val sightseeingGroups = searches.zip(groups).filter { (search, _) ->
                search.name == null && (search.tags["tourism"] == "attraction" || search.tags["leisure"] == "park")
            }.flatMap { (_, places) -> places }
            val candidates = if (preferences.durationMinutes >= 90) {
                sightseeingGroups + findOutlyingSights(start, preferences.durationMinutes, radius)
            } else {
                sightseeingGroups
            }
            return walkingRoutes.build(
                points,
                candidates,
                preferences.durationMinutes,
                preferences.maxDistanceKm * 1000,
                finishAtLastStop = preferences.returnToStart || !preferences.walkingOnly,
                spaceStops = true,
                requireTargetDuration = !preferences.distanceSpecified,
            )
        }
        if (preferences.walkArea == null &&
            preferences.walkingOnly &&
            preferences.requiredPlaces.isEmpty() &&
            (preferences.durationSpecified || searches.any { it.tags["tourism"] == "attraction" || it.tags["leisure"] == "park" })
        ) {
            return walkingRoutes.build(
                points,
                groups.flatten(),
                preferences.durationMinutes,
                preferences.maxDistanceKm * 1000,
                finishAtLastStop = preferences.returnToStart,
                spaceStops = preferences.returnToStart,
                requireTargetDuration = !preferences.distanceSpecified || !preferences.durationSpecified,
            )
        }
        val route = withContext(Dispatchers.IO) { routes.buildWalkingRoute(points.toList()) }
        validateLimits(route, preferences)
        return points to route
    }

    private suspend fun fastestDirectRoute(
        start: RoutePoint,
        candidates: List<FoundLocation>,
        preferences: Preferences,
    ): Pair<List<RoutePoint>, CalculatedRoute> = coroutineScope {
        val options = candidates.map { RoutePoint(it.latitude, it.longitude, it.name, it.address) }
            .distinctBy { it.latitude to it.longitude }
            .filter { it.latitude != start.latitude || it.longitude != start.longitude }
            .sortedBy { RouteHelper.distanceBetween(start, it) }
            .take(DIRECT_ROUTE_CANDIDATES)
            .map { destination ->
                async(Dispatchers.IO) {
                    val points = listOf(start, destination)
                    try {
                        Result.success(points to routes.buildWalkingRoute(points))
                    } catch (error: NotFoundException) {
                        Result.failure(error)
                    } catch (error: ExternalServiceException) {
                        Result.failure(error)
                    }
                }
            }.awaitAll()
        val calculated = options.mapNotNull { it.getOrNull() }
        val fastestFirst = calculated.sortedBy { it.second.durationSeconds }
        val best = fastestFirst.firstOrNull { (_, route) ->
            (!preferences.distanceSpecified || route.distanceMeters <= preferences.maxDistanceKm * 1000) &&
                (!preferences.durationSpecified || route.durationSeconds <= preferences.durationMinutes * 60)
        } ?: fastestFirst.firstOrNull() ?: throw options.firstNotNullOfOrNull { it.exceptionOrNull() }
            ?: NotFoundException("Error: Walking route was not found.")
        validateLimits(best.second, preferences)
        best
    }

    private fun validateLimits(route: CalculatedRoute, preferences: Preferences) {
        if (preferences.distanceSpecified && route.distanceMeters > preferences.maxDistanceKm * 1000) {
            throw NotFoundException("Error: The route exceeds the specified distance limit.")
        }
        if (preferences.durationSpecified && route.durationSeconds > preferences.durationMinutes * 60) {
            throw NotFoundException("Error: The route exceeds the specified walking time.")
        }
    }

    private fun findStops(start: RoutePoint, radius: Int, search: PlaceSearch): List<FoundLocation> {
        val hint = search.foodNameHint
        if (hint != null && search.tags["cuisine"] == "regional") {
            val specialties = findSpecialties(start, radius, hint)
            if (specialties.isNotEmpty()) return specialties
        }
        val places = locations.findNearby(start.latitude, start.longitude, radius, search.tags, search.name)
        val name = search.name
        if (search.tags["shop"] == "mall" && name != null && mallPrefix.containsMatchIn(search.label)) {
            val matchingMalls = places.filter { place ->
                mallPrefix.containsMatchIn(place.name) &&
                    place.name.replaceFirst(mallPrefix, "").trim(' ', '«', '»', '"').equals(name, ignoreCase = true)
            }
            if (matchingMalls.isNotEmpty()) return matchingMalls
        }
        return if (places.isEmpty() && hint != null && search.tags["cuisine"] != "regional") {
            findSpecialties(start, radius, hint)
        } else {
            places
        }
    }

    private fun findSpecialties(start: RoutePoint, radius: Int, hint: String): List<FoundLocation> {
        val cafes = locations.findNearby(start.latitude, start.longitude, radius, mapOf("amenity" to "cafe"), hint)
        return cafes.ifEmpty {
            locations.findNearby(start.latitude, start.longitude, radius, mapOf("shop" to "bakery"), hint)
        }
    }

    private suspend fun findOutlyingSights(start: RoutePoint, durationMinutes: Int, radius: Int): List<FoundLocation> = coroutineScope {
        val offsetMeters = (durationMinutes * 60 * 1.1 / 3).coerceAtMost(radius / 2.0)
        val latitudeOffset = offsetMeters / 111_000
        val longitudeOffset = latitudeOffset / cos(Math.toRadians(start.latitude)).coerceAtLeast(0.1)
        listOf(
            start.latitude + latitudeOffset to start.longitude,
            start.latitude - latitudeOffset to start.longitude,
            start.latitude to start.longitude + longitudeOffset,
            start.latitude to start.longitude - longitudeOffset,
        ).filter { (latitude, longitude) -> latitude in -90.0..90.0 && longitude in -180.0..180.0 }
            .map { (latitude, longitude) ->
                async(Dispatchers.IO) {
                    try {
                        locations.findNearby(latitude, longitude, radius / 2, mapOf("tourism" to "attraction"), null)
                    } catch (_: ExternalServiceException) {
                        emptyList()
                    }
                }
            }.awaitAll().flatten().distinctBy { it.id }
    }
    private companion object {
        const val DIRECT_ROUTE_CANDIDATES = 6
        val mallPrefix = Regex("^(?:ТРЦ|ТРК|ТЦ)\\s+", RegexOption.IGNORE_CASE)
    }
}
