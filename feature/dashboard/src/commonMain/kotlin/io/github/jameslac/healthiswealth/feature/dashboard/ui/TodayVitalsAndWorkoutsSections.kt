package io.github.jameslac.healthiswealth.feature.dashboard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineRangeTrack
import io.github.jameslac.healthiswealth.core.designsystem.component.CompactSparkline
import io.github.jameslac.healthiswealth.core.designsystem.component.ProportionalSegment
import io.github.jameslac.healthiswealth.core.designsystem.component.ProportionalStageBar
import io.github.jameslac.healthiswealth.core.designsystem.component.TrailingSparkBars
import io.github.jameslac.healthiswealth.core.designsystem.component.ZeroCenteredDeltaBar
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.feature.dashboard.SecondaryVitalChipUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalItemUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalVisualUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalsSectionUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VitalMicroVisualUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VitalTileUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.WorkoutRowUiModel

@Composable
internal fun VendorSignalsSection(
    section: VendorSignalsSectionUiModel,
    layoutPreset: TodayLayoutPreset,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val border = when (layoutPreset) {
        TodayLayoutPreset.Chrono -> BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
        TodayLayoutPreset.Editorial,
        TodayLayoutPreset.Bento -> null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (layoutPreset == TodayLayoutPreset.Editorial) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${section.sectionTitle.uppercase()} · ${section.sourceAttribution.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    Text(
                        text = "Tier 2 Native",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                for (chunk in section.items.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        VendorSignalTile(
                            item = chunk[0],
                            onClick = { onMetricClick(chunk[0].metricId) },
                            modifier = Modifier.weight(1f)
                        )
                        if (chunk.size > 1) {
                            VendorSignalTile(
                                item = chunk[1],
                                onClick = { onMetricClick(chunk[1].metricId) },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (section.items.size > 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VendorSignalTile(item: VendorSignalItemUiModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = item.category.colors().accent
    val statusAccent = item.status.colors().accent

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = item.spokenSummary
            },
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = item.formattedValue,
                    style = HealthTheme.numericTypography.compactMetric.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!item.unitLabel.isNullOrBlank()) {
                    Text(
                        text = item.unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }

        when (val vis = item.visual) {
            is VendorSignalVisualUiModel.IntradaySparkline -> {
                CompactSparkline(
                    points = vis.points,
                    accentColor = accent,
                    minScale = vis.minScale,
                    maxScale = vis.maxScale
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = vis.startFootnote,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (vis.endFootnote.isNotBlank()) {
                        Text(
                            text = vis.endFootnote,
                            style = HealthTheme.numericTypography.chartAxis,
                            color = accent
                        )
                    }
                }
            }
            is VendorSignalVisualUiModel.ZeroCenteredBar -> {
                ZeroCenteredDeltaBar(
                    value = vis.value,
                    maxAbs = vis.maxAbs,
                    accentColor = statusAccent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = vis.minLabel,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "0",
                        style = HealthTheme.numericTypography.chartAxis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = vis.maxLabel,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is VendorSignalVisualUiModel.TargetBracketBar -> {
                BaselineRangeTrack(
                    markerFraction = vis.progressFraction,
                    bandStartFraction = vis.targetStartFraction,
                    bandEndFraction = vis.targetEndFraction,
                    accentColor = accent
                )
                Text(
                    text = vis.footnote,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            is VendorSignalVisualUiModel.BoundedBar -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(vis.progressFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(statusAccent)
                    )
                }
                if (!vis.footnote.isNullOrBlank()) {
                    Text(
                        text = vis.footnote,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is VendorSignalVisualUiModel.ScalarOnly -> {
                if (!vis.footnote.isNullOrBlank()) {
                    Text(
                        text = vis.footnote,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = statusAccent
                    )
                }
            }
        }
    }
}

@Composable
internal fun CoreVitalsGridSection(
    vitals: List<VitalTileUiModel>,
    layoutPreset: TodayLayoutPreset,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (vitals.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DashboardSectionOverline(title = "Key Vitals")

        for (pair in vitals.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VitalMetricTile(
                    tile = pair[0],
                    layoutPreset = layoutPreset,
                    onClick = { onMetricClick(pair[0].metricId) },
                    modifier = Modifier.weight(1f)
                )
                if (pair.size > 1) {
                    VitalMetricTile(
                        tile = pair[1],
                        layoutPreset = layoutPreset,
                        onClick = { onMetricClick(pair[1].metricId) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun VitalMetricTile(
    tile: VitalTileUiModel,
    layoutPreset: TodayLayoutPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticModifier = modifier.semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = tile.spokenSummary
        stateDescription = tile.status.defaultLabel
    }

    when (layoutPreset) {
        TodayLayoutPreset.Editorial -> {
            Column(
                modifier = semanticModifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClick)
            ) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
                VitalMetricTileBody(
                    tile = tile,
                    layoutPreset = layoutPreset,
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp, start = 2.dp, end = 2.dp)
                )
            }
        }
        TodayLayoutPreset.Chrono -> {
            Surface(
                onClick = onClick,
                modifier = semanticModifier,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
            ) {
                VitalMetricTileBody(
                    tile = tile,
                    layoutPreset = layoutPreset,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        TodayLayoutPreset.Bento -> {
            Surface(
                onClick = onClick,
                modifier = semanticModifier,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                VitalMetricTileBody(
                    tile = tile,
                    layoutPreset = layoutPreset,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun VitalMetricTileBody(
    tile: VitalTileUiModel,
    layoutPreset: TodayLayoutPreset,
    modifier: Modifier = Modifier
) {
    val statusAccent = tile.status.colors().accent
    val categoryAccent = tile.category.colors().accent

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tile.title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.7.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (tile.trailingHeaderText != null) {
                Text(
                    text = tile.trailingHeaderText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = categoryAccent
                )
            } else {
                Icon(
                    imageVector = tile.status.icon,
                    contentDescription = null,
                    tint = statusAccent,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = tile.value,
                style = HealthTheme.numericTypography.cardMetric.copy(fontSize = 24.sp, lineHeight = 28.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!tile.unit.isNullOrBlank()) {
                Text(
                    text = tile.unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }

        VitalInlineMicroVisual(
            microVisual = tile.microVisual,
            layoutPreset = layoutPreset,
            statusAccent = statusAccent,
            categoryAccent = categoryAccent
        )

        Text(
            text = tile.deltaOrSubtext,
            style = HealthTheme.numericTypography.chartAxis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VitalInlineMicroVisual(
    microVisual: VitalMicroVisualUiModel,
    layoutPreset: TodayLayoutPreset,
    statusAccent: Color,
    categoryAccent: Color
) {
    when (microVisual) {
        is VitalMicroVisualUiModel.RangeAndSpark -> {
            if (layoutPreset == TodayLayoutPreset.Editorial && microVisual.trailingSparkValues.size >= 2) {
                TrailingSparkBars(
                    values = microVisual.trailingSparkValues,
                    accentColor = statusAccent
                )
            } else {
                BaselineRangeTrack(
                    markerFraction = microVisual.markerFraction,
                    bandStartFraction = microVisual.bandStartFraction,
                    bandEndFraction = microVisual.bandEndFraction,
                    accentColor = statusAccent,
                    bandTint = HealthTheme.colors.statusOptimal.accent.copy(alpha = 0.25f)
                )
            }
        }
        is VitalMicroVisualUiModel.SleepStagesAndSpark -> {
            val stageColors = HealthTheme.colors.sleepStages
            ProportionalStageBar(
                segments = listOf(
                    ProportionalSegment(microVisual.deepFraction, stageColors.deep.accent),
                    ProportionalSegment(microVisual.remFraction, stageColors.rem.accent),
                    ProportionalSegment(microVisual.lightFraction, stageColors.light.accent),
                    ProportionalSegment(microVisual.awakeFraction, stageColors.awake.accent)
                )
            )
        }
        is VitalMicroVisualUiModel.ProgressAndSpark -> {
            if (layoutPreset == TodayLayoutPreset.Editorial && microVisual.trailingSparkValues.size >= 2) {
                TrailingSparkBars(
                    values = microVisual.trailingSparkValues,
                    accentColor = categoryAccent
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(microVisual.progressFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(categoryAccent)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SecondaryVitalsSection(
    chips: List<SecondaryVitalChipUiModel>,
    layoutPreset: TodayLayoutPreset,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (chips.isEmpty()) return

    if (layoutPreset == TodayLayoutPreset.Bento) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (chip in chips) {
                val clickMod = if (chip.metricId != null) {
                    Modifier.clickable { onMetricClick(chip.metricId) }
                } else {
                    Modifier
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .then(clickMod)
                        .semantics(mergeDescendants = true) {
                            if (chip.metricId != null) role = Role.Button
                            contentDescription = chip.spokenSummary
                        },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = chip.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = chip.value,
                            style = HealthTheme.numericTypography.deltaLabel,
                            color = if (chip.isHighlighted) {
                                HealthTheme.colors.sleep.accent
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        val border = if (layoutPreset == TodayLayoutPreset.Chrono) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        } else {
            null
        }
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (chip in chips) {
                    val clickMod = if (chip.metricId != null) {
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onMetricClick(chip.metricId) }
                    } else {
                        Modifier
                    }
                    Row(
                        modifier = clickMod
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .semantics(mergeDescendants = true) {
                                if (chip.metricId != null) role = Role.Button
                                contentDescription = chip.spokenSummary
                            },
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = chip.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = chip.value,
                            style = HealthTheme.numericTypography.deltaLabel,
                            color = if (chip.isHighlighted) {
                                HealthTheme.colors.sleep.accent
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodayWorkoutsSection(
    workouts: List<WorkoutRowUiModel>,
    overlapSummary: String?,
    layoutPreset: TodayLayoutPreset,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val border = if (layoutPreset == TodayLayoutPreset.Chrono) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardSectionOverline(title = "Today's Workouts (${workouts.size})")
            if (!overlapSummary.isNullOrBlank()) {
                Text(
                    text = overlapSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border
        ) {
            if (workouts.isEmpty()) {
                Text(
                    text = "Active recovery day — no structured workout sessions recorded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    workouts.forEachIndexed { index, workout ->
                        WorkoutSummaryRow(
                            workout = workout,
                            onClick = { onWorkoutClick(workout.workoutId) },
                            showDivider = index < workouts.lastIndex
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutSummaryRow(workout: WorkoutRowUiModel, onClick: () -> Unit, showDivider: Boolean) {
    val loadColors = HealthTheme.colors.load
    val zonePalette = listOf(
        HealthTheme.colors.sleep.accent,
        HealthTheme.colors.recovery.accent,
        HealthTheme.colors.load.accent,
        HealthTheme.colors.statusModerate.accent,
        HealthTheme.colors.statusAttention.accent
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(14.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = workout.spokenSummary
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = loadColors.container
                    ) {
                        Text(
                            text = workout.sportTag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = loadColors.onContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = workout.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = workout.durationText,
                        style = HealthTheme.numericTypography.tableValue,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = HealthIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (workout.metaSummary.isNotBlank()) {
                Text(
                    text = workout.metaSummary,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (workout.zoneShares.any { it.fraction > 0f }) {
                ProportionalStageBar(
                    barHeight = 6.dp,
                    segments = workout.zoneShares.mapIndexed { idx, share ->
                        ProportionalSegment(
                            fraction = share.fraction,
                            color = zonePalette.getOrElse(idx) { loadColors.accent }
                        )
                    }
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 14.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
internal fun DashboardSectionOverline(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() }
    )
}
