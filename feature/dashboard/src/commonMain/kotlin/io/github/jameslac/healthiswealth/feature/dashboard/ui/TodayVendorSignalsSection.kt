package io.github.jameslac.healthiswealth.feature.dashboard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineRangeTrack
import io.github.jameslac.healthiswealth.core.designsystem.component.CompactSparkline
import io.github.jameslac.healthiswealth.core.designsystem.component.ZeroCenteredDeltaBar
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalItemUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalVisualUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalsSectionUiModel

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
                    .padding(16.dp),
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tier 2 Native",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                for (chunk in section.items.chunked(2)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        VendorSignalTile(
                            item = chunk[0],
                            onClick = { onMetricClick(chunk[0].metricId) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        if (chunk.size > 1) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 2.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            )
                            VendorSignalTile(
                                item = chunk[1],
                                onClick = { onMetricClick(chunk[1].metricId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else if (section.items.size > 1) {
                            Spacer(modifier = Modifier.width(1.dp))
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
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.alignByBaseline()
            ) {
                Text(
                    text = item.formattedValue,
                    style = HealthTheme.numericTypography.compactMetric.copy(
                        fontSize = 18.sp,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.alignByBaseline()
                )
                if (!item.unitLabel.isNullOrBlank()) {
                    Text(
                        text = item.unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        VendorSignalVisualContent(
            visual = item.visual,
            accent = accent,
            statusAccent = statusAccent
        )

        Spacer(modifier = Modifier.height(6.dp))

        VendorSignalFootnoteRow(
            visual = item.visual,
            accent = accent,
            statusAccent = statusAccent
        )
    }
}

@Composable
private fun VendorSignalVisualContent(visual: VendorSignalVisualUiModel, accent: Color, statusAccent: Color) {
    when (visual) {
        is VendorSignalVisualUiModel.IntradaySparkline -> {
            CompactSparkline(
                points = visual.points,
                accentColor = accent,
                minScale = visual.minScale,
                maxScale = visual.maxScale,
                chartHeight = 30.dp
            )
        }
        is VendorSignalVisualUiModel.ZeroCenteredBar -> {
            ZeroCenteredDeltaBar(
                value = visual.value,
                maxAbs = visual.maxAbs,
                accentColor = statusAccent
            )
        }
        is VendorSignalVisualUiModel.TargetBracketBar -> {
            BaselineRangeTrack(
                markerFraction = visual.progressFraction,
                bandStartFraction = visual.targetStartFraction,
                bandEndFraction = visual.targetEndFraction,
                accentColor = accent
            )
        }
        is VendorSignalVisualUiModel.BoundedBar -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(visual.progressFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(statusAccent)
                    )
                }
            }
        }
        is VendorSignalVisualUiModel.ScalarOnly -> {
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun VendorSignalFootnoteRow(visual: VendorSignalVisualUiModel, accent: Color, statusAccent: Color) {
    when (visual) {
        is VendorSignalVisualUiModel.IntradaySparkline -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = visual.startFootnote,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (visual.endFootnote.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = visual.endFootnote,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
        is VendorSignalVisualUiModel.ZeroCenteredBar -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = visual.minLabel,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "0",
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = visual.maxLabel,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        is VendorSignalVisualUiModel.TargetBracketBar -> {
            Text(
                text = visual.footnote,
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        is VendorSignalVisualUiModel.BoundedBar -> {
            Text(
                text = visual.footnote.orEmpty(),
                style = HealthTheme.numericTypography.chartAxis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        is VendorSignalVisualUiModel.ScalarOnly -> {
            if (!visual.footnote.isNullOrBlank()) {
                Text(
                    text = visual.footnote,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = statusAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
