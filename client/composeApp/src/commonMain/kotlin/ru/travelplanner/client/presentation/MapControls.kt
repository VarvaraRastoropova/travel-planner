package ru.travelplanner.client.presentation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun MapLayout(
    model: AppViewModel,
    collapsedFraction: Float,
    map: @Composable BoxScope.() -> Unit,
    details: @Composable (Modifier) -> Unit,
) {
    val expanded = model.state.mapExpanded
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val fraction by animateFloatAsState(
        targetValue = dragFraction ?: if (expanded) 1f else collapsedFraction,
        animationSpec = if (dragFraction == null) tween(230) else snap(),
        label = "map-height",
    )
    val bottomInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val travel = (maxHeight - 48.dp - bottomInset).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().height(travel * fraction).padding(horizontal = 12.dp).clip(RoundedCornerShape(22.dp)),
                content = map,
            )
            Box(
                Modifier.fillMaxWidth().height(48.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(if (expanded) TravelColors.Background else Color.White)
                    .testTag("mapHandle").semantics {
                        contentDescription = if (expanded) "Потяните вверх, чтобы свернуть карту" else "Потяните вниз, чтобы развернуть карту"
                        onClick {
                            model.update { it.copy(mapExpanded = !expanded) }
                            true
                        }
                    }
                    .pointerInput(expanded, travel) {
                        if (travel <= 0.dp) return@pointerInput
                        var distance = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                distance = 0f
                                focus.clearFocus()
                                keyboard?.hide()
                                dragFraction = if (expanded) 1f else collapsedFraction
                            },
                            onVerticalDrag = { change, amount ->
                                change.consume()
                                distance += amount
                                val start = if (expanded) 1f else collapsedFraction
                                dragFraction = (start + distance / travel.toPx()).coerceIn(collapsedFraction, 1f)
                            },
                            onDragCancel = { dragFraction = null },
                            onDragEnd = {
                                if (distance > 24.dp.toPx()) model.update { it.copy(mapExpanded = true) }
                                if (distance < -24.dp.toPx()) model.update { it.copy(mapExpanded = false) }
                                dragFraction = null
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(TravelColors.Border))
            }
            if (fraction < 1f) details(Modifier.fillMaxWidth().weight(1f))
            else Spacer(Modifier.height(bottomInset))
        }
    }
}

@Composable
fun MapDataCredit(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Text("© OpenStreetMap", fontSize = 10.sp, color = TravelColors.Ink, modifier = modifier.padding(6.dp)
        .clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.9f))
        .clickable { uri.openUri("https://www.openstreetmap.org/copyright") }.padding(horizontal = 4.dp, vertical = 2.dp))
}
