package io.github.jameslac.healthiswealth.core.domain.scoring

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.HeartRateZoneConfig
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarContributor
import io.github.jameslac.healthiswealth.core.domain.model.signals.RollingBaselineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal data class WeightedFactor(
    val key: String,
    val label: String,
    val delta: String,
    val rawWeight: Double,
    val subScore: Int
)

/**
 * Internal sub-factor and calibration helpers supporting [SynthesizedPillarCalculator].
 */
internal object PillarScoringSupport {
    const val MIN_SCORE = 0
    const val MAX_SCORE = 100
    private const val OPTIMAL_THRESHOLD = 75
    private const val STEADY_THRESHOLD = 50
    private const val MINUTES_PER_HOUR = 60
    const val SECONDS_PER_MINUTE = 60.0

    const val RECOVERY_HRV_WEIGHT = 0.45
    const val RECOVERY_RHR_WEIGHT = 0.25
    const val RECOVERY_SLEEP_WEIGHT = 0.30

    private const val HRV_NEUTRAL_SCORE = 80.0
    private const val HRV_Z_POINTS = 14.0
    private const val HRV_MIN_SPREAD_MILLIS = 3.5
    private const val HRV_MIN_SPREAD_FRACTION = 0.06
    private const val HRV_COLD_START_SCORE = 76
    private const val HRV_Z_MIN = -2.5
    private const val HRV_Z_MAX = 1.8

    private const val RHR_NEUTRAL_SCORE = 82.0
    private const val RHR_ELEVATION_PENALTY_PER_BPM = 5.5
    private const val RHR_LOWER_BONUS_PER_BPM = 4.0

    private const val ZONE_1 = 1
    private const val ZONE_2 = 2
    private const val ZONE_3 = 3
    private const val ZONE_4 = 4
    private const val ZONE_5 = 5
    private const val SUB_ZONE_WEIGHT = 0.6
    private const val Z1_WEIGHT = 1.0
    private const val Z2_WEIGHT = 2.0
    private const val Z3_WEIGHT = 3.2
    private const val Z4_WEIGHT = 4.5
    private const val Z5_WEIGHT = 6.0
    private const val CALORIE_FALLBACK_IMPULSE_FACTOR = 0.22
    private const val DURATION_FALLBACK_IMPULSE_PER_MIN = 1.5
    private const val STEPS_PER_THOUSAND = 1_000.0
    private const val STEP_IMPULSE_PER_THOUSAND = 3.0
    const val MAX_BACKGROUND_STEP_IMPULSE = 42.0
    private const val BACKGROUND_CALORIE_FACTOR = 0.07
    private const val MOVEMENT_DISPLAY_SUBSCORE_SCALE = 70.0

    private const val EFFICIENCY_HIGH_THRESHOLD = 90.0
    private const val EFFICIENCY_HIGH_BASE = 88.0
    private const val EFFICIENCY_HIGH_SLOPE = 1.2
    private const val EFFICIENCY_MID_THRESHOLD = 80.0
    private const val EFFICIENCY_MID_BASE = 70.0
    private const val EFFICIENCY_MID_SLOPE = 1.8
    private const val EFFICIENCY_LOW_SLOPE = 0.875
    private const val MIN_TOTAL_WEIGHT = 1e-6

    fun buildHrvRecoveryFactor(
        overnightRmssd: Double,
        vendorSevenDayBaseline: Double?,
        context: RollingBaselineContext
    ): WeightedFactor {
        val baseline = context.hrv7dMeanMillis ?: context.hrv30dMeanMillis ?: vendorSevenDayBaseline
        return if (baseline == null || baseline <= 0.0) {
            WeightedFactor(
                key = "overnight_hrv",
                label = "Overnight HRV",
                delta = "${overnightRmssd.roundToInt()} ms (calibrating baseline)",
                rawWeight = RECOVERY_HRV_WEIGHT,
                subScore = HRV_COLD_START_SCORE
            )
        } else {
            val spread = max(
                context.hrv30dStdDevMillis ?: (baseline * HRV_MIN_SPREAD_FRACTION),
                max(baseline * HRV_MIN_SPREAD_FRACTION, HRV_MIN_SPREAD_MILLIS)
            )
            val deltaMillis = overnightRmssd - baseline
            val zScore = (deltaMillis / spread).coerceIn(HRV_Z_MIN, HRV_Z_MAX)
            val subScore = (HRV_NEUTRAL_SCORE + zScore * HRV_Z_POINTS)
                .roundToInt()
                .coerceIn(MIN_SCORE, MAX_SCORE)
            val sign = if (deltaMillis >= 0.0) "+" else ""
            WeightedFactor(
                key = "overnight_hrv",
                label = "Overnight HRV vs. Baseline",
                delta = "$sign${deltaMillis.roundToInt()} ms vs ${baseline.roundToInt()} ms",
                rawWeight = RECOVERY_HRV_WEIGHT,
                subScore = subScore
            )
        }
    }

