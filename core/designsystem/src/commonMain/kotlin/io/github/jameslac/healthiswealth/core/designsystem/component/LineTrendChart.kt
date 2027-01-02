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
import androidx.compose.ui.geometry.Size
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
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme

private const val MAX_DENSE_POINT_MARKERS = 35
private const val GRID_STEPS = 2
private const val CURSOR_PAD_FACTOR = 0.4f
private const val MIN_MID_AXIS_POINTS = 5

/**
 * Single daily or window data point rendered inside [LineTrendChart].
 *
 * Null [value]s represent missing/unrecorded days and break the polyline cleanly rather than
 * interpolating fabricated readings across gaps.
 */
@Immutable
data class LineTrendPoint(
    val xLabel: String,
    val value: Float?,
    val formattedValue: String,
    val status: HealthStatus = HealthStatus.Optimal,
    val detailNote: String? = null,
    val isHighlightedAnchor: Boolean = false
)

/**
 * Shaded rolling baseline band (`[low]..[high]`) paired with dashed boundary strokes so users can
 * distinguish normal personal variation without relying on color alone.
 */
@Immutable
data class BaselineBandSpec(
    val low: Float,
    val high: Float,
    val label: String,
    val fixedScaleMin: Float? = null,
    val fixedScaleMax: Float? = null
)

/**
 * Presentation & interactivity flags for [LineTrendChart].
 */
@Immutable
data class LineTrendChartOptions(
    val chartHeight: Dp = 156.dp,
    val interactive: Boolean = true,
    val showInspectionBar: Boolean = true,
    val showAxisLabels: Boolean = true,
    val showScaleLabels: Boolean = true,
    val defaultCalloutText: String? = null
)

/**
 * Builds a structured TalkBack / VoiceOver summary for [LineTrendChart] covering timeframe, latest
 * or anchor reading, recorded range, baseline band comparison, and out-of-band anomaly count.
 */
fun buildLineTrendSpeechSummary(
    metricTitle: String,
    windowLabel: String,
    points: List<LineTrendPoint>,
    baselineBand: BaselineBandSpec? = null,
    summaryHeadline: String? = null
): String {
    val recorded = points.filter { it.value != null }
    if (recorded.isEmpty()) {
        return "$metricTitle $windowLabel trend chart: No recorded readings in this window."
    }
    val anchor = recorded.lastOrNull { it.isHighlightedAnchor } ?: recorded.last()
    val minPoint = recorded.minBy { it.value ?: Float.MAX_VALUE }
    val maxPoint = recorded.maxBy { it.value ?: -Float.MAX_VALUE }
    val outOfBandCount = countOutOfBandPoints(recorded, baselineBand)

    return buildList {
        add("$metricTitle $windowLabel trend chart (${recorded.size} of ${points.size} days recorded)")
        if (!summaryHeadline.isNullOrBlank()) add(summaryHeadline)
        add("Anchor ${anchor.xLabel}: ${anchor.formattedValue}")
        add("Range ${minPoint.formattedValue} to ${maxPoint.formattedValue}")
        if (baselineBand != null) {
            add("${baselineBand.label} ($outOfBandCount outside band)")
        } else if (outOfBandCount > 0) {
            add("$outOfBandCount day(s) flagged for attention")
        }
    }.joinToString(". ") + "."
}

private fun countOutOfBandPoints(recorded: List<LineTrendPoint>, baselineBand: BaselineBandSpec?): Int =
    if (baselineBand != null) {
        recorded.count { pt ->
            val v = pt.value ?: false.let { return@count false }
            v < baselineBand.low || v > baselineBand.high
        }
    } else {
        recorded.count { it.status == HealthStatus.Attention }
    }

/**
 * Lightweight Compose Multiplatform `Canvas` multi-day trend line chart with an optional shaded +
 * dashed rolling [baselineBand], non-color anomaly diamond markers, tabular Y/X scale cues,
 * optional scroll-safe horizontal touch scrubbing, and explicit TalkBack / VoiceOver semantics.
 */
