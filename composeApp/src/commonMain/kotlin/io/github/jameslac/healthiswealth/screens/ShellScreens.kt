package io.github.jameslac.healthiswealth.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

private val TREND_WINDOWS: List<String> = listOf("7D", "30D", "90D")

/**
 * Shell screen for `TrendsRoute` using [HealthSegmentedControl] (`7D / 30D / 90D`) and live
 * [HealthRepository] snapshots ahead of Step 5 (`#26`) shared Canvas charts.
 */
@Composable
fun TrendsShellScreen(
    healthRepository: HealthRepository,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    reselectEvents: Flow<TopLevelDestination> = emptyFlow()
) {
    val scrollState = rememberScrollState()
    var selectedWindow by rememberSaveable { mutableStateOf(TREND_WINDOWS.first()) }
    var activeMetrics by remember { mutableStateOf(SYNTHETIC_DEMO_METRICS) }
    var recentWorkouts by remember { mutableStateOf(SYNTHETIC_DEMO_WORKOUTS) }

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { destination ->
            if (destination == TopLevelDestination.Trends) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    LaunchedEffect(healthRepository, selectedWindow) {
        val latest = healthRepository.getLatestDate()
        val profile = healthRepository.getAthleteProfile()
        val today = healthRepository.getDailySnapshot(latest)
        activeMetrics = LiveRepositoryDrillDownResolver.buildCatalogMetrics(today, profile).take(4)
        val history = healthRepository.getSnapshotsInRange(latest.minus(6, DateTimeUnit.DAY), latest)
        recentWorkouts = history
            .sortedByDescending { it.date }
            .flatMap { it.workouts }
            .take(4)
            .map { LiveRepositoryDrillDownResolver.mapWorkoutSample(it, profile) }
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Trends",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Rolling biometric baselines & recent sessions (Canvas charts arrive in #26)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HealthSegmentedControl(
                options = TREND_WINDOWS,
                selectedOption = selectedWindow,
                optionLabel = { it },
                onOptionSelect = { selectedWindow = it },
                useTabularNumerals = true
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "$selectedWindow Rolling Baselines",
                    subtitle = "Tap any factor to inspect its $selectedWindow breakdown"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = activeMetrics.map { sample ->
                        {
                            HealthMetricCard(
                                title = "${sample.title} ($selectedWindow)",
                                value = sample.value,
                                unit = sample.unit,
                                category = sample.category,
                                status = sample.status,
                                deltaText = sample.deltaText,
                                subtitle = sample.subtitle,
                                onClick = { onMetricClick(sample.id) }
                            )
                        }
                    }
                )
            }

            if (recentWorkouts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Recent Workouts",
                        subtitle = "Tap a session to inspect workout drill-down details"
                    )
                    AdaptiveCardGrid(
                        useTwoColumns = useTwoColumns,
                        cards = recentWorkouts.map { workout ->
                            {
                                HealthMetricCard(
                                    title = workout.title,
                                    value = workout.duration,
                                    category = HealthCategory.Load,
                                    status = workout.status,
                                    statusLabel = workout.statusLabel,
                                    deltaText = workout.deltaText,
                                    subtitle = workout.subtitle,
                                    onClick = { onWorkoutClick(workout.id) }
                                )
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Drill-down screen for `MetricDetailRoute(metricId)` resolving live [HealthRepository] metric and
 * vendor-signal IDs ahead of `#26` Canvas trend charts.
 */
@Composable
fun MetricDetailShellScreen(
    metricId: String,
    healthRepository: HealthRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedWindow by rememberSaveable(metricId) { mutableStateOf(TREND_WINDOWS[1]) }
    var resolvedSample by remember(metricId) {
        mutableStateOf(SYNTHETIC_DEMO_METRICS.firstOrNull { it.id == metricId })
    }
    var loaded by remember(metricId) { mutableStateOf(false) }

    LaunchedEffect(healthRepository, metricId) {
        val latest = healthRepository.getLatestDate()
        val profile = healthRepository.getAthleteProfile()
        val today = healthRepository.getDailySnapshot(latest)
        val todayMatch = LiveRepositoryDrillDownResolver.resolveMetricById(metricId, today, profile)
        if (todayMatch != null) {
            resolvedSample = todayMatch
        } else {
            // Check 30d history for date-suffixed VendorMetric IDs tapped from a historical day
            val history = healthRepository.getSnapshotsInRange(latest.minus(29, DateTimeUnit.DAY), latest)
            val historicMatch = history.firstNotNullOfOrNull { day ->
                day.vendorMetrics.firstOrNull { it.id == metricId }?.let {
                    LiveRepositoryDrillDownResolver.resolveMetricById(metricId, day, profile)
                }
            }
            resolvedSample = historicMatch
        }
        loaded = true
    }

    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val sample = resolvedSample
            DrillDownTopBar(
                title = sample?.title ?: "Metric Detail",
                onBack = onBack
            )

            HealthSegmentedControl(
                options = TREND_WINDOWS,
                selectedOption = selectedWindow,
                optionLabel = { it },
                onOptionSelect = { selectedWindow = it },
                useTabularNumerals = true
            )

            if (sample != null) {
                HealthMetricCard(
                    title = "${sample.title} · $selectedWindow Snapshot",
                    value = sample.value,
                    unit = sample.unit,
                    category = sample.category,
                    status = sample.status,
                    statusLabel = sample.statusLabel,
                    deltaText = sample.deltaText,
                    subtitle = sample.subtitle
                )
                DetailExplanationSection(
                    heading = "Two-Tier Domain Breakdown",
                    body = sample.detailNotes
                )
            } else if (loaded) {
                EmptyState(
                    title = "Metric not available in active feed",
                    description = "No biometric or vendor signal matches ID '$metricId' in the current feed.",
                    actionLabel = "Go Back",
                    onActionClick = onBack
                )
            }
        }
    }
}

/**
 * Drill-down screen for `WorkoutDetailRoute(workoutId)` resolving live [HealthRepository] workouts.
 */
@Composable
fun WorkoutDetailShellScreen(
    workoutId: String,
    healthRepository: HealthRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var resolvedWorkout by remember(workoutId) {
        mutableStateOf(SYNTHETIC_DEMO_WORKOUTS.firstOrNull { it.id == workoutId })
    }
    var loaded by remember(workoutId) { mutableStateOf(false) }

    LaunchedEffect(healthRepository, workoutId) {
        val record = healthRepository.getWorkoutById(workoutId)
        if (record != null) {
            val profile = healthRepository.getAthleteProfile()
            resolvedWorkout = LiveRepositoryDrillDownResolver.mapWorkoutSample(record, profile)
        }
        loaded = true
    }

    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val workout = resolvedWorkout
            DrillDownTopBar(
                title = workout?.title ?: "Workout Detail",
                onBack = onBack
            )

            if (workout != null) {
                HealthMetricCard(
                    title = workout.title,
                    value = workout.duration,
                    category = HealthCategory.Load,
                    status = workout.status,
                    statusLabel = workout.statusLabel,
                    deltaText = workout.deltaText,
                    subtitle = workout.subtitle
                )
                DetailExplanationSection(
                    heading = "Session & Heart-Rate Zone Summary",
                    body = workout.detailNotes
                )
            } else if (loaded) {
                EmptyState(
                    title = "Workout session not found",
                    description = "No recorded workout matches ID '$workoutId' in the active feed.",
                    actionLabel = "Go Back",
                    onActionClick = onBack
                )
            }
        }
    }
}

/**
 * Fallback route screen for reserved Milestone 4 (`CoachRoute`) and Milestone 5 (`ChallengesRoute`)
 * destinations so every [TopLevelDestination] in the 5-tab contract resolves cleanly in
 * `entryProvider`.
 */
@Composable
fun ReservedDestinationShellScreen(
    destination: TopLevelDestination,
    onReturnToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val milestoneLabel = destination.plannedMilestone ?: "a future milestone"
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        EmptyState(
            icon = destination.icon,
            title = "${destination.label} arrives in $milestoneLabel",
            description = "This destination slot is reserved in the Navigation 3 route contract " +
                "and hidden from the Milestone 1 navigation bar until its feature module lands.",
            actionLabel = "Back to Today",
            onActionClick = onReturnToToday
        )
    }
}

@Composable
internal fun DrillDownTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun DetailExplanationSection(heading: String, body: String) {
    GroupedInsetSection(title = heading) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
