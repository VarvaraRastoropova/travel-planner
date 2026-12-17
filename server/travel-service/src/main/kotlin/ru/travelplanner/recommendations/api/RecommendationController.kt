package ru.travelplanner.recommendations.api

import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import ru.travelplanner.recommendations.application.RecommendationService
import ru.travelplanner.recommendations.domain.RecommendationContext

@RestController
@RequestMapping("/api/recommendations")
class RecommendationController(private val recommendationService: RecommendationService) {
    @PostMapping("/context")
    fun prepare(@Valid @RequestBody request: PrepareRecommendationRequest): RecommendationContext = recommendationService.prepare(
        text = request.text,
        latitude = request.latitude,
        longitude = request.longitude,
    )
}
