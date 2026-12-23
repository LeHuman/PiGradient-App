package com.example.ui.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HistoryMetric
import com.example.data.model.HistoryPoint
import com.example.data.model.HistoryRange
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiAccentBlue
import com.example.ui.theme.PiAmber
import com.example.ui.theme.PiBorderSubtle
import com.example.ui.theme.PiCardSurface
import com.example.ui.theme.PiCyan
import com.example.ui.theme.PiElevatedSurface
import com.example.ui.theme.PiEmerald
import com.example.ui.theme.PiSky
import com.example.ui.theme.PiTextMuted
import com.example.ui.theme.PiTextPrimary
import com.example.ui.theme.PiTextPureWhite
import com.example.ui.theme.PiTextSecondary
import com.example.ui.theme.piFilterChipBorder
import com.example.ui.theme.piFilterChipColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryChartCard(
    points: List<HistoryPoint>,
    selectedRange: HistoryRange,
    selectedMetric: HistoryMetric,
    useFahrenheit: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    isConfigured: Boolean,
    onSelectRange: (HistoryRange) -> Unit,
    onSelectMetric: (HistoryMetric) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scrubbedIndex by remember(points, selectedMetric) { mutableStateOf<Int?>(null) }

    val values = remember(points, selectedMetric, useFahrenheit) {
        points.map { pt -> extractMetricValue(pt, selectedMetric, useFahrenheit) }
    }
    val lineColor = metricColor(selectedMetric)
    val unitSuffix = when (selectedMetric) {
        HistoryMetric.TEMP -> if (useFahrenheit) "°F" else "°C"
        else -> selectedMetric.unit
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PiCardSurface,
        border = BorderStroke(1.dp, PiBorderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Historical Trends",
                    style = MaterialTheme.typography.titleMedium,
                    color = PiTextPureWhite,
                    modifier = Modifier.semantics { heading() },
                )
                if (scrubbedIndex != null && scrubbedIndex!! in points.indices) {
                    val idx = scrubbedIndex!!
                    val timeLabel = formatChartTime(points[idx].timestamp, selectedRange)
                    val valStr = formatMetricValue(values[idx], selectedMetric, unitSuffix)
                    Text(
                        text = "$valStr · $timeLabel",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = lineColor,
                    )
                } else if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = PiAccentBlue,
                        )
                        Text(
                            text = "Loading ${selectedRange.label}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = PiTextSecondary,
                        )
                    }
                } else if (values.isNotEmpty()) {
                    val minV = values.min()
                    val maxV = values.max()
                    Text(
                        text = "Min ${formatMetricValue(minV, selectedMetric, "")} · Max ${formatMetricValue(maxV, selectedMetric, unitSuffix)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = PiTextSecondary,
                    )
                }
            }

            // Time-range chips (5m -> 30d)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HistoryRange.entries.forEach { range ->
                    val selected = selectedRange == range
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRange(range) },
                        label = {
                            Text(
                                text = range.label,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                        border = piFilterChipBorder(selected = selected),
                        modifier = Modifier.testTag("history_range_${range.label}"),
                    )
                }
            }

            // Metric selector chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HistoryMetric.entries.forEach { metric ->
                    val selected = selectedMetric == metric
                    val mColor = metricColor(metric)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectMetric(metric) },
                        label = { Text(metric.label, style = MaterialTheme.typography.labelSmall) },
                        colors = piFilterChipColors(
                            unselectedContainer = PiElevatedSurface,
                            selectedAccent = mColor,
                            selectedFill = mColor,
                        ),
                        border = piFilterChipBorder(selected = selected, selectedBorderColor = mColor),
                        modifier = Modifier.testTag("history_metric_${metric.name.lowercase()}"),
                    )
                }
            }

            // Chart body
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .testTag("history_loading_bar"),
                        color = PiAccentBlue,
                        trackColor = PiElevatedSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .background(PiElevatedSurface, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        !isConfigured -> {
                            Text(
                                text = "Connect your PiGradient gateway to view historical charts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PiTextMuted,
                            )
                        }
                        isLoading && points.isEmpty() -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = PiAccentBlue,
                                    modifier = Modifier.semantics {
                                        contentDescription = "Loading historical air quality chart"
                                    },
                                )
                                Text(
                                    text = "Loading ${selectedRange.label} history…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PiTextSecondary,
                                )
                            }
                        }
                        errorMessage != null && points.isEmpty() -> {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PiTextMuted,
                            )
                        }
                        values.size < 2 -> {
                            Text(
                                text = "No historical points recorded in this ${selectedRange.label} window.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PiTextMuted,
                            )
                        }
                        else -> {
                            val thresholdVal = metricThreshold(selectedMetric, useFahrenheit)
                            val minRaw = values.min()
                            val maxRaw = values.max()
                            val span = (maxRaw - minRaw).coerceAtLeast(1.0)
                            val yMin = (minRaw - span * 0.12)
                            val yMax = (maxRaw + span * 0.12)

                            val latestFormatted = formatMetricValue(values.last(), selectedMetric, unitSuffix)
                            val minFormatted = formatMetricValue(minRaw, selectedMetric, unitSuffix)
                            val maxFormatted = formatMetricValue(maxRaw, selectedMetric, unitSuffix)
                            val chartDesc = "${selectedMetric.label} chart over ${selectedRange.label}: latest $latestFormatted, min $minFormatted, max $maxFormatted"

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(146.dp)
                                    .alpha(if (isLoading) 0.45f else 1f)
                                    .semantics { contentDescription = chartDesc }
                                .pointerInput(values) {
                                    detectTapGestures { offset ->
                                        val idx = ((offset.x / size.width) * (values.size - 1))
                                            .roundToInt()
                                            .coerceIn(0, values.lastIndex)
                                        scrubbedIndex = idx
                                    }
                                }
                                .pointerInput(values) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = { scrubbedIndex = null },
                                        onDragCancel = { scrubbedIndex = null },
                                        onHorizontalDrag = { change, _ ->
                                            val idx = ((change.position.x / size.width) * (values.size - 1))
                                                .roundToInt()
                                                .coerceIn(0, values.lastIndex)
                                            scrubbedIndex = idx
                                        },
                                    )
                                },
                        ) {
                            val w = size.width
                            val h = size.height
                            val denom = (yMax - yMin).coerceAtLeast(0.001)

                            fun yFor(v: Double): Float {
                                val norm = ((v - yMin) / denom).toFloat().coerceIn(0f, 1f)
                                return h - (norm * h)
                            }

                            // Optional threshold reference line if inside or close to viewport
                            if (thresholdVal != null && thresholdVal in yMin..yMax) {
                                val ty = yFor(thresholdVal)
                                drawLine(
                                    color = PiAmber.copy(alpha = 0.55f),
                                    start = Offset(0f, ty),
                                    end = Offset(w, ty),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                                )
                            }

                            val linePath = Path()
                            val fillPath = Path()
                            val coords = values.mapIndexed { i, v ->
                                val x = if (values.size == 1) 0f else (i.toFloat() / (values.size - 1)) * w
                                val y = yFor(v)
                                Offset(x, y)
                            }

                            coords.forEachIndexed { idx, pt ->
                                if (idx == 0) {
                                    linePath.moveTo(pt.x, pt.y)
                                    fillPath.moveTo(pt.x, h)
                                    fillPath.lineTo(pt.x, pt.y)
                                } else {
                                    linePath.lineTo(pt.x, pt.y)
                                    fillPath.lineTo(pt.x, pt.y)
                                }
                            }
                            fillPath.lineTo(coords.last().x, h)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lineColor.copy(alpha = 0.28f),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            drawPath(
                                path = linePath,
                                color = lineColor,
                                style = Stroke(
                                    width = 2.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )

                            val activeIdx = scrubbedIndex?.coerceIn(0, coords.lastIndex)
                            if (activeIdx != null) {
                                val pt = coords[activeIdx]
                                drawLine(
                                    color = PiTextPureWhite.copy(alpha = 0.35f),
                                    start = Offset(pt.x, 0f),
                                    end = Offset(pt.x, h),
                                    strokeWidth = 1.dp.toPx(),
                                )
                                drawCircle(
                                    color = lineColor,
                                    radius = 5.dp.toPx(),
                                    center = pt,
                                )
                                    drawCircle(
                                    color = PiTextPureWhite,
                                    radius = 2.5.dp.toPx(),
                                    center = pt,
                                )
                            }
                        }
                    }
                }
            }
            }

            if (points.size >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatChartTime(points.first().timestamp, selectedRange),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = PiTextMuted,
                    )
                    Text(
                        text = "Drag chart to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = PiTextMuted,
                    )
                    Text(
                        text = formatChartTime(points.last().timestamp, selectedRange),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = PiTextMuted,
                    )
                }
            }
        }
    }
}

