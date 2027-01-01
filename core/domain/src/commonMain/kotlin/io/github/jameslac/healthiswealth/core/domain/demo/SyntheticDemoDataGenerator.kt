package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.connection.SyncBatchPayload
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HeartRateSample
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSample
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepStageBreakdown
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepStageInterval
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepStageKind
import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthSourceIds
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourceKind
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import io.github.jameslac.healthiswealth.core.domain.time.WakeDateAttribution
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toInstant

/**
 * Pure algorithmic 30-day synthetic health dataset generator.
 *
 * Uses deterministic trigonometric waves and structured training microcycles—never `Random.Default`
 * and never real personal health exports—to fabricate realistic Tier 1 biometrics, multi-source
 * overlaps, and vendor-native Tier 2 metrics.
 */
internal object SyntheticDemoDataGenerator {
    const val DEFAULT_HISTORY_DAYS = 30
    val DEFAULT_ANCHOR_DATE: LocalDate = LocalDate(2027, 1, 1)
    val DEFAULT_TIME_ZONE: CapturedTimeZone =
        CapturedTimeZone.fromOffsetHours(offsetHours = -8, ianaZoneId = "America/Los_Angeles")

    private const val BASE_HRV_MILLIS = 62.0
    private const val BASE_RHR_BPM = 51
    private const val BASE_SLEEP_SECONDS = 27_600L
    private const val OVERREACH_START_INDEX = 21
    private const val OVERREACH_END_INDEX = 23
    private const val NAP_DAY_INDEX = 25
    private const val NIGHTLY_HRV_SAMPLES = 6
    private const val INTRADAY_HR_STEP_HOURS = 2
    private const val HOURS_IN_DAY = 24
    private const val SYNC_HOUR = 19
    private const val MIRROR_SHIFT_SECONDS = 42L
    private const val MIRROR_STEP_OFFSET = 140
    private const val MIRROR_SLEEP_DIFF_SECONDS = 180L
    private const val DAYS_IN_WEEK = 7
    private const val SECONDS_PER_MINUTE = 60L
    private const val STEP_LOAD_DIVISOR = 400

    fun generateBatch(
        profile: DemoVendorProfile,
        anchorDate: LocalDate = DEFAULT_ANCHOR_DATE,
        historyDays: Int = DEFAULT_HISTORY_DAYS,
        timeZone: CapturedTimeZone = DEFAULT_TIME_ZONE
    ): SyncBatchPayload {
        require(historyDays > 0) { "historyDays ($historyDays) must be positive." }
        val dates = WakeDateAttribution.trailingCalendarDates(anchorDate, historyDays)
        val accumulator = BatchAccumulator()
        val dailyCardioLoads = ArrayList<Int>(dates.size)

        dates.forEachIndexed { index, date ->
            appendDayToBatch(
                profile = profile,
                index = index,
                historyDays = historyDays,
                date = date,
                timeZone = timeZone,
                dailyCardioLoads = dailyCardioLoads,
                acc = accumulator
            )
        }

        return accumulator.toPayload()
    }

    private fun appendDayToBatch(
        profile: DemoVendorProfile,
        index: Int,
        historyDays: Int,
        date: LocalDate,
        timeZone: CapturedTimeZone,
        dailyCardioLoads: MutableList<Int>,
        acc: BatchAccumulator
    ) {
        val dayStart = LocalDateTime(date.year, date.month, date.day, 0, 0, 0)
            .toInstant(timeZone.utcOffset.asTimeZone())
        val primaryProvenance = primaryProvenanceFor(profile, date, dayStart + SYNC_HOUR.hours, timeZone)
        val physiology = computeDayPhysiology(index, historyDays)

        val workout = SyntheticWorkoutBuilder.buildWorkoutForDay(
            index = index,
            totalDays = historyDays,
            date = date,
            dayStart = dayStart,
            provenance = primaryProvenance
        )
        if (workout != null) acc.workouts += workout

        val sleep = buildPrimarySleep(date, dayStart, physiology.sleepSeconds, primaryProvenance)
        acc.sleeps += sleep
        if (index == NAP_DAY_INDEX) {
            acc.sleeps += buildAfternoonNap(date, dayStart, primaryProvenance)
        }

        val hrSummary = buildHeartRateSummary(date, dayStart, physiology.restingHrBpm, workout, primaryProvenance)
        val vitalsSummary = buildDailyVitals(profile, date, physiology, workout, primaryProvenance)
        acc.heartRates += hrSummary
        acc.hrvs += buildHrvSummary(date, dayStart, physiology.hrvMillis, primaryProvenance)
        acc.vitals += vitalsSummary

        val dayCardioLoad =
            ((workout?.durationSeconds ?: 0L) / SECONDS_PER_MINUTE).toInt() * 2 + physiology.steps / STEP_LOAD_DIVISOR
        dailyCardioLoads += dayCardioLoad

        acc.vendorMetrics += SyntheticVendorMetricsBuilder.buildForProfile(
            profile = profile,
            factors = SyntheticVendorMetricsBuilder.DaySignalFactors(
                date = date,
                dayStartInstant = dayStart,
                readinessIndex = physiology.readinessIndex,
                sleepScoreIndex = physiology.sleepScoreIndex,
                dailyCardioLoadPoints = dayCardioLoad,
                rollingWeeklyCardioLoad = dailyCardioLoads.takeLast(DAYS_IN_WEEK).sum(),
                hrvDeltaMillis = physiology.hrvMillis - BASE_HRV_MILLIS,
                hasHardWorkout = workout != null && physiology.isHighIntensityDay
            ),
            provenance = primaryProvenance
        )

        if (profile == DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP) {
            appendMirroredAppleHealthRecords(date, dayStart, timeZone, sleep, workout, vitalsSummary, hrSummary, acc)
        }
    }

