package io.github.jameslac.healthiswealth.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetNavRow
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.navigation.MoreSectionId
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

/**
 * Garmin Connect-inspired `More` directory tab organized into sleek grouped-inset sections with
 * live right-aligned counts from [HealthRepository].
 */
@Composable
fun MoreShellScreen(
    onSelectSection: (MoreSectionId) -> Unit,
    modifier: Modifier = Modifier,
    workoutCountSummary: String = "30d log",
    metricsCountSummary: String = "Tier 1 & 2",
    sourcesCountSummary: String = "Demo feed",
    reselectEvents: Flow<TopLevelDestination> = emptyFlow()
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { destination ->
            if (destination == TopLevelDestination.More) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "More",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Activity archives, complete biometric catalog, wearables, and athlete zones",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            GroupedInsetSection(title = "Activities & Biometrics") {
                GroupedInsetNavRow(
                    title = MoreSectionId.WorkoutLog.title,
                    subtitle = MoreSectionId.WorkoutLog.subtitle,
                    trailingValue = workoutCountSummary,
                    leadingIcon = HealthIcons.Load,
                    showDivider = true,
                    onClick = { onSelectSection(MoreSectionId.WorkoutLog) }
                )
                GroupedInsetNavRow(
                    title = MoreSectionId.VitalsCatalog.title,
                    subtitle = MoreSectionId.VitalsCatalog.subtitle,
                    trailingValue = metricsCountSummary,
                    leadingIcon = HealthIcons.Vitals,
                    onClick = { onSelectSection(MoreSectionId.VitalsCatalog) }
                )
            }

            GroupedInsetSection(
                title = "Devices & Athlete Profile",
                footerText = "Customizable middle tab bar slots & pinned top-bar Quick-Stats land in Milestone 2."
            ) {
                GroupedInsetNavRow(
                    title = MoreSectionId.WearableConnections.title,
                    subtitle = MoreSectionId.WearableConnections.subtitle,
                    trailingValue = sourcesCountSummary,
                    leadingIcon = HealthIcons.Wearable,
                    showDivider = true,
                    onClick = { onSelectSection(MoreSectionId.WearableConnections) }
                )
                GroupedInsetNavRow(
                    title = MoreSectionId.AthleteProfile.title,
                    subtitle = MoreSectionId.AthleteProfile.subtitle,
                    trailingValue = "5 zones",
                    leadingIcon = HealthIcons.AthleteProfile,
                    onClick = { onSelectSection(MoreSectionId.AthleteProfile) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Drill-down screen for an individual [MoreSectionId] inside the `More` tab's back stack, backed by
 * [HealthRepository] so recorded sessions and catalog vitals match the active feed.
 */
@Composable
fun MoreSectionShellScreen(
    sectionId: MoreSectionId,
    healthRepository: HealthRepository,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    onOpenOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var workouts by remember { mutableStateOf<List<SyntheticWorkoutSample>>(emptyList()) }
    var metrics by remember { mutableStateOf<List<SyntheticMetricSample>>(SYNTHETIC_DEMO_METRICS) }

    LaunchedEffect(healthRepository, sectionId) {
        val latest = healthRepository.getLatestDate()
        val profile = healthRepository.getAthleteProfile()
        if (sectionId == MoreSectionId.WorkoutLog) {
            val history = healthRepository.getSnapshotsInRange(
                startDate = latest.minus(29, DateTimeUnit.DAY),
                endDate = latest
            )
            workouts = history
                .sortedByDescending { it.date }
                .flatMap { day -> day.workouts }
                .map { LiveRepositoryDrillDownResolver.mapWorkoutSample(it, profile) }
        } else if (sectionId == MoreSectionId.VitalsCatalog) {
            val today = healthRepository.getDailySnapshot(latest)
            metrics = LiveRepositoryDrillDownResolver.buildCatalogMetrics(today, profile)
        }
    }

    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DrillDownTopBar(
                title = sectionId.title,
                onBack = onBack
            )

            when (sectionId) {
                MoreSectionId.WorkoutLog -> {
                    SectionHeader(
                        title = "Recorded Sessions (${workouts.size})",
                        subtitle = "Tap any session to open its workout breakdown"
                    )
                    AdaptiveCardGrid(
                        useTwoColumns = useTwoColumns,
                        cards = workouts.map { workout ->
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
                MoreSectionId.VitalsCatalog -> {
                    SectionHeader(
                        title = "Active Tier 1 & Tier 2 Factors (${metrics.size})",
                        subtitle = "Factors absent from the connected source are automatically omitted"
                    )
                    AdaptiveCardGrid(
                        useTwoColumns = useTwoColumns,
                        cards = metrics.map { sample ->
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
                MoreSectionId.WearableConnections -> {
                    EmptyState(
                        icon = HealthIcons.Wearable,
                        title = "Pluggable Wearable Connections (Milestones 2–3)",
                        description = "Garmin Connect Personal API (with cached 24-hour JWTs and " +
                            "pure-Kotlin .FIT parsing) lands first, followed by Apple HealthKit, " +
                            "Polar AccessLink, and Android Health Connect.",
                        actionLabel = "Preview First-Run Welcome",
                        onActionClick = onOpenOnboarding
                    )
                }
                MoreSectionId.AthleteProfile -> {
                    EmptyState(
                        icon = HealthIcons.AthleteProfile,
                        title = "Athlete Profile & Pinned Quick Stats (Milestone 2)",
                        description = "Configure local fallback max/resting heart rate, custom HR " +
                            "zones, target sleep need, metric/imperial units, and choose which " +
                            "quick-stat badges stay pinned in the top bar."
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Preview
@Composable
private fun MoreShellScreenPreview() {
    HealthIsWealthTheme {
        Surface {
            MoreShellScreen(onSelectSection = {})
        }
    }
}
