package io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendChart
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendChartOptions
import io.github.jameslac.healthiswealth.core.designsystem.component.LoadingSkeleton
import io.github.jameslac.healthiswealth.core.designsystem.component.ProportionalSegment
import io.github.jameslac.healthiswealth.core.designsystem.component.ProportionalStageBar
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.WorkoutRowUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendOverviewCardUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendWindow
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendsUiState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Stateful Navigation 3 destination composable for `TrendsRoute`.
 */
@Composable
fun TrendsRouteScreen(
    healthRepository: HealthRepository,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenWorkoutLog: (() -> Unit)? = null,
    scrollToTopRequests: Flow<Unit> = emptyFlow(),
    viewModel: TrendsViewModel = viewModel {
        TrendsViewModel(healthRepository = healthRepository)
    }
) {
    var savedWindowLabel by rememberSaveable { mutableStateOf(TrendWindow.THIRTY_DAYS.label) }
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(savedWindowLabel) {
        val target = TrendWindow.fromLabel(savedWindowLabel)
        if (uiState.selectedWindow != target) {
            viewModel.selectWindow(target)
        }
    }

    TrendsScreen(
        uiState = uiState,
        onSelectWindow = { window ->
            savedWindowLabel = window.label
            viewModel.selectWindow(window)
        },
        onMetricClick = onMetricClick,
        onWorkoutClick = onWorkoutClick,
        onOpenWorkoutLog = onOpenWorkoutLog,
        scrollToTopRequests = scrollToTopRequests,
        modifier = modifier
    )
}

/**
 * Stateless adaptive `Trends` overview rendering `7D / 30D / 90D` multi-metric [LineTrendChart]
 * cards (non-intercepting for smooth vertical scrolling) and recent workout sessions.
 */
@Composable
fun TrendsScreen(
    uiState: TrendsUiState,
    onSelectWindow: (TrendWindow) -> Unit,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenWorkoutLog: (() -> Unit)? = null,
    scrollToTopRequests: Flow<Unit> = emptyFlow()
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollToTopRequests) {
        scrollToTopRequests.collect {
            scrollState.animateScrollTo(0)
        }
    }

    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Trends",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = uiState.windowSpanSubtitle.ifBlank {
                        "Rolling biometric baselines, synthesized pillars & training load"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HealthSegmentedControl(
                options = TrendWindow.entries,
                selectedOption = uiState.selectedWindow,
                optionLabel = { it.label },
                onOptionSelect = onSelectWindow,
                useTabularNumerals = true
            )

            if (uiState.isLoading) {
                LoadingSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = "Loading multi-metric trends"
                )
            } else {
                for (group in uiState.groups) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(
                            title = group.sectionTitle,
                            subtitle = group.sectionSubtitle
                        )
                        AdaptiveCardGrid(
                            useTwoColumns = useTwoColumns,
                            cards = group.cards.map { card ->
                                {
                                    TrendOverviewMetricCard(
                                        card = card,
                                        onClick = { onMetricClick(card.metricId) }
                                    )
                                }
                            }
                        )
                    }
                }

                TrendsRecentWorkoutsSection(
                    windowLabel = uiState.selectedWindow.label,
                    volumeSummary = uiState.trainingVolumeSummary,
                    workouts = uiState.recentWorkouts,
                    totalWorkoutsCount = uiState.totalWindowWorkoutsCount,
                    onWorkoutClick = onWorkoutClick,
                    onOpenWorkoutLog = onOpenWorkoutLog
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TrendOverviewMetricCard(card: TrendOverviewCardUiModel, onClick: () -> Unit) {
    val categoryColors = card.category.colors()
    val statusColors = card.status.colors()

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = card.cardAccessibilitySummary
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = card.category.icon,
                        contentDescription = null,
                        tint = categoryColors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = card.status.icon,
                    contentDescription = null,
                    tint = statusColors.accent,
                    modifier = Modifier.size(14.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = card.windowAverageText,
                        style = HealthTheme.numericTypography.cardMetric.copy(fontSize = 22.sp, lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = card.periodDeltaText,
                        style = HealthTheme.numericTypography.chartAxis,
                        color = categoryColors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = card.latestValueText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            LineTrendChart(
                points = card.points,
                accentColor = categoryColors.accent,
                baselineBand = card.baselineBand,
                accessibilitySummary = card.chartAccessibilitySummary,
                options = LineTrendChartOptions(
                    chartHeight = 84.dp,
                    interactive = false,
                    showInspectionBar = false,
                    showAxisLabels = true,
                    showScaleLabels = false
                )
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TrendsRecentWorkoutsSection(
    windowLabel: String,
    volumeSummary: String,
    workouts: List<WorkoutRowUiModel>,
    totalWorkoutsCount: Int,
    onWorkoutClick: (String) -> Unit,
    onOpenWorkoutLog: (() -> Unit)?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionHeader(
                    title = "$windowLabel Training Volume",
                    subtitle = volumeSummary
                )
            }
            if (onOpenWorkoutLog != null && totalWorkoutsCount > 0) {
                Text(
                    text = "Workout Log ($totalWorkoutsCount)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenWorkoutLog)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .semantics { role = Role.Button }
                )
            }
        }

        if (workouts.isNotEmpty()) {
            SharedWorkoutRowsCard(
                workouts = workouts,
                onWorkoutClick = onWorkoutClick
            )
        }
    }
}

@Composable
internal fun SharedWorkoutRowsCard(
    workouts: List<WorkoutRowUiModel>,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val loadColors = HealthTheme.colors.load
    val zonePalette = listOf(
        HealthTheme.colors.sleep.accent,
        HealthTheme.colors.recovery.accent,
        HealthTheme.colors.load.accent,
        HealthTheme.colors.statusModerate.accent,
        HealthTheme.colors.statusAttention.accent
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            workouts.forEachIndexed { index, workout ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onWorkoutClick(workout.workoutId) }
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

                if (index < workouts.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 14.dp),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
            }
        }
    }
}
