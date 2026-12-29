package ru.travelplanner.recommendations.api

import io.grpc.BindableService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import ru.travelplanner.grpc.FoodVenueQuery
import ru.travelplanner.grpc.FoodVenues
import ru.travelplanner.grpc.GrpcErrors
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.GrpcServerLifecycle
import ru.travelplanner.grpc.Query
import ru.travelplanner.grpc.RecommendationApiGrpcKt
import ru.travelplanner.grpc.TravelPreferences
import ru.travelplanner.recommendations.domain.PreferenceParser
import ru.travelplanner.recommendations.infrastructure.TavilyFoodSearch

@Component
class RecommendationGrpcService(private val parser: PreferenceParser, private val foodSearch: TavilyFoodSearch) :
    RecommendationApiGrpcKt.RecommendationApiCoroutineImplBase() {
    override suspend fun parse(request: Query): TravelPreferences = GrpcErrors.server {
        require(request.text.isNotBlank() && request.text.length <= 2000) { "Error: Text must contain between 1 and 2000 characters." }
        withContext(Dispatchers.IO) { GrpcMapping.preferences(parser.parse(request.text)) }
    }

    override suspend fun findFoodVenues(request: FoodVenueQuery): FoodVenues = GrpcErrors.server {
        require(request.city.isNotBlank() && request.city.length <= 160)
        require(request.dish.isNotBlank() && request.dish.length <= 200)
        withContext(Dispatchers.IO) {
            FoodVenues.newBuilder().addAllVenues(foodSearch.find(request.city, request.dish)).build()
        }
    }
}

@Configuration
class RecommendationGrpcConfiguration {
    @Bean
    fun grpcServer(@Value("\${grpc.port}") port: Int, services: List<BindableService>): GrpcServerLifecycle =
        GrpcServerLifecycle(port, services)
}
