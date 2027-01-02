package io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.designsystem.component.LoadingSkeleton
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.VitalsCatalogUiState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.VitalsCatalogViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutLogUiState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutLogViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutSportFilter

@Composable
internal fun DrillDownBackHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = HealthIcons.ArrowBack,
                contentDescription = "Navigate back"
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
    }
}

/**
 * Stateful screen for `MoreSectionId.WorkoutLog` displaying recorded sessions, sport filters,
 * cumulative volume, and 5-zone HR distribution bars.
 */
@Composable
fun WorkoutLogRouteScreen(
    healthRepository: HealthRepository,
    onWorkoutClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutLogViewModel = viewModel {
        WorkoutLogViewModel(healthRepository = healthRepository)
    }
) {
    var savedFilterName by rememberSaveable { mutableStateOf(WorkoutSportFilter.ALL.name) }
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(savedFilterName) {
        val target = WorkoutSportFilter.entries.firstOrNull { it.name == savedFilterName }
            ?: WorkoutSportFilter.ALL
        if (uiState.selectedFilter != target) {
            viewModel.selectFilter(target)
        }
    }

    WorkoutLogScreen(
        uiState = uiState,
        onSelectFilter = { filter ->
            savedFilterName = filter.name
            viewModel.selectFilter(filter)
        },
        onWorkoutClick = onWorkoutClick,
        onBack = onBack,
        modifier = modifier
    )
}

/**
 * Stateless `Workout Log` screen.
 */
@Composable
fun WorkoutLogScreen(
    uiState: WorkoutLogUiState,
    onSelectFilter: (WorkoutSportFilter) -> Unit,
    onWorkoutClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        verticalPadding = 18.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DrillDownBackHeader(
                title = "Workout Log",
                onBack = onBack
            )

            if (uiState.availableFilters.size > 1) {
                HealthSegmentedControl(
                    options = uiState.availableFilters,
                    selectedOption = uiState.selectedFilter,
                    optionLabel = { it.label },
                    onOptionSelect = onSelectFilter
                )
            }

            if (uiState.isLoading) {
                LoadingSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = "Loading workout log"
                )
            } else if (uiState.workouts.isEmpty()) {
                EmptyState(
                    icon = HealthIcons.Load,
                    title = "No recorded sessions",
                    description = "No workouts match the selected sport filter in the active local history."
                )
            } else {
                SectionHeader(
                    title = "Recorded Sessions (${uiState.workouts.size})",
                    subtitle = uiState.summarySubtitle
                )
                SharedWorkoutRowsCard(
                    workouts = uiState.workouts,
                    onWorkoutClick = onWorkoutClick
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Stateful screen for `MoreSectionId.VitalsCatalog` listing all active Tier 1 biometrics and
 * Tier 2 synthesized & vendor-native factors.
 */
@Composable
fun VitalsCatalogRouteScreen(
    healthRepository: HealthRepository,
    onMetricClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VitalsCatalogViewModel = viewModel {
        VitalsCatalogViewModel(healthRepository = healthRepository)
    }
) {
    val uiState by viewModel.uiState.collectAsState()
    VitalsCatalogScreen(
        uiState = uiState,
        onMetricClick = onMetricClick,
        onBack = onBack,
        modifier = modifier
    )
}

/**
 * Stateless `All Vitals & Baselines` catalog screen.
 */
@Composable
fun VitalsCatalogScreen(
    uiState: VitalsCatalogUiState,
    onMetricClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                title = "All Vitals & Baselines",
                onBack = onBack
            )

            if (uiState.isLoading) {
                LoadingSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = "Loading biometric catalog"
                )
            } else {
                SectionHeader(
                    title = "Active Tier 1 & Tier 2 Factors (${uiState.items.size})",
                    subtitle = "Factors absent from the connected wearable are automatically omitted"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = uiState.items.map { item ->
                        {
                            HealthMetricCard(
                                title = item.title,
                                value = item.value,
                                unit = item.unit,
                                category = item.category,
                                status = item.status,
                                statusLabel = item.statusLabel,
                                deltaText = item.deltaText,
                                subtitle = item.subtitle,
                                onClick = { onMetricClick(item.metricId) }
                            )
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
