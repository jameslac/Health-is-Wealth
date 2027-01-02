package io.github.jameslac.healthiswealth.feature.dashboard

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import kotlinx.datetime.LocalDate

/**
 * UI preview / simulation mode allowing automated tests, Compose `@Preview`s, and Demo Mode testers
 * to verify loading, empty, and recoverable sync-error states without coupling `:feature:dashboard`
 * to `FakeHealthRepository`.
 */
enum class DashboardPreviewMode(val displayName: String) {
    Live(displayName = "Live Data"),
    Empty(displayName = "Empty Day"),
    Loading(displayName = "Loading"),
    SyncError(displayName = "Sync Error")
}

/**
 * Optional Demo Mode header chip descriptor supplied by `:composeApp` only while in Demo Data Mode.
 * `null` in production wearable mode.
 */
@Immutable
data class TodayDemoChipUiModel(val activeFeedLabel: String, val onOpenDemoControls: () -> Unit)

@Immutable
data class TodayDateHeaderUiModel(
    val selectedDate: LocalDate,
    val latestDate: LocalDate,
    val titleText: String,
    val relativeLabel: String,
    val provenanceText: String,
    val overlapSummary: String?,
    val canStepForward: Boolean
) {
    val isViewingPastDate: Boolean
        get() = selectedDate < latestDate
}

@Immutable
data class PillarGaugeUiModel(
    val metricId: String,
    val label: String,
    val score: Int?,
    val status: HealthStatus,
    val statusWord: String,
    val category: HealthCategory,
    val primaryDeltaText: String,
    val spokenSummary: String
)

@Immutable
data class HeroContributorChipUiModel(val label: String, val value: String)

@Immutable
data class HeroSynthesisUiModel(
    val recovery: PillarGaugeUiModel,
    val sleep: PillarGaugeUiModel,
    val load: PillarGaugeUiModel,
    val briefingHeadline: String,
    val confidenceNote: String?,
    val contributors: List<HeroContributorChipUiModel>
)

@Immutable
sealed interface VendorSignalVisualUiModel {
    @Immutable
    data class IntradaySparkline(
        val points: List<Float>,
        val minScale: Float,
        val maxScale: Float,
        val startFootnote: String,
        val endFootnote: String
    ) : VendorSignalVisualUiModel

    @Immutable
    data class ZeroCenteredBar(val value: Float, val maxAbs: Float, val minLabel: String, val maxLabel: String) :
        VendorSignalVisualUiModel

    @Immutable
    data class TargetBracketBar(
        val progressFraction: Float,
        val targetStartFraction: Float,
        val targetEndFraction: Float,
        val footnote: String
    ) : VendorSignalVisualUiModel

    @Immutable
    data class BoundedBar(val progressFraction: Float, val footnote: String? = null) : VendorSignalVisualUiModel

    @Immutable
    data class ScalarOnly(val footnote: String? = null) : VendorSignalVisualUiModel
}

@Immutable
data class VendorSignalItemUiModel(
    val metricId: String,
    val title: String,
    val formattedValue: String,
    val unitLabel: String?,
    val statusLabel: String?,
    val status: HealthStatus,
    val category: HealthCategory,
    val visual: VendorSignalVisualUiModel,
    val spokenSummary: String
)

@Immutable
data class VendorSignalsSectionUiModel(
    val sectionTitle: String,
    val sourceAttribution: String,
    val items: List<VendorSignalItemUiModel>
)

@Immutable
sealed interface VitalMicroVisualUiModel {
    @Immutable
    data class RangeAndSpark(
        val markerFraction: Float,
        val bandStartFraction: Float,
        val bandEndFraction: Float,
        val trailingSparkValues: List<Float>
    ) : VitalMicroVisualUiModel

    @Immutable
    data class SleepStagesAndSpark(
        val deepFraction: Float,
        val remFraction: Float,
        val lightFraction: Float,
        val awakeFraction: Float,
        val trailingSparkValues: List<Float>
    ) : VitalMicroVisualUiModel

    @Immutable
    data class ProgressAndSpark(val progressFraction: Float, val trailingSparkValues: List<Float>) :
        VitalMicroVisualUiModel
}

@Immutable
data class VitalTileUiModel(
    val metricId: String,
    val title: String,
    val value: String,
    val unit: String?,
    val trailingHeaderText: String?,
    val deltaOrSubtext: String,
    val category: HealthCategory,
    val status: HealthStatus,
    val microVisual: VitalMicroVisualUiModel,
    val spokenSummary: String
)

@Immutable
data class SecondaryVitalChipUiModel(
    val metricId: String?,
    val label: String,
    val value: String,
    val isHighlighted: Boolean = false,
    val spokenSummary: String
)

@Immutable
data class WorkoutZoneShareUiModel(val zoneNumber: Int, val fraction: Float)

@Immutable
data class WorkoutRowUiModel(
    val workoutId: String,
    val sportTag: String,
    val title: String,
    val durationText: String,
    val metaSummary: String,
    val zoneShares: List<WorkoutZoneShareUiModel>,
    val spokenSummary: String
)

@Immutable
sealed interface TodayBodyState {
    data object Loading : TodayBodyState

    @Immutable
    data class EmptyDay(val emptyTitle: String, val emptyDescription: String) : TodayBodyState

    @Immutable
    data class Ready(
        val hero: HeroSynthesisUiModel,
        val vendorSignals: VendorSignalsSectionUiModel?,
        val coreVitals: List<VitalTileUiModel>,
        val secondaryVitals: List<SecondaryVitalChipUiModel>,
        val workouts: List<WorkoutRowUiModel>,
        val syncErrorMessage: String? = null
    ) : TodayBodyState
}

@Immutable
data class TodayUiState(val header: TodayDateHeaderUiModel?, val body: TodayBodyState)
