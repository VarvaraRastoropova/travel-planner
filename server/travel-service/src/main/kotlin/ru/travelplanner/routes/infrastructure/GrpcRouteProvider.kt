package ru.travelplanner.routes.infrastructure

import jakarta.annotation.PreDestroy
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import ru.travelplanner.grpc.GrpcChannels
import ru.travelplanner.grpc.GrpcErrors
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.LocationApiGrpc
import ru.travelplanner.grpc.RoutePoints
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteProvider
import java.util.concurrent.TimeUnit

@Component
class GrpcRouteProvider(@Value("\${services.location}") target: String, @Value("\${services.timeout-seconds}") private val timeout: Long) :
    RouteProvider {
    private val channel = GrpcChannels.create(target)

    override fun buildWalkingRoute(points: List<RoutePoint>): CalculatedRoute = GrpcErrors.client {
        val stub = LocationApiGrpc.newBlockingStub(channel).withDeadlineAfter(timeout, TimeUnit.SECONDS)
        GrpcMapping.route(stub.calculate(RoutePoints.newBuilder().addAllPoints(points.map { GrpcMapping.point(it) }).build()))
    }

    @PreDestroy
    fun close() {
        GrpcChannels.close(channel)
    }
}
