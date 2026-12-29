package ru.travelplanner

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import ru.travelplanner.locations.infrastructure.OverpassProperties

@SpringBootApplication
@EnableConfigurationProperties(OverpassProperties::class)
class LocationApplication

fun main(args: Array<String>) {
    runApplication<LocationApplication>(*args)
}
