@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ru.travelplanner.client.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleCancel
import platform.UIKit.UIAlertActionStyleDestructive
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIApplication
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import ru.travelplanner.client.data.RoutePoint
import ru.travelplanner.client.presentation.App
import ru.travelplanner.client.presentation.MapLoadingIndicator

interface IosMap {
    val view: UIView
    fun update(points: List<RoutePoint>, paths: List<List<RoutePoint>>, location: RoutePoint?, focus: Int, editable: Boolean)
    fun setOnLoaded(onLoaded: () -> Unit)
    fun close()
}

private lateinit var createMap: ((RoutePoint) -> Unit) -> IosMap

fun MainViewController(platform: PlatformServices, mapFactory: ((RoutePoint) -> Unit) -> IosMap): UIViewController {
    createMap = mapFactory
    return ComposeUIViewController { App(platform) }
}

@Composable
actual fun RouteMap(points: List<RoutePoint>, paths: List<List<RoutePoint>>, location: RoutePoint?, focus: Int, editable: Boolean, onTap: (RoutePoint) -> Unit, modifier: Modifier) {
    val currentTap by rememberUpdatedState(onTap)
    val map = remember { createMap { currentTap(it) } }
    var loaded by remember(map) { mutableStateOf(false) }
    DisposableEffect(map) {
        map.setOnLoaded { loaded = true }
        onDispose { map.close() }
    }
    Box(modifier) {
        UIKitView(
            factory = { map.view },
            modifier = Modifier.matchParentSize(),
            update = { map.update(points, paths, location, focus, editable) },
        )
        if (!loaded) MapLoadingIndicator(Modifier.align(Alignment.TopCenter))
    }
}

@Composable
actual fun BackNavigation(enabled: Boolean, onBack: () -> Unit) {}

@Composable
actual fun NativeConfirmation(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit): Boolean {
    val presenter = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return false
    val currentDismiss by rememberUpdatedState(onDismiss)
    val currentConfirm by rememberUpdatedState(onConfirm)
    DisposableEffect(presenter, title, text, action) {
        val alert = UIAlertController.alertControllerWithTitle(title, text, UIAlertControllerStyleAlert)
        alert.addAction(UIAlertAction.actionWithTitle("Отмена", UIAlertActionStyleCancel) { currentDismiss() })
        alert.addAction(UIAlertAction.actionWithTitle(action, UIAlertActionStyleDestructive) { currentConfirm() })
        presenter.presentViewController(alert, animated = true, completion = null)
        onDispose {
            if (alert.presentingViewController != null) alert.dismissViewControllerAnimated(true, completion = null)
        }
    }
    return true
}
