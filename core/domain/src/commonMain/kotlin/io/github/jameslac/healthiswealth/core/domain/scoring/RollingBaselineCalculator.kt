package io.github.jameslac.healthiswealth.core.domain.scoring

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.signals.RollingBaselineContext
import io.github.jameslac.healthiswealth.core.domain.time.WakeDateAttribution
import kotlin.math.sqrt
import kotlinx.datetime.LocalDate

/**
 * Deduplicated Tier 1 daily biometric bundle consumed by [RollingBaselineCalculator] and
 * [SynthesizedPillarCalculator].
 */
data class DailyBiometricInputs(
    val date: LocalDate,
    val heartRate: DailyHeartRateSummary? = null,
    val hrv: HrvSummary? = null,
    val primarySleep: SleepSession? = null,
    val naps: List<SleepSession> = emptyList(),
    val workouts: List<ActivityRecord> = emptyList(),
    val vitals: DailyVitals? = null
) {
    val totalSleepSeconds: Long
        get() = (primarySleep?.totalSleepSeconds ?: 0L) + naps.sumOf { it.totalSleepSeconds }
}

/**
 * Computes 7-day acute and 30-day chronic physiological rolling baselines strictly from prior
 * calendar wake dates so DST transitions and timezone travel never skew day windows.
 */
object RollingBaselineCalculator {
    const val SHORT_WINDOW_DAYS = 7
    const val CHRONIC_WINDOW_DAYS = 30
    const val MIN_ESTABLISHED_BASELINE_DAYS = 3

    /**
     * Builds a [RollingBaselineContext] for [targetDate] from historical [priorHistoryByDate]
     * (and optional prior synthesized daily load scores in [priorLoadScoresByDate]).
     */
    fun computeContext(
        targetDate: LocalDate,
        priorHistoryByDate: Map<LocalDate, DailyBiometricInputs>,
        priorLoadScoresByDate: Map<LocalDate, Int> = emptyMap()
    ): RollingBaselineContext {
        val window7Dates = WakeDateAttribution.priorCalendarDates(targetDate, SHORT_WINDOW_DAYS)
        val window30Dates = WakeDateAttribution.priorCalendarDates(targetDate, CHRONIC_WINDOW_DAYS)

        val hrv7Values = window7Dates.mapNotNull { priorHistoryByDate[it]?.hrv?.overnightRmssdMillis }
        val hrv30Values = window30Dates.mapNotNull { priorHistoryByDate[it]?.hrv?.overnightRmssdMillis }
        val rhr7Values = window7Dates.mapNotNull { priorHistoryByDate[it]?.heartRate?.restingHrBpm?.toDouble() }
        val rhr30Values = window30Dates.mapNotNull { priorHistoryByDate[it]?.heartRate?.restingHrBpm?.toDouble() }
        val sleep7Values = window7Dates.mapNotNull { date ->
            val day = priorHistoryByDate[date] ?: return@mapNotNull null
            day.totalSleepSeconds.takeIf { day.primarySleep != null || day.naps.isNotEmpty() }?.toDouble()
        }
        val load7Values = window7Dates.mapNotNull { priorLoadScoresByDate[it]?.toDouble() }

        val distinctDaysWithBiometrics = window30Dates.count { date ->
            val day = priorHistoryByDate[date]
            day != null && (day.hrv != null || day.heartRate?.restingHrBpm != null || day.primarySleep != null)
        }

        return RollingBaselineContext(
            hrv7dMeanMillis = hrv7Values.meanOrNull(),
            hrv30dMeanMillis = hrv30Values.meanOrNull(),
            hrv30dStdDevMillis = hrv30Values.populationStdDevOrNull(),
            rhr7dMeanBpm = rhr7Values.meanOrNull(),
            rhr30dMeanBpm = rhr30Values.meanOrNull(),
            sleep7dMeanSeconds = sleep7Values.meanOrNull(),
            load7dMeanScore = load7Values.meanOrNull(),
            baselineDaysAvailable = distinctDaysWithBiometrics
        )
    }

    private fun List<Double>.meanOrNull(): Double? = if (isEmpty()) null else sum() / size.toDouble()

    private fun List<Double>.populationStdDevOrNull(): Double? {
        if (size < 2) return null
        val mean = sum() / size.toDouble()
        val variance = sumOf { value ->
            val diff = value - mean
            diff * diff
        } / size.toDouble()
        return sqrt(variance)
    }
}
