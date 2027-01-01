package io.github.jameslac.healthiswealth.core.domain.scoring

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarConfidence
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarContributor
import io.github.jameslac.healthiswealth.core.domain.model.signals.RollingBaselineContext
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedPillar
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedSummary
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate

/**
 * Pure-Kotlin, transparent calculators deriving the three universal daily [SynthesizedSummary]
 * pillars (`Recovery`, `Sleep`, and `Load`) from Tier 1 raw biometrics and [AthleteProfile]
 * fallbacks.
 */
object SynthesizedPillarCalculator {
    private const val SLEEP_DURATION_WEIGHT = 0.50
    private const val SLEEP_EFFICIENCY_WEIGHT = 0.25
    private const val SLEEP_RESTORATIVE_WEIGHT = 0.25
    private const val MAX_NAP_CREDIT_SECONDS = 5_400L
    private const val IDEAL_RESTORATIVE_SHARE = 0.42
    private const val RESTORATIVE_IDEAL_BASE_SCORE = 90.0
    private const val FULL_RECOVERY_FACTORS_COUNT = 3

    private const val IMPULSE_HALF_SATURATION = 145.0
    private const val HIGH_LOAD_THRESHOLD = 65
    private const val PEAK_LOAD_THRESHOLD = 86
    private const val PRODUCTIVE_LOAD_MIN = 40
    private const val RESTORATIVE_LOAD_MAX = 45

    /**
     * Synthesizes a single day's [SynthesizedSummary] given [today]'s deduplicated Tier 1 inputs,
     * pre-computed [rollingContext], and local [athleteProfile] fallbacks.
     */
    fun synthesizeDay(
        today: DailyBiometricInputs,
        athleteProfile: AthleteProfile = AthleteProfile(),
        rollingContext: RollingBaselineContext = RollingBaselineContext()
    ): SynthesizedSummary {
        val sleepPillar = calculateSleepPillar(today, athleteProfile)
        val recoveryPillar = calculateRecoveryPillar(today, sleepPillar, athleteProfile, rollingContext)
        val loadPillar = calculateLoadPillar(today, recoveryPillar, athleteProfile)

        return SynthesizedSummary(
            date = today.date,
            recovery = recoveryPillar,
            sleep = sleepPillar,
            load = loadPillar,
            rollingContext = rollingContext
        )
    }

    /**
     * Synthesizes an ordered multi-day history, computing rolling 7d/30d baselines progressively
     * across calendar wake dates.
     */
    fun synthesizeHistory(
        days: List<DailyBiometricInputs>,
        athleteProfile: AthleteProfile = AthleteProfile()
    ): List<SynthesizedSummary> {
        if (days.isEmpty()) return emptyList()
        val orderedDays = days.sortedBy { it.date }
        val byDate = orderedDays.associateBy { it.date }
        val loadScoresByDate = mutableMapOf<LocalDate, Int>()
        val results = ArrayList<SynthesizedSummary>(orderedDays.size)

        for (day in orderedDays) {
            val context = RollingBaselineCalculator.computeContext(
                targetDate = day.date,
                priorHistoryByDate = byDate,
                priorLoadScoresByDate = loadScoresByDate
            )
            val summary = synthesizeDay(today = day, athleteProfile = athleteProfile, rollingContext = context)
            summary.load.score?.let { score -> loadScoresByDate[day.date] = score }
            results += summary
        }
        return results
    }

