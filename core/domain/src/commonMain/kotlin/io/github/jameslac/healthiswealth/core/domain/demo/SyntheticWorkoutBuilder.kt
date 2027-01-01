package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityTimeSeriesPoint
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HeartRateZoneDuration
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.WorkoutType
import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Deterministic `.FIT`-style synthetic workout builder supporting [SyntheticDemoDataGenerator].
 */
internal object SyntheticWorkoutBuilder {
    private const val DAYS_IN_WEEK = 7
    private const val WORKOUT_START_HOUR = 7
    private const val WORKOUT_START_MINUTE = 30
    private const val SECONDS_PER_MINUTE = 60L
    private const val WORKOUT_STREAM_POINTS = 12
    private const val STREAM_HR_WAVE_BPM = 14.0
    private const val STREAM_HR_DIP_BPM = 6
    private const val STREAM_POWER_DIP_WATTS = 12
    private const val RUN_BASE_CADENCE = 174
    private const val RUN_CADENCE_MOD = 5
    private const val BIKE_BASE_CADENCE = 88
    private const val BIKE_CADENCE_MOD = 4
    private const val KCAL_HR_OFFSET = 65
    private const val KCAL_FACTOR = 0.115
    private const val RESTING_KCAL_PER_MIN = 1.4
    private const val BASE_RUN_SLOT = 0
    private const val THRESHOLD_SLOT = 2
    private const val STRENGTH_SLOT = 4
    private const val ENDURANCE_RIDE_SLOT = 5

    fun buildWorkoutForDay(
        index: Int,
        totalDays: Int,
        date: LocalDate,
        dayStart: Instant,
        provenance: DataProvenance
    ): ActivityRecord? {
        val isToday = index == totalDays - 1
        val slot = if (isToday) THRESHOLD_SLOT else index % DAYS_IN_WEEK
        val template = templateForSlot(slot) ?: return null

        val start = dayStart + WORKOUT_START_HOUR.hours + WORKOUT_START_MINUTE.minutes
        val durationSec = template.durationMinutes * SECONDS_PER_MINUTE
        val end = start + durationSec.seconds
        val zones = buildZoneDurations(slot, durationSec)
        val stream = buildStreamSamples(template, durationSec)
        val activeKcal = (template.durationMinutes * (template.avgHr - KCAL_HR_OFFSET) * KCAL_FACTOR)
            .roundToInt()
            .toDouble()

        return ActivityRecord(
            id = "${provenance.sourceId}-workout-$date",
            workoutType = template.type,
            title = template.title,
            startTime = start,
            endTime = end,
            durationSeconds = durationSec,
            activeCaloriesKcal = activeKcal,
            totalCaloriesKcal = activeKcal + template.durationMinutes * RESTING_KCAL_PER_MIN,
            distanceMeters = template.distanceMeters,
            averageHrBpm = template.avgHr,
            maxHrBpm = template.maxHr,
            averagePowerWatts = template.avgPowerWatts,
            hrZoneDurations = zones,
            samples = stream,
            provenance = provenance.copy(externalRecordId = "${provenance.sourceId}-workout-$date"),
            localDate = date
        )
    }

    private fun templateForSlot(slot: Int): WorkoutTemplate? = when (slot) {
        BASE_RUN_SLOT -> WorkoutTemplate(
            type = WorkoutType.RUNNING,
            title = "Easy Aerobic Base Run",
            durationMinutes = 42,
            distanceMeters = 7_400.0,
            avgHr = 141,
            maxHr = 156,
            avgPowerWatts = null
        )
        THRESHOLD_SLOT -> WorkoutTemplate(
            type = WorkoutType.RUNNING,
            title = "Threshold Tempo Run",
            durationMinutes = 48,
            distanceMeters = 8_850.0,
            avgHr = 164,
            maxHr = 179,
            avgPowerWatts = 295
        )
        STRENGTH_SLOT -> WorkoutTemplate(
            type = WorkoutType.STRENGTH_TRAINING,
            title = "Strength & Core Session",
            durationMinutes = 50,
            distanceMeters = null,
            avgHr = 126,
            maxHr = 152,
            avgPowerWatts = null
        )
        ENDURANCE_RIDE_SLOT -> WorkoutTemplate(
            type = WorkoutType.CYCLING,
            title = "Zone 2 Endurance Ride",
            durationMinutes = 85,
            distanceMeters = 41_500.0,
            avgHr = 139,
            maxHr = 161,
            avgPowerWatts = 218
        )
        else -> null
    }

    private fun buildStreamSamples(template: WorkoutTemplate, durationSec: Long): List<ActivityTimeSeriesPoint> =
        (0 until WORKOUT_STREAM_POINTS).map { step ->
            val progress = step.toDouble() / WORKOUT_STREAM_POINTS.toDouble()
            val hrOffset = (sin(progress * PI) * STREAM_HR_WAVE_BPM).roundToInt()
            val cadence = if (template.type == WorkoutType.RUNNING) {
                RUN_BASE_CADENCE + (step % RUN_CADENCE_MOD)
            } else {
                BIKE_BASE_CADENCE + (step % BIKE_CADENCE_MOD)
            }
            ActivityTimeSeriesPoint(
                elapsedSeconds = (durationSec * step) / WORKOUT_STREAM_POINTS,
                heartRateBpm = (template.avgHr - STREAM_HR_DIP_BPM + hrOffset).coerceAtMost(template.maxHr),
                powerWatts = template.avgPowerWatts?.let { it - STREAM_POWER_DIP_WATTS + hrOffset * 2 },
                cadenceRpm = cadence
            )
        }

    private fun buildZoneDurations(slot: Int, totalSeconds: Long): List<HeartRateZoneDuration> {
        val z1Share = if (slot == THRESHOLD_SLOT) 0.15 else 0.24
        val z2Share = if (slot == THRESHOLD_SLOT) 0.28 else 0.58
        val z3Share = if (slot == THRESHOLD_SLOT) 0.15 else 0.18
        val z4Share = if (slot == THRESHOLD_SLOT) 0.37 else 0.0

        val z1 = (totalSeconds * z1Share).roundToInt().toLong()
        val z2 = (totalSeconds * z2Share).roundToInt().toLong()
        val z3 = (totalSeconds * z3Share).roundToInt().toLong()
        val z4 = (totalSeconds * z4Share).roundToInt().toLong()
        val z5 = (totalSeconds - z1 - z2 - z3 - z4).coerceAtLeast(0L)

        return listOf(
            HeartRateZoneDuration(zoneNumber = 1, durationSeconds = z1),
            HeartRateZoneDuration(zoneNumber = 2, durationSeconds = z2),
            HeartRateZoneDuration(zoneNumber = 3, durationSeconds = z3),
            HeartRateZoneDuration(zoneNumber = 4, durationSeconds = z4),
            HeartRateZoneDuration(zoneNumber = 5, durationSeconds = z5)
        )
    }

    private data class WorkoutTemplate(
        val type: WorkoutType,
        val title: String,
        val durationMinutes: Int,
        val distanceMeters: Double?,
        val avgHr: Int,
        val maxHr: Int,
        val avgPowerWatts: Int?
    )
}
