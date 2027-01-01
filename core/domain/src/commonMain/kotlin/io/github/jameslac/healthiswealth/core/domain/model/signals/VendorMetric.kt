package io.github.jameslac.healthiswealth.core.domain.model.signals

import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Classifies unmodified first-party vendor interpretations preserved in Tier 2.
 *
 * Includes [CUSTOM] so future wearable integrations can surface vendor-specific scores before new
 * core enum constants are needed.
 */
enum class VendorMetricKind {
    /** Garmin continuous 0–100 intraday Body Battery energy curve and charge/drain totals. */
    GARMIN_BODY_BATTERY,

    /** Garmin 0–100 continuous and daily average Stress score. */
    GARMIN_DAILY_STRESS,

    /** Garmin 0–100 morning Training Readiness (when available). */
    GARMIN_TRAINING_READINESS,

    /** Polar Nightly Recharge status and composite recovery score. */
    POLAR_NIGHTLY_RECHARGE,

    /** Polar Autonomic Nervous System (ANS) Charge (-10.0 to +10.0 vs. 28-day baseline). */
    POLAR_ANS_CHARGE,

    /** Polar 1–100 Sleep Charge score. */
    POLAR_SLEEP_CHARGE,

    /** Polar Cardio Load strain / tolerance status. */
    POLAR_CARDIO_LOAD,

    /** Google Health (Pixel Watch / Fitbit) 0–100 Daily Readiness Score. */
    GOOGLE_DAILY_READINESS,

    /** Google Health daily Cardio Load points contributing toward a personalized weekly target. */
    GOOGLE_CARDIO_LOAD,

    /** Google Health 0–100 Sleep Score. */
    GOOGLE_SLEEP_SCORE,

    /** Google Health Mental Wellbeing Resilience score. */
    GOOGLE_RESILIENCE,

    /** Extensible fallback for contributor-added vendor scores. */
    CUSTOM
}

/**
 * Intraday time-series point for continuous vendor signals (such as Garmin Body Battery or Stress).
 */
data class VendorMetricPoint(val timestamp: Instant, val value: Double)

/**
 * Tier 2 unmodified vendor-native metric preserved alongside our own [SynthesizedSummary].
 *
 * Never rescaled or overwritten during ingestion so users can always inspect the exact terminology,
 * scale ([minScale]..[maxScale]), status label, and intraday curve reported by their wearable app.
 */
data class VendorMetric(
    val id: String,
    val date: LocalDate,
    val kind: VendorMetricKind,
    val vendorDisplayName: String,
    val scalarValue: Double,
    val minScale: Double? = null,
    val maxScale: Double? = null,
    val unit: String? = null,
    val statusLabel: String? = null,
    val intradaySeries: List<VendorMetricPoint> = emptyList(),
    val metadata: Map<String, String> = emptyMap(),
    val provenance: DataProvenance
) {
    init {
        require(id.isNotBlank()) { "VendorMetric id must not be blank." }
        require(vendorDisplayName.isNotBlank()) { "vendorDisplayName must not be blank." }
        if (minScale != null && maxScale != null) {
            require(maxScale >= minScale) {
                "maxScale ($maxScale) must be >= minScale ($minScale)."
            }
        }
    }
}