    fun calculateSleepPillar(today: DailyBiometricInputs, athleteProfile: AthleteProfile): SynthesizedPillar {
        val primary = today.primarySleep
        if (primary == null && today.naps.isEmpty()) {
            return SynthesizedPillar(
                score = null,
                band = PillarBand.INSUFFICIENT_DATA,
                confidence = PillarConfidence.NONE,
                headline = "No sleep recorded"
            )
        }
        val targetNeedSeconds = primary?.sleepNeedSeconds ?: athleteProfile.targetSleepDurationSeconds
        val napCreditSeconds = today.naps.sumOf { it.totalSleepSeconds }.coerceAtMost(MAX_NAP_CREDIT_SECONDS)
        val effectiveSleepSeconds = (primary?.totalSleepSeconds ?: 0L) + napCreditSeconds
        val durationRatio = effectiveSleepSeconds.toDouble() / targetNeedSeconds.coerceAtLeast(1L).toDouble()
        val durationSubScore = (durationRatio * PillarScoringSupport.MAX_SCORE.toDouble())
            .roundToInt()
            .coerceIn(PillarScoringSupport.MIN_SCORE, PillarScoringSupport.MAX_SCORE)
        val deltaMinutes = ((effectiveSleepSeconds - targetNeedSeconds) / PillarScoringSupport.SECONDS_PER_MINUTE)
            .roundToInt()
        val deltaText = PillarScoringSupport.formatSignedMinutes(deltaMinutes)

        return if (primary == null) {
            SynthesizedPillar(
                score = durationSubScore,
                band = PillarScoringSupport.standardBandForScore(durationSubScore),
                confidence = PillarConfidence.LOW,
                headline = "Nap only — no overnight session",
                contributors = listOf(
                    PillarContributor(
                        key = "sleep_duration",
                        label = "Sleep vs. Need",
                        formattedDelta = deltaText,
                        weight = 1.0,
                        subScore = durationSubScore
                    )
                )
            )
        } else {
            scorePrimarySleepSession(primary, durationSubScore, deltaText)
        }
    }

    fun calculateRecoveryPillar(
        today: DailyBiometricInputs,
        sleepPillar: SynthesizedPillar,
        athleteProfile: AthleteProfile,
        rollingContext: RollingBaselineContext
    ): SynthesizedPillar {
        val factors = buildList {
            today.hrv?.let { hrv ->
                add(
                    PillarScoringSupport.buildHrvRecoveryFactor(
                        overnightRmssd = hrv.overnightRmssdMillis,
                        vendorSevenDayBaseline = hrv.sevenDayBaselineMillis,
                        context = rollingContext
                    )
                )
            }
            today.heartRate?.restingHrBpm?.let { rhr ->
                add(PillarScoringSupport.buildRhrRecoveryFactor(rhr, athleteProfile, rollingContext))
            }
            sleepPillar.score?.let { sleepScore ->
                add(
                    WeightedFactor(
                        key = "sleep_pillar",
                        label = "Sleep Restoration",
                        delta = "$sleepScore / 100",
                        rawWeight = PillarScoringSupport.RECOVERY_SLEEP_WEIGHT,
                        subScore = sleepScore
                    )
                )
            }
        }
        if (factors.isEmpty()) {
            return SynthesizedPillar(
                score = null,
                band = PillarBand.INSUFFICIENT_DATA,
                confidence = PillarConfidence.NONE,
                headline = "Awaiting morning biometrics"
            )
        }

        val (score, contributors) = PillarScoringSupport.combineWeightedFactors(factors)
        val band = PillarScoringSupport.standardBandForScore(score)
        val hasBaseline =
            rollingContext.baselineDaysAvailable >= RollingBaselineCalculator.MIN_ESTABLISHED_BASELINE_DAYS
        val confidence = when {
            factors.size == FULL_RECOVERY_FACTORS_COUNT && hasBaseline -> PillarConfidence.HIGH
            factors.size >= 2 -> PillarConfidence.MODERATE
            else -> PillarConfidence.LOW
        }
        val headline = when (band) {
            PillarBand.OPTIMAL -> "Primed for high-output training"
            PillarBand.STEADY -> "Balanced — steady aerobic readiness"
            PillarBand.ATTENTION -> "Prioritize light movement & recovery"
            PillarBand.INSUFFICIENT_DATA -> "Awaiting morning biometrics"
        }
        return SynthesizedPillar(score, band, confidence, headline, contributors)
    }

