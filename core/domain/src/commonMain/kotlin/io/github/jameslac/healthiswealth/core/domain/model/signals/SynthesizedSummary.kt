package io.github.jameslac.healthiswealth.core.domain.model.signals

import kotlinx.datetime.LocalDate

/**
 * Domain-level semantic status band for an app-synthesized pillar, kept decoupled from Compose UI
 * tokens while mapping 1:1 onto `:core:designsystem`'s `HealthStatus`.
 */
enum class PillarBand {
    OPTIMAL,
    STEADY,
    ATTENTION,
    INSUFFICIENT_DATA
}

/**
 * Indicates how complete the Tier 1 inputs and historical rolling baselines were when computing a
 * [SynthesizedPillar].
 */
enum class PillarConfidence {
    /** Full primary Tier 1 biometrics plus >= 3 prior baseline days available. */
    HIGH,

    /** Cold-start (< 3 baseline days) or partial biometric fallback (e.g., sleep without stages). */
    MODERATE,

    /** Single-signal fallback estimate only. */
    LOW,

    /** No usable Tier 1 inputs for the date; [SynthesizedPillar.score] is `null`. */
    NONE
}

/**
 * Transparent sub-factor explaining how a [SynthesizedPillar] score was derived.
 */
data class PillarContributor(
    val key: String,
    val label: String,
    val formattedDelta: String,
    val weight: Double,
    val subScore: Int
) {
    init {
        require(key.isNotBlank()) { "PillarContributor key must not be blank." }
        require(weight in 0.0..1.0) { "PillarContributor weight ($weight) must be in 0.0..1.0." }
        require(subScore in MIN_SCORE..MAX_SCORE) {
            "PillarContributor subScore ($subScore) must be in $MIN_SCORE..$MAX_SCORE."
        }
    }

    companion object {
        const val MIN_SCORE = 0
        const val MAX_SCORE = 100
    }
}

/**
 * Single universal app-synthesized pillar (`0..100`, or `null` when [band] is
 * [PillarBand.INSUFFICIENT_DATA]).
 */
data class SynthesizedPillar(
    val score: Int?,
    val band: PillarBand,
    val confidence: PillarConfidence,
    val headline: String,
    val contributors: List<PillarContributor> = emptyList()
) {
    init {
        if (band == PillarBand.INSUFFICIENT_DATA) {
            require(score == null) {
                "SynthesizedPillar score must be null when band is INSUFFICIENT_DATA."
            }
        } else {
            require(score != null && score in PillarContributor.MIN_SCORE..PillarContributor.MAX_SCORE) {
                "SynthesizedPillar score ($score) must be within 0..100 when data is present."
            }
        }
        require(headline.isNotBlank()) { "SynthesizedPillar headline must not be blank." }
    }
}

/**
 * Rolling 7-day and 30-day physiological baseline averages anchored to calendar wake dates prior
 * to [SynthesizedSummary.date].
 */
data class RollingBaselineContext(
    val hrv7dMeanMillis: Double? = null,
    val hrv30dMeanMillis: Double? = null,
    val hrv30dStdDevMillis: Double? = null,
    val rhr7dMeanBpm: Double? = null,
    val rhr30dMeanBpm: Double? = null,
    val sleep7dMeanSeconds: Double? = null,
    val load7dMeanScore: Double? = null,
    val baselineDaysAvailable: Int = 0
)

/**
 * Tier 2 app-synthesized daily pillars calculated transparently from Tier 1 raw biometrics and
 * `AthleteProfile` fallbacks.
 *
 * Uses three universal pillars—[recovery], [sleep], and [load]—that every wearable integration can
 * feed without fabricating unmeasured daytime stress/energy curves. Continuous vendor-specific
 * constructs (such as Garmin Body Battery or Polar ANS Charge) are preserved separately as
 * unmodified [VendorMetric] entries whenever the connected source declares those capabilities.
 */
data class SynthesizedSummary(
    val date: LocalDate,
    val recovery: SynthesizedPillar,
    val sleep: SynthesizedPillar,
    val load: SynthesizedPillar,
    val rollingContext: RollingBaselineContext = RollingBaselineContext()
)
