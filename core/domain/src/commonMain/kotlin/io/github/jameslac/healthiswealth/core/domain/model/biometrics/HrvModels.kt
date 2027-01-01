package io.github.jameslac.healthiswealth.core.domain.model.biometrics

import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Single HRV RMSSD measurement (in milliseconds) within an overnight sleep window.
 */
data class HrvSample(val timestamp: Instant, val rmssdMillis: Double) {
    init {
        require(rmssdMillis > 0.0 && rmssdMillis <= MAX_RMSSD_MILLIS) {
            "rmssdMillis ($rmssdMillis) must be in (0.0, $MAX_RMSSD_MILLIS]."
        }
    }

    companion object {
        const val MAX_RMSSD_MILLIS = 350.0
    }
}

/**
 * Tier 1 overnight Heart Rate Variability (RMSSD) summary attributed to [wakeDate].
 *
 * Vendors may optionally supply their own pre-computed [sevenDayBaselineMillis] and normal band
 * ([vendorBaselineLowMillis]..[vendorBaselineHighMillis]), while app-synthesized scoring always
 * maintains transparent local rolling baselines across Tier 1 history.
 */
data class HrvSummary(
    val wakeDate: LocalDate,
    val overnightRmssdMillis: Double,
    val sevenDayBaselineMillis: Double? = null,
    val vendorBaselineLowMillis: Double? = null,
    val vendorBaselineHighMillis: Double? = null,
    val nightlySamples: List<HrvSample> = emptyList(),
    val provenance: DataProvenance
) {
    init {
        require(overnightRmssdMillis > 0.0 && overnightRmssdMillis <= HrvSample.MAX_RMSSD_MILLIS) {
            "overnightRmssdMillis ($overnightRmssdMillis) out of physiological bounds."
        }
        if (vendorBaselineLowMillis != null && vendorBaselineHighMillis != null) {
            require(vendorBaselineHighMillis >= vendorBaselineLowMillis) {
                "vendorBaselineHighMillis ($vendorBaselineHighMillis) must be >= " +
                    "vendorBaselineLowMillis ($vendorBaselineLowMillis)."
            }
        }
    }
}
