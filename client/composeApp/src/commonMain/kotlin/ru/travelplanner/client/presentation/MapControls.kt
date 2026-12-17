package ru.travelplanner.client.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun MapExpandButton(model: AppViewModel, modifier: Modifier = Modifier) {
    val expanded = model.state.mapExpanded
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(modifier.padding(12.dp), shape = RoundedCornerShape(14.dp), color = Color.White, shadowElevation = 3.dp) {
        IconButton(onClick = {
            focus.clearFocus()
            keyboard?.hide()
            model.update { it.copy(mapExpanded = !expanded) }
        }, modifier = Modifier.testTag("mapExpand").semantics { contentDescription = if (expanded) "Свернуть карту" else "Развернуть карту" }) {
            ActionIcon(if (expanded) ActionSymbol.COLLAPSE else ActionSymbol.EXPAND)
        }
    }
}

@Composable
fun MapHandle(model: AppViewModel, modifier: Modifier = Modifier) {
    val expanded = model.state.mapExpanded
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun setExpanded(value: Boolean) {
        focus.clearFocus()
        keyboard?.hide()
        model.update { it.copy(mapExpanded = value) }
    }
    Box(modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color.White)
        .testTag("mapHandle").semantics { contentDescription = if (expanded) "Показать детали маршрута" else "Развернуть карту" }
        .clickable { setExpanded(!expanded) }
        .pointerInput(expanded) {
            var distance = 0f
            detectVerticalDragGestures(onDragStart = { distance = 0f }, onVerticalDrag = { change, amount -> change.consume(); distance += amount }, onDragEnd = {
                if (distance < -24.dp.toPx()) setExpanded(false)
                if (distance > 24.dp.toPx()) setExpanded(true)
            })
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(TravelColors.Border))
    }
}

@Composable
fun MapDataCredit(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Text("© OpenStreetMap", fontSize = 10.sp, color = TravelColors.Ink, modifier = modifier.padding(6.dp)
        .clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.9f))
        .clickable { uri.openUri("https://www.openstreetmap.org/copyright") }.padding(horizontal = 4.dp, vertical = 2.dp))
}