private fun extractMetricValue(
    pt: HistoryPoint,
    metric: HistoryMetric,
    useFahrenheit: Boolean,
): Double = when (metric) {
    HistoryMetric.AQI_PM25 -> pt.pm02Comp
    HistoryMetric.CO2 -> pt.rco2.toDouble()
    HistoryMetric.TEMP -> if (useFahrenheit) (pt.atmpComp * 9.0 / 5.0) + 32.0 else pt.atmpComp
    HistoryMetric.HUMIDITY -> pt.rhumComp
    HistoryMetric.TVOC -> pt.tvocIndex.toDouble()
    HistoryMetric.NOX -> pt.noxIndex.toDouble()
}

private fun metricColor(metric: HistoryMetric): Color = when (metric) {
    HistoryMetric.AQI_PM25 -> PiEmerald
    HistoryMetric.CO2 -> PiAmber
    HistoryMetric.TEMP -> PiAccentBlue
    HistoryMetric.HUMIDITY -> PiCyan
    HistoryMetric.TVOC -> PiSky
    HistoryMetric.NOX -> PiEmerald
}

private fun metricThreshold(metric: HistoryMetric, useFahrenheit: Boolean): Double? = when (metric) {
    HistoryMetric.AQI_PM25 -> 12.0
    HistoryMetric.CO2 -> 1000.0
    HistoryMetric.TEMP -> if (useFahrenheit) 76.0 else 24.4
    HistoryMetric.HUMIDITY -> 60.0
    HistoryMetric.TVOC -> 150.0
    HistoryMetric.NOX -> 5.0
}

private fun formatMetricValue(v: Double, metric: HistoryMetric, suffix: String): String {
    val num = when (metric) {
        HistoryMetric.CO2, HistoryMetric.TVOC, HistoryMetric.NOX -> v.roundToInt().toString()
        else -> String.format(Locale.US, "%.1f", v)
    }
    return if (suffix.isBlank()) num else "$num $suffix"
}

private fun formatChartTime(epochSec: Long, range: HistoryRange): String {
    if (epochSec <= 0L) return "--"
    val pattern = when (range) {
        HistoryRange.SEVEN_DAYS, HistoryRange.THIRTY_DAYS -> "MM/dd HH:mm"
        else -> "HH:mm"
    }
    return SimpleDateFormat(pattern, Locale.US).format(Date(epochSec * 1000L))
}
