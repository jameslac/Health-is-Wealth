package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import kotlin.math.abs

private const val CURSOR_PAD_FACTOR = 0.4f
private const val SINGLE_POINT_CENTER_FRACTION = 0.5f
private const val MIN_MID_TIME_POINTS = 3

/**
 * Single continuous time-series sample rendered inside [IntradayCurveChart] (e.g., 24-hour Body
 * Battery charge/drain, intraday Heart Rate, overnight HRV curve, or workout `.FIT` stream).
 */
@Immutable
data class IntradayCurvePoint(
    val elapsedFraction: Float,
    val timeLabel: String,
    val value: Float,
    val formattedValue: String,
    val footnote: String? = null
)

/**
 * Dashed or dotted horizontal reference line rendered across [IntradayCurveChart] (e.g., Resting HR,
 * workout Average HR, or Zone 4 threshold).
 */
@Immutable
data class IntradayReferenceLine(
    val value: Float,
    val label: String,
    val patternCue: StrokePatternCue = StrokePatternCue.Dashed
)

/**
 * Presentation & scale flags for [IntradayCurveChart].
 */
@Immutable
data class IntradayCurveChartOptions(
    val chartHeight: Dp = 152.dp,
    val interactive: Boolean = true,
    val showInspectionBar: Boolean = true,
    val fixedScaleMin: Float? = null,
    val fixedScaleMax: Float? = null,
    val defaultCalloutText: String? = null,
    val referenceLines: List<IntradayReferenceLine> = emptyList()
)

/**
 * Finds the nearest [IntradayCurvePoint] index for normalized horizontal pointer position
 * [xFraction] (`0f..1f`), or `-1` when [points] is empty.
 */
fun resolveNearestCurvePointIndex(xFraction: Float, points: List<IntradayCurvePoint>): Int {
    if (points.isEmpty()) return -1
    val clamped = xFraction.coerceIn(0f, 1f)
    return points.indices.minBy { idx ->
        abs(points[idx].elapsedFraction.coerceIn(0f, 1f) - clamped)
    }
}

/**
 * Builds a structured TalkBack / VoiceOver summary for [IntradayCurveChart] announcing start/end
 * time bounds, peak, low, latest value, and reference lines.
 */
fun buildIntradayCurveSpeechSummary(
    seriesTitle: String,
    points: List<IntradayCurvePoint>,
    referenceLines: List<IntradayReferenceLine> = emptyList()
): String {
    if (points.isEmpty()) {
        return "$seriesTitle intraday curve: No time-series samples recorded."
    }
    val first = points.first()
    val last = points.last()
    val peak = points.maxBy { it.value }
    val low = points.minBy { it.value }

    return buildList {
        add("$seriesTitle intraday curve (${points.size} samples, ${first.timeLabel} to ${last.timeLabel})")
        add("Start ${first.formattedValue}, Peak ${peak.formattedValue} at ${peak.timeLabel}")
        add("Low ${low.formattedValue} at ${low.timeLabel}, End ${last.formattedValue}")
        for (ref in referenceLines) {
            add("Reference: ${ref.label}")
        }
    }.joinToString(". ") + "."
}

/**
 * Continuous time-series `Canvas` curve chart for 24-hour energy/HR curves and `.FIT` workout
 * streams, pairing colorblind-safe strokes with upward/downward peak & trough triangle markers,
 * dashed/dotted reference thresholds, scroll-safe horizontal scrubbing, and screen-reader semantics.
 */
@Composable
fun IntradayCurveChart(
    points: List<IntradayCurvePoint>,
    accentColor: Color,
    accessibilitySummary: String,
    modifier: Modifier = Modifier,
    options: IntradayCurveChartOptions = IntradayCurveChartOptions()
) {
    require(accessibilitySummary.isNotBlank()) {
        "IntradayCurveChart requires a non-blank accessibilitySummary for TalkBack and VoiceOver."
    }

    var selectedIndex by remember(points) { mutableIntStateOf(-1) }
    val activePoint = points.getOrNull(selectedIndex)
    val scaleBounds = remember(points, options.fixedScaleMin, options.fixedScaleMax, options.referenceLines) {
        computeChartScaleBounds(
            values = points.map { it.value },
            extraBounds = options.referenceLines.map { it.value },
            fixedMin = options.fixedScaleMin,
            fixedMax = options.fixedScaleMax
        )
    }
    val palette = rememberIntradayPalette(accentColor)
    val spokenState = formatActiveCurvePointState(activePoint)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilitySummary
                if (spokenState != null) {
                    stateDescription = spokenState
                }
            },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (options.showInspectionBar) {
            val (primary, secondary) = resolveIntradayCalloutTexts(
                points = points,
                activePoint = activePoint,
                selectedIndex = selectedIndex,
                options = options
            )
            ChartInspectionCalloutBar(
                primaryText = primary,
                secondaryText = secondary,
                accentColor = accentColor,
                isInspecting = activePoint != null,
                onClearSelection = { selectedIndex = -1 }
            )
        }

        IntradayCurveCanvasBox(
            points = points,
            scaleBounds = scaleBounds,
            selectedIndex = selectedIndex,
            palette = palette,
            options = options,
            onSelectIndex = { selectedIndex = it }
        )

        if (points.isNotEmpty()) {
            val midLabel = if (points.size >= MIN_MID_TIME_POINTS) points[points.size / 2].timeLabel else null
            ChartAxisLabelsRow(
                startLabel = points.first().timeLabel,
                middleLabel = midLabel,
                endLabel = points.last().timeLabel
            )
        }
    }
}

