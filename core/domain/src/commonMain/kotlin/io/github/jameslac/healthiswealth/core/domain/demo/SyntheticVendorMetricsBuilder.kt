package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetricKind
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetricPoint
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Deterministic generator of unmodified Tier 2 [VendorMetric] entries tailored to each
 * [DemoVendorProfile]'s real-world terminology and scale.
 */
internal object SyntheticVendorMetricsBuilder {
    private const val SCALE_MIN_ZERO = 0.0
    private const val SCALE_MAX_HUNDRED = 100.0
    private const val ANS_MIN_SCALE = -10.0
    private const val ANS_MAX_SCALE = 10.0
    private const val ANS_DELTA_MULTIPLIER = 0.85
    private const val DECIMAL_ROUND_FACTOR = 10.0
    private const val POLAR_RECHARGE_MIN = 1.0
    private const val POLAR_RECHARGE_MAX = 6.0
    private const val POLAR_TIER_VERY_GOOD = 6.0
    private const val POLAR_TIER_GOOD = 5.0
    private const val POLAR_TIER_OK = 4.0
    private const val POLAR_TIER_COMPROMISED = 3.0
    private const val POLAR_TIER_POOR = 2.0
    private const val POLAR_VERY_GOOD_MIN = 84
    private const val POLAR_GOOD_MIN = 74
    private const val POLAR_OK_MIN = 60
    private const val POLAR_COMPROMISED_MIN = 48
    private const val POLAR_PRODUCTIVE_RATIO = 1.16
    private const val POLAR_MAINTAINING_RATIO = 0.96
    private const val POLAR_PRODUCTIVE_CUTOFF = 1.12
    private const val HOURS_IN_DAY = 24
    private const val WAKE_HOUR = 7
    private const val MORNING_PEAK_MIN = 45.0
    private const val MORNING_PEAK_CAP = 98.0
    private const val BODY_BATTERY_FLOOR = 12.0
    private const val MIDNIGHT_OFFSET = 28.0
    private const val HARD_DRAIN_PER_HOUR = 9.5
    private const val EASY_DRAIN_PER_HOUR = 3.2
    private const val AFTERNOON_DRAIN_PER_HOUR = 2.1
    private const val MORNING_BLOCK_HOURS = 3.0
    private const val MIN_CHARGED_DISPLAY = 10
    private const val MIN_DRAINED_DISPLAY = 15
    private const val STRESS_BASE = 58
    private const val STRESS_HARD_BONUS = 7
    private const val STRESS_MIN = 18
    private const val STRESS_MAX = 62
    private const val STRESS_OPTIMAL_MAX = 28
    private const val STRESS_ELEVATED_MIN = 42
    private const val READINESS_HIGH_MIN = 75
    private const val READINESS_MODERATE_MIN = 50
    private const val SLEEP_RESTORATIVE_MIN = 80
    private const val RESILIENCE_STEADY_MIN = 55
    private const val RESILIENCE_MIN = 30
    private const val RESILIENCE_MAX = 98
    private const val WEEKLY_TARGET_LOW = "420"
    private const val WEEKLY_TARGET_HIGH = "560"

    internal data class DaySignalFactors(
        val date: LocalDate,
        val dayStartInstant: Instant,
        val readinessIndex: Int,
        val sleepScoreIndex: Int,
        val dailyCardioLoadPoints: Int,
        val rollingWeeklyCardioLoad: Int,
        val hrvDeltaMillis: Double,
        val hasHardWorkout: Boolean
    )

    fun buildForProfile(
        profile: DemoVendorProfile,
        factors: DaySignalFactors,
        provenance: DataProvenance
    ): List<VendorMetric> = when (profile) {
        DemoVendorProfile.GARMIN,
        DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP -> buildGarminMetrics(factors, provenance)
        DemoVendorProfile.POLAR -> buildPolarMetrics(factors, provenance)
        DemoVendorProfile.GOOGLE_HEALTH -> buildGoogleHealthMetrics(factors, provenance)
        DemoVendorProfile.APPLE_HEALTH -> emptyList()
    }

