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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jameslac.healthiswealth.core.designsystem.component.RadialPillarGauge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.feature.dashboard.HeroContributorChipUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.HeroSynthesisUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.PillarGaugeUiModel

@Composable
internal fun TodayHeroSynthesisSection(
    hero: HeroSynthesisUiModel,
    layoutPreset: TodayLayoutPreset,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (layoutPreset) {
        TodayLayoutPreset.Editorial -> EditorialHeroSection(
            hero = hero,
            onMetricClick = onMetricClick,
            modifier = modifier
        )
        TodayLayoutPreset.Chrono -> ChronoHeroSection(
            hero = hero,
            onMetricClick = onMetricClick,
            modifier = modifier
        )
        TodayLayoutPreset.Bento -> BentoHeroSection(
            hero = hero,
            onMetricClick = onMetricClick,
            modifier = modifier
        )
    }
}

@Composable
private fun EditorialHeroSection(
    hero: HeroSynthesisUiModel,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val recoveryAccent = hero.recovery.status.colors().accent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadialPillarGauge(
                label = hero.recovery.label,
                score = hero.recovery.score,
                status = hero.recovery.status,
                statusText = hero.recovery.statusWord,
                accentColor = recoveryAccent,
                diameter = 112.dp,
                strokeWidth = 9.dp,
                accessibilitySummary = hero.recovery.spokenSummary,
                onClick = { onMetricClick(hero.recovery.metricId) }
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EditorialHorizontalPillarMeter(
                    pillar = hero.sleep,
                    accentColor = HealthTheme.colors.sleep.accent,
                    onClick = { onMetricClick(hero.sleep.metricId) }
                )
                EditorialHorizontalPillarMeter(
                    pillar = hero.load,
                    accentColor = HealthTheme.colors.load.accent,
                    onClick = { onMetricClick(hero.load.metricId) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(recoveryAccent)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = hero.briefingHeadline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hero.confidenceNote != null) {
                    Text(
                        text = hero.confidenceNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ContributorChipsGrid(contributors = hero.contributors)
            }
        }
    }
}

@Composable
private fun EditorialHorizontalPillarMeter(pillar: PillarGaugeUiModel, accentColor: Color, onClick: () -> Unit) {
    val fraction = ((pillar.score ?: 0).toFloat() / 100f).coerceIn(0f, 1f)
    val scoreDisplay = pillar.score?.toString() ?: "—"
    val spokenState = if (pillar.score != null) {
        "${pillar.score} out of 100, ${pillar.statusWord}"
    } else {
        pillar.statusWord
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = pillar.spokenSummary
                stateDescription = spokenState
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = pillar.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.alignByBaseline()
            ) {
                Text(
                    text = scoreDisplay,
                    style = HealthTheme.numericTypography.compactMetric.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = "· ${pillar.statusWord}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.alignByBaseline()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@Composable
private fun ChronoHeroSection(
    hero: HeroSynthesisUiModel,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadialPillarGauge(
                    label = hero.recovery.label,
                    score = hero.recovery.score,
                    status = hero.recovery.status,
                    statusText = hero.recovery.statusWord,
                    accentColor = hero.recovery.status.colors().accent,
                    diameter = 92.dp,
                    strokeWidth = 7.5.dp,
                    accessibilitySummary = hero.recovery.spokenSummary,
                    onClick = { onMetricClick(hero.recovery.metricId) },
                    modifier = Modifier.weight(1f)
                )
                RadialPillarGauge(
                    label = hero.sleep.label,
                    score = hero.sleep.score,
                    status = hero.sleep.status,
                    statusText = hero.sleep.statusWord,
                    accentColor = HealthTheme.colors.sleep.accent,
                    diameter = 92.dp,
                    strokeWidth = 7.5.dp,
                    accessibilitySummary = hero.sleep.spokenSummary,
                    onClick = { onMetricClick(hero.sleep.metricId) },
                    modifier = Modifier.weight(1f)
                )
                RadialPillarGauge(
                    label = hero.load.label,
                    score = hero.load.score,
                    status = hero.load.status,
                    statusText = hero.load.statusWord,
                    accentColor = HealthTheme.colors.load.accent,
                    diameter = 92.dp,
                    strokeWidth = 7.5.dp,
                    accessibilitySummary = hero.load.spokenSummary,
                    onClick = { onMetricClick(hero.load.metricId) },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = hero.briefingHeadline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hero.confidenceNote != null) {
                    Text(
                        text = hero.confidenceNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ContributorChipsGrid(contributors = hero.contributors)
            }
        }
    }
}

@Composable
private fun BentoHeroSection(
    hero: HeroSynthesisUiModel,
    onMetricClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoPillarTile(
                pillar = hero.recovery,
                accentColor = hero.recovery.status.colors().accent,
                onClick = { onMetricClick(hero.recovery.metricId) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            BentoPillarTile(
                pillar = hero.sleep,
                accentColor = HealthTheme.colors.sleep.accent,
                onClick = { onMetricClick(hero.sleep.metricId) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            BentoPillarTile(
                pillar = hero.load,
                accentColor = HealthTheme.colors.load.accent,
                onClick = { onMetricClick(hero.load.metricId) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = hero.briefingHeadline,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ContributorChipsGrid(contributors = hero.contributors)
            }
        }
    }
}

@Composable
private fun BentoPillarTile(
    pillar: PillarGaugeUiModel,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = ((pillar.score ?: 0).toFloat() / 100f).coerceIn(0f, 1f)
    val spokenState = if (pillar.score != null) {
        "${pillar.score} out of 100, ${pillar.statusWord}"
    } else {
        pillar.statusWord
    }

    Surface(
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = pillar.spokenSummary
            stateDescription = spokenState
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pillar.label.uppercase(),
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
                Icon(
                    imageVector = pillar.status.icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = pillar.score?.toString() ?: "—",
                style = HealthTheme.numericTypography.cardMetric,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = pillar.primaryDeltaText,
                style = HealthTheme.numericTypography.chartAxis,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ContributorChipsGrid(contributors: List<HeroContributorChipUiModel>) {
    if (contributors.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (pair in contributors.chunked(2)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContributorChipCell(
                    chip = pair[0],
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                if (pair.size > 1) {
                    ContributorChipCell(
                        chip = pair[1],
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ContributorChipCell(chip: HeroContributorChipUiModel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = chip.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = chip.value,
                style = HealthTheme.numericTypography.chartAxis.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
