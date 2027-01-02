package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DEFAULT_MIN_SCALE_SPAN = 1f
private const val FLAT_VALUE_PADDING_RATIO = 0.12f
private const val RANGE_HEADROOM_RATIO = 0.10f
private const val MIN_ABSOLUTE_PADDING = 1f
private const val DASH_ON_DP = 6f
private const val DASH_OFF_DP = 4f
private const val DOT_ON_DP = 2f
private const val DOT_OFF_DP = 3.5f
private const val HATCH_LONG_DP = 5f
private const val HATCH_GAP_DP = 2.5f
private const val HATCH_SHORT_DP = 1.5f

/**
 * Resolved Y-axis numeric bounds (`[min]..[max]`) for a Compose `Canvas` chart, guaranteed to have
 * strictly positive [span] so normalization never divides by zero on flat or single-point series.
 */
@Immutable
data class ChartScaleBounds(val min: Float, val max: Float) {
    val span: Float
        get() = (max - min).takeIf { it > 0.0001f } ?: DEFAULT_MIN_SCALE_SPAN

    fun normalize(value: Float): Float = ((value - min) / span).coerceIn(0f, 1f)
}

/**
 * Computes padded Y-axis bounds covering [values] and optional reference/baseline bounds, honoring
 * explicit [fixedMin] / [fixedMax] overrides when supplied (for example, `0..100` pillar scores).
 */
fun computeChartScaleBounds(
    values: List<Float>,
    extraBounds: List<Float> = emptyList(),
    fixedMin: Float? = null,
    fixedMax: Float? = null
): ChartScaleBounds {
    val combined = buildList {
        addAll(values.filter { it.isFinite() })
        addAll(extraBounds.filter { it.isFinite() })
    }
    if (combined.isEmpty()) {
        val fallbackMin = fixedMin ?: 0f
        val fallbackMax = fixedMax ?: 100f
        return if (fallbackMax > fallbackMin) {
            ChartScaleBounds(fallbackMin, fallbackMax)
        } else {
            ChartScaleBounds(fallbackMin, fallbackMin + DEFAULT_MIN_SCALE_SPAN)
        }
    }

    val rawMin = combined.min()
    val rawMax = combined.max()
    val rawSpan = rawMax - rawMin
    val pad = if (rawSpan < 0.0001f) {
        (abs(rawMax) * FLAT_VALUE_PADDING_RATIO).coerceAtLeast(MIN_ABSOLUTE_PADDING)
    } else {
        (rawSpan * RANGE_HEADROOM_RATIO).coerceAtLeast(rawSpan * 0.04f)
    }

    val resolvedMin = fixedMin ?: (rawMin - pad)
    val resolvedMax = fixedMax ?: (rawMax + pad)
    return if (resolvedMax > resolvedMin) {
        ChartScaleBounds(resolvedMin, resolvedMax)
    } else {
        ChartScaleBounds(resolvedMin, resolvedMin + DEFAULT_MIN_SCALE_SPAN)
    }
}

private const val AXIS_THOUSAND_THRESHOLD = 1_000f
private const val AXIS_INTEGER_THRESHOLD = 10f
private const val AXIS_TENTHS_FACTOR = 10f
private const val AXIS_TENTHS_DIVISOR = 10

/**
 * Maps a normalized horizontal pointer fraction (`0f..1f`) to the nearest item index in `0 until count`,
 * or `-1` when [count] is `<= 0`.
 */
fun resolveNearestChartIndex(xFraction: Float, count: Int): Int = when {
    count <= 0 -> -1
    count == 1 -> 0
    else -> (xFraction.coerceIn(0f, 1f) * (count - 1).toFloat()).roundToInt().coerceIn(0, count - 1)
}

/**
 * Formats a chart Y-axis numeric label compactly without trailing `.0` noise.
 */
internal fun formatCompactAxisValue(value: Float): String {
    val absVal = abs(value)
    return when {
        absVal >= AXIS_THOUSAND_THRESHOLD -> {
            val scaled = ((value / AXIS_THOUSAND_THRESHOLD) * AXIS_TENTHS_FACTOR).roundToInt() / AXIS_TENTHS_FACTOR
            "${scaled}k"
        }
        absVal >= AXIS_INTEGER_THRESHOLD || absVal == 0f -> value.roundToInt().toString()
        else -> {
            val tenths = (value * AXIS_TENTHS_FACTOR).roundToInt()
            val sign = if (tenths < 0) "-" else ""
            val absTenths = abs(tenths)
            "$sign${absTenths / AXIS_TENTHS_DIVISOR}.${absTenths % AXIS_TENTHS_DIVISOR}"
        }
    }
}

