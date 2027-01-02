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
    const val EXTENDED_HISTORY_DAYS = 90
    val DEFAULT_ANCHOR_DATE: LocalDate = LocalDate(2027, 1, 1)
    val DEFAULT_TIME_ZONE: CapturedTimeZone =
        CapturedTimeZone.fromOffsetHours(offsetHours = -8, ianaZoneId = "America/Los_Angeles")

    private const val BASE_HRV_MILLIS = 62.0
    private const val BASE_RHR_BPM = 51
    private const val BASE_SLEEP_SECONDS = 27_600L
    private const val MACRO_SPAN_DAYS = 60.0
    private const val OVERREACH_MAX_DAYS_FROM_TODAY = 8
    private const val OVERREACH_MIN_DAYS_FROM_TODAY = 6
    private const val NAP_DAYS_FROM_TODAY = 4
    private const val NIGHTLY_HRV_SAMPLES = 6
    private const val INTRADAY_HR_SLOTS = 48
    private const val MINUTES_PER_HALF_HOUR = 30
    private const val SLEEP_END_HALF_HOUR_SLOT = 13
    private const val WORKOUT_START_HALF_HOUR_SLOT = 15
    private const val WORKOUT_END_HALF_HOUR_SLOT = 17
    private const val EVENING_WIND_DOWN_SLOT = 43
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
        val daysFromToday = (historyDays - 1) - index
        val physiology = computeDayPhysiology(daysFromToday)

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
        if (daysFromToday == NAP_DAYS_FROM_TODAY) {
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

    private fun computeDayPhysiology(daysFromToday: Int): DayPhysiology {
        val isToday = daysFromToday == 0
        val isOverreached = daysFromToday in OVERREACH_MIN_DAYS_FROM_TODAY..OVERREACH_MAX_DAYS_FROM_TODAY
        val canonicalOffset = (DEFAULT_HISTORY_DAYS - 1) - daysFromToday
        val angle = (2.0 * PI * canonicalOffset.toDouble()) / DAYS_IN_WEEK.toDouble()
        val wave = sin(angle)
        val secondaryWave = cos(angle * 0.5)
        val macroDaysBeyond30 = (daysFromToday - (DEFAULT_HISTORY_DAYS - 1)).coerceAtLeast(0)
        val macroRatio = (macroDaysBeyond30.toDouble() / MACRO_SPAN_DAYS).coerceIn(0.0, 1.0)
        val hrvMillis = SyntheticMacroPhysiology.resolveHrv(
            daysFromToday,
            wave,
            secondaryWave,
            macroDaysBeyond30,
            macroRatio
        )
        val restingHr = SyntheticMacroPhysiology.resolveRestingHr(daysFromToday, wave, macroDaysBeyond30, macroRatio)
        val sleepSeconds = when {
            isToday -> 28_080L
            isOverreached -> 20_700L
            else -> BASE_SLEEP_SECONDS + (secondaryWave * 2_100.0).roundToInt().toLong()
        }
        val slot = canonicalOffset.mod(DAYS_IN_WEEK)
        val steps = stepsForSlot(isToday, slot, canonicalOffset)
        val sleepScore = ((sleepSeconds.toDouble() / 28_800.0) * 90.0).roundToInt().coerceIn(52, 96)
        val readiness = (78.0 + (hrvMillis - BASE_HRV_MILLIS) * 2.1 - (restingHr - BASE_RHR_BPM) * 2.4)
            .roundToInt()
            .coerceIn(38, 95)
        val skinTempDelta = if (isOverreached) 0.32 else ((wave * 0.12 * 100.0).roundToInt() / 100.0)
        val vo2Max = SyntheticMacroPhysiology.resolveVo2Max(daysFromToday, macroDaysBeyond30, macroRatio)

        return DayPhysiology(
            hrvMillis = (hrvMillis * 10.0).roundToInt() / 10.0,
            restingHrBpm = restingHr,
            sleepSeconds = sleepSeconds,
            steps = steps,
            readinessIndex = readiness,
            sleepScoreIndex = sleepScore,
            skinTempDeltaCelsius = skinTempDelta,
            vo2MaxMlKgMin = (vo2Max * 10.0).roundToInt() / 10.0,
            isHighIntensityDay = isToday || slot == 2 || slot == 5
        )
    }

    private fun stepsForSlot(isToday: Boolean, slot: Int, canonicalOffset: Int): Int {
        val baseStepsBySlot = intArrayOf(9_100, 7_200, 11_350, 6_800, 9_300, 14_200, 7_400)
        val todaySteps = 9_840
        val jitterMod = 750
        val jitterStep = 43
        return if (isToday) {
            todaySteps
        } else {
            baseStepsBySlot[slot] + (canonicalOffset * jitterStep).mod(jitterMod)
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
        val stages = SyntheticMacroPhysiology.buildUltradianSleepStages(
            onsetInstant = onsetInstant,
            lightSeconds = lightSeconds,
            deepSeconds = deepSeconds,
            remSeconds = remSeconds,
            awakeSeconds = awakeSeconds
        )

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
            stages = stages,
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
        val overnightDip = 2
        val ambulatoryLift = 16
        val eveningLift = 9
        val workoutFallbackLift = 75
        val samples = (0 until INTRADAY_HR_SLOTS).map { slot ->
            val bpm = when {
                slot <= SLEEP_END_HALF_HOUR_SLOT -> {
                    val wave = (slot % 4) - overnightDip
                    (restingHrBpm + wave).coerceAtLeast(HeartRateSample.MIN_BPM)
                }
                workout != null && slot in WORKOUT_START_HALF_HOUR_SLOT..WORKOUT_END_HALF_HOUR_SLOT -> {
                    val target = workout.averageHrBpm ?: (restingHrBpm + workoutFallbackLift)
                    if (slot == WORKOUT_START_HALF_HOUR_SLOT + 1) {
                        workout.maxHrBpm ?: target
                    } else {
                        target
                    }
                }
                slot >= EVENING_WIND_DOWN_SLOT -> restingHrBpm + eveningLift + (slot % 3)
                else -> restingHrBpm + ambulatoryLift + ((slot * 5) % 13)
            }
            HeartRateSample(timestamp = dayStart + (slot * MINUTES_PER_HALF_HOUR).minutes, bpm = bpm)
        }
        val floorBpm = (restingHrBpm - overnightDip).coerceAtLeast(HeartRateSample.MIN_BPM)
        return DailyHeartRateSummary(
            date = date,
            restingHrBpm = restingHrBpm,
            minHrBpm = minOf(floorBpm, samples.minOf { it.bpm }),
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
            vo2MaxMlKgMin = physiology.vo2MaxMlKgMin,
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
        val vo2MaxMlKgMin: Double,
        val isHighIntensityDay: Boolean
    )
}

private object SyntheticMacroPhysiology {
    private const val BASE_HRV_MILLIS = 62.0
    private const val TODAY_HRV_MILLIS = 66.0
    private const val OVERREACH_FLOOR_HRV_MILLIS = 50.0
    private const val OVERREACH_HRV_STEP_MS = 1.5
    private const val MACRO_WAVE_HRV_MS = 3.8
    private const val RECENT_WAVE_HRV_MS = 4.5
    private const val SECONDARY_WAVE_HRV_MS = 2.0
    private const val BASE_RHR_BPM = 51
    private const val TODAY_RHR_BPM = 49
    private const val OVERREACH_RHR_BPM = 57
    private const val RHR_WAVE_BPM = 2.0
    private const val BASE_VO2_MAX = 54.5
    private const val MESOCYCLE_DAYS = 21.0
    private const val MACRO_HRV_DRIFT_MS = 3.6
    private const val MESOCYCLE_HRV_WAVE_MS = 2.2
    private const val MACRO_RHR_DRIFT_BPM = 2.0
    private const val MACRO_VO2_DRIFT = 1.6
    private const val RECENT_VO2_SPAN = 0.4
    private const val OVERREACH_MAX_DAYS_FROM_TODAY = 8
    private const val OVERREACH_MIN_DAYS_FROM_TODAY = 6
    private const val HUNDRED_PERCENT = 100L
    private const val DEEP_CYCLE1_PCT = 46L
    private const val DEEP_CYCLE2_PCT = 36L
    private const val REM_CYCLE1_PCT = 14L
    private const val REM_CYCLE2_PCT = 22L
    private const val REM_CYCLE3_PCT = 30L
    private const val LIGHT_SEG1_PCT = 14L
    private const val LIGHT_SEG2_PCT = 22L
    private const val LIGHT_SEG3_PCT = 24L
    private const val LIGHT_SEG4_PCT = 22L

    fun resolveHrv(
        daysFromToday: Int,
        wave: Double,
        secondaryWave: Double,
        macroDaysBeyond30: Int,
        macroRatio: Double
    ): Double {
        val mesocycleWave = sin((2.0 * PI * daysFromToday.toDouble()) / MESOCYCLE_DAYS)
        return when {
            daysFromToday == 0 -> TODAY_HRV_MILLIS
            daysFromToday in OVERREACH_MIN_DAYS_FROM_TODAY..OVERREACH_MAX_DAYS_FROM_TODAY ->
                OVERREACH_FLOOR_HRV_MILLIS + (OVERREACH_MAX_DAYS_FROM_TODAY - daysFromToday) * OVERREACH_HRV_STEP_MS
            macroDaysBeyond30 > 0 ->
                BASE_HRV_MILLIS - macroRatio * MACRO_HRV_DRIFT_MS +
                    wave * MACRO_WAVE_HRV_MS + mesocycleWave * MESOCYCLE_HRV_WAVE_MS
            else -> BASE_HRV_MILLIS + wave * RECENT_WAVE_HRV_MS + secondaryWave * SECONDARY_WAVE_HRV_MS
        }
    }

    fun resolveRestingHr(daysFromToday: Int, wave: Double, macroDaysBeyond30: Int, macroRatio: Double): Int = when {
        daysFromToday == 0 -> TODAY_RHR_BPM
        daysFromToday in OVERREACH_MIN_DAYS_FROM_TODAY..OVERREACH_MAX_DAYS_FROM_TODAY -> OVERREACH_RHR_BPM
        macroDaysBeyond30 > 0 ->
            BASE_RHR_BPM + (macroRatio * MACRO_RHR_DRIFT_BPM).roundToInt() - (wave * RHR_WAVE_BPM).roundToInt()
        else -> BASE_RHR_BPM - (wave * RHR_WAVE_BPM).roundToInt()
    }

    fun resolveVo2Max(daysFromToday: Int, macroDaysBeyond30: Int, macroRatio: Double): Double {
        val maxRecentOffset = (SyntheticDemoDataGenerator.DEFAULT_HISTORY_DAYS - 1).toDouble()
        val recentProgress = 1.0 - (daysFromToday.coerceIn(0, maxRecentOffset.toInt()).toDouble() / maxRecentOffset)
        return if (macroDaysBeyond30 > 0) {
            BASE_VO2_MAX - RECENT_VO2_SPAN - macroRatio * MACRO_VO2_DRIFT
        } else {
            BASE_VO2_MAX - RECENT_VO2_SPAN * (1.0 - recentProgress)
        }
    }

    fun buildUltradianSleepStages(
        onsetInstant: Instant,
        lightSeconds: Long,
        deepSeconds: Long,
        remSeconds: Long,
        awakeSeconds: Long
    ): List<SleepStageInterval> {
        val deep1 = (deepSeconds * DEEP_CYCLE1_PCT) / HUNDRED_PERCENT
        val deep2 = (deepSeconds * DEEP_CYCLE2_PCT) / HUNDRED_PERCENT
        val deep3 = (deepSeconds - deep1 - deep2).coerceAtLeast(0L)
        val rem1 = (remSeconds * REM_CYCLE1_PCT) / HUNDRED_PERCENT
        val rem2 = (remSeconds * REM_CYCLE2_PCT) / HUNDRED_PERCENT
        val rem3 = (remSeconds * REM_CYCLE3_PCT) / HUNDRED_PERCENT
        val rem4 = (remSeconds - rem1 - rem2 - rem3).coerceAtLeast(0L)
        val awake1 = awakeSeconds / 2L
        val awake2 = (awakeSeconds - awake1).coerceAtLeast(0L)
        val light1 = (lightSeconds * LIGHT_SEG1_PCT) / HUNDRED_PERCENT
        val light2 = (lightSeconds * LIGHT_SEG2_PCT) / HUNDRED_PERCENT
        val light3 = (lightSeconds * LIGHT_SEG3_PCT) / HUNDRED_PERCENT
        val light4 = (lightSeconds * LIGHT_SEG4_PCT) / HUNDRED_PERCENT
        val light5 = (lightSeconds - light1 - light2 - light3 - light4).coerceAtLeast(0L)

        val plan = listOf(
            SleepStageKind.LIGHT to light1,
            SleepStageKind.DEEP to deep1,
            SleepStageKind.REM to rem1,
            SleepStageKind.LIGHT to light2,
            SleepStageKind.DEEP to deep2,
            SleepStageKind.AWAKE to awake1,
            SleepStageKind.REM to rem2,
            SleepStageKind.LIGHT to light3,
            SleepStageKind.DEEP to deep3,
            SleepStageKind.REM to rem3,
            SleepStageKind.AWAKE to awake2,
            SleepStageKind.LIGHT to light4,
            SleepStageKind.REM to rem4,
            SleepStageKind.LIGHT to light5
        )

        var cursor = onsetInstant
        return buildList {
            for ((kind, durationSec) in plan) {
                if (durationSec > 0L) {
                    val next = cursor + durationSec.seconds
                    add(SleepStageInterval(stage = kind, startTime = cursor, endTime = next))
                    cursor = next
                }
            }
        }
    }
}
