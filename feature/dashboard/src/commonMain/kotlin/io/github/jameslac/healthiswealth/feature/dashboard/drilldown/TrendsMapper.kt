package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineBandSpec
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendPoint
import io.github.jameslac.healthiswealth.core.designsystem.component.buildLineTrendSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.repository.ConnectedSourceSummary
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.core.domain.time.WakeDateAttribution
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardDateFormatting
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardFormatting
import io.github.jameslac.healthiswealth.feature.dashboard.TodayVitalsMapper
import io.github.jameslac.healthiswealth.feature.dashboard.WorkoutRowUiModel
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate

@Immutable
data class TrendOverviewCardUiModel(
    val metricId: String,
    val title: String,
    val tierTag: String,
    val category: HealthCategory,
    val status: HealthStatus,
    val windowAverageText: String,
    val latestValueText: String,
    val periodDeltaText: String,
    val points: List<LineTrendPoint>,
    val baselineBand: BaselineBandSpec?,
    val chartAccessibilitySummary: String,
    val cardAccessibilitySummary: String
)

@Immutable
data class TrendSectionGroupUiModel(
    val sectionTitle: String,
    val sectionSubtitle: String,
    val cards: List<TrendOverviewCardUiModel>
)

@Immutable
data class TrendsUiState(
    val selectedWindow: TrendWindow = TrendWindow.THIRTY_DAYS,
    val isLoading: Boolean = true,
    val windowSpanSubtitle: String = "",
    val trainingVolumeSummary: String = "",
    val groups: List<TrendSectionGroupUiModel> = emptyList(),
    val recentWorkouts: List<WorkoutRowUiModel> = emptyList(),
    val totalWindowWorkoutsCount: Int = 0
)

/**
 * Pure mapper assembling multi-metric [TrendsUiState] sections across `7D`, `30D`, and `90D`.
 */
object TrendsMapper {
    private const val RECENT_WORKOUT_PREVIEW_LIMIT = 4
    private const val SECONDS_PER_HOUR_F = 3_600f

    private val PRIMARY_BIOMETRIC_TREND_IDS: Set<String> = setOf(
        QuickStatMetricIds.OVERNIGHT_HRV,
        QuickStatMetricIds.RESTING_HR,
        QuickStatMetricIds.SLEEP_DURATION,
        QuickStatMetricIds.DAILY_STEPS,
        QuickStatMetricIds.ACTIVE_CALORIES,
        QuickStatMetricIds.VO2_MAX,
        QuickStatMetricIds.SKIN_TEMP_DELTA,
        QuickStatMetricIds.RESPIRATION_RATE,
        QuickStatMetricIds.SPO2
    )

    internal fun map(
        latestDate: LocalDate,
        window: TrendWindow,
        windowSnapshots: List<DailyHealthSnapshot>,
        priorSnapshots: List<DailyHealthSnapshot>,
        profile: AthleteProfile,
        connectedSources: List<ConnectedSourceSummary>
    ): TrendsUiState {
        val ordered = windowSnapshots.sortedBy { it.date }
        val byDate = ordered.associateBy { it.date }
        val calendarDates = WakeDateAttribution.trailingCalendarDates(latestDate, window.dayCount)
        val todaySnapshot = byDate[latestDate] ?: ordered.lastOrNull()
        val descriptors = if (todaySnapshot != null) {
            MetricDescriptorResolver.buildActiveCatalogDescriptors(todaySnapshot, ordered, profile)
        } else {
            emptyList()
        }

        val allCards = descriptors.mapNotNull { desc ->
            buildTrendOverviewCard(desc, window, calendarDates, byDate, ordered, priorSnapshots, profile)
        }
        val groups = buildTrendGroups(allCards, window, connectedSources)

        val allWorkoutsDesc = ordered
            .sortedByDescending { it.date }
            .flatMap { it.workouts }
        val recentRows = TodayVitalsMapper.mapWorkouts(
            workouts = allWorkoutsDesc.take(RECENT_WORKOUT_PREVIEW_LIMIT),
            profile = profile
        )
        val recordedDays = ordered.count { day ->
            day.hrv != null || day.primarySleep != null || day.vitals != null || day.heartRate != null
        }
        val startHeader = DashboardDateFormatting.formatFullDayHeader(calendarDates.first()).substringAfter(", ")
        val endHeader = DashboardDateFormatting.formatFullDayHeader(calendarDates.last()).substringAfter(", ")

        return TrendsUiState(
            selectedWindow = window,
            isLoading = false,
            windowSpanSubtitle = "$startHeader – $endHeader · $recordedDays of ${calendarDates.size} days recorded",
            trainingVolumeSummary = formatTrainingVolumeSummary(allWorkoutsDesc, profile),
            groups = groups,
            recentWorkouts = recentRows,
            totalWindowWorkoutsCount = allWorkoutsDesc.size
        )
    }

