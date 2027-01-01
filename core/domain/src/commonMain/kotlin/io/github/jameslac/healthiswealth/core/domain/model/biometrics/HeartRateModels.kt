package io.github.jameslac.healthiswealth.core.domain.model.biometrics

import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Single point-in-time heart-rate reading within a continuous intraday or workout stream.
 */
data class HeartRateSample(val timestamp: Instant, val bpm: Int) {
    init {
        require(bpm in MIN_BPM..MAX_BPM) { "HeartRateSample bpm ($bpm) must be in $MIN_BPM..$MAX_BPM." }
    }

    companion object {
        const val MIN_BPM = 20
        const val MAX_BPM = 260
    }
}

/**
 * Tier 1 daily heart-rate summary paired with optional intraday [samples] and [provenance].
 *
 * Morning [restingHrBpm] attributes to [date] (the local wake/calendar day).
 */
data class DailyHeartRateSummary(
    val date: LocalDate,
    val restingHrBpm: Int? = null,
    val minHrBpm: Int? = null,
    val maxHrBpm: Int? = null,
    val averageHrBpm: Int? = null,
    val samples: List<HeartRateSample> = emptyList(),
    val provenance: DataProvenance
) {
    init {
        restingHrBpm?.let {
            require(it in HeartRateSample.MIN_BPM..HeartRateSample.MAX_BPM) {
                "restingHrBpm ($it) out of physiological bounds."
            }
        }
        if (minHrBpm != null && maxHrBpm != null) {
            require(maxHrBpm >= minHrBpm) {
                "maxHrBpm ($maxHrBpm) must be >= minHrBpm ($minHrBpm)."
            }
        }
    }
}
