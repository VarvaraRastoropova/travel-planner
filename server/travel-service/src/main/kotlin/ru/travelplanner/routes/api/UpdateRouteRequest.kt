package ru.travelplanner.routes.api

import ru.travelplanner.routes.domain.RoutePoint

data class UpdateRouteRequest(val name: String, val points: List<RoutePoint>, val version: Long)
