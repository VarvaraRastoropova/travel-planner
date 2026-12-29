package ru.travelplanner.locations.infrastructure

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("overpass")
data class OverpassProperties(
    val servers: List<OverpassServer>,
    val connectTimeoutMs: Int,
    val readTimeoutMs: Int,
    val cacheSeconds: Long = 300,
)
