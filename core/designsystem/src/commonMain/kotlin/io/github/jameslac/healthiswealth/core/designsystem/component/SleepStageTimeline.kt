package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.SleepStageType
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.SleepStageColors
import kotlin.math.abs

private const val LANE_CENTER_OFFSET = 0.5f
private const val PILL_HEIGHT_RATIO = 0.56f
private const val PILL_CORNER_RATIO = 0.32f
private const val DIMMED_PILL_ALPHA = 0.42f
private const val AWAKE_BASE_FILL_FACTOR = 0.45f

private val HYPNOGRAM_LANE_ORDER: List<SleepStageType> = listOf(
    SleepStageType.Awake,
    SleepStageType.Rem,
    SleepStageType.Light,
    SleepStageType.Deep
)

/**
 * Single contiguous sleep stage interval rendered inside [SleepStageTimeline].
 */
@Immutable
data class SleepStageBlock(
    val stage: SleepStageType,
    val startOffsetSeconds: Long,
    val endOffsetSeconds: Long,
    val startClockLabel: String,
    val endClockLabel: String,
    val formattedDuration: String
) {
    val durationSeconds: Long
        get() = (endOffsetSeconds - startOffsetSeconds).coerceAtLeast(0L)
}

/**
 * Summary item in the 4-stage legend strip rendered beneath [SleepStageTimeline].
 */
@Immutable
data class SleepStageTotalSummary(val stage: SleepStageType, val formattedDuration: String)

/**
 * Presentation & interactivity flags for [SleepStageTimeline].
 */
@Immutable
data class SleepStageTimelineOptions(
    val chartHeight: Dp = 132.dp,
    val interactive: Boolean = true,
    val showInspectionBar: Boolean = true,
    val defaultCalloutText: String? = null,
    val defaultSecondaryText: String? = null,
    val stageTotals: List<SleepStageTotalSummary> = emptyList()
)

/**
 * Resolves which [SleepStageBlock] index covers normalized horizontal position [xFraction] (`0f..1f`),
 * falling back to the nearest interval boundary when gaps exist, or `-1` when [blocks] is empty.
 */
fun resolveSleepStageBlockIndex(xFraction: Float, blocks: List<SleepStageBlock>, totalWindowSeconds: Long): Int {
    if (blocks.isEmpty() || totalWindowSeconds <= 0L) return -1
    val targetSeconds = (xFraction.coerceIn(0f, 1f) * totalWindowSeconds.toFloat()).toLong()
    val exactIndex = blocks.indexOfFirst { targetSeconds in it.startOffsetSeconds..it.endOffsetSeconds }
    return if (exactIndex >= 0) {
        exactIndex
    } else {
        blocks.indices.minBy { idx ->
            val block = blocks[idx]
            val mid = (block.startOffsetSeconds + block.endOffsetSeconds) / 2L
            abs(mid - targetSeconds)
        }
    }
}

/**
 * Builds a structured TalkBack / VoiceOver summary for [SleepStageTimeline] announcing the sleep
 * window, total sleep duration, and stage totals across Deep, REM, Light, and Awake.
 */
fun buildSleepTimelineSpeechSummary(
    sleepStartLabel: String,
    wakeTimeLabel: String,
    totalAsleepLabel: String,
    stageTotals: List<SleepStageTotalSummary>,
    intervalCount: Int
): String {
    if (intervalCount <= 0 && stageTotals.isEmpty()) {
        return "Sleep stage timeline: No stage intervals recorded for this sleep session."
    }
    val stagePart = stageTotals.joinToString(", ") { "${it.stage.displayName} ${it.formattedDuration}" }
    return buildList {
        add("Sleep stage hypnogram: $totalAsleepLabel asleep ($sleepStartLabel to $wakeTimeLabel)")
        if (stagePart.isNotBlank()) add(stagePart)
        if (intervalCount > 0) add("$intervalCount stage intervals across Awake, REM, Light, and Deep lanes")
    }.joinToString(". ") + "."
}

/**
 * Four-lane vertical-offset sleep hypnogram `Canvas` (`Awake` / `REM` / `Light` / `Deep`) pairing
 * colorblind-safe [SleepStageColors] with explicit vertical stage lanes, left-axis `AW`/`RM`/`LT`/`DP`
 * codes, hatched texture on `Awake` bouts, scroll-safe touch scrubbing, and screen-reader semantics.
 */