    fun buildRhrRecoveryFactor(
        restingHrBpm: Int,
        athleteProfile: AthleteProfile,
        context: RollingBaselineContext
    ): WeightedFactor {
        val baseline = context.rhr7dMeanBpm
            ?: context.rhr30dMeanBpm
            ?: athleteProfile.restingHeartRateBpm?.toDouble()
        return if (baseline == null) {
            WeightedFactor(
                key = "resting_hr",
                label = "Resting Heart Rate",
                delta = "$restingHrBpm bpm (calibrating baseline)",
                rawWeight = RECOVERY_RHR_WEIGHT,
                subScore = HRV_COLD_START_SCORE
            )
        } else {
            val deltaBpm = restingHrBpm.toDouble() - baseline
            val rawScore = if (deltaBpm >= 0.0) {
                RHR_NEUTRAL_SCORE - deltaBpm * RHR_ELEVATION_PENALTY_PER_BPM
            } else {
                RHR_NEUTRAL_SCORE + abs(deltaBpm) * RHR_LOWER_BONUS_PER_BPM
            }
            val subScore = rawScore.roundToInt().coerceIn(MIN_SCORE, MAX_SCORE)
            val roundedDelta = deltaBpm.roundToInt()
            val sign = if (roundedDelta > 0) "+" else ""
            WeightedFactor(
                key = "resting_hr",
                label = "Resting HR vs. Baseline",
                delta = "$sign$roundedDelta bpm ($restingHrBpm bpm)",
                rawWeight = RECOVERY_RHR_WEIGHT,
                subScore = subScore
            )
        }
    }

    fun computeWorkoutImpulse(workout: ActivityRecord, zoneConfig: HeartRateZoneConfig): Double {
        val avgHr = workout.averageHrBpm
        val activeKcal = workout.activeCaloriesKcal
        return when {
            workout.hrZoneDurations.isNotEmpty() ->
                workout.hrZoneDurations.sumOf { zoneDuration ->
                    val minutes = zoneDuration.durationSeconds.toDouble() / SECONDS_PER_MINUTE
                    minutes * weightForZone(zoneDuration.zoneNumber)
                }
            avgHr != null -> {
                val zone = zoneConfig.zoneForBpm(avgHr)
                (workout.durationSeconds.toDouble() / SECONDS_PER_MINUTE) * weightForZone(zone)
            }
            activeKcal != null -> activeKcal * CALORIE_FALLBACK_IMPULSE_FACTOR
            else ->
                (workout.durationSeconds.toDouble() / SECONDS_PER_MINUTE) * DURATION_FALLBACK_IMPULSE_PER_MIN
        }
    }

    fun computeBackgroundVitalsImpulse(vitals: DailyVitals?, hasWorkouts: Boolean): Double {
        val steps = vitals?.steps
        val calories = vitals?.activeCaloriesKcal
        return when {
            vitals == null -> 0.0
            steps != null ->
                ((steps.toDouble() / STEPS_PER_THOUSAND) * STEP_IMPULSE_PER_THOUSAND)
                    .coerceAtMost(MAX_BACKGROUND_STEP_IMPULSE)
            calories != null && !hasWorkouts ->
                (calories * BACKGROUND_CALORIE_FACTOR).coerceAtMost(MAX_BACKGROUND_STEP_IMPULSE)
            else -> 0.0
        }
    }

