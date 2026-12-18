// app/src/main/java/com/example/financetracker/ui/dashboard/DonutChart.kt
package com.nerdants.financetracker.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import com.nerdants.financetracker.data.model.CategorySpend

val ChartPalette = listOf(
    Color(0xFF26A69A), Color(0xFFEF5350), Color(0xFF5C6BC0), Color(0xFFFFA726),
    Color(0xFF66BB6A), Color(0xFFAB47BC), Color(0xFF29B6F6), Color(0xFFFF7043),
    Color(0xFF8D6E63), Color(0xFF78909C)
)

/** Dependency-free donut chart drawn with Compose Canvas. */
@Composable
fun DonutChart(data: List<CategorySpend>, modifier: Modifier = Modifier) {
    val total = data.sumOf { it.amount }.toFloat()
    Canvas(modifier) {
        if (total <= 0f) return@Canvas
        val stroke = size.minDimension * 0.22f
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        var start = -90f
        data.forEachIndexed { i, d ->
            val sweep = (d.amount.toFloat() / total) * 360f
            drawArc(
                color = ChartPalette[i % ChartPalette.size],
                startAngle = start, sweepAngle = sweep, useCenter = false,
                topLeft = topLeft, size = Size(diameter, diameter),
                style = Stroke(width = stroke)
            )
            start += sweep
        }
    }
}