@Composable
fun LineTrendChart(
    points: List<LineTrendPoint>,
    accentColor: Color,
    accessibilitySummary: String,
    modifier: Modifier = Modifier,
    baselineBand: BaselineBandSpec? = null,
    options: LineTrendChartOptions = LineTrendChartOptions()
) {
    require(accessibilitySummary.isNotBlank()) {
        "LineTrendChart requires a non-blank accessibilitySummary for TalkBack and VoiceOver."
    }

    var selectedIndex by remember(points) { mutableIntStateOf(-1) }
    val activePoint = points.getOrNull(selectedIndex)
    val validValues = remember(points) { points.mapNotNull { it.value } }
    val scaleBounds = remember(validValues, baselineBand) {
        val bandBounds = if (baselineBand != null) listOf(baselineBand.low, baselineBand.high) else emptyList()
        computeChartScaleBounds(
            values = validValues,
            extraBounds = bandBounds,
            fixedMin = baselineBand?.fixedScaleMin,
            fixedMax = baselineBand?.fixedScaleMax
        )
    }
    val palette = rememberLineTrendPalette(accentColor)
    val spokenState = activePoint?.let { pt ->
        val note = pt.detailNote?.let { ", $it" }.orEmpty()
        "Selected ${pt.xLabel}: ${pt.formattedValue}$note"
    }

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
            val (primaryText, secondaryText) = resolveTrendCalloutTexts(
                points = points,
                activePoint = activePoint,
                baselineBand = baselineBand,
                defaultCalloutText = options.defaultCalloutText
            )
            ChartInspectionCalloutBar(
                primaryText = primaryText,
                secondaryText = secondaryText,
                accentColor = accentColor,
                isInspecting = activePoint != null,
                onClearSelection = { selectedIndex = -1 }
            )
        }

        LineTrendCanvasBox(
            points = points,
            scaleBounds = scaleBounds,
            baselineBand = baselineBand,
            selectedIndex = selectedIndex,
            palette = palette,
            options = options,
            hasValidValues = validValues.isNotEmpty(),
            onSelectIndex = { selectedIndex = it }
        )

        if (options.showAxisLabels && points.isNotEmpty()) {
            val midLabel = if (points.size >= MIN_MID_AXIS_POINTS) points[points.size / 2].xLabel else null
            ChartAxisLabelsRow(
                startLabel = points.first().xLabel,
                middleLabel = midLabel,
                endLabel = points.last().xLabel
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun LineTrendCanvasBox(
    points: List<LineTrendPoint>,
    scaleBounds: ChartScaleBounds,
    baselineBand: BaselineBandSpec?,
    selectedIndex: Int,
    palette: LineTrendPalette,
    options: LineTrendChartOptions,
    hasValidValues: Boolean,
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
                    onSelectIndex(resolveNearestChartIndex(fraction, points.size))
                },
                onTapFraction = { fraction ->
                    val tapped = resolveNearestChartIndex(fraction, points.size)
                    onSelectIndex(if (selectedIndex == tapped) -1 else tapped)
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLineTrendCanvas(
                points = points,
                scaleBounds = scaleBounds,
                baselineBand = baselineBand,
                selectedIndex = selectedIndex,
                palette = palette
            )
        }

        if (options.showScaleLabels && hasValidValues) {
            Text(
                text = formatCompactAxisValue(scaleBounds.max),
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 2.dp)
            )
            Text(
                text = formatCompactAxisValue(scaleBounds.min),
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp)
            )
        }
    }
}

@Composable
private fun rememberLineTrendPalette(accentColor: Color): LineTrendPalette {
    val attentionAccent = HealthTheme.colors.statusAttention.accent
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
    val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    return remember(accentColor, attentionAccent, surfaceColor, gridColor, cursorColor) {
        LineTrendPalette(
            accent = accentColor,
            attention = attentionAccent,
            surface = surfaceColor,
            grid = gridColor,
            cursor = cursorColor
        )
    }
}

private fun resolveTrendCalloutTexts(
    points: List<LineTrendPoint>,
    activePoint: LineTrendPoint?,
    baselineBand: BaselineBandSpec?,
    defaultCalloutText: String?
): Pair<String, String?> {
    val anchor = points.lastOrNull { it.isHighlightedAnchor && it.value != null }
        ?: points.lastOrNull { it.value != null }
    val primaryText = when {
        activePoint != null -> "${activePoint.xLabel} · ${activePoint.formattedValue}"
        !defaultCalloutText.isNullOrBlank() -> defaultCalloutText
        anchor != null -> "${anchor.xLabel} · ${anchor.formattedValue}"
        else -> "No readings in window"
    }
    val secondaryText = when {
        activePoint != null -> activePoint.detailNote ?: activePoint.status.defaultLabel
        baselineBand != null -> baselineBand.label
        else -> anchor?.detailNote
    }
    return primaryText to secondaryText
}

