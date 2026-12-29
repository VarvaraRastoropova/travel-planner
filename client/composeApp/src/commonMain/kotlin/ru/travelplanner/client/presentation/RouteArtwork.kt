package ru.travelplanner.client.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun RouteArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFFE8F7F9), Color(0xFFF1F6FC))))
        drawRoundRect(Color(0xFFD8EEE8), Offset(width * 0.05f, height * 0.1f), Size(width * 0.32f, height * 0.32f), CornerRadius(14.dp.toPx()))
        drawRoundRect(Color(0xFFDDEBF8), Offset(width * 0.56f, height * 0.62f), Size(width * 0.39f, height * 0.29f), CornerRadius(14.dp.toPx()))
        drawRoundRect(Color(0xFFE4ECF2), Offset(width * 0.6f, height * 0.08f), Size(width * 0.28f, height * 0.31f), CornerRadius(14.dp.toPx()))
        val streets = Path().apply {
            moveTo(-width * 0.1f, height * 0.63f)
            cubicTo(width * 0.26f, height * 0.35f, width * 0.57f, height * 0.84f, width * 1.1f, height * 0.38f)
            moveTo(width * 0.3f, -height * 0.2f)
            lineTo(width * 0.55f, height * 1.2f)
            moveTo(width * 0.85f, -height * 0.1f)
            lineTo(width * 0.15f, height * 1.2f)
        }
        drawPath(streets, Color.White.copy(alpha = 0.9f), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
        val route = Path().apply {
            moveTo(width * 0.19f, height * 0.74f)
            cubicTo(width * 0.26f, height * 0.29f, width * 0.51f, height * 0.89f, width * 0.55f, height * 0.45f)
            cubicTo(width * 0.59f, height * 0.12f, width * 0.79f, height * 0.54f, width * 0.83f, height * 0.22f)
        }
        drawPath(route, Color.White, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
        drawPath(route, TravelColors.Teal, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        listOf(Offset(width * 0.19f, height * 0.74f), Offset(width * 0.55f, height * 0.45f), Offset(width * 0.83f, height * 0.22f)).forEach { point ->
            drawCircle(Color.White, 9.dp.toPx(), point)
            drawCircle(TravelColors.Teal, 6.dp.toPx(), point)
            drawCircle(Color.White, 2.dp.toPx(), point)
        }
    }
}

@Composable
fun JourneyBanner(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFFE3F4F5)).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1.3f).padding(start = 20.dp, top = 22.dp, bottom = 22.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF56747F))
        }
        RouteArtwork(Modifier.weight(1f).fillMaxHeight().heightIn(min = 150.dp))
    }
}

@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    Canvas(modifier.size(42.dp)) {
        val center = Offset(size.width / 2, size.height * 0.4f)
        val pin = Path().apply {
            moveTo(center.x, size.height * 0.9f)
            cubicTo(size.width * 0.33f, size.height * 0.65f, size.width * 0.14f, size.height * 0.53f, size.width * 0.21f, size.height * 0.29f)
            cubicTo(size.width * 0.32f, 0f, size.width * 0.68f, 0f, size.width * 0.79f, size.height * 0.29f)
            cubicTo(size.width * 0.86f, size.height * 0.53f, size.width * 0.67f, size.height * 0.65f, center.x, size.height * 0.9f)
            close()
        }
        drawPath(pin, TravelColors.Teal)
        drawCircle(Color.White, size.width * 0.11f, center)
    }
}
