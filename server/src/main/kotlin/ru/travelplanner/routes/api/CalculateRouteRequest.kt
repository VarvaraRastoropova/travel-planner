package ru.travelplanner.routes.api

import ru.travelplanner.routes.domain.RoutePoint

data class CalculateRouteRequest(
    val points: List<RoutePoint>
)