private data class LineTrendPalette(
    val accent: Color,
    val attention: Color,
    val surface: Color,
    val grid: Color,
    val cursor: Color
)

private fun DrawScope.drawLineTrendCanvas(
    points: List<LineTrendPoint>,
    scaleBounds: ChartScaleBounds,
    baselineBand: BaselineBandSpec?,
    selectedIndex: Int,
    palette: LineTrendPalette
) {
    val padX = 7.dp.toPx()
    val padY = 8.dp.toPx()
    val plotWidth = (size.width - padX * 2f).coerceAtLeast(1f)
    val plotHeight = (size.height - padY * 2f).coerceAtLeast(1f)

    fun xForIndex(index: Int): Float = if (points.size <= 1) {
        size.width / 2f
    } else {
        padX + (index.toFloat() / points.lastIndex.toFloat()) * plotWidth
    }

    fun yForValue(value: Float): Float = size.height - padY - scaleBounds.normalize(value) * plotHeight

    val gridDash = StrokePatternCue.Dotted.toPathEffect(1.dp.toPx())
    for (step in 0..GRID_STEPS) {
        val gy = padY + (step.toFloat() / GRID_STEPS.toFloat()) * plotHeight
        drawLine(palette.grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = gridDash)
    }

    if (baselineBand != null && baselineBand.high >= baselineBand.low) {
        drawBaselineBandOverlay(
            topY = yForValue(baselineBand.high),
            bottomY = yForValue(baselineBand.low),
            accentColor = palette.accent
        )
    }

    drawSegmentedTrendPaths(
        points = points,
        xForIndex = ::xForIndex,
        yForValue = ::yForValue,
        bottomY = size.height - padY,
        accentColor = palette.accent
    )

    if (selectedIndex in points.indices) {
        val sx = xForIndex(selectedIndex)
        drawLine(
            color = palette.cursor,
            start = Offset(sx, padY * CURSOR_PAD_FACTOR),
            end = Offset(sx, size.height - padY * CURSOR_PAD_FACTOR),
            strokeWidth = 1.25.dp.toPx(),
            pathEffect = StrokePatternCue.Dashed.toPathEffect(1.dp.toPx())
        )
    }

    drawTrendPointMarkers(points, baselineBand, selectedIndex, ::xForIndex, ::yForValue, palette)
}

