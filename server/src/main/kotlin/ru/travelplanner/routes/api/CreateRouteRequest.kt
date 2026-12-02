package ru.travelplanner.routes.api

import ru.travelplanner.routes.domain.RoutePoint

data class CreateRouteRequest(
    val name: String,
    val points: List<RoutePoint>
)
