package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineBandSpec
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurvePoint
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayReferenceLine
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendPoint
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageBlock
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTotalSummary
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import kotlinx.datetime.LocalDate

/**
 * Selectable rolling trend window shared across `MetricDetail` and `Trends`.
 */
enum class TrendWindow(val label: String, val dayCount: Int, val trailingOffsetDays: Int) {
    SEVEN_DAYS(label = "7D", dayCount = 7, trailingOffsetDays = 6),
    THIRTY_DAYS(label = "30D", dayCount = 30, trailingOffsetDays = 29),
    NINETY_DAYS(label = "90D", dayCount = 90, trailingOffsetDays = 89);

    companion object {
        fun fromLabel(label: String): TrendWindow = entries.firstOrNull { it.label == label } ?: THIRTY_DAYS
    }
}

/**
 * Identifies where a metric sits within our Two-Tier Canonical Domain Architecture.
 */
enum class MetricTierBadge(val shortTag: String, val description: String) {
    TIER_1_RAW(
        shortTag = "Tier 1 Raw Biometric",
        description = "Objective physiological measurement normalized across wearables with full source provenance."
    ),
    TIER_2_SYNTHESIZED(
        shortTag = "Tier 2 App-Synthesized",
        description = "Transparent 0–100 daily pillar derived locally from Tier 1 raw biometrics and rolling baselines."
    ),
    TIER_2_VENDOR_NATIVE(
        shortTag = "Tier 2 Vendor-Native",
        description = "First-party wearable signal preserved unmodified in its native scale and terminology."
    )
}

@Immutable
data class MetricStatCellUiModel(val label: String, val value: String, val supportingText: String? = null)

@Immutable
data class DailyMetricBreakdownRowUiModel(
    val dateIso: String,
    val dateLabel: String,
    val formattedValue: String,
    val deltaOrStatusText: String,
    val sourceBadge: String,
    val status: HealthStatus,
    val isAnchorDate: Boolean = false
)

@Immutable
sealed interface MetricCompanionChartUiModel {
    @Immutable
    data class SleepHypnogram(
        val sectionTitle: String,
        val sectionSubtitle: String,
        val blocks: List<SleepStageBlock>,
        val sleepStartLabel: String,
        val midSleepLabel: String?,
        val wakeTimeLabel: String,
        val stageTotals: List<SleepStageTotalSummary>,
        val defaultCalloutText: String,
        val napCallout: String?,
        val accessibilitySummary: String
    ) : MetricCompanionChartUiModel

    @Immutable
    data class IntradayCurve(
        val sectionTitle: String,
        val sectionSubtitle: String,
        val points: List<IntradayCurvePoint>,
        val fixedScaleMin: Float?,
        val fixedScaleMax: Float?,
        val referenceLines: List<IntradayReferenceLine>,
        val defaultCalloutText: String,
        val accessibilitySummary: String
    ) : MetricCompanionChartUiModel
}

@Immutable
sealed interface MetricDetailBodyState {
    data object Loading : MetricDetailBodyState

    @Immutable
    data class NotFound(val metricId: String, val message: String) : MetricDetailBodyState

    @Immutable
    data class Ready(
        val metricId: String,
        val title: String,
        val category: HealthCategory,
        val tierBadge: MetricTierBadge,
        val anchorDate: LocalDate,
        val anchorDateLabel: String,
        val isHistoricalAnchor: Boolean,
        val headlineValue: String,
        val headlineUnit: String?,
        val headlineStatus: HealthStatus,
        val headlineStatusLabel: String,
        val headlineDeltaText: String,
        val sourceSummary: String,
        val trendPoints: List<LineTrendPoint>,
        val baselineBand: BaselineBandSpec?,
        val trendCalloutText: String,
        val trendAccessibilitySummary: String,
        val comparisonCells: List<MetricStatCellUiModel>,
        val companionChart: MetricCompanionChartUiModel?,
        val domainNotes: String,
        val contributorItems: List<MetricStatCellUiModel>,
        val dailyBreakdown: List<DailyMetricBreakdownRowUiModel>
    ) : MetricDetailBodyState
}

@Immutable
data class MetricDetailUiState(
    val selectedWindow: TrendWindow = TrendWindow.THIRTY_DAYS,
    val body: MetricDetailBodyState = MetricDetailBodyState.Loading
)
