package ru.travelplanner.locations.api

import io.grpc.BindableService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import ru.travelplanner.grpc.GrpcErrors
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.GrpcServerLifecycle
import ru.travelplanner.grpc.Location
import ru.travelplanner.grpc.LocationApiGrpcKt
import ru.travelplanner.grpc.Locations
import ru.travelplanner.grpc.NearbyQuery
import ru.travelplanner.grpc.PlaceQuery
import ru.travelplanner.grpc.Point
import ru.travelplanner.grpc.Query
import ru.travelplanner.grpc.RoutePoints
import ru.travelplanner.grpc.WalkingRoute
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.locations.domain.PlaceSearchRules
import ru.travelplanner.routes.domain.RouteProvider

@Component
class LocationGrpcService(private val locations: LocationProvider, private val routes: RouteProvider) :
    LocationApiGrpcKt.LocationApiCoroutineImplBase() {
    override suspend fun describePoint(request: Point): Location = GrpcErrors.server {
        RouteHelper.validateCoordinates(request.latitude, request.longitude)
        withContext(Dispatchers.IO) { GrpcMapping.location(locations.describePoint(request.latitude, request.longitude)) }
    }

    override suspend fun findCity(request: Point): Location = GrpcErrors.server {
        RouteHelper.validateCoordinates(request.latitude, request.longitude)
        withContext(Dispatchers.IO) { GrpcMapping.location(locations.findCity(request.latitude, request.longitude)) }
    }

    override suspend fun findCities(request: Query): Locations = GrpcErrors.server {
        require(request.text.isNotBlank() && request.text.length <= 200) { "Error: Invalid city query." }
        withContext(Dispatchers.IO) {
            Locations.newBuilder().addAllLocations(locations.findCities(request.text).map { GrpcMapping.location(it) }).build()
        }
    }

    override suspend fun findPlaces(request: PlaceQuery): Locations = GrpcErrors.server {
        require(request.text.isNotBlank() && request.text.length <= 200 && request.hasCity()) { "Error: Invalid place query." }
        withContext(Dispatchers.IO) {
            Locations.newBuilder().addAllLocations(
                locations.findPlaces(request.text, GrpcMapping.location(request.city)).map {
                    GrpcMapping.location(it)
                },
            ).build()
        }
    }

    override suspend fun findNearby(request: NearbyQuery): Locations = GrpcErrors.server {
        RouteHelper.validateCoordinates(request.center.latitude, request.center.longitude)
        require(!request.hasName() || request.name.isNotBlank() && request.name.length <= 200) { "Error: Invalid place name filter." }
        require(request.radiusMeters in 100..PlaceSearchRules.nearbyRadiusLimit(request.tagsMap)) { "Error: Invalid nearby query." }
        PlaceSearchRules.validate(request.tagsMap, if (request.hasName()) request.name else null)
        withContext(Dispatchers.IO) {
            Locations.newBuilder().addAllLocations(
                locations.findNearby(
                    request.center.latitude,
                    request.center.longitude,
                    request.radiusMeters,
                    request.tagsMap,
                    if (request.hasName()) request.name else null,
                ).map {
                    GrpcMapping.location(it)
                },
            ).build()
        }
    }

    override suspend fun calculate(request: RoutePoints): WalkingRoute = GrpcErrors.server {
        require(request.pointsCount in 2..30) { "Error: Route must contain between 2 and 30 points." }
        request.pointsList.forEach { RouteHelper.validateCoordinates(it.latitude, it.longitude) }
        withContext(Dispatchers.IO) { GrpcMapping.route(routes.buildWalkingRoute(request.pointsList.map { GrpcMapping.point(it) })) }
    }
}

@Configuration
class LocationGrpcConfiguration {
    @Bean
    fun grpcServer(@Value("\${grpc.port}") port: Int, services: List<BindableService>): GrpcServerLifecycle =
        GrpcServerLifecycle(port, services)
}
