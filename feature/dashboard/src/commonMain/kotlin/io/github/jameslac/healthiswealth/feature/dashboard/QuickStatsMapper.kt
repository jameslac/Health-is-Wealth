package io.github.jameslac.healthiswealth.feature.dashboard

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedPillar
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Presentation model for a single pinned Quick-Stat badge anchored to **Today's** latest snapshot
 * inside the persistent top utility bar.
 */
@Immutable
data class DashboardQuickStatUiModel(
    val metricId: String,
    val shortLabel: String,
    val value: String,
    val category: HealthCategory,
    val status: HealthStatus,
    val spokenSummary: String
)

/**
 * Maps Today's latest [DailyHealthSnapshot] and user [AthleteProfile.pinnedQuickStatMetricIds] into
 * deterministic top-bar badges without mutating when the user browses historical dates below.
 */
object QuickStatsMapper {
    private const val SLEEP_ATTENTION_DEFICIT_SECONDS = -3_600L
    private const val SLEEP_OPTIMAL_DEFICIT_SECONDS = -900L
    private const val STEPS_OPTIMAL_FLOOR = 8_500
    private const val STEPS_STEADY_FLOOR = 5_000
    private const val VENDOR_SHORT_LABEL_MAX = 6

    fun mapTodayQuickStats(
        todaySnapshot: DailyHealthSnapshot,
        profile: AthleteProfile
    ): List<DashboardQuickStatUiModel> = profile.pinnedQuickStatMetricIds.map { metricId ->
        resolveSingleQuickStat(metricId = metricId, snapshot = todaySnapshot, profile = profile)
    }

    private fun resolveSingleQuickStat(
        metricId: String,
        snapshot: DailyHealthSnapshot,
        profile: AthleteProfile
    ): DashboardQuickStatUiModel = when (metricId) {
        QuickStatMetricIds.DAILY_RECOVERY -> mapPillarBadge(
            metricId = metricId,
            shortLabel = "REC",
            fullLabel = "Today's Recovery",
            pillar = snapshot.synthesized.recovery,
            category = HealthCategory.Recovery
        )
        QuickStatMetricIds.SLEEP_SCORE -> mapPillarBadge(
            metricId = metricId,
            shortLabel = "SLP",
            fullLabel = "Today's Sleep Score",
            pillar = snapshot.synthesized.sleep,
            category = HealthCategory.Sleep
        )
        QuickStatMetricIds.DAILY_LOAD -> mapPillarBadge(
            metricId = metricId,
            shortLabel = "LOAD",
            fullLabel = "Today's Day Load",
            pillar = snapshot.synthesized.load,
            category = HealthCategory.Load
        )
        QuickStatMetricIds.OVERNIGHT_HRV -> mapHrvBadge(metricId, snapshot)
        QuickStatMetricIds.RESTING_HR -> mapRestingHrBadge(metricId, snapshot)
        QuickStatMetricIds.SLEEP_DURATION -> mapSleepDurationBadge(metricId, snapshot, profile)
        QuickStatMetricIds.DAILY_STEPS -> mapStepsBadge(metricId, snapshot)
        QuickStatMetricIds.VENDOR_PRIMARY_SIGNAL -> mapVendorBadge(metricId, snapshot.vendorMetrics.firstOrNull())
        else -> QuickStatsSecondaryBadgeHelper.resolve(metricId, snapshot, profile)
            ?: mapVendorBadge(metricId, snapshot.vendorMetrics.firstOrNull { it.id == metricId })
    }

    private fun mapPillarBadge(
        metricId: String,
        shortLabel: String,
        fullLabel: String,
        pillar: SynthesizedPillar,
        category: HealthCategory
    ): DashboardQuickStatUiModel {
        val status = DashboardFormatting.mapPillarBandToStatus(pillar.band)
        val statusWord = DashboardFormatting.mapPillarBandLabel(pillar.band)
        val valueText = pillar.score?.toString() ?: "—"
        return DashboardQuickStatUiModel(
            metricId = metricId,
            shortLabel = shortLabel,
            value = valueText,
            category = category,
            status = status,
            spokenSummary = "$fullLabel: $valueText. Status: $statusWord."
        )
    }

