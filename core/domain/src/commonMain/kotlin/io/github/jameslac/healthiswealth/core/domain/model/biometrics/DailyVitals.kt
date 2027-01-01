package io.github.jameslac.healthiswealth.core.domain.model.biometrics

import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import kotlinx.datetime.LocalDate

/**
 * Tier 1 universal daily movement and physiological vitals summary for a local calendar [date].
 *
 * Fields remain nullable because different wearables capture subsets of vitals (for example, chest
 * straps or basic trackers without pulse oximetry or skin-temperature sensors).
 */
data class DailyVitals(
    val date: LocalDate,
    val steps: Int? = null,
    val activeCaloriesKcal: Double? = null,
    val distanceMeters: Double? = null,
    val respirationBrpm: Double? = null,
    val spo2Percent: Double? = null,
    val skinTemperatureDeltaCelsius: Double? = null,
    val vo2MaxMlKgMin: Double? = null,
    val provenance: DataProvenance
) {
    init {
        steps?.let { require(it >= 0) { "steps ($it) must be non-negative." } }
        activeCaloriesKcal?.let { require(it >= 0.0) { "activeCaloriesKcal ($it) must be non-negative." } }
        distanceMeters?.let { require(it >= 0.0) { "distanceMeters ($it) must be non-negative." } }
        respirationBrpm?.let { require(it > 0.0) { "respirationBrpm ($it) must be positive." } }
        spo2Percent?.let {
            require(it in MIN_SPO2_PERCENT..MAX_SPO2_PERCENT) {
                "spo2Percent ($it) must be within $MIN_SPO2_PERCENT..$MAX_SPO2_PERCENT."
            }
        }
    }

    companion object {
        private const val MIN_SPO2_PERCENT = 50.0
        private const val MAX_SPO2_PERCENT = 100.0
    }
}
