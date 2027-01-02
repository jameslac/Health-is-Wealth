package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme

private const val GAUGE_START_ANGLE = 145f
private const val GAUGE_MAX_SWEEP = 250f
private const val MAX_PILLAR_SCORE = 100f
private const val MIN_SPARKBAR_RATIO = 0.20f
private const val COMPACT_STROKE_SCALE = 0.88f

private val TIGHT_CENTERED_LINE_HEIGHT_STYLE = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both
)

/**
 * Single segment in a [ProportionalStageBar] (e.g., sleep stage or heart-rate training zone).
 */
@Immutable
data class ProportionalSegment(val fraction: Float, val color: Color)

/**
 * Open `250°` radial arc pillar gauge pairing a bold tabular score (`0..100` or `—` when `null`)
 * with tight uppercase micro-labeling, non-color status icon + label, and TalkBack / VoiceOver
 * `contentDescription` + `stateDescription`.
 */
@Composable
fun RadialPillarGauge(
    label: String,
    score: Int?,
    status: HealthStatus,
    statusText: String,
    modifier: Modifier = Modifier,
    accentColor: Color = status.colors().accent,
    diameter: Dp = 96.dp,
    strokeWidth: Dp = 8.dp,
    accessibilitySummary: String? = null,
    onClick: (() -> Unit)? = null
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val clampedProgress = normalizeFraction(
        value = score?.toFloat() ?: 0f,
        min = 0f,
        max = MAX_PILLAR_SCORE
    )
    val scoreDisplay = score?.toString() ?: "—"
    val spokenState = if (score != null) "$score out of 100, $statusText" else statusText
    val spokenContent = accessibilitySummary ?: "$label pillar: $spokenState."
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .then(clickModifier)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .semantics(mergeDescendants = true) {
                if (onClick != null) {
                    role = Role.Button
                }
                contentDescription = spokenContent
                stateDescription = spokenState
            },
        contentAlignment = Alignment.TopCenter
    ) {
        val resolvedDiameter = minOf(diameter, maxWidth)
        val isCompactDial = resolvedDiameter < 86.dp
        val resolvedStroke = if (isCompactDial) strokeWidth * COMPACT_STROKE_SCALE else strokeWidth

        Box(
            modifier = Modifier
                .width(resolvedDiameter)
                .height(resolvedDiameter + 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(resolvedDiameter)
                    .align(Alignment.TopCenter),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokePx = resolvedStroke.toPx()
                    val arcRadius = (size.minDimension - strokePx) / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val topLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                    drawArc(
                        color = trackColor,
                        startAngle = GAUGE_START_ANGLE,
                        sweepAngle = GAUGE_MAX_SWEEP,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (score != null && clampedProgress > 0f) {
                        drawArc(
                            color = accentColor,
                            startAngle = GAUGE_START_ANGLE,
                            sweepAngle = GAUGE_MAX_SWEEP * clampedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                RadialPillarCenterText(
                    scoreDisplay = scoreDisplay,
                    label = label,
                    resolvedDiameter = resolvedDiameter,
                    isCompactDial = isCompactDial
                )
            }

            Row(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = status.icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun RadialPillarCenterText(scoreDisplay: String, label: String, resolvedDiameter: Dp, isCompactDial: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = (-4).dp)
    ) {
        val numericStyle = when {
            resolvedDiameter >= 104.dp ->
                HealthTheme.numericTypography.heroMetric.copy(
                    fontSize = 30.sp,
                    lineHeight = 32.sp,
                    lineHeightStyle = TIGHT_CENTERED_LINE_HEIGHT_STYLE
                )
            isCompactDial ->
                HealthTheme.numericTypography.cardMetric.copy(
                    fontSize = 20.sp,
                    lineHeight = 22.sp,
                    lineHeightStyle = TIGHT_CENTERED_LINE_HEIGHT_STYLE
                )
            else ->
                HealthTheme.numericTypography.cardMetric.copy(
                    fontSize = 23.sp,
                    lineHeight = 25.sp,
                    lineHeightStyle = TIGHT_CENTERED_LINE_HEIGHT_STYLE
                )
        }
        Text(
            text = scoreDisplay,
            style = numericStyle,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (isCompactDial) 7.5.sp else 8.5.sp,
                lineHeight = if (isCompactDial) 9.sp else 10.sp,
                letterSpacing = 0.3.sp,
                lineHeightStyle = TIGHT_CENTERED_LINE_HEIGHT_STYLE
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Horizontal baseline range micro-visual displaying a shaded normal band
 * ([bandStartFraction]..[bandEndFraction]) and a high-contrast marker pin at [markerFraction].
 */
@Composable
fun BaselineRangeTrack(
    markerFraction: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    bandStartFraction: Float = 0.25f,
    bandEndFraction: Float = 0.75f,
    bandTint: Color = accentColor.copy(alpha = 0.28f),
    accessibilityDescription: String? = null
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val pinBorderColor = MaterialTheme.colorScheme.surfaceContainerLow
    val semModifier = applyMicroVisualSemantics(accessibilityDescription)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .then(semModifier)
    ) {
        val barHeight = 6.dp.toPx()
        val barTop = (size.height - barHeight) / 2f
        val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barHeight),
            cornerRadius = radius
        )

        val safeStart = bandStartFraction.coerceIn(0f, 1f)
        val safeEnd = bandEndFraction.coerceIn(safeStart, 1f)
        if (safeEnd > safeStart) {
            drawRoundRect(
                color = bandTint,
                topLeft = Offset(size.width * safeStart, barTop),
                size = Size(size.width * (safeEnd - safeStart), barHeight),
                cornerRadius = radius
            )
        }

        val pinRadius = 5.dp.toPx()
        val haloRadius = pinRadius + 1.5.dp.toPx()
        val maxPinX = (size.width - haloRadius).coerceAtLeast(haloRadius)
        val pinX = haloRadius + (maxPinX - haloRadius) * markerFraction.coerceIn(0f, 1f)
        val pinCenter = Offset(pinX, size.height / 2f)
        drawCircle(color = pinBorderColor, radius = haloRadius, center = pinCenter)
        drawCircle(color = accentColor, radius = pinRadius, center = pinCenter)
    }
}

/**
 * Compact 7-day trailing mini-sparkbars highlighting the final (selected day) bar in [accentColor]
 * against muted historical bars.
 */
@Composable
fun TrailingSparkBars(
    values: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    barHeight: Dp = 26.dp,
    accessibilityDescription: String? = null
) {
    val mutedBarColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val normalized = normalizeSparkBars(values)
    val semModifier = applyMicroVisualSemantics(accessibilityDescription)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .then(semModifier)
    ) {
        if (normalized.isEmpty()) return@Canvas
        val gapPx = 3.dp.toPx()
        val count = normalized.size
        val totalGaps = gapPx * (count - 1).coerceAtLeast(0)
        val barWidth = ((size.width - totalGaps) / count.toFloat()).coerceAtLeast(2f)
        val corner = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

        normalized.forEachIndexed { index, ratio ->
            val h = (size.height * ratio).coerceAtLeast(4.dp.toPx())
            val x = index * (barWidth + gapPx)
            val y = size.height - h
            val isLatest = index == normalized.lastIndex
            drawRoundRect(
                color = if (isLatest) accentColor else mutedBarColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Multi-segment proportional horizontal bar used for 4-stage sleep proportions and 5-zone workout
 * heart-rate distributions.
 */
@Composable
fun ProportionalStageBar(
    segments: List<ProportionalSegment>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 8.dp,
    accessibilityDescription: String? = null
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeSegments = segments.filter { it.fraction > 0f }
    val total = activeSegments.sumOf { it.fraction.toDouble() }.toFloat()
    val semModifier = applyMicroVisualSemantics(accessibilityDescription)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(percent = 50))
            .then(semModifier)
    ) {
        if (activeSegments.isEmpty() || total <= 0f) {
            drawRect(color = trackColor)
            return@Canvas
        }
        val gapPx = 2.dp.toPx()
        val totalGap = gapPx * (activeSegments.size - 1).coerceAtLeast(0)
        val availableWidth = (size.width - totalGap).coerceAtLeast(1f)
        var cursorX = 0f

        activeSegments.forEachIndexed { index, segment ->
            val w = availableWidth * (segment.fraction / total)
            drawRoundRect(
                color = segment.color,
                topLeft = Offset(cursorX, 0f),
                size = Size(w.coerceAtLeast(1f), size.height),
                cornerRadius = CornerRadius(size.height / 3f, size.height / 3f)
            )
            cursorX += w + if (index < activeSegments.lastIndex) gapPx else 0f
        }
    }
}

/**
 * Compact intraday area + polyline sparkline for continuous Tier 2 signals (such as 24-hour
 * `Body Battery` charge/drain curves) with an endpoint marker.
 */
@Composable
fun CompactSparkline(
    points: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    minScale: Float = 0f,
    maxScale: Float = 100f,
    chartHeight: Dp = 36.dp,
    accessibilityDescription: String? = null
) {
    val semModifier = applyMicroVisualSemantics(accessibilityDescription)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(chartHeight)
            .then(semModifier)
    ) {
        if (points.size < 2) return@Canvas
        val endDotRadiusPx = 3.dp.toPx()
        val padX = endDotRadiusPx + 1.dp.toPx()
        val padY = 4.dp.toPx()
        val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableHeight = (size.height - padY * 2f).coerceAtLeast(1f)
        val range = (maxScale - minScale).takeIf { it > 0f } ?: 1f

        val offsets = points.mapIndexed { index, value ->
            val x = padX + (index.toFloat() / points.lastIndex.toFloat()) * usableWidth
            val norm = ((value - minScale) / range).coerceIn(0f, 1f)
            val y = size.height - padY - (norm * usableHeight)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(offsets.first().x, offsets.first().y)
            for (i in 1 until offsets.size) {
                lineTo(offsets[i].x, offsets[i].y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(offsets.last().x, size.height)
            lineTo(offsets.first().x, size.height)
            close()
        }

        drawPath(path = fillPath, color = accentColor.copy(alpha = 0.16f))
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(color = accentColor, radius = endDotRadiusPx, center = offsets.last())
    }
}

/**
 * Center-zero signed horizontal bar (`-maxAbs..0..+maxAbs`) for autonomic / baseline delta signals
 * such as Polar `ANS Charge` (`-10..+10`).
 */
@Composable
fun ZeroCenteredDeltaBar(
    value: Float,
    maxAbs: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    accessibilityDescription: String? = null
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val semModifier = applyMicroVisualSemantics(accessibilityDescription)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .then(semModifier)
    ) {
        val barHeight = 7.dp.toPx()
        val barTop = (size.height - barHeight) / 2f
        val radius = CornerRadius(barHeight / 2f, barHeight / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barHeight),
            cornerRadius = radius
        )

        val centerX = size.width / 2f
        val safeMax = maxAbs.takeIf { it > 0f } ?: 1f
        val signedRatio = (value / safeMax).coerceIn(-1f, 1f)
        val deltaPx = (size.width / 2f) * signedRatio
        val left = minOf(centerX, centerX + deltaPx)
        val width = kotlin.math.abs(deltaPx).coerceAtLeast(3.dp.toPx())

        drawRoundRect(
            color = accentColor,
            topLeft = Offset(left, barTop),
            size = Size(width, barHeight),
            cornerRadius = radius
        )
        drawLine(
            color = zeroLineColor,
            start = Offset(centerX, 0f),
            end = Offset(centerX, size.height),
            strokeWidth = 1.5.dp.toPx()
        )
    }
}

internal fun normalizeFraction(value: Float, min: Float, max: Float): Float {
    if (max <= min) return 0f
    return ((value - min) / (max - min)).coerceIn(0f, 1f)
}

internal fun normalizeSparkBars(values: List<Float>): List<Float> {
    if (values.isEmpty()) return emptyList()
    val minVal = values.min()
    val maxVal = values.max()
    val floor = minVal * 0.85f
    val span = (maxVal - floor).takeIf { it > 0.0001f } ?: 1f
    return values.map { v ->
        (MIN_SPARKBAR_RATIO + (1f - MIN_SPARKBAR_RATIO) * ((v - floor) / span))
            .coerceIn(MIN_SPARKBAR_RATIO, 1f)
    }
}

private fun applyMicroVisualSemantics(accessibilityDescription: String?): Modifier =
    if (accessibilityDescription.isNullOrBlank()) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics {
            contentDescription = accessibilityDescription
        }
    }

@Preview
@Composable
private fun HealthMicroVisualsPreview() {
    HealthIsWealthTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RadialPillarGauge(
                        label = "Recovery",
                        score = 89,
                        status = HealthStatus.Optimal,
                        statusText = "Optimal"
                    )
                    RadialPillarGauge(
                        label = "Load",
                        score = null,
                        status = HealthStatus.Neutral,
                        statusText = "No data"
                    )
                }
                BaselineRangeTrack(
                    markerFraction = 0.72f,
                    accentColor = HealthTheme.colors.statusOptimal.accent
                )
                TrailingSparkBars(
                    values = listOf(60f, 62f, 59f, 63f, 61f, 64f, 66f),
                    accentColor = HealthTheme.colors.recovery.accent
                )
                CompactSparkline(
                    points = listOf(58f, 70f, 84f, 89f, 74f, 61f, 48f, 39f),
                    accentColor = HealthTheme.colors.recovery.accent
                )
                ZeroCenteredDeltaBar(
                    value = 3.4f,
                    maxAbs = 10f,
                    accentColor = HealthTheme.colors.statusOptimal.accent
                )
            }
        }
    }
}