private fun DrawScope.drawBaselineBandOverlay(topY: Float, bottomY: Float, accentColor: Color) {
    val bandHeight = (bottomY - topY).coerceAtLeast(2.dp.toPx())
    val fillAlpha = 0.13f
    val borderAlpha = 0.55f
    drawRect(
        color = accentColor.copy(alpha = fillAlpha),
        topLeft = Offset(0f, topY),
        size = Size(size.width, bandHeight)
    )
    val dashEffect = StrokePatternCue.Dashed.toPathEffect(1.dp.toPx())
    drawLine(
        color = accentColor.copy(alpha = borderAlpha),
        start = Offset(0f, topY),
        end = Offset(size.width, topY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = dashEffect
    )
    drawLine(
        color = accentColor.copy(alpha = borderAlpha),
        start = Offset(0f, bottomY),
        end = Offset(size.width, bottomY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = dashEffect
    )
}

private fun DrawScope.drawSegmentedTrendPaths(
    points: List<LineTrendPoint>,
    xForIndex: (Int) -> Float,
    yForValue: (Float) -> Float,
    bottomY: Float,
    accentColor: Color
) {
    val segments = mutableListOf<List<Offset>>()
    var currentSegment = mutableListOf<Offset>()
    points.forEachIndexed { index, point ->
        val v = point.value
        if (v != null && v.isFinite()) {
            currentSegment += Offset(xForIndex(index), yForValue(v))
        } else if (currentSegment.isNotEmpty()) {
            segments += currentSegment
            currentSegment = mutableListOf()
        }
    }
    if (currentSegment.isNotEmpty()) {
        segments += currentSegment
    }

    val fillBrush = Brush.verticalGradient(
        colors = listOf(accentColor.copy(alpha = 0.20f), accentColor.copy(alpha = 0.01f))
    )
    val lineStroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

    for (segment in segments) {
        if (segment.size >= 2) {
            val linePath = Path().apply {
                moveTo(segment.first().x, segment.first().y)
                for (i in 1 until segment.size) {
                    lineTo(segment[i].x, segment[i].y)
                }
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(segment.last().x, bottomY)
                lineTo(segment.first().x, bottomY)
                close()
            }
            drawPath(path = areaPath, brush = fillBrush)
            drawPath(path = linePath, color = accentColor, style = lineStroke)
        }
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawTrendPointMarkers(
    points: List<LineTrendPoint>,
    baselineBand: BaselineBandSpec?,
    selectedIndex: Int,
    xForIndex: (Int) -> Float,
    yForValue: (Float) -> Float,
    palette: LineTrendPalette
) {
    val sparseThreshold = 10
    val showAllDots = points.size <= MAX_DENSE_POINT_MARKERS
    val dotRadius = if (points.size <= sparseThreshold) 3.5.dp.toPx() else 2.6.dp.toPx()
    val diamondRadius = 4.6.dp.toPx()
    val lastValidIdx = points.indexOfLast { it.value != null }

    points.forEachIndexed { index, point ->
        val v = point.value ?: return@forEachIndexed
        val center = Offset(xForIndex(index), yForValue(v))
        val isSelected = index == selectedIndex
        val isAnchor = point.isHighlightedAnchor || index == lastValidIdx
        val isOutOfBand = (baselineBand != null && (v < baselineBand.low || v > baselineBand.high)) ||
            point.status == HealthStatus.Attention

        when {
            isSelected -> {
                drawCircle(color = palette.surface, radius = 6.5.dp.toPx(), center = center)
                drawCircle(
                    color = if (isOutOfBand) palette.attention else palette.accent,
                    radius = 4.8.dp.toPx(),
                    center = center
                )
            }
            isOutOfBand -> {
                drawDiamondMarker(
                    center = center,
                    radiusPx = diamondRadius,
                    fillColor = palette.surface,
                    strokeColor = palette.attention,
                    strokeWidthPx = 1.8.dp.toPx()
                )
            }
            isAnchor -> {
                drawCircle(color = palette.surface, radius = 5.dp.toPx(), center = center)
                drawCircle(color = palette.accent, radius = 3.6.dp.toPx(), center = center)
            }
            showAllDots -> {
                drawCircle(color = palette.accent, radius = dotRadius, center = center)
            }
        }
    }
}

@Preview
@Composable
private fun LineTrendChartPreview() {
    HealthIsWealthTheme {
        Surface {
            val samplePoints = listOf(
                LineTrendPoint("Dec 26", 53f, "53 ms", HealthStatus.Attention, "-9 ms vs 7d"),
                LineTrendPoint("Dec 27", 58f, "58 ms", HealthStatus.Optimal, "-4 ms vs 7d"),
                LineTrendPoint("Dec 28", 61f, "61 ms", HealthStatus.Optimal, "-1 ms vs 7d"),
                LineTrendPoint("Dec 29", 63f, "63 ms", HealthStatus.Optimal, "+1 ms vs 7d"),
                LineTrendPoint("Dec 30", 60f, "60 ms", HealthStatus.Optimal, "-2 ms vs 7d"),
                LineTrendPoint("Dec 31", 64f, "64 ms", HealthStatus.Optimal, "+2 ms vs 7d"),
                LineTrendPoint("Jan 1", 66f, "66 ms", HealthStatus.Optimal, "+4 ms vs 7d", isHighlightedAnchor = true)
            )
            val band = BaselineBandSpec(low = 57f, high = 68f, label = "Baseline 57–68 ms")
            LineTrendChart(
                points = samplePoints,
                accentColor = HealthTheme.colors.vitals.accent,
                baselineBand = band,
                accessibilitySummary = buildLineTrendSpeechSummary(
                    metricTitle = "Overnight HRV",
                    windowLabel = "7D",
                    points = samplePoints,
                    baselineBand = band
                ),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
