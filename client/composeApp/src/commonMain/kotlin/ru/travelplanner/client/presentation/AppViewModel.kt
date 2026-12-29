package ru.travelplanner.client.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import ru.travelplanner.client.data.*
import ru.travelplanner.client.platform.PlatformServices

class AppViewModel(private var platform: PlatformServices) : ViewModel() {
    var state by mutableStateOf(AppState())
        private set
    private val api = TravelApi().apply { serverUrl = platform.defaultServerUrl }
    private var pollingJob: Job? = null
    private var locationTimeout: Job? = null

    init {
        if (platform.read("locationAsked") == null) {
            platform.write("locationAsked", "true")
            platform.requestLocationPermission()
        }
        restore()
    }

    fun attachPlatform(value: PlatformServices) {
        if (platform !== value) {
            platform.stopLocationUpdates()
            platform = value
            if (state.screen in listOf(Screen.ROUTE, Screen.EDIT_ROUTE, Screen.GENERATE)) startLocation()
        }
    }

    fun update(change: (AppState) -> AppState) { state = change(state) }

    fun restore() {
        api.token = platform.read("token")
        if (api.token == null) {
            state = state.copy(screen = Screen.AUTH, error = null)
            return
        }
        request {
            val user = api.me()
            val trips = api.trips()
            state = state.copy(screen = Screen.TRIPS, user = user, trips = trips)
            if (platform.read("pendingUser") == user.id) {
                state = state.copy(pendingId = platform.read("pendingId"), pendingTripId = platform.read("pendingTrip"))
            }
        }
    }

    fun signIn() {
        if (emailError(state.email) != null || passwordError(state.password) != null) return
        request {
            api.token = null
            if (state.registration) {
                api.register(state.email.trim(), state.password)
                state = state.copy(registration = false, password = "", notice = "Аккаунт создан. Войдите с вашим паролем.")
            } else {
                val session = api.login(state.email.trim(), state.password)
                api.token = session.accessToken
                platform.write("token", session.accessToken)
                val user = api.me()
                state = state.copy(user = user, password = "", screen = Screen.TRIPS, trips = emptyList())
                if (platform.read("pendingUser") == user.id) {
                    state = state.copy(pendingId = platform.read("pendingId"), pendingTripId = platform.read("pendingTrip"))
                }
                state = state.copy(trips = api.trips())
            }
        }
    }

    fun signOut() {
        request {
            api.logout()
            pollingJob?.cancel()
            platform.stopLocationUpdates()
            platform.write("token", null)
            api.token = null
            state = AppState(screen = Screen.AUTH)
        }
    }

    fun changeAccount() {
        platform.write("token", null)
        api.token = null
        state = AppState(screen = Screen.AUTH)
    }

    fun saveTrip(existing: Trip?, onSaved: () -> Unit) {
        if (nameError(state.tripName) != null) return
        request {
            val trip = if (existing == null) api.createTrip(state.tripName.trim()) else api.renameTrip(existing, state.tripName.trim())
            val trips = state.trips.filterNot { it.id == trip.id } + trip
            state = state.copy(trips = trips.sortedByDescending { it.createdAt }, trip = if (state.trip?.id == trip.id) trip else state.trip, tripName = "")
            if (existing == null) selectTrip(trip)
            onSaved()
        }
    }

    fun deleteTrip(trip: Trip, onDeleted: () -> Unit) {
        request {
            api.deleteTrip(trip.id)
            if (state.pendingTripId == trip.id) clearPending()
            state = state.copy(trips = state.trips.filterNot { it.id == trip.id }, trip = null, screen = Screen.TRIPS)
            onDeleted()
        }
    }

    fun openTrip(trip: Trip) {
        selectTrip(trip)
        loadRoutes()
    }

    private fun selectTrip(trip: Trip) {
        state = state.copy(screen = Screen.TRIP, mapExpanded = false, trip = trip, routes = emptyList(), route = null, error = null, notice = null)
    }

    private fun loadRoutes() {
        val trip = state.trip ?: return
        request { state = state.copy(routes = api.routes(trip.id)) }
    }