    private fun buildTrendGroups(
        allCards: List<TrendOverviewCardUiModel>,
        window: TrendWindow,
        connectedSources: List<ConnectedSourceSummary>
    ): List<TrendSectionGroupUiModel> {
        val pillarCards = allCards.filter { it.tierTag == MetricTierBadge.TIER_2_SYNTHESIZED.shortTag }
        val biometricCards = allCards.filter { it.metricId in PRIMARY_BIOMETRIC_TREND_IDS }
        val vendorCards = allCards.filter { it.tierTag == MetricTierBadge.TIER_2_VENDOR_NATIVE.shortTag }
        return buildList {
            if (pillarCards.isNotEmpty()) {
                add(
                    TrendSectionGroupUiModel(
                        sectionTitle = "Synthesized Daily Pillars",
                        sectionSubtitle = "${window.label} rolling averages vs. prior ${window.label.lowercase()}",
                        cards = pillarCards
                    )
                )
            }
            if (biometricCards.isNotEmpty()) {
                add(
                    TrendSectionGroupUiModel(
                        sectionTitle = "Tier 1 Physiological Baselines",
                        sectionSubtitle = "Shaded dashed band marks your personal rolling baseline",
                        cards = biometricCards
                    )
                )
            }
            if (vendorCards.isNotEmpty()) {
                val sourceName = connectedSources.firstOrNull()?.displayName ?: "Connected Wearable"
                add(
                    TrendSectionGroupUiModel(
                        sectionTitle = "Vendor-Native Device Signals",
                        sectionSubtitle = "Unmodified Tier 2 trajectories from $sourceName",
                        cards = vendorCards
                    )
                )
            }
        }
    }

    @Suppress("LongParameterList")
    private fun buildTrendOverviewCard(
        descriptor: ResolvedMetricDescriptor,
        window: TrendWindow,
        calendarDates: List<LocalDate>,
        byDate: Map<LocalDate, DailyHealthSnapshot>,
        orderedSnapshots: List<DailyHealthSnapshot>,
        priorSnapshots: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): TrendOverviewCardUiModel? {
        val extractedByDate = LinkedHashMap<LocalDate, ExtractedDailyMetricPoint>()
        for (date in calendarDates) {
            val day = byDate[date] ?: continue
            descriptor.extractDay(day, profile)?.let { extractedByDate[date] = it }
        }
        if (extractedByDate.isEmpty()) return null

        val values = extractedByDate.values.map { it.numericValue }
        val mean = values.average().toFloat()
        val meanText = descriptor.formatNumericMean(mean, profile)
        val latestEntry = extractedByDate.entries.last().value
        val priorValues = priorSnapshots.mapNotNull { descriptor.extractDay(it, profile)?.numericValue }
        val deltaText = formatOverviewDelta(descriptor, window, mean, priorValues, profile)
        val band = descriptor.buildBaselineBand(orderedSnapshots, values, profile)

        val points = calendarDates.map { date ->
            val shortDate = DashboardDateFormatting.formatFullDayHeader(date).substringAfter(", ")
            val pt = extractedByDate[date]
            if (pt != null) {
                LineTrendPoint(
                    xLabel = shortDate,
                    value = pt.numericValue,
                    formattedValue = pt.formattedValue,
                    status = pt.status,
                    isHighlightedAnchor = date == calendarDates.last()
                )
            } else {
                LineTrendPoint(shortDate, null, "No record", HealthStatus.Neutral)
            }
        }
        val chartSummary = buildLineTrendSpeechSummary(
            metricTitle = descriptor.shortLabel,
            windowLabel = window.label,
            points = points,
            baselineBand = band,
            summaryHeadline = "${window.label} average $meanText"
        )
        return TrendOverviewCardUiModel(
            metricId = descriptor.canonicalRouteId,
            title = descriptor.shortLabel,
            tierTag = descriptor.tierBadge.shortTag,
            category = descriptor.category,
            status = latestEntry.status,
            windowAverageText = meanText,
            latestValueText = "Latest ${latestEntry.formattedValue}",
            periodDeltaText = deltaText,
            points = points,
            baselineBand = band,
            chartAccessibilitySummary = chartSummary,
            cardAccessibilitySummary = "${descriptor.shortLabel} (${window.label}): average $meanText, " +
                "$deltaText. Latest ${latestEntry.formattedValue}. Double-tap for full breakdown."
        )
    }

