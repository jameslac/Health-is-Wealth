package io.github.jameslac.healthiswealth.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.component.StatusBadge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.di.DataEntryMode
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private val TREND_WINDOWS: List<String> = listOf("7D", "30D", "90D")

/**
 * Step 2 (`#23`) shell screen for `TodayRoute` prior to full `:feature:dashboard` implementation
 * in Step 4 (`#25`). Preserves clickable synthetic `HealthMetricCard` samples so per-tab back
 * stacks and foldable bar/rail transitions are immediately verifiable on device.
 */
@Composable
fun TodayShellScreen(
    appName: String,
    entryMode: DataEntryMode,
    onMetricClick: (String) -> Unit,
    onOpenOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    reselectEvents: Flow<TopLevelDestination> = emptyFlow()
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { destination ->
            if (destination == TopLevelDestination.Today) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            StatusBadge(
                status = HealthStatus.Neutral,
                label = entryMode.badgeLabel
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$appName · Daily synthesis & vitals shell (tap any card to drill down)",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DemoModeBannerCard(
                entryMode = entryMode,
                onOpenOnboarding = onOpenOnboarding
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Key Daily Signals (Synthetic Sample)",
                    subtitle = "Tabular numerals (tnum) + non-color status icons and drill-downs"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = SYNTHETIC_DEMO_METRICS.map { sample ->
                        {
                            HealthMetricCard(
                                title = sample.title,
                                value = sample.value,
                                unit = sample.unit,
                                category = sample.category,
                                status = sample.status,
                                statusLabel = sample.statusLabel,
                                deltaText = sample.deltaText,
                                subtitle = sample.subtitle,
                                onClick = { onMetricClick(sample.id) }
                            )
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DemoModeBannerCard(entryMode: DataEntryMode, onOpenOnboarding: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = entryMode.summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onOpenOnboarding) {
                Text("First-Run Welcome")
            }
        }
    }
}

/**
 * Step 2 (`#23`) shell screen for `TrendsRoute` (rolling baselines & workout log) prior to Step 5
 * (`#26`) shared Canvas charts. Includes saveable window selection (`7D`/`30D`/`90D`) and workout
 * drill-downs to verify independent per-tab state preservation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendsShellScreen(
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    reselectEvents: Flow<TopLevelDestination> = emptyFlow()
) {
    val scrollState = rememberScrollState()
    var selectedWindow by rememberSaveable { mutableStateOf(TREND_WINDOWS.first()) }

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { destination ->
            if (destination == TopLevelDestination.Trends) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Trends",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Rolling biometric baselines & workout log (Canvas charts land in #26)",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (window in TREND_WINDOWS) {
                    FilterChip(
                        selected = window == selectedWindow,
                        onClick = { selectedWindow = window },
                        label = { Text("$window Window") }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "$selectedWindow Rolling Baselines",
                    subtitle = "Tap a metric to test Trends tab back-stack isolation"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = SYNTHETIC_DEMO_METRICS.take(2).map { sample ->
                        {
                            HealthMetricCard(
                                title = "${sample.title} ($selectedWindow)",
                                value = sample.value,
                                unit = sample.unit,
                                category = sample.category,
                                status = sample.status,
                                deltaText = sample.deltaText,
                                subtitle = "Tap for $selectedWindow breakdown",
                                onClick = { onMetricClick(sample.id) }
                            )
                        }
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Recent Workouts",
                    subtitle = "Tap a session to inspect workout drill-down routing"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = SYNTHETIC_DEMO_WORKOUTS.map { workout ->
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

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Drill-down screen for `MetricDetailRoute(metricId)`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetricDetailShellScreen(metricId: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val sample = SYNTHETIC_DEMO_METRICS.firstOrNull { it.id == metricId }
    var selectedWindow by rememberSaveable(metricId) { mutableStateOf(TREND_WINDOWS[1]) }

    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DrillDownTopBar(
                title = sample?.title ?: "Metric Detail ($metricId)",
                onBack = onBack
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (window in TREND_WINDOWS) {
                    FilterChip(
                        selected = window == selectedWindow,
                        onClick = { selectedWindow = window },
                        label = { Text(window) }
                    )
                }
            }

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
                DetailExplanationCard(
                    heading = "Two-Tier Domain Breakdown",
                    body = sample.detailNotes
                )
            } else {
                EmptyState(
                    title = "Synthetic sample not found",
                    description = "No preview sample matches metric ID '$metricId'.",
                    actionLabel = "Go Back",
                    onActionClick = onBack
                )
            }
        }
    }
}

/**
 * Drill-down screen for `WorkoutDetailRoute(workoutId)`.
 */
@Composable
fun WorkoutDetailShellScreen(workoutId: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val workout = SYNTHETIC_DEMO_WORKOUTS.firstOrNull { it.id == workoutId }

    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DrillDownTopBar(
                title = workout?.title ?: "Workout Detail ($workoutId)",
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
                DetailExplanationCard(
                    heading = "Session Summary (Synthetic Fixture)",
                    body = workout.detailNotes
                )
            } else {
                EmptyState(
                    title = "Workout session not found",
                    description = "No synthetic workout matches ID '$workoutId'.",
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
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun DetailExplanationCard(heading: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview
@Composable
private fun TodayShellScreenPreview() {
    HealthIsWealthTheme {
        Surface {
            TodayShellScreen(
                appName = "Health is Wealth",
                entryMode = DataEntryMode.DemoData,
                onMetricClick = {},
                onOpenOnboarding = {}
            )
        }
    }
}