    fun openRoute(route: SavedRoute) {
        state = state.copy(screen = Screen.ROUTE, mapExpanded = false, route = route, error = null, notice = null)
        request { state = state.copy(route = api.route(route.tripId, route.id)) }
    }

    fun renameRoute(onRenamed: () -> Unit) {
        val route = state.route ?: return
        val error = nameError(state.routeName)
        if (error != null) {
            state = state.copy(error = error)
            return
        }
        request {
            val renamed = api.renameRoute(route, state.routeName.trim())
            state = state.copy(route = renamed, routes = state.routes.map { if (it.id == renamed.id) renamed else it })
            onRenamed()
        }
    }

    fun deleteRoute(onDeleted: () -> Unit) {
        val route = state.route ?: return
        request {
            api.deleteRoute(route.tripId, route.id)
            state = state.copy(routes = state.routes.filterNot { it.id == route.id }, route = null, screen = Screen.TRIP)
            onDeleted()
        }
    }

    fun showGenerationForm() {
        state = state.copy(screen = Screen.GENERATE, routeName = "", wishes = "", error = null, notice = null)
    }

    fun generate() {
        val trip = state.trip ?: return
        if (state.pendingId != null || nameError(state.routeName) != null || wishesError(state.wishes) != null) return
        val location = state.location
        submitGeneration(trip.id, GenerationRequest(state.routeName.trim(), state.wishes.trim(), location?.latitude, location?.longitude))
    }

    fun retryGeneration() {
        val failed = state.generation?.takeIf { it.status == "FAILED" } ?: return
        submitGeneration(failed.tripId, GenerationRequest(failed.name, failed.text, failed.latitude, failed.longitude))
    }

    private fun submitGeneration(tripId: String, generationRequest: GenerationRequest) {
        if (state.pendingId != null) return
        request {
            val job = api.generate(tripId, generationRequest)
            platform.write("pendingUser", state.user?.id)
            platform.write("pendingId", job.id)
            platform.write("pendingTrip", job.tripId)
            state = state.copy(screen = Screen.GENERATION, generation = job, pendingId = job.id, pendingTripId = job.tripId)
            pollGeneration()
        }
    }

    fun resumeGeneration() {
        if (state.pendingId == null || state.polling) return
        state = state.copy(screen = Screen.GENERATION, error = null)
        pollGeneration()
    }

