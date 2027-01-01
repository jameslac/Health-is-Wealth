package io.github.jameslac.healthiswealth.screens

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.navigation.QuickStatBadgeItem

@Immutable
internal data class SyntheticMetricSample(
    val id: String,
    val shortLabel: String,
    val title: String,
    val value: String,
    val unit: String? = null,
    val category: HealthCategory,
    val status: HealthStatus,
    val statusLabel: String? = null,
    val deltaText: String,
    val subtitle: String,
    val detailNotes: String
) {
    val compactDisplayValue: String
        get() = when {
            unit == null || unit.startsWith("/") -> value
            else -> "$value $unit"
        }
}

@Immutable
internal data class SyntheticWorkoutSample(
    val id: String,
    val title: String,
    val duration: String,
    val status: HealthStatus,
    val statusLabel: String,
    val deltaText: String,
    val subtitle: String,
    val detailNotes: String
)

internal val SYNTHETIC_DEMO_METRICS: List<SyntheticMetricSample> = listOf(
    SyntheticMetricSample(
        id = "daily_recovery",
        shortLabel = "Recovery",
        title = "Daily Recovery",
        value = "84",
        unit = "/ 100",
        category = HealthCategory.Recovery,
        status = HealthStatus.Optimal,
        deltaText = "+9 pts vs 30d rolling baseline",
        subtitle = "Synthesized from overnight HRV, RHR, and sleep",
        detailNotes = "App-synthesized Tier 2 pillar combining overnight HRV RMSSD (+6 ms above " +
            "7d baseline), resting HR (49 bpm), and sleep efficiency (91%)."
    ),
    SyntheticMetricSample(
        id = "overnight_hrv",
        shortLabel = "HRV",
        title = "Overnight HRV (RMSSD)",
        value = "62",
        unit = "ms",
        category = HealthCategory.Vitals,
        status = HealthStatus.Moderate,
        deltaText = "Within 7d normal range (58–66 ms)",
        subtitle = "Demo preview · Zero personal data",
        detailNotes = "Tier 1 raw overnight RMSSD average attributed to wake date so travel and " +
            "DST transitions never skew 7-day or 30-day rolling baselines."
    ),
    SyntheticMetricSample(
        id = "sleep_duration",
        shortLabel = "Sleep",
        title = "Sleep Duration",
        value = "6h 18m",
        category = HealthCategory.Sleep,
        status = HealthStatus.Attention,
        statusLabel = "Below target",
        deltaText = "-1h 12m vs 7h 30m sleep need",
        subtitle = "Deep 1h 24m · REM 1h 32m · Light 3h 22m",
        detailNotes = "Full stage timeline, baseline band charts, and 30-day synthetic demo " +
            "repository wire into :feature:dashboard in Steps 3–5 (#24–#26)."
    ),
    SyntheticMetricSample(
        id = "day_strain_load",
        shortLabel = "Load",
        title = "Cardio & Activity Load",
        value = "68",
        unit = "pts",
        category = HealthCategory.Load,
        status = HealthStatus.Optimal,
        statusLabel = "Balanced",
        deltaText = "8,940 steps · 540 active kcal",
        subtitle = "1 threshold run + active recovery walk",
        detailNotes = "Combines heart-rate zone time-in-zone impulse with daily active energy " +
            "expenditure across deduplicated wearable sources."
    )
)

internal val SYNTHETIC_DEMO_WORKOUTS: List<SyntheticWorkoutSample> = listOf(
    SyntheticWorkoutSample(
        id = "workout_tempo_run",
        title = "Threshold Tempo Run",
        duration = "48m 12s",
        status = HealthStatus.Optimal,
        statusLabel = "Zone 4 Focus",
        deltaText = "8.6 km · Avg HR 164 bpm · 512 kcal",
        subtitle = "Synthetic .FIT sample · Yesterday 07:15",
        detailNotes = "20m warm-up in Zone 2, 20m sustained threshold block at 168–173 bpm, " +
            "and 8m easy cool-down."
    ),
    SyntheticWorkoutSample(
        id = "workout_aerobic_ride",
        title = "Zone 2 Aerobic Endurance Ride",
        duration = "1h 15m",
        status = HealthStatus.Moderate,
        statusLabel = "Aerobic Base",
        deltaText = "34.2 km · Avg HR 138 bpm · 620 kcal",
        subtitle = "Synthetic .FIT sample · 3 days ago",
        detailNotes = "Steady aerobic base session staying 92% within Zone 2 heart-rate cap."
    )
)

/**
 * Default pinned Quick-Stats badges shown in the persistent top utility bar during Milestone 1.
 *
 * Designed as an ordered, data-driven list so users will be able to customize which Tier 1 / Tier 2
 * metrics are pinned to the header once `FakeHealthRepository` and local preferences land.
 */
internal val DEFAULT_DEMO_QUICK_STATS: List<QuickStatBadgeItem> =
    SYNTHETIC_DEMO_METRICS.map { sample ->
        QuickStatBadgeItem(
            metricId = sample.id,
            shortLabel = sample.shortLabel,
            value = sample.compactDisplayValue,
            category = sample.category,
            status = sample.status
        )
    }