@Composable
private fun IntradayCurveCanvasBox(
    points: List<IntradayCurvePoint>,
    scaleBounds: ChartScaleBounds,
    selectedIndex: Int,
    palette: IntradayCurvePalette,
    options: IntradayCurveChartOptions,
    onSelectIndex: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(options.chartHeight)
            .chartHorizontalScrub(
                enabled = options.interactive && points.isNotEmpty(),
                key = points,
                onScrubFraction = { fraction ->
                    onSelectIndex(resolveNearestCurvePointIndex(fraction, points))
                },
                onTapFraction = { fraction ->
                    val tapped = resolveNearestCurvePointIndex(fraction, points)
                    onSelectIndex(if (selectedIndex == tapped) -1 else tapped)
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntradayCurveCanvas(
                points = points,
                scaleBounds = scaleBounds,
                referenceLines = options.referenceLines,
                selectedIndex = selectedIndex,
                palette = palette
            )
        }

        if (points.isNotEmpty()) {
            Text(
                text = formatCompactAxisValue(scaleBounds.max),
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 2.dp)
            )
            Text(
                text = formatCompactAxisValue(scaleBounds.min),
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp)
            )
        }
    }
}

@Composable
private fun rememberIntradayPalette(accentColor: Color): IntradayCurvePalette {
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
    val refStrokeColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
    val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    val peakAccent = HealthTheme.colors.statusOptimal.accent
    val lowAccent = HealthTheme.colors.statusModerate.accent
    return remember(accentColor, surfaceColor, gridColor, refStrokeColor, cursorColor, peakAccent, lowAccent) {
        IntradayCurvePalette(
            accent = accentColor,
            peak = peakAccent,
            low = lowAccent,
            surface = surfaceColor,
            grid = gridColor,
            reference = refStrokeColor,
            cursor = cursorColor
        )
    }
}

private fun formatActiveCurvePointState(activePoint: IntradayCurvePoint?): String? = activePoint?.let { pt ->
    val note = pt.footnote?.let { ", $it" }.orEmpty()
    "Selected ${pt.timeLabel}: ${pt.formattedValue}$note"
}

private fun resolveIntradayCalloutTexts(
    points: List<IntradayCurvePoint>,
    activePoint: IntradayCurvePoint?,
    selectedIndex: Int,
    options: IntradayCurveChartOptions
): Pair<String, String?> {
    val peak = points.maxByOrNull { it.value }
    val low = points.minByOrNull { it.value }
    val primary = when {
        activePoint != null -> "${activePoint.timeLabel} · ${activePoint.formattedValue}"
        !options.defaultCalloutText.isNullOrBlank() -> options.defaultCalloutText
        peak != null && low != null ->
            "▲ Peak ${peak.formattedValue} (${peak.timeLabel}) · ▼ Low ${low.formattedValue}"
        else -> "No samples recorded"
    }
    val secondary = when {
        activePoint != null -> activePoint.footnote ?: "Sample ${selectedIndex + 1}/${points.size}"
        options.referenceLines.isNotEmpty() -> options.referenceLines.first().label
        points.isNotEmpty() -> "End ${points.last().formattedValue}"
        else -> null
    }
    return primary to secondary
}

private data class IntradayCurvePalette(
    val accent: Color,
    val peak: Color,
    val low: Color,
    val surface: Color,
    val grid: Color,
    val reference: Color,
    val cursor: Color
)

