package com.fadileledath.runtimeinsights.ui

import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadileledath.runtimeinsights.data.UsageAnalysis
import com.fadileledath.runtimeinsights.data.WeeklyUsage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable internal fun HistogramChart(a: UsageAnalysis) {
    val accent = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelPaint = remember(labelColor) { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { this.color = labelColor.toArgb() } }
    Canvas(Modifier.fillMaxSize()) {
    val maximum = (a.histogram.maxOrNull() ?: 1).toFloat().coerceAtLeast(1f)
    val plot = drawAxes(a.histogramMaxMinutes.toFloat(), maximum, { "${it.roundToInt()}m" }, { it.roundToInt().toString() }, gridColor = gridColor, labelPaint = labelPaint)
    val barWidth = plot.width / a.histogram.size
    a.histogram.forEachIndexed { index, count ->
        val height = plot.height * count / maximum
        drawRect(accent, Offset(plot.left + index * barWidth + 2.dp.toPx(), plot.bottom - height), androidx.compose.ui.geometry.Size((barWidth - 4.dp.toPx()).coerceAtLeast(1f), height))
    }
    }
}

@Composable internal fun WeeklyUsageChart(weeks: List<WeeklyUsage>) {
    val accent = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelPaint = remember(labelColor) { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { this.color = labelColor.toArgb() } }
    Canvas(Modifier.fillMaxSize()) {
    if (weeks.isEmpty()) return@Canvas
    val maximum = (weeks.maxOfOrNull { it.durationMs } ?: 1L).toFloat().coerceAtLeast(1f)
    val plot = drawAxes(
        xMaximum = (weeks.size - 1).coerceAtLeast(1).toFloat(),
        yMaximum = maximum,
        xLabel = { index -> weekLabel(weeks[index.roundToInt().coerceIn(0, weeks.lastIndex)].weekStart) },
        yLabel = { duration(it.toLong()) },
        gridColor = gridColor, labelPaint = labelPaint,
    )
    val slotWidth = plot.width / weeks.size
    val barWidth = (slotWidth * 0.62f).coerceAtLeast(2.dp.toPx())
    weeks.forEachIndexed { index, week ->
        val height = plot.height * week.durationMs / maximum
        drawRect(
            accent,
            Offset(plot.left + index * slotWidth + (slotWidth - barWidth) / 2, plot.bottom - height),
            androidx.compose.ui.geometry.Size(barWidth, height),
        )
    }
    }
}

@Composable internal fun LineChart(values: List<Float>, color: Color, maximum: Float, reliableThrough: Int? = null, yLabel: (Float) -> String) {
    val accent = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelPaint = remember(labelColor) { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { this.color = labelColor.toArgb() } }
    Canvas(Modifier.fillMaxSize()) {
    val xMaximum = (values.size - 1).coerceAtLeast(1).toFloat()
    val plot = drawAxes(xMaximum, maximum, { "${it.roundToInt()}m" }, yLabel, reliableThrough?.toFloat(), gridColor, labelPaint)
    if (values.size < 2) return@Canvas
    val step = plot.width / (values.size - 1)
    for (index in 0 until values.lastIndex) {
        val first = values[index]; val second = values[index + 1]
        val segmentColor = if (reliableThrough != null && index >= reliableThrough) color.copy(alpha = 0.35f) else color
        drawLine(segmentColor, Offset(plot.left + index * step, plot.bottom - (first / maximum) * plot.height), Offset(plot.left + (index + 1) * step, plot.bottom - (second / maximum) * plot.height), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    }
    }
}

private data class ChartPlot(val left: Float, val top: Float, val width: Float, val height: Float) { val bottom get() = top + height }

private fun DrawScope.drawAxes(xMaximum: Float, yMaximum: Float, xLabel: (Float) -> String, yLabel: (Float) -> String, reliableThrough: Float? = null, gridColor: Color, labelPaint: AndroidPaint): ChartPlot {
    val left = 46.dp.toPx(); val top = 8.dp.toPx(); val right = 8.dp.toPx(); val bottom = 24.dp.toPx()
    val plot = ChartPlot(left, top, (size.width - left - right).coerceAtLeast(1f), (size.height - top - bottom).coerceAtLeast(1f))
    val axisColor = Color(labelPaint.color)
    val supportedUntil = reliableThrough?.takeIf { it >= 0 }?.coerceIn(0f, xMaximum)
    if (supportedUntil != null) {
        val boundaryX = plot.left + plot.width * supportedUntil / xMaximum
        drawRect(Color(0xFF2E7D32).copy(alpha = 0.10f), Offset(plot.left, plot.top), androidx.compose.ui.geometry.Size(boundaryX - plot.left, plot.height))
        drawLine(Color(0xFF1B5E20), Offset(boundaryX, plot.top), Offset(boundaryX, plot.bottom), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        drawChartLabel("15+ sessions", plot.left + 4.dp.toPx(), plot.top + 12.dp.toPx(), AndroidPaint.Align.LEFT, labelPaint)
    }
    for (tick in 0..4) {
        val fraction = tick / 4f; val x = plot.left + plot.width * fraction; val y = plot.bottom - plot.height * fraction
        drawLine(gridColor, Offset(plot.left, y), Offset(plot.left + plot.width, y), 1.dp.toPx())
        drawLine(axisColor, Offset(x, plot.bottom), Offset(x, plot.bottom + 4.dp.toPx()), 1.dp.toPx())
        drawLine(axisColor, Offset(plot.left - 4.dp.toPx(), y), Offset(plot.left, y), 1.dp.toPx())
        drawChartLabel(xLabel(xMaximum * fraction), x, plot.bottom + 15.dp.toPx(), AndroidPaint.Align.CENTER, labelPaint)
        drawChartLabel(yLabel(yMaximum * fraction), plot.left - 7.dp.toPx(), y + 3.dp.toPx(), AndroidPaint.Align.RIGHT, labelPaint)
    }
    drawLine(axisColor, Offset(plot.left, plot.top), Offset(plot.left, plot.bottom), 1.dp.toPx())
    drawLine(axisColor, Offset(plot.left, plot.bottom), Offset(plot.left + plot.width, plot.bottom), 1.dp.toPx())
    return plot
}

private fun DrawScope.drawChartLabel(text: String, x: Float, y: Float, align: AndroidPaint.Align, paint: AndroidPaint) = drawIntoCanvas { canvas ->
    canvas.nativeCanvas.drawText(text, x, y, paint.apply { textSize = 10.sp.toPx(); textAlign = align })
}

private fun weekLabel(weekStart: Long): String = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(weekStart))
