package ru.travelplanner.client.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class ActionSymbol { BACK, EDIT, DELETE, LOGOUT, LOCATION, RETRY, POWER, EXPAND, COLLAPSE }

@Composable
fun ActionIcon(symbol: ActionSymbol, color: Color = TravelColors.Teal) {
    Canvas(Modifier.size(22.dp)) {
        val unit = size.minDimension / 24
        val stroke = Stroke(width = 1.8f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        when (symbol) {
            ActionSymbol.BACK -> {
                drawLine(color, point(5f, 12f), point(20f, 12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                val arrow = Path().apply { moveTo(11 * unit, 6 * unit); lineTo(5 * unit, 12 * unit); lineTo(11 * unit, 18 * unit) }
                drawPath(arrow, color, style = stroke)
            }
            ActionSymbol.EDIT -> {
                val pencil = Path().apply {
                    moveTo(4 * unit, 20 * unit); lineTo(5 * unit, 15 * unit); lineTo(16 * unit, 4 * unit)
                    lineTo(20 * unit, 8 * unit); lineTo(9 * unit, 19 * unit); close()
                }
                drawPath(pencil, color, style = stroke)
                drawLine(color, point(13f, 7f), point(17f, 11f), strokeWidth = stroke.width)
            }
            ActionSymbol.DELETE -> {
                val bin = Path().apply {
                    moveTo(6 * unit, 8 * unit); lineTo(7 * unit, 20 * unit); lineTo(17 * unit, 20 * unit)
                    lineTo(18 * unit, 8 * unit)
                    moveTo(4 * unit, 7 * unit); lineTo(20 * unit, 7 * unit)
                    moveTo(9 * unit, 7 * unit); lineTo(9 * unit, 4 * unit); lineTo(15 * unit, 4 * unit); lineTo(15 * unit, 7 * unit)
                }
                drawPath(bin, color, style = stroke)
            }
            ActionSymbol.LOGOUT -> {
                val door = Path().apply { moveTo(10 * unit, 4 * unit); lineTo(7 * unit, 4 * unit); quadraticTo(4 * unit, 4 * unit, 4 * unit, 7 * unit); lineTo(4 * unit, 17 * unit); quadraticTo(4 * unit, 20 * unit, 7 * unit, 20 * unit); lineTo(10 * unit, 20 * unit) }
                val arrow = Path().apply { moveTo(16 * unit, 7 * unit); lineTo(21 * unit, 12 * unit); lineTo(16 * unit, 17 * unit) }
                drawPath(door, color, style = stroke)
                drawLine(color, point(10f, 12f), point(21f, 12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawPath(arrow, color, style = stroke)
            }
            ActionSymbol.EXPAND, ActionSymbol.COLLAPSE -> {
                val corners = if (symbol == ActionSymbol.EXPAND) listOf(4f to 4f, 20f to 4f, 4f to 20f, 20f to 20f) else listOf(9f to 9f, 15f to 9f, 9f to 15f, 15f to 15f)
                corners.forEachIndexed { index, (x, y) ->
                    val dx = if (index % 2 == 0) 5f else -5f
                    val dy = if (index < 2) 5f else -5f
                    val direction = if (symbol == ActionSymbol.EXPAND) 1 else -1
                    val corner = Path().apply { moveTo((x + dx * direction) * unit, y * unit); lineTo(x * unit, y * unit); lineTo(x * unit, (y + dy * direction) * unit) }
                    drawPath(corner, color, style = stroke)
                }
            }
            ActionSymbol.LOCATION -> {
                drawCircle(color, radius = 6 * unit, center = point(12f, 12f), style = stroke)
                drawCircle(color, radius = 2 * unit, center = point(12f, 12f))
                listOf(2f to 5f, 19f to 22f).forEach { (start, end) ->
                    drawLine(color, point(start, 12f), point(end, 12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    drawLine(color, point(12f, start), point(12f, end), strokeWidth = stroke.width, cap = StrokeCap.Round)
                }
            }
            ActionSymbol.RETRY -> {
                drawArc(color, startAngle = 45f, sweepAngle = 285f, useCenter = false, topLeft = point(5f, 5f), size = Size(14 * unit, 14 * unit), style = stroke)
                val arrow = Path().apply { moveTo(20 * unit, 3 * unit); lineTo(20 * unit, 9 * unit); lineTo(14 * unit, 9 * unit) }
                drawPath(arrow, color, style = stroke)
            }
            ActionSymbol.POWER -> {
                drawArc(color, startAngle = -55f, sweepAngle = 290f, useCenter = false, topLeft = point(4f, 5f), size = Size(16 * unit, 16 * unit), style = stroke)
                drawLine(color, point(12f, 3f), point(12f, 12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
        }
    }
}