    private fun pollGeneration() {
        val id = state.pendingId ?: return
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            state = state.copy(polling = true, error = null)
            try {
                withTimeout(240_000) {
                    while (true) {
                        val job = api.generation(id)
                        state = state.copy(generation = job, routeName = job.name, wishes = job.text)
                        if (job.status == "FAILED") {
                            clearPending()
                            state = state.copy(error = serverError(job.error.orEmpty()))
                            break
                        }
                        if (job.status == "COMPLETED") {
                            val routeId = job.routeId ?: throw ApiException(502, "Error: Route not found.")
                            val route = api.route(job.tripId, routeId)
                            val trip = state.trips.find { it.id == job.tripId }
                            clearPending()
                            state = state.copy(route = route, trip = trip, screen = Screen.ROUTE, notice = null)
                            break
                        }
                        delay(2000)
                    }
                }
            } catch (_: TimeoutCancellationException) {
                state = state.copy(error = "Заявка ещё обрабатывается. Можно вернуться позже и проверить её состояние.")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                handleError(error)
            } finally {
                state = state.copy(polling = false)
            }
        }
    }

    private fun clearPending() {
        platform.write("pendingId", null)
        platform.write("pendingTrip", null)
        platform.write("pendingUser", null)
        state = state.copy(pendingId = null, pendingTripId = null)
    }

    fun editRoute(existing: SavedRoute? = null) {
        state = state.copy(screen = Screen.EDIT_ROUTE, mapExpanded = false, route = existing, routeName = existing?.name ?: "", points = existing?.points ?: emptyList(), searchCity = "", searchQuery = "", foundPlaces = emptyList(), error = null, notice = null)
    }

    fun addPoint(point: RoutePoint) {
        if (state.busy) return
        if (state.points.size >= 30) {
            state = state.copy(error = "В маршрут можно добавить не более 30 мест.")
            return
        }
        if (!point.name.isNullOrBlank()) {
            state = state.copy(points = state.points + point)
        } else {
            request {
                val place = api.describePoint(point)
                state = state.copy(points = state.points + point.copy(name = place.name, address = place.address))
            }
        }
    }

    fun renamePoint(index: Int, name: String) {
        state = state.copy(points = state.points.mapIndexed { position, point -> if (position == index) point.copy(name = name) else point })
    }

    fun removePoint(index: Int) { state = state.copy(points = state.points.filterIndexed { position, _ -> position != index }) }

    fun movePoint(index: Int, direction: Int) {
        val other = index + direction
        if (other !in state.points.indices) return
        val points = state.points.toMutableList()
        val point = points[index]
        points[index] = points[other]
        points[other] = point
        state = state.copy(points = points)
    }

    fun findPlaces() {
        val query = state.searchQuery.trim()
        if (query.isBlank()) return
        val reference = state.points.firstOrNull() ?: state.location
        val cityOverride = state.searchCity.trim()
        if (cityOverride.isEmpty() && reference == null) {
            state = state.copy(error = "Укажите город, добавьте точку на карте или разрешите определение геопозиции.")
            return
        }
        request {
            state = state.copy(foundPlaces = api.places(cityOverride.ifEmpty { null }, query, reference))
            if (state.foundPlaces.isEmpty()) state = state.copy(notice = "Места не найдены. Уточните название.")
        }
    }

    fun saveRoute() {
        val trip = state.trip ?: run {
            state = state.copy(error = "Откройте поездку перед сохранением маршрута.")
            return
        }
        val validationError = nameError(state.routeName)
        if (validationError != null || state.points.size !in 2..30) {
            val pointsError = if (state.points.size < 2) "Добавьте хотя бы два места." else "В маршрут можно добавить не более 30 мест."
            state = state.copy(error = validationError ?: pointsError)
            return
        }
        request {
            val route = api.saveRoute(trip.id, RouteRequest(state.routeName.trim(), state.points, state.route?.version), state.route?.id)
            state = state.copy(route = route, screen = Screen.ROUTE, notice = null)
        }
    }

    fun startLocation() {
        locationTimeout?.cancel()
        locationTimeout = viewModelScope.launch {
            delay(20_000)
            if (state.location == null) state = state.copy(locationError = "Координаты пока недоступны. Проверьте геолокацию или укажите город вручную.")
        }
        platform.startLocationUpdates(
            onLocation = { locationTimeout?.cancel(); state = state.copy(location = it, locationError = null) },
            onError = { locationTimeout?.cancel(); state = state.copy(locationError = it) },
        )
    }

    fun stopLocation() { locationTimeout?.cancel(); platform.stopLocationUpdates() }
    fun openSettings() { platform.openSettings() }
    fun focusLocation() {
        state = state.copy(focus = state.focus + 1)
    }

    fun back() {
        if (state.busy) return
        val screen = when (state.screen) {
            Screen.TRIP -> Screen.TRIPS
            Screen.GENERATE, Screen.GENERATION -> Screen.TRIP
            Screen.ROUTE -> Screen.TRIP
            Screen.EDIT_ROUTE -> if (state.route == null) Screen.TRIP else Screen.ROUTE
            else -> state.screen
        }
        pollingJob?.cancel()
        state = state.copy(screen = screen, mapExpanded = false, error = null, notice = null, polling = false)
        if (screen == Screen.TRIP) loadRoutes()
    }

    private fun request(action: suspend () -> Unit) {
        if (state.busy) return
        state = state.copy(busy = true, error = null, notice = null)
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                handleError(error)
            } finally {
                state = state.copy(busy = false)
            }
        }
    }

    private fun handleError(error: Exception) {
        if (error is ApiException && error.status == 401) {
            platform.write("token", null)
            api.token = null
            state = state.copy(screen = Screen.AUTH, user = null, pendingId = null, pendingTripId = null)
        }
        state = state.copy(error = errorMessage(error))
    }

    override fun onCleared() {
        pollingJob?.cancel()
        locationTimeout?.cancel()
        platform.stopLocationUpdates()
        api.close()
    }
}
