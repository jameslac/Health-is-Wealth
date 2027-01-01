package io.github.jameslac.healthiswealth.core.domain.scoring

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HeartRateZoneDuration
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepStageBreakdown
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.WorkoutType
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthSourceIds
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarConfidence
import io.github.jameslac.healthiswealth.core.domain.model.signals.RollingBaselineContext
import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class SynthesizedPillarCalculatorTest {
    private val testProvenance = DataProvenance(
        sourceId = HealthSourceIds.DEMO_SYNTHETIC,
        capturedAt = Instant.parse("2027-01-01T15:00:00Z"),
        timeZone = CapturedTimeZone.UTC
    )

    @Test
    fun `empty day returns insufficient data with null scores rather than fabricated placeholders`() {
        val summary = SynthesizedPillarCalculator.synthesizeDay(
            today = DailyBiometricInputs(date = LocalDate(2027, 1, 1))
        )

        assertNull(summary.recovery.score)
        assertEquals(PillarBand.INSUFFICIENT_DATA, summary.recovery.band)
        assertEquals(PillarConfidence.NONE, summary.recovery.confidence)

        assertNull(summary.sleep.score)
        assertEquals(PillarBand.INSUFFICIENT_DATA, summary.sleep.band)

        assertNull(summary.load.score)
        assertEquals(PillarBand.INSUFFICIENT_DATA, summary.load.band)
    }

    @Test
    fun `high HRV low RHR and restorative sleep produce optimal high-confidence recovery`() {
        val date = LocalDate(2027, 1, 10)
        val context = RollingBaselineContext(
            hrv7dMeanMillis = 60.0,
            hrv30dMeanMillis = 59.0,
            hrv30dStdDevMillis = 5.0,
            rhr7dMeanBpm = 53.0,
            rhr30dMeanBpm = 54.0,
            baselineDaysAvailable = 10
        )
        val sleep = SleepSession(
            id = "sleep-opt",
            startTime = Instant.parse("2027-01-09T23:00:00Z"),
            endTime = Instant.parse("2027-01-10T07:15:00Z"),
            startTimeZone = CapturedTimeZone.UTC,
            endTimeZone = CapturedTimeZone.UTC,
            totalSleepSeconds = 28_200L, // 7h 50m
            inBedSeconds = 29_700L,
            stageBreakdown = SleepStageBreakdown(
                lightSeconds = 15_600L,
                deepSeconds = 6_300L,
                remSeconds = 6_300L,
                awakeSeconds = 1_500L
            ),
            provenance = testProvenance
        )
        val workout = ActivityRecord(
            id = "tempo-1",
            workoutType = WorkoutType.RUNNING,
            title = "Tempo Run",
            startTime = Instant.parse("2027-01-10T10:00:00Z"),
            endTime = Instant.parse("2027-01-10T10:48:00Z"),
            hrZoneDurations = listOf(
                HeartRateZoneDuration(1, 480L),
                HeartRateZoneDuration(2, 1_080L),
                HeartRateZoneDuration(4, 1_320L)
            ),
            provenance = testProvenance
        )

        val summary = SynthesizedPillarCalculator.synthesizeDay(
            today = DailyBiometricInputs(
                date = date,
                heartRate = DailyHeartRateSummary(date = date, restingHrBpm = 50, provenance = testProvenance),
                hrv = HrvSummary(wakeDate = date, overnightRmssdMillis = 67.0, provenance = testProvenance),
                primarySleep = sleep,
                workouts = listOf(workout),
                vitals = DailyVitals(date = date, steps = 9_200, provenance = testProvenance)
            ),
            rollingContext = context
        )

        assertEquals(PillarBand.OPTIMAL, summary.sleep.band)
        assertEquals(PillarConfidence.HIGH, summary.sleep.confidence)
        assertEquals(PillarBand.OPTIMAL, summary.recovery.band)
        assertEquals(PillarConfidence.HIGH, summary.recovery.confidence)
        assertTrue((summary.recovery.score ?: 0) >= 85)
        assertEquals(PillarBand.OPTIMAL, summary.load.band)
        assertTrue((summary.load.score ?: 0) in 60..78)
    }

    @Test
    fun `suppressed HRV elevated RHR and short sleep trigger attention recovery and contextual load warning`() {
        val date = LocalDate(2027, 1, 12)
        val context = RollingBaselineContext(
            hrv7dMeanMillis = 64.0,
            hrv30dMeanMillis = 63.0,
            hrv30dStdDevMillis = 4.5,
            rhr7dMeanBpm = 51.0,
            baselineDaysAvailable = 12
        )
        val hardWorkout = ActivityRecord(
            id = "hard-hiit",
            workoutType = WorkoutType.HIIT,
            title = "Hard Intervals",
            startTime = Instant.parse("2027-01-12T17:00:00Z"),
            endTime = Instant.parse("2027-01-12T17:55:00Z"),
            hrZoneDurations = listOf(
                HeartRateZoneDuration(3, 1_200L),
                HeartRateZoneDuration(4, 1_200L),
                HeartRateZoneDuration(5, 900L)
            ),
            provenance = testProvenance
        )

        val overreachedSummary = SynthesizedPillarCalculator.synthesizeDay(
            today = buildSuppressedDayInputs(date, workouts = listOf(hardWorkout), steps = 11_000),
            rollingContext = context
        )

        assertEquals(PillarBand.ATTENTION, overreachedSummary.recovery.band)
        assertTrue((overreachedSummary.recovery.score ?: 100) < 50)
        assertEquals(PillarBand.ATTENTION, overreachedSummary.load.band)

        val restorativeSummary = SynthesizedPillarCalculator.synthesizeDay(
            today = buildSuppressedDayInputs(date, workouts = emptyList(), steps = 5_500),
            rollingContext = context
        )
        assertEquals(PillarBand.OPTIMAL, restorativeSummary.load.band)
    }

    private fun buildSuppressedDayInputs(
        date: LocalDate,
        workouts: List<ActivityRecord>,
        steps: Int
    ): DailyBiometricInputs {
        val shortSleep = SleepSession(
            id = "sleep-short",
            startTime = Instant.parse("2027-01-12T01:45:00Z"),
            endTime = Instant.parse("2027-01-12T06:55:00Z"),
            startTimeZone = CapturedTimeZone.UTC,
            endTimeZone = CapturedTimeZone.UTC,
            totalSleepSeconds = 16_200L,
            inBedSeconds = 18_600L,
            stageBreakdown = SleepStageBreakdown(
                lightSeconds = 11_700L,
                deepSeconds = 2_400L,
                remSeconds = 2_100L,
                awakeSeconds = 2_400L
            ),
            provenance = testProvenance
        )
        return DailyBiometricInputs(
            date = date,
            heartRate = DailyHeartRateSummary(date = date, restingHrBpm = 59, provenance = testProvenance),
            hrv = HrvSummary(wakeDate = date, overnightRmssdMillis = 46.0, provenance = testProvenance),
            primarySleep = shortSleep,
            workouts = workouts,
            vitals = DailyVitals(date = date, steps = steps, provenance = testProvenance)
        )
    }

    @Test
    fun `partial wearables without sleep stages HRV or HR zones degrade gracefully with moderate confidence`() {
        val date = LocalDate(2027, 1, 5)
        val stageFreeSleep = SleepSession(
            id = "sleep-basic",
            startTime = Instant.parse("2027-01-04T23:30:00Z"),
            endTime = Instant.parse("2027-01-05T07:15:00Z"),
            startTimeZone = CapturedTimeZone.UTC,
            endTimeZone = CapturedTimeZone.UTC,
            totalSleepSeconds = 26_100L,
            inBedSeconds = 27_900L,
            stageBreakdown = SleepStageBreakdown(),
            provenance = testProvenance
        )
        val avgHrOnlyWorkout = ActivityRecord(
            id = "ride-avg-hr",
            workoutType = WorkoutType.CYCLING,
            title = "Aerobic Ride",
            startTime = Instant.parse("2027-01-05T12:00:00Z"),
            endTime = Instant.parse("2027-01-05T13:00:00Z"),
            averageHrBpm = 145,
            provenance = testProvenance
        )
        val calorieOnlyStrength = ActivityRecord(
            id = "strength-no-hr",
            workoutType = WorkoutType.STRENGTH_TRAINING,
            title = "Gym Session",
            startTime = Instant.parse("2027-01-05T17:00:00Z"),
            endTime = Instant.parse("2027-01-05T17:45:00Z"),
            activeCaloriesKcal = 280.0,
            provenance = testProvenance
        )

        val summary = SynthesizedPillarCalculator.synthesizeDay(
            today = DailyBiometricInputs(
                date = date,
                heartRate = DailyHeartRateSummary(date = date, restingHrBpm = 56, provenance = testProvenance),
                primarySleep = stageFreeSleep,
                workouts = listOf(avgHrOnlyWorkout, calorieOnlyStrength)
            ),
            athleteProfile = AthleteProfile(maxHeartRateBpm = 192, restingHeartRateBpm = 56)
        )

        assertNotNull(summary.sleep.score)
        assertEquals(PillarConfidence.MODERATE, summary.sleep.confidence)
        assertEquals(2, summary.sleep.contributors.size)

        assertNotNull(summary.recovery.score)
        assertEquals(PillarConfidence.MODERATE, summary.recovery.confidence)

        assertNotNull(summary.load.score)
        assertEquals(PillarConfidence.MODERATE, summary.load.confidence)
    }

    @Test
    fun `synthesizeHistory builds rolling 7d baseline progressively across multi-day sequence`() {
        val startDate = LocalDate(2027, 1, 1)
        val inputs = (0 until 10).map { index ->
            val date = startDate.plus(index, DateTimeUnit.DAY)
            DailyBiometricInputs(
                date = date,
                heartRate = DailyHeartRateSummary(
                    date = date,
                    restingHrBpm = 54 - (index % 3),
                    provenance = testProvenance
                ),
                hrv = HrvSummary(
                    wakeDate = date,
                    overnightRmssdMillis = 58.0 + index.toDouble(),
                    provenance = testProvenance
                ),
                primarySleep = SleepSession(
                    id = "sleep-$index",
                    startTime = Instant.parse("2027-01-01T00:00:00Z"),
                    endTime = Instant.parse("2027-01-01T07:45:00Z"),
                    startTimeZone = CapturedTimeZone.UTC,
                    endTimeZone = CapturedTimeZone.UTC,
                    wakeDate = date,
                    totalSleepSeconds = 27_000L,
                    provenance = testProvenance
                ),
                vitals = DailyVitals(date = date, steps = 8_500 + index * 200, provenance = testProvenance)
            )
        }

        val summaries = SynthesizedPillarCalculator.synthesizeHistory(inputs)
        assertEquals(10, summaries.size)
        assertEquals(0, summaries.first().rollingContext.baselineDaysAvailable)
        assertEquals(PillarConfidence.MODERATE, summaries.first().recovery.confidence)
        assertEquals(9, summaries.last().rollingContext.baselineDaysAvailable)
        assertEquals(PillarConfidence.HIGH, summaries.last().recovery.confidence)
        assertNotNull(summaries.last().rollingContext.hrv7dMeanMillis)
        assertNotNull(summaries.last().rollingContext.load7dMeanScore)
    }
}
