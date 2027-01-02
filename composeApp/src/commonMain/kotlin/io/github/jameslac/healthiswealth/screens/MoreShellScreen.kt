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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetNavRow
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.VitalsCatalogRouteScreen
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.WorkoutLogRouteScreen
import io.github.jameslac.healthiswealth.navigation.MoreSectionId
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Garmin Connect-inspired `More` directory tab organized into sleek grouped-inset sections with
 * live right-aligned summaries.
 */
@Composable
fun MoreShellScreen(
    onSelectSection: (MoreSectionId) -> Unit,
    modifier: Modifier = Modifier,
    workoutCountSummary: String = "90d log",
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
 * Drill-down dispatcher for an individual [MoreSectionId] inside the `More` tab's back stack,
 * delegating `WorkoutLog` and `VitalsCatalog` to `:feature:dashboard`.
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
    when (sectionId) {
        MoreSectionId.WorkoutLog -> {
            WorkoutLogRouteScreen(
                healthRepository = healthRepository,
                onWorkoutClick = onWorkoutClick,
                onBack = onBack,
                modifier = modifier
            )
        }
        MoreSectionId.VitalsCatalog -> {
            VitalsCatalogRouteScreen(
                healthRepository = healthRepository,
                onMetricClick = onMetricClick,
                onBack = onBack,
                modifier = modifier
            )
        }
        MoreSectionId.WearableConnections,
        MoreSectionId.AthleteProfile -> {
            PlannedMoreSectionScreen(
                sectionId = sectionId,
                onOpenOnboarding = onOpenOnboarding,
                onBack = onBack,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun PlannedMoreSectionScreen(
    sectionId: MoreSectionId,
    onOpenOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            DrillDownTopBar(
                title = sectionId.title,
                onBack = onBack
            )

            if (sectionId == MoreSectionId.WearableConnections) {
                EmptyState(
                    icon = HealthIcons.Wearable,
                    title = "Pluggable Wearable Connections (Milestones 2–3)",
                    description = "Garmin Connect Personal API (with cached 24-hour JWTs and " +
                        "pure-Kotlin .FIT parsing) lands first, followed by Apple HealthKit, " +
                        "Polar AccessLink, and Android Health Connect.",
                    actionLabel = "Preview First-Run Welcome",
                    onActionClick = onOpenOnboarding
                )
            } else {
                EmptyState(
                    icon = HealthIcons.AthleteProfile,
                    title = "Athlete Profile & Pinned Quick Stats (Milestone 2)",
                    description = "Configure local fallback max/resting heart rate, custom HR " +
                        "zones, target sleep need, metric/imperial units, and choose which " +
                        "quick-stat badges stay pinned in the top bar."
                )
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
