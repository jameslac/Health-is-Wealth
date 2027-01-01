package io.github.jameslac.healthiswealth.core.domain.model.biometrics

import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import io.github.jameslac.healthiswealth.core.domain.time.WakeDateAttribution
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Canonical Tier 1 sleep stage classification across wearable vendors.
 */
enum class SleepStageKind {
    LIGHT,
    DEEP,
    REM,
    AWAKE
}

/**
 * Contiguous time interval spent in a single [SleepStageKind] during a [SleepSession].
 */
data class SleepStageInterval(val stage: SleepStageKind, val startTime: Instant, val endTime: Instant) {
    init {
        require(endTime >= startTime) {
            "SleepStageInterval endTime ($endTime) must be >= startTime ($startTime)."
        }
    }

    val durationSeconds: Long
        get() = (endTime - startTime).inWholeSeconds
}

/**
 * Aggregate time (in seconds) spent in each sleep stage within a [SleepSession].
 */
data class SleepStageBreakdown(
    val lightSeconds: Long = 0L,
    val deepSeconds: Long = 0L,
    val remSeconds: Long = 0L,
    val awakeSeconds: Long = 0L
) {
    init {
        require(lightSeconds >= 0L && deepSeconds >= 0L && remSeconds >= 0L && awakeSeconds >= 0L) {
            "SleepStageBreakdown stage durations must be non-negative."
        }
    }

    val asleepSeconds: Long
        get() = lightSeconds + deepSeconds + remSeconds

    val restorativeSeconds: Long
        get() = deepSeconds + remSeconds

    val hasStageData: Boolean
        get() = asleepSeconds > 0L

    val restorativeShare: Double
        get() = if (asleepSeconds > 0L) restorativeSeconds.toDouble() / asleepSeconds.toDouble() else 0.0
}

/**
 * Tier 1 overnight sleep session or daytime nap.
 *
 * Always stores both [startTimeZone] (sleep onset) and [endTimeZone] (wake-up) alongside physical
 * [startTime] and [endTime] instants, attributing [wakeDate] consistently via
 * [WakeDateAttribution.attributeToWakeDate] so cross-timezone flights and 23h/25h DST transitions
 * never distort elapsed duration or shift rolling 7d/30d baselines.
 */
data class SleepSession(
    val id: String,
    val startTime: Instant,
    val endTime: Instant,
    val startTimeZone: CapturedTimeZone,
    val endTimeZone: CapturedTimeZone,
    val wakeDate: LocalDate = WakeDateAttribution.attributeToWakeDate(endTime, endTimeZone),
    val isPrimarySleep: Boolean = true,
    val totalSleepSeconds: Long,
    val inBedSeconds: Long = (endTime - startTime).inWholeSeconds.coerceAtLeast(totalSleepSeconds),
    val stageBreakdown: SleepStageBreakdown = SleepStageBreakdown(),
    val efficiencyPercent: Double = computeEfficiencyPercent(totalSleepSeconds, inBedSeconds),
    val sleepNeedSeconds: Long? = null,
    val stages: List<SleepStageInterval> = emptyList(),
    val provenance: DataProvenance
) {
    init {
        require(id.isNotBlank()) { "SleepSession id must not be blank." }
        require(endTime >= startTime) {
            "SleepSession endTime ($endTime) must be >= startTime ($startTime)."
        }
        require(totalSleepSeconds >= 0L) {
            "totalSleepSeconds ($totalSleepSeconds) must be non-negative."
        }
        require(inBedSeconds >= totalSleepSeconds) {
            "inBedSeconds ($inBedSeconds) must be >= totalSleepSeconds ($totalSleepSeconds)."
        }
        require(efficiencyPercent in MIN_PERCENT..MAX_PERCENT) {
            "efficiencyPercent ($efficiencyPercent) must be within $MIN_PERCENT..$MAX_PERCENT."
        }
    }

    /**
     * Physical elapsed wall-independent duration between [startTime] and [endTime].
     */
    val elapsedWindowSeconds: Long
        get() = (endTime - startTime).inWholeSeconds

    /**
     * Signed difference (in seconds) between [totalSleepSeconds] and the session's recorded
     * [sleepNeedSeconds] (or [fallbackSleepNeedSeconds] from `AthleteProfile`).
     */
    fun sleepNeedDeltaSeconds(fallbackSleepNeedSeconds: Long): Long =
        totalSleepSeconds - (sleepNeedSeconds ?: fallbackSleepNeedSeconds)

    companion object {
        private const val MIN_PERCENT = 0.0
        private const val MAX_PERCENT = 100.0

        fun computeEfficiencyPercent(totalSleepSeconds: Long, inBedSeconds: Long): Double {
            if (inBedSeconds <= 0L) return MIN_PERCENT
            return ((totalSleepSeconds.toDouble() / inBedSeconds.toDouble()) * MAX_PERCENT)
                .coerceIn(MIN_PERCENT, MAX_PERCENT)
        }
    }
}
