package ru.travelplanner.recommendations.infrastructure

import jakarta.annotation.PreDestroy
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import ru.travelplanner.grpc.FoodVenue
import ru.travelplanner.grpc.FoodVenueQuery
import ru.travelplanner.grpc.GrpcChannels
import ru.travelplanner.grpc.GrpcErrors
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.Query
import ru.travelplanner.grpc.RecommendationApiGrpc
import ru.travelplanner.recommendations.domain.PreferenceParser
import ru.travelplanner.routes.domain.Preferences
import java.util.concurrent.TimeUnit

@Component
class GrpcPreferenceParser(
    @Value("\${services.recommendation}") target: String,
    @Value("\${services.timeout-seconds}") private val timeout: Long,
) : PreferenceParser {
    private val channel = GrpcChannels.create(target)

    override fun parse(text: String): Preferences = GrpcErrors.client {
        GrpcMapping.preferences(stub().parse(Query.newBuilder().setText(text).build()))
    }

    fun findFoodVenues(city: String, dish: String): List<FoodVenue> = GrpcErrors.client {
        stub().findFoodVenues(FoodVenueQuery.newBuilder().setCity(city).setDish(dish).build()).venuesList
    }

    private fun stub(): RecommendationApiGrpc.RecommendationApiBlockingStub =
        RecommendationApiGrpc.newBlockingStub(channel).withDeadlineAfter(timeout, TimeUnit.SECONDS)

    @PreDestroy
    fun close() {
        GrpcChannels.close(channel)
    }
}