@Composable
fun SleepStageTimeline(
    blocks: List<SleepStageBlock>,
    sleepStartLabel: String,
    wakeTimeLabel: String,
    accessibilitySummary: String,
    modifier: Modifier = Modifier,
    midSleepLabel: String? = null,
    options: SleepStageTimelineOptions = SleepStageTimelineOptions()
) {
    require(accessibilitySummary.isNotBlank()) {
        "SleepStageTimeline requires a non-blank accessibilitySummary for TalkBack and VoiceOver."
    }

    val totalWindowSeconds = remember(blocks) {
        blocks.maxOfOrNull { it.endOffsetSeconds }?.coerceAtLeast(1L) ?: 0L
    }
    var selectedIndex by remember(blocks) { mutableIntStateOf(-1) }
    val activeBlock = blocks.getOrNull(selectedIndex)
    val spokenState = activeBlock?.let { blk ->
        "Selected ${blk.stage.displayName} (${blk.stage.shortCode}): " +
            "${blk.startClockLabel} to ${blk.endClockLabel}, ${blk.formattedDuration}"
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
            val (primary, secondary) = resolveSleepCalloutTexts(
                activeBlock = activeBlock,
                blockCount = blocks.size,
                sleepStartLabel = sleepStartLabel,
                wakeTimeLabel = wakeTimeLabel,
                options = options
            )
            val calloutAccent = activeBlock?.stage?.resolveColors(HealthTheme.colors)?.accent
                ?: HealthTheme.colors.sleep.accent
            ChartInspectionCalloutBar(
                primaryText = primary,
                secondaryText = secondary,
                accentColor = calloutAccent,
                isInspecting = activeBlock != null,
                onClearSelection = { selectedIndex = -1 }
            )
        }

        SleepHypnogramPlotRow(
            blocks = blocks,
            totalWindowSeconds = totalWindowSeconds,
            selectedIndex = selectedIndex,
            options = options,
            onSelectIndex = { selectedIndex = it }
        )

        ChartAxisLabelsRow(
            startLabel = sleepStartLabel,
            middleLabel = midSleepLabel,
            endLabel = wakeTimeLabel,
            modifier = Modifier.padding(start = 30.dp)
        )

        if (options.stageTotals.isNotEmpty()) {
            SleepStageTotalsLegendRow(totals = options.stageTotals)
        }
    }
}

