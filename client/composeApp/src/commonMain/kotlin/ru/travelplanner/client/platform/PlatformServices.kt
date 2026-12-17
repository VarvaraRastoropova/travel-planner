package ru.travelplanner.client.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ru.travelplanner.client.data.RoutePoint

interface PlatformServices {
    val defaultServerUrl: String
    fun read(key: String): String?
    fun write(key: String, value: String?)
    fun requestLocationPermission()
    fun startLocationUpdates(onLocation: (RoutePoint) -> Unit, onError: (String) -> Unit)
    fun stopLocationUpdates()
    fun openSettings()
}

@Composable
expect fun RouteMap(points: List<RoutePoint>, paths: List<List<RoutePoint>>, location: RoutePoint?, focus: Int, editable: Boolean, onTap: (RoutePoint) -> Unit, modifier: Modifier)

@Composable
expect fun BackNavigation(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun NativeConfirmation(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit): Boolean
