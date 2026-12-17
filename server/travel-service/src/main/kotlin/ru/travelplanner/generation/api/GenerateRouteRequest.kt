package ru.travelplanner.generation.api

data class GenerateRouteRequest(val name: String, val text: String, val latitude: Double? = null, val longitude: Double? = null)