    private fun formatOverviewDelta(
        descriptor: ResolvedMetricDescriptor,
        window: TrendWindow,
        mean: Float,
        priorValues: List<Float>,
        profile: AthleteProfile
    ): String {
        if (priorValues.isEmpty()) return "${window.label} rolling mean"
        val diff = mean - priorValues.average().toFloat()
        val deltaPart = when (descriptor.canonicalRouteId) {
            QuickStatMetricIds.SLEEP_DURATION ->
                DashboardFormatting.formatSignedDurationHm((diff * SECONDS_PER_HOUR_F).toLong())
            QuickStatMetricIds.DAILY_STEPS ->
                "${if (diff >= 0f) "+" else ""}${DashboardFormatting.formatNumberWithCommas(diff.roundToInt())}"
            QuickStatMetricIds.VO2_MAX,
            QuickStatMetricIds.RESPIRATION_RATE ->
                DashboardFormatting.formatSignedOneDecimal(diff.toDouble())
            QuickStatMetricIds.SKIN_TEMP_DELTA -> {
                val unit = profile.unitPreferences.temperature
                DashboardFormatting.formatSignedOneDecimal(diff.toDouble()) +
                    if (unit.name == "FAHRENHEIT") "°F" else "°C"
            }
            else -> {
                val unit = descriptor.unitLabel.orEmpty()
                if (unit.isBlank() || unit == "/ 100") {
                    "${if (diff.roundToInt() >= 0) "+" else ""}${diff.roundToInt()} pts"
                } else {
                    DashboardFormatting.formatSignedInt(diff.roundToInt(), unit)
                }
            }
        }
        return "$deltaPart vs prior ${window.label.lowercase()}"
    }

    private fun formatTrainingVolumeSummary(
        workouts: List<io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord>,
        profile: AthleteProfile
    ): String {
        if (workouts.isEmpty()) return "No recorded workouts in selected timeframe"
        val totalDuration = DashboardFormatting.formatDurationHm(workouts.sumOf { it.durationSeconds })
        val totalMeters = workouts.mapNotNull { it.distanceMeters }.sum()
        val totalKcal = workouts.mapNotNull { it.activeCaloriesKcal }.sum().roundToInt()
        val parts = buildList {
            add("${workouts.size} workout(s)")
            add(totalDuration)
            if (totalMeters > 0.0) {
                add(DashboardFormatting.formatDistance(totalMeters, profile.unitPreferences.distance))
            }
            if (totalKcal > 0) {
                add("${DashboardFormatting.formatNumberWithCommas(totalKcal)} kcal")
            }
        }
        return parts.joinToString(" · ")
    }
}
