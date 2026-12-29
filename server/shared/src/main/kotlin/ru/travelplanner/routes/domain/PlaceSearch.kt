package ru.travelplanner.routes.domain

data class PlaceSearch(
    val label: String,
    val tags: Map<String, String>,
    val name: String? = null,
    val foodNameHint: String? = null,
    val visits: Int = 1,
)
