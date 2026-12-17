package ru.travelplanner.client.platform

import java.lang.ref.WeakReference
import android.view.MotionEvent
import android.view.ViewGroup
import com.yandex.mapkit.ScreenPoint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import com.yandex.mapkit.map.MapLoadedListener
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yandex.mapkit.geometry.BoundingBox
import com.yandex.mapkit.geometry.Geometry
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.geometry.Polyline
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.InputListener
import com.yandex.mapkit.map.Map
import com.yandex.mapkit.mapview.MapView
import com.yandex.runtime.image.ImageProvider
import ru.travelplanner.client.data.RoutePoint
import ru.travelplanner.client.presentation.MapLoadingIndicator

@Composable
actual fun RouteMap(points: List<RoutePoint>, paths: List<List<RoutePoint>>, location: RoutePoint?, focus: Int, editable: Boolean, onTap: (RoutePoint) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            setOnGenericMotionListener { _, event ->
                if (event.action == MotionEvent.ACTION_SCROLL) {
                    val map = mapWindow.map
                    val camera = map.cameraPosition
                    val scale = 32 * context.resources.displayMetrics.density
                    val target = mapWindow.screenToWorld(ScreenPoint(
                        width / 2f + event.getAxisValue(MotionEvent.AXIS_HSCROLL) * scale,
                        height / 2f + event.getAxisValue(MotionEvent.AXIS_VSCROLL) * scale,
                    ))
                    target?.let { map.move(CameraPosition(it, camera.zoom, camera.azimuth, camera.tilt)) }
                    true
                } else false
            }
        }
    }
    var loaded by remember { mutableStateOf(false) }
    val loadedListener = remember { MapLoadedListener { loaded = true } }
    DisposableEffect(mapView) {
        mapView.mapWindow.map.setMapLoadedListener(WeakReference(loadedListener))
        onDispose { mapView.mapWindow.map.setMapLoadedListener(null) }
    }
    val currentTap by rememberUpdatedState(onTap)
    val currentEditable by rememberUpdatedState(editable)
    val listener = remember {
        object : InputListener {
            override fun onMapTap(map: Map, point: Point) {}
            override fun onMapLongTap(map: Map, point: Point) {
                if (currentEditable) currentTap(RoutePoint(point.latitude, point.longitude))
            }
        }
    }
    val weakListener = remember(listener) { WeakReference<InputListener>(listener) }
    DisposableEffect(mapView) {
        mapView.mapWindow.map.addInputListener(weakListener)
        onDispose { mapView.mapWindow.map.removeInputListener(weakListener) }
    }
    LifecycleResumeEffect(mapView) {
        mapView.onStart()
        onPauseOrDispose { mapView.onStop() }
    }
    LaunchedEffect(points, paths, location) {
        val map = mapView.mapWindow.map
        map.mapObjects.clear()
        paths.filter { it.size >= 2 }.forEach { path ->
            map.mapObjects.addPolyline(Polyline(path.map { Point(it.latitude, it.longitude) })).apply {
                setStrokeColor(Color.rgb(0, 131, 136))
                strokeWidth = 5f
            }
        }
        points.forEachIndexed { index, point ->
            map.mapObjects.addPlacemark().apply {
                geometry = Point(point.latitude, point.longitude)
                setIcon(ImageProvider.fromBitmap(marker((index + 1).toString(), Color.rgb(0, 131, 136))))
            }
        }
        location?.let { point ->
            map.mapObjects.addPlacemark().apply {
                geometry = Point(point.latitude, point.longitude)
                setIcon(ImageProvider.fromBitmap(marker("", Color.rgb(35, 112, 220))))
            }
        }
    }
    var framed by remember { mutableStateOf(false) }
    LaunchedEffect(points, paths) {
        if (points.isNotEmpty()) {
            val all = paths.flatten().ifEmpty { points }
            val south = all.minOf { it.latitude }
            val north = all.maxOf { it.latitude }
            val west = all.minOf { it.longitude }
            val east = all.maxOf { it.longitude }
            val box = BoundingBox(Point(south - 0.001, west - 0.001), Point(north + 0.001, east + 0.001))
            val camera = mapView.mapWindow.map.cameraPosition(Geometry.fromBoundingBox(box))
            mapView.mapWindow.map.move(CameraPosition(camera.target, (camera.zoom - 0.4f).coerceAtLeast(1f), 0f, 0f))
            framed = true
        } else if (!framed) {
            val point = location ?: RoutePoint(59.9387, 30.3162)
            mapView.mapWindow.map.move(CameraPosition(Point(point.latitude, point.longitude), 13f, 0f, 0f))
        }
    }
    var lastFocus by remember { mutableStateOf(0) }
    LaunchedEffect(location, focus) {
        if (location != null && (focus != lastFocus || !framed && points.isEmpty())) {
            mapView.mapWindow.map.move(CameraPosition(Point(location.latitude, location.longitude), 16f, 0f, 0f))
            framed = true
            lastFocus = focus
        }
    }
    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (!loaded) MapLoadingIndicator(Modifier.align(Alignment.TopCenter))
    }
}

private fun marker(text: String, color: Int): Bitmap {
    val image = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.WHITE
    canvas.drawCircle(36f, 36f, 32f, paint)
    paint.color = color
    canvas.drawCircle(36f, 36f, if (text.isEmpty()) 17f else 27f, paint)
    paint.color = Color.WHITE
    paint.textSize = 30f
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText(text, 36f, 47f, paint)
    return image
}

@Composable
actual fun BackNavigation(enabled: Boolean, onBack: () -> Unit) { BackHandler(enabled, onBack) }

@Composable
actual fun NativeConfirmation(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit): Boolean = false
