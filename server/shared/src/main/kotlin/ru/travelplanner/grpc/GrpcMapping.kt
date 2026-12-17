package ru.travelplanner.grpc

import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.PlaceSearch
import ru.travelplanner.routes.domain.Preferences
import ru.travelplanner.routes.domain.RoutePoint

object GrpcMapping {
    fun point(point: RoutePoint): Point = Point.newBuilder().setLatitude(point.latitude).setLongitude(point.longitude).build()
    fun point(point: Point): RoutePoint = RoutePoint(point.latitude, point.longitude)

    fun location(location: FoundLocation): Location {
        val result = Location.newBuilder().setId(location.id).setName(location.name).setAddress(location.address)
            .setLatitude(location.latitude).setLongitude(location.longitude)
        location.bounds?.let {
            result.setBounds(Bounds.newBuilder().setWest(it.west).setSouth(it.south).setEast(it.east).setNorth(it.north))
        }
        return result.build()
    }

    fun location(location: Location): FoundLocation {
        val bounds = if (location.hasBounds()) {
            LocationBounds(location.bounds.west, location.bounds.south, location.bounds.east, location.bounds.north)
        } else {
            null
        }
        return FoundLocation(location.id, location.name, location.address, location.latitude, location.longitude, bounds)
    }

    fun route(route: CalculatedRoute): WalkingRoute =
        WalkingRoute.newBuilder().setDistanceMeters(route.distanceMeters).setDurationSeconds(route.durationSeconds)
            .addAllPaths(route.paths.map { line -> Path.newBuilder().addAllPoints(line.map { point(it) }).build() }).build()

    fun route(route: WalkingRoute): CalculatedRoute = CalculatedRoute(
        route.distanceMeters,
        route.durationSeconds,
        route.pathsList.map { line ->
            line.pointsList.map { point(it) }
        },
    )

    fun preferences(preferences: Preferences): TravelPreferences {
        val result = TravelPreferences.newBuilder().setDurationMinutes(preferences.durationMinutes)
            .setMaxDistanceKm(preferences.maxDistanceKm).setWalkingOnly(preferences.walkingOnly).addAllInterests(preferences.interests)
            .setTimedWalk(preferences.timedWalk)
            .setReturnToStart(preferences.returnToStart)
            .setDurationSpecified(preferences.durationSpecified)
            .setDistanceSpecified(preferences.distanceSpecified)
            .addAllRequiredPlaces(preferences.requiredPlaces)
            .addAllSearches(preferences.searches.map { search(it) })
        preferences.startingSearch?.let { result.startingSearch = search(it) }
        preferences.walkArea?.let { result.walkArea = it }
        preferences.city?.let { result.city = it }
        preferences.locationQuery?.let { result.locationQuery = it }
        return result.build()
    }

    fun preferences(preferences: TravelPreferences): Preferences = Preferences(
        if (preferences.hasCity()) preferences.city else null,
        if (preferences.hasLocationQuery()) preferences.locationQuery else null,
        preferences.durationMinutes,
        preferences.maxDistanceKm,
        preferences.interestsList,
        preferences.requiredPlacesList,
        preferences.searchesList.map { search(it) },
        preferences.walkingOnly,
        if (preferences.hasStartingSearch()) search(preferences.startingSearch) else null,
        preferences.timedWalk,
        !preferences.hasDurationSpecified() || preferences.durationSpecified,
        !preferences.hasDistanceSpecified() || preferences.distanceSpecified,
        if (preferences.hasWalkArea()) preferences.walkArea else null,
        preferences.returnToStart,
    )

    private fun search(search: PlaceSearch): PlaceSearchQuery =
        PlaceSearchQuery.newBuilder().setLabel(search.label).putAllTags(search.tags).apply {
            search.name?.let { setName(it) }
            search.foodNameHint?.let { setFoodNameHint(it) }
            if (search.visits != 1) setVisits(search.visits)
        }.build()

    private fun search(search: PlaceSearchQuery): PlaceSearch = PlaceSearch(
        search.label,
        search.tagsMap,
        if (search.hasName()) search.name else null,
        if (search.hasFoodNameHint()) search.foodNameHint else null,
        if (search.hasVisits()) search.visits else 1,
    )
}