    fun buildLoadContributors(
        today: DailyBiometricInputs,
        workoutImpulse: Double,
        backgroundImpulse: Double,
        overallLoadScore: Int
    ): List<PillarContributor> {
        val totalImpulse = (workoutImpulse + backgroundImpulse).coerceAtLeast(1.0)
        val workoutShare = if (workoutImpulse + backgroundImpulse > 0.0) {
            (workoutImpulse / totalImpulse).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val backgroundShare = (1.0 - workoutShare).coerceIn(0.0, 1.0)

        return buildList {
            if (today.workouts.isNotEmpty()) {
                val minutes = (today.workouts.sumOf { it.durationSeconds } / SECONDS_PER_MINUTE).roundToInt()
                add(
                    PillarContributor(
                        key = "workout_impulse",
                        label = "Structured Workouts",
                        formattedDelta = "${today.workouts.size} session(s) · ${minutes}m",
                        weight = workoutShare,
                        subScore = overallLoadScore
                    )
                )
            }
            val vitals = today.vitals
            if (vitals != null && (vitals.steps != null || vitals.activeCaloriesKcal != null)) {
                val stepsLabel = vitals.steps?.let { "$it steps" }
                    ?: "${vitals.activeCaloriesKcal?.roundToInt() ?: 0} active kcal"
                val movementSubScore = (
                    (backgroundImpulse / MAX_BACKGROUND_STEP_IMPULSE) *
                        MOVEMENT_DISPLAY_SUBSCORE_SCALE
                    )
                    .roundToInt()
                    .coerceIn(MIN_SCORE, MAX_SCORE)
                add(
                    PillarContributor(
                        key = "daily_movement",
                        label = "Daily Movement",
                        formattedDelta = stepsLabel,
                        weight = if (today.workouts.isEmpty()) 1.0 else backgroundShare,
                        subScore = movementSubScore
                    )
                )
            }
        }
    }

    fun scoreSleepEfficiency(efficiencyPercent: Double): Int = when {
        efficiencyPercent >= EFFICIENCY_HIGH_THRESHOLD ->
            (EFFICIENCY_HIGH_BASE + (efficiencyPercent - EFFICIENCY_HIGH_THRESHOLD) * EFFICIENCY_HIGH_SLOPE)
                .roundToInt()
        efficiencyPercent >= EFFICIENCY_MID_THRESHOLD ->
            (EFFICIENCY_MID_BASE + (efficiencyPercent - EFFICIENCY_MID_THRESHOLD) * EFFICIENCY_MID_SLOPE)
                .roundToInt()
        else -> (efficiencyPercent * EFFICIENCY_LOW_SLOPE).roundToInt()
    }.coerceIn(MIN_SCORE, MAX_SCORE)

    fun standardBandForScore(score: Int): PillarBand = when {
        score >= OPTIMAL_THRESHOLD -> PillarBand.OPTIMAL
        score >= STEADY_THRESHOLD -> PillarBand.STEADY
        else -> PillarBand.ATTENTION
    }

    fun combineWeightedFactors(factors: List<WeightedFactor>): Pair<Int, List<PillarContributor>> {
        val totalWeight = factors.sumOf { it.rawWeight }.coerceAtLeast(MIN_TOTAL_WEIGHT)
        var weightedSum = 0.0
        val contributors = factors.map { factor ->
            val normalizedWeight = (factor.rawWeight / totalWeight).coerceIn(0.0, 1.0)
            weightedSum += factor.subScore.toDouble() * normalizedWeight
            PillarContributor(
                key = factor.key,
                label = factor.label,
                formattedDelta = factor.delta,
                weight = normalizedWeight,
                subScore = factor.subScore
            )
        }
        return weightedSum.roundToInt().coerceIn(MIN_SCORE, MAX_SCORE) to contributors
    }

    fun formatSignedMinutes(deltaMinutes: Int): String {
        val sign = if (deltaMinutes > 0) "+" else "-"
        val absMinutes = abs(deltaMinutes)
        val hours = absMinutes / MINUTES_PER_HOUR
        val minutes = absMinutes % MINUTES_PER_HOUR
        return when {
            deltaMinutes == 0 -> "On target"
            hours > 0 && minutes > 0 -> "${sign}${hours}h ${minutes}m vs need"
            hours > 0 -> "${sign}${hours}h vs need"
            else -> "${sign}${minutes}m vs need"
        }
    }

    private fun weightForZone(zone: Int): Double = when (zone) {
        ZONE_1 -> Z1_WEIGHT
        ZONE_2 -> Z2_WEIGHT
        ZONE_3 -> Z3_WEIGHT
        ZONE_4 -> Z4_WEIGHT
        ZONE_5 -> Z5_WEIGHT
        else -> SUB_ZONE_WEIGHT
    }
}