    private fun mapHrvBadge(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val hrv = snapshot.hrv
        return if (hrv == null) {
            unavailableQuickStat(metricId, "HRV", "Today's Overnight HRV", HealthCategory.Vitals)
        } else {
            val rounded = hrv.overnightRmssdMillis.roundToInt()
            val low = hrv.vendorBaselineLowMillis ?: snapshot.synthesized.rollingContext.hrv7dMeanMillis?.minus(4.0)
            val status = if (low != null && hrv.overnightRmssdMillis < low) {
                HealthStatus.Attention
            } else {
                HealthStatus.Optimal
            }
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "HRV",
                value = "$rounded ms",
                category = HealthCategory.Vitals,
                status = status,
                spokenSummary = "Today's Overnight HRV: $rounded milliseconds. Status: ${status.defaultLabel}."
            )
        }
    }

    private fun mapRestingHrBadge(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val rhr = snapshot.heartRate?.restingHrBpm
        return if (rhr == null) {
            unavailableQuickStat(metricId, "RHR", "Today's Resting Heart Rate", HealthCategory.Vitals)
        } else {
            val baseline = snapshot.synthesized.rollingContext.rhr7dMeanBpm
            val status = when {
                baseline != null && rhr > baseline + 3.0 -> HealthStatus.Attention
                baseline != null && rhr > baseline + 1.5 -> HealthStatus.Moderate
                else -> HealthStatus.Optimal
            }
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "RHR",
                value = "$rhr bpm",
                category = HealthCategory.Vitals,
                status = status,
                spokenSummary = "Today's Resting Heart Rate: $rhr beats per minute. Status: ${status.defaultLabel}."
            )
        }
    }

    private fun mapSleepDurationBadge(
        metricId: String,
        snapshot: DailyHealthSnapshot,
        profile: AthleteProfile
    ): DashboardQuickStatUiModel {
        val sleep = snapshot.primarySleep
        return if (sleep == null) {
            unavailableQuickStat(metricId, "SLP", "Today's Sleep Duration", HealthCategory.Sleep)
        } else {
            val formatted = DashboardFormatting.formatDurationHm(sleep.totalSleepSeconds)
            val delta = sleep.sleepNeedDeltaSeconds(profile.targetSleepDurationSeconds)
            val status = when {
                delta <= SLEEP_ATTENTION_DEFICIT_SECONDS -> HealthStatus.Attention
                delta < SLEEP_OPTIMAL_DEFICIT_SECONDS -> HealthStatus.Moderate
                else -> HealthStatus.Optimal
            }
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "SLP",
                value = formatted,
                category = HealthCategory.Sleep,
                status = status,
                spokenSummary = "Today's Sleep Duration: $formatted. Status: ${status.defaultLabel}."
            )
        }
    }

    private fun mapStepsBadge(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val steps = snapshot.vitals?.steps
        return if (steps == null) {
            unavailableQuickStat(metricId, "STEPS", "Today's Steps", HealthCategory.Load)
        } else {
            val formatted = DashboardFormatting.formatNumberWithCommas(steps)
            val status = when {
                steps >= STEPS_OPTIMAL_FLOOR -> HealthStatus.Optimal
                steps >= STEPS_STEADY_FLOOR -> HealthStatus.Moderate
                else -> HealthStatus.Neutral
            }
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "STEPS",
                value = formatted,
                category = HealthCategory.Load,
                status = status,
                spokenSummary = "Today's Steps: $formatted. Status: ${status.defaultLabel}."
            )
        }
    }

    private fun mapVendorBadge(metricId: String, vendorMetric: VendorMetric?): DashboardQuickStatUiModel =
        if (vendorMetric == null) {
            unavailableQuickStat(metricId, "SIG", "Today's Device Signal", HealthCategory.Recovery)
        } else {
            val formatted = DashboardFormatting.formatOneDecimal(vendorMetric.scalarValue).removeSuffix(".0")
            DashboardQuickStatUiModel(
                metricId = vendorMetric.id,
                shortLabel = vendorMetric.vendorDisplayName.take(VENDOR_SHORT_LABEL_MAX).uppercase(),
                value = formatted,
                category = HealthCategory.Recovery,
                status = HealthStatus.Optimal,
                spokenSummary = "Today's ${vendorMetric.vendorDisplayName}: $formatted."
            )
        }
}

private object QuickStatsSecondaryBadgeHelper {
    private const val SPO2_OPTIMAL_FLOOR = 95.0
    private const val TEMP_ELEVATED_DELTA_C = 0.25

