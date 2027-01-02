package io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurveChart
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurveChartOptions
import io.github.jameslac.healthiswealth.core.designsystem.component.LoadingSkeleton
import io.github.jameslac.healthiswealth.core.designsystem.component.ProportionalSegment
import io.github.jameslac.healthiswealth.core.designsystem.component.ProportionalStageBar
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricStatCellUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutDetailUiState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutDetailViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutStreamChartUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutStreamKind
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutZoneBreakdownRowUiModel

/**
 * Stateful Navigation 3 destination composable for `WorkoutDetailRoute(workoutId)`.
 */
@Composable
fun WorkoutDetailRouteScreen(
    workoutId: String,
    healthRepository: HealthRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutDetailViewModel = viewModel(key = workoutId) {
        WorkoutDetailViewModel(
            workoutId = workoutId,
            healthRepository = healthRepository
        )
    }
) {
    val uiState by viewModel.uiState.collectAsState()
    WorkoutDetailScreen(
        uiState = uiState,
        onBack = onBack,
        modifier = modifier
    )
}

/**
 * Stateless adaptive `Workout Detail` screen rendering session metrics, interactive `.FIT` / JSON
 * [IntradayCurveChart] streams (Heart Rate, Power, Cadence, Elevation), 5-zone HR distribution,
 * and `DataProvenance` attribution.
 */
@Composable
fun WorkoutDetailScreen(uiState: WorkoutDetailUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val headerTitle = (uiState.takeIf { it is WorkoutDetailUiState.Ready } as? WorkoutDetailUiState.Ready)?.title
        ?: "Workout Detail"

    AdaptivePageContainer(
        verticalPadding = 18.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DrillDownBackHeader(
                title = headerTitle,
                onBack = onBack
            )

            when (uiState) {
                WorkoutDetailUiState.Loading -> {
                    LoadingSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        shape = MaterialTheme.shapes.medium,
                        loadingDescription = "Loading workout session details"
                    )
                }
                is WorkoutDetailUiState.NotFound -> {
                    EmptyState(
                        title = "Workout session not found",
                        description = uiState.message,
                        actionLabel = "Go Back",
                        onActionClick = onBack
                    )
                }
                is WorkoutDetailUiState.Ready -> {
                    WorkoutDetailReadyBody(
                        state = uiState,
                        useTwoColumns = useTwoColumns
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun WorkoutDetailReadyBody(state: WorkoutDetailUiState.Ready, useTwoColumns: Boolean) {
    WorkoutSessionHeroCard(state = state)

    if (useTwoColumns) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (state.streams.isNotEmpty()) {
                    WorkoutStreamsCard(streams = state.streams)
                }
                WorkoutProvenanceSection(items = state.provenanceItems)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (state.zoneRows.isNotEmpty()) {
                    WorkoutHeartRateZonesCard(zoneRows = state.zoneRows)
                }
            }
        }
    } else {
        if (state.streams.isNotEmpty()) {
            WorkoutStreamsCard(streams = state.streams)
        }
        if (state.zoneRows.isNotEmpty()) {
            WorkoutHeartRateZonesCard(zoneRows = state.zoneRows)
        }
        WorkoutProvenanceSection(items = state.provenanceItems)
    }
}

@Composable
private fun WorkoutSessionHeroCard(state: WorkoutDetailUiState.Ready) {
    val loadColors = HealthTheme.colors.load

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = loadColors.container
                ) {
                    Text(
                        text = "${state.sportTag} · ${state.sportDisplayName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = loadColors.onContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = state.dateAndWindowText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            for (pair in state.summaryStats.chunked(2)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutStatCell(cell = pair[0], modifier = Modifier.weight(1f).fillMaxHeight())
                    if (pair.size > 1) {
                        WorkoutStatCell(cell = pair[1], modifier = Modifier.weight(1f).fillMaxHeight())
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutStatCell(cell: MetricStatCellUiModel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = cell.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = cell.value,
                style = HealthTheme.numericTypography.compactMetric.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!cell.supportingText.isNullOrBlank()) {
                Text(
                    text = cell.supportingText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WorkoutStreamsCard(streams: List<WorkoutStreamChartUiModel>) {
    var selectedStreamName by rememberSaveable(streams.size) {
        mutableStateOf(streams.first().kind.name)
    }
    val activeStream = streams.firstOrNull { it.kind.name == selectedStreamName } ?: streams.first()
    val accent = when (activeStream.kind) {
        WorkoutStreamKind.HEART_RATE -> HealthTheme.colors.vitals.accent
        WorkoutStreamKind.POWER -> HealthTheme.colors.load.accent
        WorkoutStreamKind.CADENCE -> HealthTheme.colors.recovery.accent
        WorkoutStreamKind.ELEVATION -> HealthTheme.colors.sleep.accent
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "Session Time-Series Stream",
                subtitle = "Tap or drag horizontally to inspect elapsed workout readings"
            )

            if (streams.size > 1) {
                HealthSegmentedControl(
                    options = streams,
                    selectedOption = activeStream,
                    optionLabel = { it.kind.label },
                    onOptionSelect = { selectedStreamName = it.kind.name }
                )
            }

            IntradayCurveChart(
                points = activeStream.points,
                accentColor = accent,
                accessibilitySummary = activeStream.accessibilitySummary,
                options = IntradayCurveChartOptions(
                    chartHeight = 160.dp,
                    interactive = true,
                    defaultCalloutText = activeStream.defaultCalloutText,
                    referenceLines = activeStream.referenceLines
                )
            )
        }
    }
}

@Composable
private fun WorkoutHeartRateZonesCard(zoneRows: List<WorkoutZoneBreakdownRowUiModel>) {
    val zonePalette = listOf(
        HealthTheme.colors.sleep.accent,
        HealthTheme.colors.recovery.accent,
        HealthTheme.colors.load.accent,
        HealthTheme.colors.statusModerate.accent,
        HealthTheme.colors.statusAttention.accent
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "HEART-RATE TRAINING ZONES",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() }
            )

            ProportionalStageBar(
                barHeight = 10.dp,
                segments = zoneRows.mapIndexed { idx, row ->
                    ProportionalSegment(
                        fraction = row.shareFraction,
                        color = zonePalette.getOrElse(idx) { HealthTheme.colors.load.accent }
                    )
                },
                accessibilityDescription = "Heart-rate zone distribution: " +
                    zoneRows.joinToString(", ") { "${it.zoneTitle} ${it.durationText} (${it.percentageText})" }
            )

            zoneRows.forEachIndexed { idx, row ->
                val accent = zonePalette.getOrElse(idx) { HealthTheme.colors.load.accent }
                val spoken = "${row.zoneTitle} (${row.bpmBoundsText}): ${row.durationText}, ${row.percentageText}."
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) { contentDescription = spoken },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Column {
                                Text(
                                    text = row.zoneTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = row.bpmBoundsText,
                                    style = HealthTheme.numericTypography.chartAxis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${row.durationText}  ·  ${row.percentageText}",
                            style = HealthTheme.numericTypography.tableValue,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutProvenanceSection(items: List<MetricStatCellUiModel>) {
    if (items.isEmpty()) return
    GroupedInsetSection(title = "Source Provenance & Attribution") {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!item.supportingText.isNullOrBlank()) {
                        Text(
                            text = item.supportingText,
                            style = HealthTheme.numericTypography.chartAxis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = item.value,
                    style = HealthTheme.numericTypography.deltaLabel,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (index < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 14.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            }
        }
    }
}
