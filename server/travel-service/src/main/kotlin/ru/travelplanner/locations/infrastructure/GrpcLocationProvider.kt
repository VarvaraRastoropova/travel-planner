package ru.travelplanner.locations.infrastructure

import jakarta.annotation.PreDestroy
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import ru.travelplanner.grpc.GrpcChannels
import ru.travelplanner.grpc.GrpcErrors
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.LocationApiGrpc
import ru.travelplanner.grpc.NearbyQuery
import ru.travelplanner.grpc.PlaceQuery
import ru.travelplanner.grpc.Point
import ru.travelplanner.grpc.Query
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationProvider
import java.util.concurrent.TimeUnit

@Component
class GrpcLocationProvider(
    @Value("\${services.location}") target: String,
    @Value("\${services.timeout-seconds}") private val timeout: Long,
) : LocationProvider {
    private val channel = GrpcChannels.create(target)
    private fun stub(): LocationApiGrpc.LocationApiBlockingStub =
        LocationApiGrpc.newBlockingStub(channel).withDeadlineAfter(timeout, TimeUnit.SECONDS)

    override fun describePoint(latitude: Double, longitude: Double): FoundLocation = GrpcErrors.client {
        GrpcMapping.location(stub().describePoint(Point.newBuilder().setLatitude(latitude).setLongitude(longitude).build()))
    }

    override fun findCity(latitude: Double, longitude: Double): FoundLocation = GrpcErrors.client {
        GrpcMapping.location(stub().findCity(Point.newBuilder().setLatitude(latitude).setLongitude(longitude).build()))
    }

    override fun findCities(query: String): List<FoundLocation> = GrpcErrors.client {
        stub().findCities(Query.newBuilder().setText(query).build()).locationsList.map { GrpcMapping.location(it) }
    }

    override fun findPlaces(query: String, city: FoundLocation): List<FoundLocation> = GrpcErrors.client {
        stub().findPlaces(PlaceQuery.newBuilder().setText(query).setCity(GrpcMapping.location(city)).build()).locationsList.map {
            GrpcMapping.location(it)
        }
    }

    override fun findNearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        tags: Map<String, String>,
        name: String?,
    ): List<FoundLocation> = GrpcErrors.client {
        val center = Point.newBuilder().setLatitude(latitude).setLongitude(longitude)
        val query = NearbyQuery.newBuilder().setCenter(center).setRadiusMeters(radiusMeters).putAllTags(tags)
        name?.let { query.name = it }
        stub().findNearby(query.build())
            .locationsList.map { GrpcMapping.location(it) }
    }

    @PreDestroy
    fun close() {
        GrpcChannels.close(channel)
    }
}