@Composable
private fun SleepHypnogramPlotRow(
    blocks: List<SleepStageBlock>,
    totalWindowSeconds: Long,
    selectedIndex: Int,
    options: SleepStageTimelineOptions,
    onSelectIndex: (Int) -> Unit
) {
    val stageColors = HealthTheme.colors.sleepStages
    val laneTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    val connectorColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
    val cursorColor = MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(options.chartHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.SpaceAround,
            horizontalAlignment = Alignment.End
        ) {
            for (laneStage in HYPNOGRAM_LANE_ORDER) {
                Text(
                    text = laneStage.shortCode,
                    style = HealthTheme.numericTypography.chartAxis.copy(fontWeight = FontWeight.Bold),
                    color = laneStage.resolveColors(HealthTheme.colors).accent,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .chartHorizontalScrub(
                    enabled = options.interactive && blocks.isNotEmpty(),
                    key = blocks,
                    onScrubFraction = { fraction ->
                        onSelectIndex(resolveSleepStageBlockIndex(fraction, blocks, totalWindowSeconds))
                    },
                    onTapFraction = { fraction ->
                        val tapped = resolveSleepStageBlockIndex(fraction, blocks, totalWindowSeconds)
                        onSelectIndex(if (selectedIndex == tapped) -1 else tapped)
                    }
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawSleepHypnogramCanvas(
                    blocks = blocks,
                    totalWindowSeconds = totalWindowSeconds,
                    selectedIndex = selectedIndex,
                    palette = SleepHypnogramPalette(
                        stages = stageColors,
                        laneTrack = laneTrackColor,
                        connector = connectorColor,
                        cursor = cursorColor
                    )
                )
            }
        }
    }
}

private fun resolveSleepCalloutTexts(
    activeBlock: SleepStageBlock?,
    blockCount: Int,
    sleepStartLabel: String,
    wakeTimeLabel: String,
    options: SleepStageTimelineOptions
): Pair<String, String?> {
    val primary = when {
        activeBlock != null ->
            "${activeBlock.stage.displayName} (${activeBlock.stage.shortCode}) · " +
                "${activeBlock.startClockLabel}–${activeBlock.endClockLabel}"
        !options.defaultCalloutText.isNullOrBlank() -> options.defaultCalloutText
        else -> "$sleepStartLabel – $wakeTimeLabel"
    }
    val secondary = when {
        activeBlock != null -> activeBlock.formattedDuration
        !options.defaultSecondaryText.isNullOrBlank() -> options.defaultSecondaryText
        blockCount > 0 -> "$blockCount stage cycles"
        else -> null
    }
    return primary to secondary
}

@Composable
private fun SleepStageTotalsLegendRow(totals: List<SleepStageTotalSummary>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (item in totals) {
            val tone = item.stage.resolveColors(HealthTheme.colors)
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, tone.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SleepStageSwatch(stage = item.stage, accent = tone.accent, outline = tone.outline)
                        Text(
                            text = "${item.stage.displayName} · ${item.stage.shortCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = item.formattedDuration,
                        style = HealthTheme.numericTypography.deltaLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepStageSwatch(stage: SleepStageType, accent: Color, outline: Color) {
    val shape = RoundedCornerShape(3.dp)
    if (stage == SleepStageType.Awake) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(shape)
                .background(accent.copy(alpha = 0.30f))
                .border(width = 1.2.dp, color = outline, shape = shape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(shape)
                .background(accent)
        )
    }
}

private data class SleepHypnogramPalette(
    val stages: SleepStageColors,
    val laneTrack: Color,
    val connector: Color,
    val cursor: Color
)

private fun DrawScope.drawSleepHypnogramCanvas(
    blocks: List<SleepStageBlock>,
    totalWindowSeconds: Long,
    selectedIndex: Int,
    palette: SleepHypnogramPalette
) {
    val laneCount = HYPNOGRAM_LANE_ORDER.size
    val laneSlotHeight = size.height / laneCount.toFloat()
    val pillHeight = (laneSlotHeight * PILL_HEIGHT_RATIO).coerceAtLeast(8.dp.toPx())
    val pillCorner = CornerRadius(pillHeight * PILL_CORNER_RATIO, pillHeight * PILL_CORNER_RATIO)

    for (laneIdx in 0 until laneCount) {
        val centerY = laneSlotHeight * (laneIdx + LANE_CENTER_OFFSET)
        drawRoundRect(
            color = palette.laneTrack,
            topLeft = Offset(0f, centerY - 2.dp.toPx()),
            size = Size(size.width, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }

    if (blocks.isEmpty() || totalWindowSeconds <= 0L) return

    fun laneCenterY(stage: SleepStageType): Float {
        val idx = HYPNOGRAM_LANE_ORDER.indexOf(stage).coerceAtLeast(0)
        return laneSlotHeight * (idx + LANE_CENTER_OFFSET)
    }

    fun xForSeconds(seconds: Long): Float =
        ((seconds.toFloat() / totalWindowSeconds.toFloat()).coerceIn(0f, 1f)) * size.width

    for (i in 0 until blocks.lastIndex) {
        val transitionX = xForSeconds(blocks[i].endOffsetSeconds)
        drawLine(
            color = palette.connector,
            start = Offset(transitionX, laneCenterY(blocks[i].stage)),
            end = Offset(transitionX, laneCenterY(blocks[i + 1].stage)),
            strokeWidth = 1.2.dp.toPx()
        )
    }

    blocks.forEachIndexed { index, block ->
        val left = xForSeconds(block.startOffsetSeconds)
        val width = (xForSeconds(block.endOffsetSeconds) - left).coerceAtLeast(2.5.dp.toPx())
        val top = laneCenterY(block.stage) - pillHeight / 2f
        val rect = Rect(left, top, (left + width).coerceAtMost(size.width), top + pillHeight)
        val fillAlpha = if (selectedIndex < 0 || index == selectedIndex) 1f else DIMMED_PILL_ALPHA
        drawSingleSleepStagePill(
            stage = block.stage,
            rect = rect,
            pillCorner = pillCorner,
            fillAlpha = fillAlpha,
            isSelected = index == selectedIndex,
            palette = palette
        )
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawSingleSleepStagePill(
    stage: SleepStageType,
    rect: Rect,
    pillCorner: CornerRadius,
    fillAlpha: Float,
    isSelected: Boolean,
    palette: SleepHypnogramPalette
) {
    val accent = when (stage) {
        SleepStageType.Deep -> palette.stages.deep.accent
        SleepStageType.Rem -> palette.stages.rem.accent
        SleepStageType.Light -> palette.stages.light.accent
        SleepStageType.Awake -> palette.stages.awake.accent
    }
    val pillAlpha = if (stage == SleepStageType.Awake) fillAlpha * AWAKE_BASE_FILL_FACTOR else fillAlpha
    drawRoundRect(
        color = accent.copy(alpha = pillAlpha),
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = pillCorner
    )

    if (stage == SleepStageType.Awake) {
        drawAwakeHatchOverlay(rect = rect, pillCorner = pillCorner, hatchColor = accent.copy(alpha = fillAlpha))
    }

    if (isSelected) {
        drawRoundRect(
            color = palette.cursor,
            topLeft = rect.topLeft,
            size = rect.size,
            cornerRadius = pillCorner,
            style = Stroke(width = 1.8.dp.toPx())
        )
        val midX = (rect.left + rect.right) / 2f
        val cursorAlpha = 0.6f
        drawLine(
            color = palette.cursor.copy(alpha = cursorAlpha),
            start = Offset(midX, 0f),
            end = Offset(midX, size.height),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = StrokePatternCue.Dashed.toPathEffect(1.dp.toPx())
        )
    }
}

private fun DrawScope.drawAwakeHatchOverlay(rect: Rect, pillCorner: CornerRadius, hatchColor: Color) {
    val clip = Path().apply {
        addRoundRect(RoundRect(rect = rect, cornerRadius = pillCorner))
    }
    clipPath(clip) {
        val stepPx = 5.dp.toPx()
        var x = rect.left - rect.height
        while (x < rect.right + rect.height) {
            drawLine(
                color = hatchColor,
                start = Offset(x, rect.bottom),
                end = Offset(x + rect.height, rect.top),
                strokeWidth = 1.3.dp.toPx()
            )
            x += stepPx
        }
    }
    drawRoundRect(
        color = hatchColor,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = pillCorner,
        style = Stroke(width = 1.3.dp.toPx())
    )
}

@Preview
@Composable
private fun SleepStageTimelinePreview() {
    HealthIsWealthTheme(darkTheme = true) {
        Surface {
            val blocks = listOf(
                SleepStageBlock(SleepStageType.Light, 0L, 2_400L, "22:38", "23:18", "40m"),
                SleepStageBlock(SleepStageType.Deep, 2_400L, 5_400L, "23:18", "00:08", "50m"),
                SleepStageBlock(SleepStageType.Rem, 5_400L, 7_200L, "00:08", "00:38", "30m"),
                SleepStageBlock(SleepStageType.Light, 7_200L, 11_400L, "00:38", "01:48", "1h 10m"),
                SleepStageBlock(SleepStageType.Deep, 11_400L, 14_100L, "01:48", "02:33", "45m"),
                SleepStageBlock(SleepStageType.Awake, 14_100L, 15_000L, "02:33", "02:48", "15m"),
                SleepStageBlock(SleepStageType.Rem, 15_000L, 18_600L, "02:48", "03:48", "1h 00m"),
                SleepStageBlock(SleepStageType.Light, 18_600L, 24_600L, "03:48", "05:28", "1h 40m"),
                SleepStageBlock(SleepStageType.Rem, 24_600L, 27_600L, "05:28", "06:18", "50m"),
                SleepStageBlock(SleepStageType.Light, 27_600L, 29_220L, "06:18", "06:45", "27m")
            )
            val totals = listOf(
                SleepStageTotalSummary(SleepStageType.Deep, "1h 35m"),
                SleepStageTotalSummary(SleepStageType.Rem, "2h 20m"),
                SleepStageTotalSummary(SleepStageType.Light, "3h 57m"),
                SleepStageTotalSummary(SleepStageType.Awake, "15m")
            )
            SleepStageTimeline(
                blocks = blocks,
                sleepStartLabel = "22:38",
                midSleepLabel = "02:40",
                wakeTimeLabel = "06:45",
                accessibilitySummary = buildSleepTimelineSpeechSummary(
                    sleepStartLabel = "22:38",
                    wakeTimeLabel = "06:45",
                    totalAsleepLabel = "7h 52m",
                    stageTotals = totals,
                    intervalCount = blocks.size
                ),
                options = SleepStageTimelineOptions(
                    defaultCalloutText = "7h 52m asleep · 95% efficiency",
                    defaultSecondaryText = "22:38 – 06:45",
                    stageTotals = totals
                ),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
