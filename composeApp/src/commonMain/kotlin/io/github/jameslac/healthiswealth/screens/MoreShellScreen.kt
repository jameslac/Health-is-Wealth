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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.navigation.MoreSectionId
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination
import io.github.jameslac.healthiswealth.settings.SettingsDirectoryRowCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Garmin Connect-inspired `More` catch-all directory tab organizing deeper health sub-categories,
 * activity archives, wearable connections, and athlete profile modules that do not belong on the
 * quick front-page dashboard.
 */
@Composable
fun MoreShellScreen(
    onSelectSection: (MoreSectionId) -> Unit,
    modifier: Modifier = Modifier,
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
                    text = "More",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "In-depth activity logs, biometric catalogs, devices, and athlete profile",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Activities & Biometrics",
                    subtitle = "Deep-dive views beyond the quick Today summary"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = listOf(
                        {
                            SettingsDirectoryRowCard(
                                title = MoreSectionId.WorkoutLog.title,
                                subtitle = MoreSectionId.WorkoutLog.subtitle,
                                icon = HealthIcons.Load,
                                onClick = { onSelectSection(MoreSectionId.WorkoutLog) }
                            )
                        },
                        {
                            SettingsDirectoryRowCard(
                                title = MoreSectionId.VitalsCatalog.title,
                                subtitle = MoreSectionId.VitalsCatalog.subtitle,
                                icon = HealthIcons.Vitals,
                                onClick = { onSelectSection(MoreSectionId.VitalsCatalog) }
                            )
                        }
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Devices & Athlete Profile",
                    subtitle = "Pluggable wearable sources and personal training zones"
                )
                AdaptiveCardGrid(
                    useTwoColumns = useTwoColumns,
                    cards = listOf(
                        {
                            SettingsDirectoryRowCard(
                                title = MoreSectionId.WearableConnections.title,
                                subtitle = MoreSectionId.WearableConnections.subtitle,
                                icon = HealthIcons.Wearable,
                                onClick = { onSelectSection(MoreSectionId.WearableConnections) }
                            )
                        },
                        {
                            SettingsDirectoryRowCard(
                                title = MoreSectionId.AthleteProfile.title,
                                subtitle = MoreSectionId.AthleteProfile.subtitle,
                                icon = HealthIcons.AthleteProfile,
                                onClick = { onSelectSection(MoreSectionId.AthleteProfile) }
                            )
                        }
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Drill-down screen for an individual [MoreSectionId] inside the `More` tab's back stack.
 */
@Composable
fun MoreSectionShellScreen(
    sectionId: MoreSectionId,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    onOpenOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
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
                        title = "Recorded Sessions (Synthetic Sample)",
                        subtitle = "Tap any session to open its full workout breakdown"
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
                MoreSectionId.VitalsCatalog -> {
                    SectionHeader(
                        title = "Tier 1 & Tier 2 Metrics Catalog",
                        subtitle = "Tap any metric to inspect 7d / 30d / 90d snapshots"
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
