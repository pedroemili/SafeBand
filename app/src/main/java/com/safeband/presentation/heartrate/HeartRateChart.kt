package com.safeband.presentation.heartrate

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safeband.R
import com.safeband.domain.model.HeartRateMeasurement
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val chartTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("es"))

@Composable
fun HeartRateChart(
    measurements: List<HeartRateMeasurement>,
    modifier: Modifier = Modifier,
) {
    val points = remember(measurements) { measurements.sortedBy { it.measuredAtEpochMillis } }
    val lineColor = MaterialTheme.colorScheme.primary
    val pointColor = MaterialTheme.colorScheme.tertiary
    val axisColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val bpmUnit = stringResource(R.string.heart_bpm_unit)

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.heart_chart_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (points.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.heart_chart_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.heart_chart_empty_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val minimum = points.minOf { it.bpm }
                val maximum = points.maxOf { it.bpm }
                val chartDescription = stringResource(
                    R.string.heart_chart_description,
                    points.size,
                    minimum,
                    maximum,
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .semantics { contentDescription = chartDescription },
                ) {
                    val left = 48.dp.toPx()
                    val right = size.width - 10.dp.toPx()
                    val top = 28.dp.toPx()
                    val bottom = size.height - 34.dp.toPx()
                    if (right <= left || bottom <= top) return@Canvas

                    val dataPadding = if (minimum == maximum) {
                        5f
                    } else {
                        ((maximum - minimum) * 0.1f).coerceAtLeast(2f)
                    }
                    val yMinimum = (minimum - dataPadding).coerceAtLeast(0f)
                    val yMaximum = maximum + dataPadding
                    val yRange = (yMaximum - yMinimum).coerceAtLeast(1f)
                    val firstTimestamp = points.first().measuredAtEpochMillis
                    val lastTimestamp = points.last().measuredAtEpochMillis
                    val timeRange = lastTimestamp - firstTimestamp

                    fun yFor(bpm: Int): Float =
                        bottom - ((bpm - yMinimum) / yRange) * (bottom - top)

                    val plottedPoints = points.mapIndexed { index, measurement ->
                        val fraction = when {
                            points.size == 1 -> 0.5f
                            timeRange > 0L -> {
                                (measurement.measuredAtEpochMillis - firstTimestamp).toFloat() /
                                    timeRange.toFloat()
                            }
                            else -> index.toFloat() / (points.size - 1).toFloat()
                        }
                        Offset(
                            x = left + fraction.coerceIn(0f, 1f) * (right - left),
                            y = yFor(measurement.bpm),
                        )
                    }

                    drawLine(
                        color = axisColor.copy(alpha = 0.25f),
                        start = Offset(left, top),
                        end = Offset(right, top),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = axisColor.copy(alpha = 0.25f),
                        start = Offset(left, (top + bottom) / 2f),
                        end = Offset(right, (top + bottom) / 2f),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = axisColor,
                        start = Offset(left, top),
                        end = Offset(left, bottom),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = axisColor,
                        start = Offset(left, bottom),
                        end = Offset(right, bottom),
                        strokeWidth = 1.dp.toPx(),
                    )

                    if (plottedPoints.size > 1) {
                        val path = Path().apply {
                            plottedPoints.forEachIndexed { index, point ->
                                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    plottedPoints.forEach { point ->
                        drawCircle(
                            color = pointColor,
                            radius = 3.5.dp.toPx(),
                            center = point,
                        )
                    }

                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = labelColor.toArgb()
                        textSize = 11.sp.toPx()
                    }
                    drawContext.canvas.nativeCanvas.apply {
                        labelPaint.textAlign = Paint.Align.RIGHT
                        drawText(
                            yMaximum.roundToInt().toString(),
                            left - 7.dp.toPx(),
                            top + 4.dp.toPx(),
                            labelPaint,
                        )
                        drawText(
                            yMinimum.roundToInt().toString(),
                            left - 7.dp.toPx(),
                            bottom,
                            labelPaint,
                        )
                        labelPaint.textAlign = Paint.Align.LEFT
                        drawText(bpmUnit, left, 13.dp.toPx(), labelPaint)
                        drawText(
                            formatChartTime(firstTimestamp),
                            left,
                            size.height - 8.dp.toPx(),
                            labelPaint,
                        )
                        if (points.size > 1) {
                            labelPaint.textAlign = Paint.Align.RIGHT
                            drawText(
                                formatChartTime(lastTimestamp),
                                right,
                                size.height - 8.dp.toPx(),
                                labelPaint,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatChartTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(chartTimeFormatter)
