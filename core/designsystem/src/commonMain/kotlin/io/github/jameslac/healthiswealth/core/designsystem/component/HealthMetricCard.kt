package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme

/**
 * Primary dashboard & summary card displaying a biometric or synthesized pillar metric using
 * tabular numerals (`tnum`), non-color status/category cues, and synthesized screen-reader semantics.
 */
@Composable
fun HealthMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    category: HealthCategory? = null,
    status: HealthStatus? = null,
    statusLabel: String? = null,
    deltaText: String? = null,
    subtitle: String? = null,
    accessibilitySummary: String? = null,
    onClick: (() -> Unit)? = null
) {
    val resolvedStatusLabel = statusLabel ?: status?.defaultLabel
    val spokenSummary = accessibilitySummary ?: buildMetricSpeechSummary(
        title = title,
        value = value,
        unit = unit,
        statusLabel = resolvedStatusLabel,
        deltaText = deltaText,
        subtitle = subtitle
    )
    val cardColors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    )
    val cardBorder = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
    val semanticModifier = modifier
        .fillMaxWidth()
        .semantics(mergeDescendants = true) {
            contentDescription = spokenSummary
        }

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = semanticModifier,
            shape = MaterialTheme.shapes.medium,
            colors = cardColors,
            border = cardBorder
        ) {
            HealthMetricCardBody(
                title = title,
                value = value,
                unit = unit,
                category = category,
                status = status,
                resolvedStatusLabel = resolvedStatusLabel,
                deltaText = deltaText,
                subtitle = subtitle,
                showDrillDownChevron = true
            )
        }
    } else {
        Card(
            modifier = semanticModifier,
            shape = MaterialTheme.shapes.medium,
            colors = cardColors,
            border = cardBorder
        ) {
            HealthMetricCardBody(
                title = title,
                value = value,
                unit = unit,
                category = category,
                status = status,
                resolvedStatusLabel = resolvedStatusLabel,
                deltaText = deltaText,
                subtitle = subtitle,
                showDrillDownChevron = false
            )
        }
    }
}

@Composable
private fun HealthMetricCardBody(
    title: String,
    value: String,
    unit: String?,
    category: HealthCategory?,
    status: HealthStatus?,
    resolvedStatusLabel: String?,
    deltaText: String?,
    subtitle: String?,
    showDrillDownChevron: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                if (category != null) {
                    val categoryColors = category.colors()
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(categoryColors.container),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = null,
                            tint = categoryColors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (status != null && resolvedStatusLabel != null) {
                    StatusBadge(
                        status = status,
                        label = resolvedStatusLabel
                    )
                }
                if (showDrillDownChevron) {
                    Icon(
                        imageVector = HealthIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = value,
                style = HealthTheme.numericTypography.cardMetric,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!unit.isNullOrBlank()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }

        if (!deltaText.isNullOrBlank() || !subtitle.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!deltaText.isNullOrBlank()) {
                    val deltaColor = status?.colors()?.accent
                        ?: MaterialTheme.colorScheme.primary
                    Text(
                        text = deltaText,
                        style = HealthTheme.numericTypography.deltaLabel,
                        color = deltaColor
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

internal fun buildMetricSpeechSummary(
    title: String,
    value: String,
    unit: String?,
    statusLabel: String?,
    deltaText: String?,
    subtitle: String?
): String = buildList {
    val valueWithUnit = if (unit.isNullOrBlank()) value else "$value $unit"
    add("$title: $valueWithUnit")
    if (!statusLabel.isNullOrBlank()) add("Status: $statusLabel")
    if (!deltaText.isNullOrBlank()) add(deltaText)
    if (!subtitle.isNullOrBlank()) add(subtitle)
}.joinToString(separator = ". ")

@Preview
@Composable
private fun HealthMetricCardPreview() {
    HealthIsWealthTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HealthMetricCard(
                    title = "Overnight HRV",
                    value = "64",
                    unit = "ms",
                    category = HealthCategory.Vitals,
                    status = HealthStatus.Optimal,
                    deltaText = "+6 ms vs 7d baseline",
                    subtitle = "7d range 54–61 ms · Garmin",
                    onClick = {}
                )
                HealthMetricCard(
                    title = "Sleep Duration",
                    value = "6h 18m",
                    category = HealthCategory.Sleep,
                    status = HealthStatus.Attention,
                    statusLabel = "Below need",
                    deltaText = "-1h 12m vs 7h 30m target"
                )
            }
        }
    }
}