    private fun buildGarminMetrics(factors: DaySignalFactors, provenance: DataProvenance): List<VendorMetric> {
        val morningPeak = factors.readinessIndex.toDouble().coerceIn(MORNING_PEAK_MIN, MORNING_PEAK_CAP)
        val startMidnight = (morningPeak - MIDNIGHT_OFFSET).coerceAtLeast(BODY_BATTERY_FLOOR)
        val hourlyPoints = buildBodyBatterySeries(factors, morningPeak, startMidnight)
        val charged = (morningPeak - startMidnight).roundToInt().coerceAtLeast(MIN_CHARGED_DISPLAY)
        val endOfDay = hourlyPoints.last().value.roundToInt()
        val drained = (morningPeak.roundToInt() - endOfDay).coerceAtLeast(MIN_DRAINED_DISPLAY)

        val stressAvg = (
            STRESS_BASE - (factors.readinessIndex / 2) + if (factors.hasHardWorkout) STRESS_HARD_BONUS else 0
            ).coerceIn(STRESS_MIN, STRESS_MAX)
        val stressBand = when {
            stressAvg <= STRESS_OPTIMAL_MAX -> "Low"
            stressAvg >= STRESS_ELEVATED_MIN -> "Elevated"
            else -> "Balanced"
        }

        return listOf(
            VendorMetric(
                id = "garmin-bb-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.GARMIN_BODY_BATTERY,
                vendorDisplayName = "Body Battery",
                scalarValue = morningPeak.roundToInt().toDouble(),
                minScale = SCALE_MIN_ZERO,
                maxScale = SCALE_MAX_HUNDRED,
                unit = "/ 100",
                statusLabel = "Peak ${morningPeak.roundToInt()} · +$charged / -$drained",
                intradaySeries = hourlyPoints,
                metadata = mapOf(
                    "morningPeak" to morningPeak.roundToInt().toString(),
                    "charged" to "+$charged",
                    "drained" to "-$drained",
                    "currentEnd" to endOfDay.toString()
                ),
                provenance = provenance
            ),
            VendorMetric(
                id = "garmin-stress-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.GARMIN_DAILY_STRESS,
                vendorDisplayName = "Stress",
                scalarValue = stressAvg.toDouble(),
                minScale = SCALE_MIN_ZERO,
                maxScale = SCALE_MAX_HUNDRED,
                unit = "/ 100",
                statusLabel = stressBand,
                provenance = provenance
            )
        )
    }

    private fun buildBodyBatterySeries(
        factors: DaySignalFactors,
        morningPeak: Double,
        startMidnight: Double
    ): List<VendorMetricPoint> {
        val workoutDrain = if (factors.hasHardWorkout) HARD_DRAIN_PER_HOUR else EASY_DRAIN_PER_HOUR
        val workoutEndHour = 10
        return (0..HOURS_IN_DAY).map { hour ->
            val raw = when {
                hour <= WAKE_HOUR ->
                    startMidnight + (morningPeak - startMidnight) * (hour.toDouble() / WAKE_HOUR.toDouble())
                hour <= workoutEndHour ->
                    morningPeak - (hour - WAKE_HOUR) * workoutDrain
                else ->
                    morningPeak - MORNING_BLOCK_HOURS * workoutDrain -
                        (hour - workoutEndHour) * AFTERNOON_DRAIN_PER_HOUR
            }.coerceIn(BODY_BATTERY_FLOOR, SCALE_MAX_HUNDRED)
            VendorMetricPoint(
                timestamp = factors.dayStartInstant + hour.hours,
                value = raw.roundToInt().toDouble()
            )
        }
    }

    private fun buildPolarMetrics(factors: DaySignalFactors, provenance: DataProvenance): List<VendorMetric> {
        val ansCharge = (factors.hrvDeltaMillis * ANS_DELTA_MULTIPLIER).coerceIn(ANS_MIN_SCALE, ANS_MAX_SCALE)
        val roundedAns = (ansCharge * DECIMAL_ROUND_FACTOR).roundToInt() / DECIMAL_ROUND_FACTOR
        val (rechargeTier, rechargeLabel) = polarRechargeBand(factors.readinessIndex)
        val cardioRatio = if (factors.hasHardWorkout) POLAR_PRODUCTIVE_RATIO else POLAR_MAINTAINING_RATIO

        return listOf(
            VendorMetric(
                id = "polar-nr-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.POLAR_NIGHTLY_RECHARGE,
                vendorDisplayName = "Nightly Recharge",
                scalarValue = rechargeTier,
                minScale = POLAR_RECHARGE_MIN,
                maxScale = POLAR_RECHARGE_MAX,
                statusLabel = rechargeLabel,
                metadata = mapOf(
                    "ansCharge" to roundedAns.toString(),
                    "sleepCharge" to factors.sleepScoreIndex.toString()
                ),
                provenance = provenance
            ),
            VendorMetric(
                id = "polar-ans-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.POLAR_ANS_CHARGE,
                vendorDisplayName = "ANS Charge",
                scalarValue = roundedAns,
                minScale = ANS_MIN_SCALE,
                maxScale = ANS_MAX_SCALE,
                statusLabel = if (roundedAns >= 0.0) "Above 28d baseline" else "Below 28d baseline",
                provenance = provenance
            ),
            VendorMetric(
                id = "polar-sc-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.POLAR_SLEEP_CHARGE,
                vendorDisplayName = "Sleep Charge",
                scalarValue = factors.sleepScoreIndex.toDouble(),
                minScale = POLAR_RECHARGE_MIN,
                maxScale = SCALE_MAX_HUNDRED,
                unit = "/ 100",
                statusLabel = if (factors.sleepScoreIndex >= READINESS_HIGH_MIN) "Above usual" else "Usual",
                provenance = provenance
            ),
            VendorMetric(
                id = "polar-cl-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.POLAR_CARDIO_LOAD,
                vendorDisplayName = "Cardio Load Status",
                scalarValue = cardioRatio,
                statusLabel = if (cardioRatio > POLAR_PRODUCTIVE_CUTOFF) "Productive" else "Maintaining",
                provenance = provenance
            )
        )
    }