    fun calculateLoadPillar(
        today: DailyBiometricInputs,
        recoveryPillar: SynthesizedPillar,
        athleteProfile: AthleteProfile
    ): SynthesizedPillar {
        val hasMovement = today.workouts.isNotEmpty() ||
            today.vitals?.steps != null ||
            today.vitals?.activeCaloriesKcal != null
        if (!hasMovement) {
            return SynthesizedPillar(
                score = null,
                band = PillarBand.INSUFFICIENT_DATA,
                confidence = PillarConfidence.NONE,
                headline = "No activity recorded"
            )
        }

        val zoneConfig = athleteProfile.resolvedHeartRateZones()
        val workoutImpulse = today.workouts.sumOf { workout ->
            PillarScoringSupport.computeWorkoutImpulse(workout, zoneConfig)
        }
        val backgroundImpulse =
            PillarScoringSupport.computeBackgroundVitalsImpulse(today.vitals, today.workouts.isNotEmpty())
        val totalImpulse = (workoutImpulse + backgroundImpulse).coerceAtLeast(0.0)
        val loadScore = (PillarScoringSupport.MAX_SCORE * (1.0 - exp(-totalImpulse / IMPULSE_HALF_SATURATION)))
            .roundToInt()
            .coerceIn(PillarScoringSupport.MIN_SCORE, PillarScoringSupport.MAX_SCORE)

        val contributors =
            PillarScoringSupport.buildLoadContributors(today, workoutImpulse, backgroundImpulse, loadScore)
        val (band, headline) = evaluateContextualLoadBand(loadScore, recoveryPillar.band)
        val hasHrWorkouts = today.workouts.isEmpty() ||
            today.workouts.all { it.hrZoneDurations.isNotEmpty() || it.averageHrBpm != null }
        val confidence = if (hasHrWorkouts) PillarConfidence.HIGH else PillarConfidence.MODERATE

        return SynthesizedPillar(loadScore, band, confidence, headline, contributors)
    }

    private fun scorePrimarySleepSession(
        primary: SleepSession,
        durationSubScore: Int,
        deltaText: String
    ): SynthesizedPillar {
        val efficiencySubScore = PillarScoringSupport.scoreSleepEfficiency(primary.efficiencyPercent)
        val hasStages = primary.stageBreakdown.hasStageData
        val rawFactors = buildList {
            add(WeightedFactor("sleep_duration", "Sleep vs. Need", deltaText, SLEEP_DURATION_WEIGHT, durationSubScore))
            add(
                WeightedFactor(
                    key = "sleep_efficiency",
                    label = "Sleep Efficiency",
                    delta = "${primary.efficiencyPercent.roundToInt()}%",
                    rawWeight = SLEEP_EFFICIENCY_WEIGHT,
                    subScore = efficiencySubScore
                )
            )
            if (hasStages) {
                val share = primary.stageBreakdown.restorativeShare
                val restorativeScore = ((share / IDEAL_RESTORATIVE_SHARE) * RESTORATIVE_IDEAL_BASE_SCORE)
                    .roundToInt()
                    .coerceIn(PillarScoringSupport.MIN_SCORE, PillarScoringSupport.MAX_SCORE)
                add(
                    WeightedFactor(
                        key = "restorative_stages",
                        label = "Deep + REM Share",
                        delta = "${(share * PillarScoringSupport.MAX_SCORE).roundToInt()}%",
                        rawWeight = SLEEP_RESTORATIVE_WEIGHT,
                        subScore = restorativeScore
                    )
                )
            }
        }
        val (finalScore, contributors) = PillarScoringSupport.combineWeightedFactors(rawFactors)
        val band = PillarScoringSupport.standardBandForScore(finalScore)
        val confidence = if (hasStages) PillarConfidence.HIGH else PillarConfidence.MODERATE
        val headline = when (band) {
            PillarBand.OPTIMAL -> "Restorative overnight sleep"
            PillarBand.STEADY -> "Adequate sleep recovery"
            PillarBand.ATTENTION -> "Sleep debt accumulating"
            PillarBand.INSUFFICIENT_DATA -> "No sleep recorded"
        }
        return SynthesizedPillar(finalScore, band, confidence, headline, contributors)
    }

    private fun evaluateContextualLoadBand(loadScore: Int, recoveryBand: PillarBand): Pair<PillarBand, String> = when {
        recoveryBand == PillarBand.ATTENTION && loadScore >= HIGH_LOAD_THRESHOLD ->
            PillarBand.ATTENTION to "High load on suppressed recovery"
        loadScore >= PEAK_LOAD_THRESHOLD ->
            PillarBand.ATTENTION to "Peak strain — prioritize recovery tonight"
        recoveryBand == PillarBand.ATTENTION && loadScore <= RESTORATIVE_LOAD_MAX ->
            PillarBand.OPTIMAL to "Restorative load aligned with recovery need"
        recoveryBand == PillarBand.OPTIMAL && loadScore in PRODUCTIVE_LOAD_MIN until PEAK_LOAD_THRESHOLD ->
            PillarBand.OPTIMAL to "Productive load matched to readiness"
        else ->
            PillarBand.STEADY to "Balanced daily cardio & movement load"
    }
}