private fun DrawScope.drawIntradayCurveCanvas(
    points: List<IntradayCurvePoint>,
    scaleBounds: ChartScaleBounds,
    referenceLines: List<IntradayReferenceLine>,
    selectedIndex: Int,
    palette: IntradayCurvePalette
) {
    val padX = 7.dp.toPx()
    val padY = 8.dp.toPx()
    val plotWidth = (size.width - padX * 2f).coerceAtLeast(1f)
    val plotHeight = (size.height - padY * 2f).coerceAtLeast(1f)

    fun xForFraction(fraction: Float): Float = padX + fraction.coerceIn(0f, 1f) * plotWidth
    fun yForValue(value: Float): Float = size.height - padY - scaleBounds.normalize(value) * plotHeight

    drawCurveGridAndReferences(padY, plotHeight, referenceLines, ::yForValue, palette)
    if (points.isEmpty()) return

    val offsets = points.mapIndexed { idx, pt ->
        val fallback = if (points.size <= 1) SINGLE_POINT_CENTER_FRACTION else idx.toFloat() / points.lastIndex
        val frac = if (pt.elapsedFraction.isFinite()) pt.elapsedFraction else fallback
        Offset(xForFraction(frac), yForValue(pt.value))
    }

    drawCurvePathAndExtrema(points, offsets, size.height - padY, palette)

    if (selectedIndex in offsets.indices) {
        val activeCenter = offsets[selectedIndex]
        drawLine(
            color = palette.cursor,
            start = Offset(activeCenter.x, padY * CURSOR_PAD_FACTOR),
            end = Offset(activeCenter.x, size.height - padY * CURSOR_PAD_FACTOR),
            strokeWidth = 1.25.dp.toPx(),
            pathEffect = StrokePatternCue.Dashed.toPathEffect(1.dp.toPx())
        )
        drawCircle(color = palette.surface, radius = 6.5.dp.toPx(), center = activeCenter)
        drawCircle(color = palette.accent, radius = 4.8.dp.toPx(), center = activeCenter)
    }
}

private fun DrawScope.drawCurveGridAndReferences(
    padY: Float,
    plotHeight: Float,
    referenceLines: List<IntradayReferenceLine>,
    yForValue: (Float) -> Float,
    palette: IntradayCurvePalette
) {
    val gridDash = StrokePatternCue.Dotted.toPathEffect(1.dp.toPx())
    for (step in 0..2) {
        val gy = padY + (step.toFloat() / 2f) * plotHeight
        drawLine(palette.grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = gridDash)
    }
    for (ref in referenceLines) {
        val ry = yForValue(ref.value)
        drawLine(
            color = palette.reference,
            start = Offset(0f, ry),
            end = Offset(size.width, ry),
            strokeWidth = 1.3.dp.toPx(),
            pathEffect = ref.patternCue.toPathEffect(1.dp.toPx())
        )
    }
}

private fun DrawScope.drawCurvePathAndExtrema(
    points: List<IntradayCurvePoint>,
    offsets: List<Offset>,
    bottomY: Float,
    palette: IntradayCurvePalette
) {
    if (offsets.size >= 2) {
        val curvePath = Path().apply {
            moveTo(offsets.first().x, offsets.first().y)
            for (i in 1 until offsets.size) {
                lineTo(offsets[i].x, offsets[i].y)
            }
        }
        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(offsets.last().x, bottomY)
            lineTo(offsets.first().x, bottomY)
            close()
        }
        val topFillAlpha = 0.22f
        val bottomFillAlpha = 0.01f
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(palette.accent.copy(alpha = topFillAlpha), palette.accent.copy(alpha = bottomFillAlpha))
            )
        )
        drawPath(
            path = curvePath,
            color = palette.accent,
            style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    val peakIndex = points.indices.maxBy { points[it].value }
    val lowIndex = points.indices.minBy { points[it].value }
    if (points[peakIndex].value > points[lowIndex].value) {
        drawTriangleExtremumMarker(offsets[peakIndex], 4.6.dp.toPx(), true, palette.peak, palette.surface)
        drawTriangleExtremumMarker(offsets[lowIndex], 4.6.dp.toPx(), false, palette.low, palette.surface)
    }
    drawCircle(color = palette.surface, radius = 4.5.dp.toPx(), center = offsets.last())
    drawCircle(color = palette.accent, radius = 3.2.dp.toPx(), center = offsets.last())
}

@Preview
@Composable
private fun IntradayCurveChartPreview() {
    HealthIsWealthTheme {
        Surface {
            val points = listOf(
                IntradayCurvePoint(0.00f, "00:00", 61f, "61 / 100", "Sleep recharge"),
                IntradayCurvePoint(0.15f, "03:30", 74f, "74 / 100", "Deep sleep charge"),
                IntradayCurvePoint(0.29f, "07:00", 89f, "89 / 100", "Morning peak"),
                IntradayCurvePoint(0.42f, "10:00", 63f, "63 / 100", "Post-tempo run"),
                IntradayCurvePoint(0.62f, "15:00", 51f, "51 / 100", "Afternoon steady"),
                IntradayCurvePoint(0.83f, "20:00", 43f, "43 / 100", "Evening wind-down"),
                IntradayCurvePoint(1.00f, "24:00", 39f, "39 / 100", "End of day")
            )
            IntradayCurveChart(
                points = points,
                accentColor = HealthTheme.colors.recovery.accent,
                accessibilitySummary = buildIntradayCurveSpeechSummary("Body Battery", points),
                options = IntradayCurveChartOptions(
                    fixedScaleMin = 0f,
                    fixedScaleMax = 100f
                ),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
