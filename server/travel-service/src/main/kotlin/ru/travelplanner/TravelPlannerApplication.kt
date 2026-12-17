package ru.travelplanner

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@EnableScheduling
@SpringBootApplication
class TravelPlannerApplication

fun main(args: Array<String>) {
    runApplication<TravelPlannerApplication>(*args)
}
