// app/src/main/java/com/nerdants/financetracker/ui/dashboard/DonutChart.kt   (REPLACE)
package com.nerdants.financetracker.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import com.nerdants.financetracker.data.model.CategorySpend

/** Solid category colors (values are always repeated as text in the legend). */
val ChartPalette = listOf(
    Color(0xFF7C3CFF), Color(0xFFFF3D81), Color(0xFF00C48C), Color(0xFFFFB300),
    Color(0xFF1E90FF), Color(0xFFFF6B2C), Color(0xFFC63DF5), Color(0xFF00C2D6),
    Color(0xFF7ED321), Color(0xFF8A8AB8)
)

/** Dependency-free donut chart. */
@Composable
fun DonutChart(data: List<CategorySpend>, modifier: Modifier = Modifier) {
    val total = data.sumOf { it.amount }.toFloat()
    Canvas(modifier) {
        if (total <= 0f) return@Canvas
        val stroke = size.minDimension * 0.20f
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val gap = if (data.size > 1) 1.5f else 0f
        var start = -90f
        data.forEachIndexed { i, d ->
            val sweep = (d.amount.toFloat() / total) * 360f
            drawArc(
                color = ChartPalette[i % ChartPalette.size],
                startAngle = start + gap / 2f, sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                useCenter = false, topLeft = topLeft, size = Size(diameter, diameter),
                style = Stroke(stroke)
            )
            start += sweep
        }
    }
}
