package io.github.jameslac.healthiswealth.screens

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.navigation.QuickStatBadgeItem

/**
 * Initial synchronous fallback Quick-Stats badges rendered on the first frame before
 * `HealthRepository` emits Today's live snapshot.
 */
internal val DEFAULT_DEMO_QUICK_STATS: List<QuickStatBadgeItem> = listOf(
    QuickStatBadgeItem(
        metricId = QuickStatMetricIds.DAILY_RECOVERY,
        shortLabel = "REC",
        value = "89",
        category = HealthCategory.Recovery,
        status = HealthStatus.Optimal
    ),
    QuickStatBadgeItem(
        metricId = QuickStatMetricIds.OVERNIGHT_HRV,
        shortLabel = "HRV",
        value = "66 ms",
        category = HealthCategory.Vitals,
        status = HealthStatus.Optimal
    ),
    QuickStatBadgeItem(
        metricId = QuickStatMetricIds.SLEEP_DURATION,
        shortLabel = "SLP",
        value = "7h 48m",
        category = HealthCategory.Sleep,
        status = HealthStatus.Optimal
    ),
    QuickStatBadgeItem(
        metricId = QuickStatMetricIds.DAILY_LOAD,
        shortLabel = "LOAD",
        value = "78",
        category = HealthCategory.Load,
        status = HealthStatus.Optimal
    )
)