/**
 * Converts a [StrokePatternCue] into a Compose [PathEffect] scaled by [pxPerDp] for colorblind-safe
 * reference lines, baseline bands, and threshold strokes.
 */
internal fun StrokePatternCue.toPathEffect(pxPerDp: Float): PathEffect? = when (this) {
    StrokePatternCue.Solid -> null
    StrokePatternCue.Dashed -> PathEffect.dashPathEffect(
        floatArrayOf(DASH_ON_DP * pxPerDp, DASH_OFF_DP * pxPerDp)
    )
    StrokePatternCue.Dotted -> PathEffect.dashPathEffect(
        floatArrayOf(DOT_ON_DP * pxPerDp, DOT_OFF_DP * pxPerDp)
    )
    StrokePatternCue.Hatched -> PathEffect.dashPathEffect(
        floatArrayOf(
            HATCH_LONG_DP * pxPerDp,
            HATCH_GAP_DP * pxPerDp,
            HATCH_SHORT_DP * pxPerDp,
            HATCH_GAP_DP * pxPerDp
        )
    )
}

/**
 * Vertical-scroll-safe touch & horizontal drag inspection modifier for detail `Canvas` charts.
 *
 * When [enabled] is `false` (for example, compact overview charts inside `Trends`), returns an
 * inert [Modifier] so vertical page scrolling is never intercepted.
 */
internal fun Modifier.chartHorizontalScrub(
    enabled: Boolean,
    key: Any,
    onScrubFraction: (Float) -> Unit,
    onTapFraction: (Float) -> Unit
): Modifier {
    if (!enabled) return this
    return this
        .pointerInput(key) {
            detectTapGestures { offset ->
                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                onTapFraction((offset.x / widthPx).coerceIn(0f, 1f))
            }
        }
        .pointerInput(key) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                onScrubFraction((change.position.x / widthPx).coerceIn(0f, 1f))
            }
        }
}

/**
 * Compact tabular inspection bar displayed above interactive charts, pairing an active scrubbed
 * value readout (or idle range summary) with a 1-tap clear affordance.
 */
@Composable
internal fun ChartInspectionCalloutBar(
    primaryText: String,
    secondaryText: String?,
    accentColor: Color,
    isInspecting: Boolean,
    modifier: Modifier = Modifier,
    onClearSelection: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = if (isInspecting) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (isInspecting) {
            BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = primaryText,
                style = HealthTheme.numericTypography.deltaLabel.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!secondaryText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = secondaryText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = if (isInspecting) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (isInspecting && onClearSelection != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onClearSelection)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * Three-anchor horizontal X-axis label row rendered in tabular numerals below a chart `Canvas`.
 */
@Composable
internal fun ChartAxisLabelsRow(
    startLabel: String,
    middleLabel: String?,
    endLabel: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = startLabel,
            style = HealthTheme.numericTypography.chartAxis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        if (!middleLabel.isNullOrBlank()) {
            Text(
                text = middleLabel,
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(
            text = endLabel,
            style = HealthTheme.numericTypography.chartAxis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * Draws a hollow diamond marker (non-color anomaly/out-of-band cue) centered at [center].
 */
internal fun DrawScope.drawDiamondMarker(
    center: Offset,
    radiusPx: Float,
    fillColor: Color,
    strokeColor: Color,
    strokeWidthPx: Float
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radiusPx)
        lineTo(center.x + radiusPx, center.y)
        lineTo(center.x, center.y + radiusPx)
        lineTo(center.x - radiusPx, center.y)
        close()
    }
    drawPath(path = path, color = fillColor)
    drawPath(path = path, color = strokeColor, style = Stroke(width = strokeWidthPx))
}

/**
 * Draws an upward (`isPeak = true`) or downward (`isPeak = false`) triangle marker as a non-color
 * extreme-value cue on continuous curves.
 */
internal fun DrawScope.drawTriangleExtremumMarker(
    center: Offset,
    radiusPx: Float,
    isPeak: Boolean,
    fillColor: Color,
    haloColor: Color
) {
    val dir = if (isPeak) -1f else 1f
    val path = Path().apply {
        moveTo(center.x, center.y + dir * radiusPx)
        lineTo(center.x + radiusPx * 0.9f, center.y - dir * radiusPx * 0.75f)
        lineTo(center.x - radiusPx * 0.9f, center.y - dir * radiusPx * 0.75f)
        close()
    }
    drawCircle(color = haloColor, radius = radiusPx * 1.15f, center = center)
    drawPath(path = path, color = fillColor)
}