    private fun computeDayPhysiology(index: Int, totalDays: Int): DayPhysiology {
        val isToday = index == totalDays - 1
        val isOverreached = index in OVERREACH_START_INDEX..OVERREACH_END_INDEX
        val angle = (2.0 * PI * index.toDouble()) / DAYS_IN_WEEK.toDouble()
        val wave = sin(angle)
        val secondaryWave = cos(angle * 0.5)

        val hrvMillis = when {
            isToday -> 66.0
            isOverreached -> 50.0 + (index - OVERREACH_START_INDEX) * 1.5
            else -> BASE_HRV_MILLIS + wave * 4.5 + secondaryWave * 2.0
        }
        val restingHr = when {
            isToday -> 49
            isOverreached -> 57
            else -> BASE_RHR_BPM - (wave * 2.0).roundToInt()
        }
        val sleepSeconds = when {
            isToday -> 28_080L
            isOverreached -> 20_700L
            else -> BASE_SLEEP_SECONDS + (secondaryWave * 2_100.0).roundToInt().toLong()
        }
        val slot = index % DAYS_IN_WEEK
        val steps = stepsForSlot(isToday, slot, index)
        val sleepScore = ((sleepSeconds.toDouble() / 28_800.0) * 90.0).roundToInt().coerceIn(52, 96)
        val readiness = (78.0 + (hrvMillis - BASE_HRV_MILLIS) * 2.1 - (restingHr - BASE_RHR_BPM) * 2.4)
            .roundToInt()
            .coerceIn(38, 95)
        val skinTempDelta = if (isOverreached) 0.32 else ((wave * 0.12 * 100.0).roundToInt() / 100.0)

        return DayPhysiology(
            hrvMillis = (hrvMillis * 10.0).roundToInt() / 10.0,
            restingHrBpm = restingHr,
            sleepSeconds = sleepSeconds,
            steps = steps,
            readinessIndex = readiness,
            sleepScoreIndex = sleepScore,
            skinTempDeltaCelsius = skinTempDelta,
            isHighIntensityDay = isToday || slot == 2 || slot == 5
        )
    }

    private fun stepsForSlot(isToday: Boolean, slot: Int, index: Int): Int {
        val baseStepsBySlot = intArrayOf(9_100, 7_200, 11_350, 6_800, 9_300, 14_200, 7_400)
        val todaySteps = 9_840
        val jitterMod = 750
        val jitterStep = 43
        return if (isToday) {
            todaySteps
        } else {
            baseStepsBySlot[slot] + (index * jitterStep) % jitterMod
        }
    }

    private fun buildPrimarySleep(
        wakeDate: LocalDate,
        dayStart: Instant,
        totalSleepSeconds: Long,
        provenance: DataProvenance
    ): SleepSession {
        val wakeInstant = dayStart + 6.hours + 45.minutes
        val awakeSeconds = 1_620L
        val inBedSeconds = totalSleepSeconds + awakeSeconds
        val onsetInstant = wakeInstant - inBedSeconds.seconds

        val deepSeconds = (totalSleepSeconds * 0.21).roundToInt().toLong()
        val remSeconds = (totalSleepSeconds * 0.23).roundToInt().toLong()
        val lightSeconds = (totalSleepSeconds - deepSeconds - remSeconds).coerceAtLeast(0L)

        val t1 = onsetInstant + (lightSeconds / 2).seconds
        val t2 = t1 + deepSeconds.seconds
        val t3 = t2 + awakeSeconds.seconds
        val t4 = t3 + remSeconds.seconds

        return SleepSession(
            id = "${provenance.sourceId}-sleep-$wakeDate",
            startTime = onsetInstant,
            endTime = wakeInstant,
            startTimeZone = provenance.timeZone,
            endTimeZone = provenance.timeZone,
            wakeDate = wakeDate,
            isPrimarySleep = true,
            totalSleepSeconds = totalSleepSeconds,
            inBedSeconds = inBedSeconds,
            stageBreakdown = SleepStageBreakdown(lightSeconds, deepSeconds, remSeconds, awakeSeconds),
            stages = listOf(
                SleepStageInterval(SleepStageKind.LIGHT, onsetInstant, t1),
                SleepStageInterval(SleepStageKind.DEEP, t1, t2),
                SleepStageInterval(SleepStageKind.AWAKE, t2, t3),
                SleepStageInterval(SleepStageKind.REM, t3, t4),
                SleepStageInterval(SleepStageKind.LIGHT, t4, wakeInstant)
            ),
            provenance = provenance.copy(externalRecordId = "${provenance.sourceId}-sleep-$wakeDate")
        )
    }

