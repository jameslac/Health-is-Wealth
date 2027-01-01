package io.github.jameslac.healthiswealth.navigation

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus

/**
 * Compact glanceable metric pill displayed in [PersistentQuickStatsTopBar].
 *
 * Kept data-driven so the pinned header badges can later be user-customized across any Tier 1 raw
 * biometric or Tier 2 vendor/synthesized signal.
 */
@Immutable
data class QuickStatBadgeItem(
    val metricId: String,
    val shortLabel: String,
    val value: String,
    val category: HealthCategory,
    val status: HealthStatus,
    val spokenSummary: String? = null
)