    fun resolve(metricId: String, snapshot: DailyHealthSnapshot, profile: AthleteProfile): DashboardQuickStatUiModel? =
        when (metricId) {
            QuickStatMetricIds.ACTIVE_CALORIES -> mapCalories(metricId, snapshot)
            QuickStatMetricIds.SPO2 -> mapSpo2(metricId, snapshot)
            QuickStatMetricIds.RESPIRATION_RATE -> mapRespiration(metricId, snapshot)
            QuickStatMetricIds.SKIN_TEMP_DELTA -> mapSkinTemp(metricId, snapshot, profile)
            QuickStatMetricIds.VO2_MAX -> mapVo2Max(metricId, snapshot)
            else -> null
        }

    private fun mapVo2Max(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val vo2 = snapshot.vitals?.vo2MaxMlKgMin
        return if (vo2 == null) {
            unavailableQuickStat(metricId, "VO2", "Today's VO2max", HealthCategory.Load)
        } else {
            val formatted = DashboardFormatting.formatOneDecimal(vo2)
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "VO2",
                value = formatted,
                category = HealthCategory.Load,
                status = HealthStatus.Optimal,
                spokenSummary = "Today's VO2max: $formatted milliliters per kilogram per minute."
            )
        }
    }

    private fun mapCalories(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val kcal = snapshot.vitals?.activeCaloriesKcal?.roundToInt()
        return if (kcal == null) {
            unavailableQuickStat(metricId, "KCAL", "Today's Active Calories", HealthCategory.Load)
        } else {
            val formatted = "${DashboardFormatting.formatNumberWithCommas(kcal)} kcal"
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "KCAL",
                value = formatted,
                category = HealthCategory.Load,
                status = HealthStatus.Optimal,
                spokenSummary = "Today's Active Energy: $formatted."
            )
        }
    }

    private fun mapSpo2(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val spo2 = snapshot.vitals?.spo2Percent
        return if (spo2 == null) {
            unavailableQuickStat(metricId, "SpO2", "Today's Blood Oxygen", HealthCategory.Vitals)
        } else {
            val rounded = spo2.roundToInt()
            val status = if (spo2 >= SPO2_OPTIMAL_FLOOR) HealthStatus.Optimal else HealthStatus.Attention
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "SpO2",
                value = "$rounded%",
                category = HealthCategory.Vitals,
                status = status,
                spokenSummary = "Today's Blood Oxygen: $rounded percent. Status: ${status.defaultLabel}."
            )
        }
    }

    private fun mapRespiration(metricId: String, snapshot: DailyHealthSnapshot): DashboardQuickStatUiModel {
        val resp = snapshot.vitals?.respirationBrpm
        return if (resp == null) {
            unavailableQuickStat(metricId, "RESP", "Today's Respiration", HealthCategory.Vitals)
        } else {
            val formatted = "${DashboardFormatting.formatOneDecimal(resp)} brpm"
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "RESP",
                value = formatted,
                category = HealthCategory.Vitals,
                status = HealthStatus.Optimal,
                spokenSummary = "Today's Respiration Rate: $formatted."
            )
        }
    }

    private fun mapSkinTemp(
        metricId: String,
        snapshot: DailyHealthSnapshot,
        profile: AthleteProfile
    ): DashboardQuickStatUiModel {
        val deltaC = snapshot.vitals?.skinTemperatureDeltaCelsius
        return if (deltaC == null) {
            unavailableQuickStat(metricId, "TEMP", "Today's Skin Temperature Delta", HealthCategory.Vitals)
        } else {
            val formatted = DashboardFormatting.formatTemperatureDelta(
                deltaCelsius = deltaC,
                unit = profile.unitPreferences.temperature
            )
            val status = if (abs(deltaC) >= TEMP_ELEVATED_DELTA_C) {
                HealthStatus.Attention
            } else {
                HealthStatus.Optimal
            }
            DashboardQuickStatUiModel(
                metricId = metricId,
                shortLabel = "TEMP",
                value = formatted,
                category = HealthCategory.Vitals,
                status = status,
                spokenSummary = "Today's Skin Temperature Delta: $formatted. Status: ${status.defaultLabel}."
            )
        }
    }
}

private fun unavailableQuickStat(
    metricId: String,
    shortLabel: String,
    fullLabel: String,
    category: HealthCategory
): DashboardQuickStatUiModel = DashboardQuickStatUiModel(
    metricId = metricId,
    shortLabel = shortLabel,
    value = "—",
    category = category,
    status = HealthStatus.Neutral,
    spokenSummary = "$fullLabel: No data recorded today."
)