    private fun polarRechargeBand(readinessIndex: Int): Pair<Double, String> = when {
        readinessIndex >= POLAR_VERY_GOOD_MIN -> POLAR_TIER_VERY_GOOD to "Very Good"
        readinessIndex >= POLAR_GOOD_MIN -> POLAR_TIER_GOOD to "Good"
        readinessIndex >= POLAR_OK_MIN -> POLAR_TIER_OK to "OK"
        readinessIndex >= POLAR_COMPROMISED_MIN -> POLAR_TIER_COMPROMISED to "Compromised"
        else -> POLAR_TIER_POOR to "Poor"
    }

    private fun buildGoogleHealthMetrics(factors: DaySignalFactors, provenance: DataProvenance): List<VendorMetric> {
        val readinessBand = when {
            factors.readinessIndex >= READINESS_HIGH_MIN -> "High Readiness"
            factors.readinessIndex >= READINESS_MODERATE_MIN -> "Moderate Readiness"
            else -> "Low Readiness"
        }
        val resilience = ((factors.readinessIndex + factors.sleepScoreIndex) / 2)
            .coerceIn(RESILIENCE_MIN, RESILIENCE_MAX)
        val resilienceBand = when {
            resilience >= READINESS_HIGH_MIN -> "Strong"
            resilience >= RESILIENCE_STEADY_MIN -> "Steady"
            else -> "Rebuilding"
        }

        return listOf(
            VendorMetric(
                id = "gh-readiness-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.GOOGLE_DAILY_READINESS,
                vendorDisplayName = "Daily Readiness",
                scalarValue = factors.readinessIndex.toDouble(),
                minScale = SCALE_MIN_ZERO,
                maxScale = SCALE_MAX_HUNDRED,
                unit = "/ 100",
                statusLabel = readinessBand,
                provenance = provenance
            ),
            googleCardioLoadMetric(factors, provenance),
            VendorMetric(
                id = "gh-sleep-score-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.GOOGLE_SLEEP_SCORE,
                vendorDisplayName = "Sleep Score",
                scalarValue = factors.sleepScoreIndex.toDouble(),
                minScale = SCALE_MIN_ZERO,
                maxScale = SCALE_MAX_HUNDRED,
                unit = "/ 100",
                statusLabel = if (factors.sleepScoreIndex >= SLEEP_RESTORATIVE_MIN) "Restorative" else "Fair",
                provenance = provenance
            ),
            VendorMetric(
                id = "gh-resilience-${factors.date}",
                date = factors.date,
                kind = VendorMetricKind.GOOGLE_RESILIENCE,
                vendorDisplayName = "Resilience",
                scalarValue = resilience.toDouble(),
                minScale = SCALE_MIN_ZERO,
                maxScale = SCALE_MAX_HUNDRED,
                unit = "/ 100",
                statusLabel = resilienceBand,
                provenance = provenance
            )
        )
    }

    private fun googleCardioLoadMetric(factors: DaySignalFactors, provenance: DataProvenance): VendorMetric =
        VendorMetric(
            id = "gh-cardio-load-${factors.date}",
            date = factors.date,
            kind = VendorMetricKind.GOOGLE_CARDIO_LOAD,
            vendorDisplayName = "Cardio Load",
            scalarValue = factors.dailyCardioLoadPoints.toDouble(),
            unit = "pts",
            statusLabel = "Weekly ${factors.rollingWeeklyCardioLoad} / $WEEKLY_TARGET_LOW–$WEEKLY_TARGET_HIGH",
            metadata = mapOf(
                "weeklyAccumulatedLoad" to factors.rollingWeeklyCardioLoad.toString(),
                "weeklyTargetLow" to WEEKLY_TARGET_LOW,
                "weeklyTargetHigh" to WEEKLY_TARGET_HIGH
            ),
            provenance = provenance
        )
}