    private fun buildAfternoonNap(date: LocalDate, dayStart: Instant, provenance: DataProvenance): SleepSession {
        val napStart = dayStart + 14.hours
        val napDuration = 2_100L
        return SleepSession(
            id = "${provenance.sourceId}-nap-$date",
            startTime = napStart,
            endTime = napStart + napDuration.seconds,
            startTimeZone = provenance.timeZone,
            endTimeZone = provenance.timeZone,
            wakeDate = date,
            isPrimarySleep = false,
            totalSleepSeconds = napDuration,
            inBedSeconds = napDuration + 300L,
            stageBreakdown = SleepStageBreakdown(lightSeconds = 1_500L, deepSeconds = 600L),
            provenance = provenance.copy(externalRecordId = "${provenance.sourceId}-nap-$date")
        )
    }

    private fun buildHeartRateSummary(
        date: LocalDate,
        dayStart: Instant,
        restingHrBpm: Int,
        workout: ActivityRecord?,
        provenance: DataProvenance
    ): DailyHeartRateSummary {
        val samples = (0 until HOURS_IN_DAY step INTRADAY_HR_STEP_HOURS).map { hour ->
            val bpm = when {
                hour < 6 -> restingHrBpm + (hour % 2)
                hour == 8 && workout != null -> workout.averageHrBpm ?: (restingHrBpm + 75)
                else -> restingHrBpm + 16 + ((hour * 3) % 11)
            }
            HeartRateSample(timestamp = dayStart + hour.hours, bpm = bpm)
        }
        return DailyHeartRateSummary(
            date = date,
            restingHrBpm = restingHrBpm,
            minHrBpm = (restingHrBpm - 2).coerceAtLeast(HeartRateSample.MIN_BPM),
            maxHrBpm = maxOf(workout?.maxHrBpm ?: 0, samples.maxOf { it.bpm }),
            averageHrBpm = samples.map { it.bpm }.average().roundToInt(),
            samples = samples,
            provenance = provenance.copy(externalRecordId = "${provenance.sourceId}-hr-$date")
        )
    }

    private fun buildHrvSummary(
        date: LocalDate,
        dayStart: Instant,
        overnightRmssd: Double,
        provenance: DataProvenance
    ): HrvSummary {
        val samples = (0 until NIGHTLY_HRV_SAMPLES).map { idx ->
            HrvSample(
                timestamp = dayStart + (idx + 1).hours,
                rmssdMillis = (overnightRmssd + (idx - 2) * 1.6).coerceAtLeast(15.0)
            )
        }
        return HrvSummary(
            wakeDate = date,
            overnightRmssdMillis = overnightRmssd,
            sevenDayBaselineMillis = BASE_HRV_MILLIS,
            vendorBaselineLowMillis = BASE_HRV_MILLIS - 5.0,
            vendorBaselineHighMillis = BASE_HRV_MILLIS + 6.0,
            nightlySamples = samples,
            provenance = provenance.copy(externalRecordId = "${provenance.sourceId}-hrv-$date")
        )
    }

    private fun buildDailyVitals(
        profile: DemoVendorProfile,
        date: LocalDate,
        physiology: DayPhysiology,
        workout: ActivityRecord?,
        provenance: DataProvenance
    ): DailyVitals {
        val workoutKcal = workout?.activeCaloriesKcal ?: 0.0
        val stepKcal = physiology.steps * 0.036
        return DailyVitals(
            date = date,
            steps = physiology.steps,
            activeCaloriesKcal = (workoutKcal + stepKcal).roundToInt().toDouble(),
            distanceMeters = (workout?.distanceMeters ?: 0.0) + physiology.steps * 0.74,
            respirationBrpm = 14.4 + if (physiology.isHighIntensityDay) 0.5 else 0.0,
            spo2Percent = 97.0,
            skinTemperatureDeltaCelsius = if (profile != DemoVendorProfile.POLAR) {
                physiology.skinTempDeltaCelsius
            } else {
                null
            },
            vo2MaxMlKgMin = 54.5,
            provenance = provenance.copy(externalRecordId = "${provenance.sourceId}-vitals-$date")
        )
    }

