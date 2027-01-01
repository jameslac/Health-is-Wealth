package io.github.jameslac.healthiswealth.core.domain.model.biometrics

import io.github.jameslac.healthiswealth.core.domain.model.profile.HeartRateZone
import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Canonical Tier 1 workout / exercise categories normalized across wearable providers.
 */
enum class WorkoutType(val displayName: String) {
    RUNNING("Running"),
    CYCLING("Cycling"),
    STRENGTH_TRAINING("Strength Training"),
    SWIMMING("Swimming"),
    WALKING("Walking"),
    HIKING("Hiking"),
    HIIT("HIIT"),
    ROWING("Rowing"),
    YOGA_MOBILITY("Yoga & Mobility"),
    OTHER("Workout")
}

/**
 * Time spent in a specific heart-rate training zone (`1..5`) during an [ActivityRecord].
 */
data class HeartRateZoneDuration(val zoneNumber: Int, val durationSeconds: Long) {
    init {
        require(zoneNumber in HeartRateZone.MIN_ZONE_NUMBER..HeartRateZone.MAX_ZONE_NUMBER) {
            "zoneNumber ($zoneNumber) must be in 1..5."
        }
        require(durationSeconds >= 0L) {
            "durationSeconds ($durationSeconds) must be non-negative."
        }
    }
}

/**
 * Granular workout stream sample normalized from `.FIT` binary records or JSON time-series.
 */
data class ActivityTimeSeriesPoint(
    val elapsedSeconds: Long,
    val heartRateBpm: Int? = null,
    val powerWatts: Int? = null,
    val cadenceRpm: Int? = null,
    val speedMetersPerSecond: Double? = null,
    val elevationMeters: Double? = null
) {
    init {
        require(elapsedSeconds >= 0L) { "elapsedSeconds ($elapsedSeconds) must be non-negative." }
    }
}

/**
 * Tier 1 recorded workout or physical activity session with full provenance and optional streams.
 */
data class ActivityRecord(
    val id: String,
    val workoutType: WorkoutType,
    val title: String,
    val startTime: Instant,
    val endTime: Instant,
    val durationSeconds: Long = (endTime - startTime).inWholeSeconds,
    val activeCaloriesKcal: Double? = null,
    val totalCaloriesKcal: Double? = null,
    val distanceMeters: Double? = null,
    val averageHrBpm: Int? = null,
    val maxHrBpm: Int? = null,
    val averagePowerWatts: Int? = null,
    val averageCadenceRpm: Int? = null,
    val elevationGainMeters: Double? = null,
    val hrZoneDurations: List<HeartRateZoneDuration> = emptyList(),
    val samples: List<ActivityTimeSeriesPoint> = emptyList(),
    val provenance: DataProvenance,
    val localDate: LocalDate = provenance.timeZone.localDateAt(startTime)
) {
    init {
        require(id.isNotBlank()) { "ActivityRecord id must not be blank." }
        require(title.isNotBlank()) { "ActivityRecord title must not be blank." }
        require(endTime >= startTime) {
            "ActivityRecord endTime ($endTime) must be >= startTime ($startTime)."
        }
        require(durationSeconds >= 0L) {
            "ActivityRecord durationSeconds ($durationSeconds) must be non-negative."
        }
    }
}
