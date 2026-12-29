package ru.travelplanner.client.presentation

import ru.travelplanner.client.data.*

enum class Screen { START, AUTH, TRIPS, TRIP, GENERATE, GENERATION, ROUTE, EDIT_ROUTE }

data class AppState(
    val screen: Screen = Screen.START,
    val user: User? = null,
    val email: String = "",
    val password: String = "",
    val registration: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val trips: List<Trip> = emptyList(),
    val trip: Trip? = null,
    val routes: List<SavedRoute> = emptyList(),
    val route: SavedRoute? = null,
    val tripName: String = "",
    val routeName: String = "",
    val wishes: String = "",
    val points: List<RoutePoint> = emptyList(),
    val searchCity: String = "",
    val searchQuery: String = "",
    val foundPlaces: List<FoundLocation> = emptyList(),
    val location: RoutePoint? = null,
    val locationError: String? = null,
    val focus: Int = 0,
    val mapExpanded: Boolean = false,
    val generation: GenerationJob? = null,
    val pendingId: String? = null,
    val pendingTripId: String? = null,
    val polling: Boolean = false,
)