    @Suppress("LongParameterList")
    private fun appendMirroredAppleHealthRecords(
        date: LocalDate,
        dayStart: Instant,
        timeZone: CapturedTimeZone,
        primarySleep: SleepSession,
        primaryWorkout: ActivityRecord?,
        primaryVitals: DailyVitals,
        primaryHr: DailyHeartRateSummary,
        acc: BatchAccumulator
    ) {
        val appleProvenance = DataProvenance(
            sourceId = HealthSourceIds.APPLE_HEALTH,
            externalRecordId = "hk-$date",
            capturedAt = dayStart + SYNC_HOUR.hours + 5.minutes,
            timeZone = timeZone,
            sourceKind = SourceKind.OS_AGGREGATOR,
            originAppOrDevice = "com.garmin.connect.mobile"
        )
        acc.sleeps += primarySleep.copy(
            id = "apple_health-sleep-$date",
            totalSleepSeconds = (primarySleep.totalSleepSeconds - MIRROR_SLEEP_DIFF_SECONDS).coerceAtLeast(0L),
            provenance = appleProvenance.copy(externalRecordId = "hk-sleep-$date")
        )
        acc.vitals += primaryVitals.copy(
            steps = (primaryVitals.steps ?: 0) + MIRROR_STEP_OFFSET,
            provenance = appleProvenance.copy(
                externalRecordId = "hk-vitals-$date",
                originAppOrDevice = "Apple Watch & iPhone"
            )
        )
        acc.heartRates += primaryHr.copy(
            restingHrBpm = primaryHr.restingHrBpm?.plus(1),
            provenance = appleProvenance.copy(externalRecordId = "hk-hr-$date")
        )
        if (primaryWorkout != null) {
            acc.workouts += primaryWorkout.copy(
                id = "apple_health-workout-$date",
                startTime = primaryWorkout.startTime + MIRROR_SHIFT_SECONDS.seconds,
                endTime = primaryWorkout.endTime + MIRROR_SHIFT_SECONDS.seconds,
                provenance = appleProvenance.copy(externalRecordId = "hk-workout-$date")
            )
        }
    }

    private fun primaryProvenanceFor(
        profile: DemoVendorProfile,
        date: LocalDate,
        syncedAt: Instant,
        timeZone: CapturedTimeZone
    ): DataProvenance {
        val (sourceId, kind, device) = when (profile) {
            DemoVendorProfile.GARMIN,
            DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP ->
                Triple(HealthSourceIds.GARMIN_PERSONAL, SourceKind.DIRECT_VENDOR, "Synthetic Forerunner 965")
            DemoVendorProfile.POLAR ->
                Triple(HealthSourceIds.POLAR, SourceKind.DIRECT_VENDOR, "Synthetic Vantage V3")
            DemoVendorProfile.GOOGLE_HEALTH ->
                Triple(HealthSourceIds.GOOGLE_HEALTH, SourceKind.DIRECT_VENDOR, "Synthetic Pixel Watch 4")
            DemoVendorProfile.APPLE_HEALTH ->
                Triple(HealthSourceIds.APPLE_HEALTH, SourceKind.OS_AGGREGATOR, "Synthetic Apple Watch")
        }
        return DataProvenance(
            sourceId = sourceId,
            externalRecordId = "$sourceId-$date",
            capturedAt = syncedAt,
            timeZone = timeZone,
            sourceKind = kind,
            originAppOrDevice = device
        )
    }

    private class BatchAccumulator {
        val heartRates = mutableListOf<DailyHeartRateSummary>()
        val hrvs = mutableListOf<HrvSummary>()
        val sleeps = mutableListOf<SleepSession>()
        val workouts = mutableListOf<ActivityRecord>()
        val vitals = mutableListOf<DailyVitals>()
        val vendorMetrics = mutableListOf<VendorMetric>()

        fun toPayload(): SyncBatchPayload = SyncBatchPayload(
            heartRateSummaries = heartRates,
            hrvSummaries = hrvs,
            sleepSessions = sleeps,
            workouts = workouts,
            dailyVitals = vitals,
            vendorMetrics = vendorMetrics
        )
    }

    private data class DayPhysiology(
        val hrvMillis: Double,
        val restingHrBpm: Int,
        val sleepSeconds: Long,
        val steps: Int,
        val readinessIndex: Int,
        val sleepScoreIndex: Int,
        val skinTempDeltaCelsius: Double,
        val isHighIntensityDay: Boolean
    )
}
