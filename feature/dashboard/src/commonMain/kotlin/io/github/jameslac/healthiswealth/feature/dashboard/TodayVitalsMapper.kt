package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import kotlin.math.roundToInt

/**
 * Maps Tier 1 raw biometrics and workouts on a [DailyHealthSnapshot] (plus 7-day trailing history)
 * into core vital tiles, omitted-when-absent secondary vital chips, and workout summary rows.
 */
internal object TodayVitalsMapper {
    private const val DEFAULT_BAND_START = 0.25f
    private const val DEFAULT_BAND_END = 0.75f
    private const val DEFAULT_HRV_SPREAD_MS = 5.0
    private const val DEFAULT_RHR_SPREAD_BPM = 3.0
    private const val STEP_GOAL_REFERENCE = 10_000f
    private const val STEP_OPTIMAL_MIN = 8_500
    private const val STEP_STEADY_MIN = 5_000
    private const val SLEEP_ATTENTION_DEFICIT_SEC = -3_600L
    private const val SLEEP_MOD_DEFICIT_SEC = -900L
    private const val SECONDS_PER_HOUR_F = 3_600f

    fun mapCoreVitals(
        snapshot: DailyHealthSnapshot,
        trailingSnapshots: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): List<VitalTileUiModel> = buildList {
        buildHrvTile(snapshot, trailingSnapshots)?.let(::add)
        buildRestingHrTile(snapshot, trailingSnapshots)?.let(::add)
        buildSleepTile(snapshot, trailingSnapshots, profile)?.let(::add)
        buildMovementTile(snapshot, trailingSnapshots, profile)?.let(::add)
    }

    fun mapSecondaryVitals(snapshot: DailyHealthSnapshot, profile: AthleteProfile): List<SecondaryVitalChipUiModel> =
        buildList {
            val vitals = snapshot.vitals
            vitals?.respirationBrpm?.let { resp ->
                val v = "${DashboardFormatting.formatOneDecimal(resp)} brpm"
                add(
                    SecondaryVitalChipUiModel(QuickStatMetricIds.RESPIRATION_RATE, "Resp", v, false, "Respiration: $v.")
                )
            }
            vitals?.spo2Percent?.let { spo2 ->
                val v = "${spo2.roundToInt()}%"
                add(SecondaryVitalChipUiModel(QuickStatMetricIds.SPO2, "SpO2", v, false, "Blood oxygen: $v."))
            }
            vitals?.skinTemperatureDeltaCelsius?.let { deltaC ->
                val v = DashboardFormatting.formatTemperatureDelta(deltaC, profile.unitPreferences.temperature)
                add(
                    SecondaryVitalChipUiModel(
                        QuickStatMetricIds.SKIN_TEMP_DELTA,
                        "Skin Temp",
                        v,
                        false,
                        "Skin temp: $v."
                    )
                )
            }
            vitals?.vo2MaxMlKgMin?.let { vo2 ->
                val v = DashboardFormatting.formatOneDecimal(vo2)
                add(SecondaryVitalChipUiModel(QuickStatMetricIds.DAILY_LOAD, "VO2max", v, false, "VO2max: $v."))
            }
            if (snapshot.naps.isNotEmpty()) {
                val napText = "+${DashboardFormatting.formatDurationHm(
                    snapshot.naps.sumOf {
                        it.totalSleepSeconds
                    }
                )} Nap"
                add(
                    SecondaryVitalChipUiModel(
                        QuickStatMetricIds.SLEEP_DURATION,
                        "Recovery",
                        napText,
                        true,
                        "Nap: $napText."
                    )
                )
            }
        }

    fun mapWorkouts(workouts: List<ActivityRecord>, profile: AthleteProfile): List<WorkoutRowUiModel> =
        workouts.map { workout ->
            val durationText = DashboardFormatting.formatDurationHm(workout.durationSeconds)
            val metaParts = buildList {
                workout.distanceMeters?.takeIf { it > 0.0 }?.let { meters ->
                    add(DashboardFormatting.formatDistance(meters, profile.unitPreferences.distance))
                }
                workout.averageHrBpm?.let { bpm -> add("$bpm bpm avg") }
                workout.activeCaloriesKcal?.let { kcal -> add("${kcal.roundToInt()} kcal") }
                workout.provenance.originAppOrDevice?.let(::add)
            }
            val metaSummary = metaParts.joinToString(" · ")
            val totalZoneSec = workout.hrZoneDurations.sumOf { it.durationSeconds }.coerceAtLeast(1L)
            val zoneShares = (1..5).map { zoneNum ->
                val sec = workout.hrZoneDurations.firstOrNull { it.zoneNumber == zoneNum }?.durationSeconds ?: 0L
                WorkoutZoneShareUiModel(
                    zoneNumber = zoneNum,
                    fraction = sec.toFloat() / totalZoneSec.toFloat()
                )
            }
            WorkoutRowUiModel(
                workoutId = workout.id,
                sportTag = DashboardDateFormatting.workoutShortTag(workout.workoutType),
                title = workout.title,
                durationText = durationText,
                metaSummary = metaSummary,
                zoneShares = zoneShares,
                spokenSummary = "${workout.title}, ${workout.workoutType.displayName}, $durationText. $metaSummary."
            )
        }

    private fun buildHrvTile(snapshot: DailyHealthSnapshot, trailing: List<DailyHealthSnapshot>): VitalTileUiModel? {
        val hrv = snapshot.hrv ?: return null
        val valueMs = hrv.overnightRmssdMillis.roundToInt()
        val baseline = hrv.sevenDayBaselineMillis ?: snapshot.synthesized.rollingContext.hrv7dMeanMillis
        val bandLow = hrv.vendorBaselineLowMillis ?: (baseline?.minus(DEFAULT_HRV_SPREAD_MS) ?: (valueMs - 6.0))
        val bandHigh = hrv.vendorBaselineHighMillis ?: (baseline?.plus(DEFAULT_HRV_SPREAD_MS) ?: (valueMs + 6.0))
        val span = (bandHigh - bandLow).coerceAtLeast(1.0)
        val trackMin = bandLow - span * 0.5
        val trackMax = bandHigh + span * 0.5
        val marker = ((hrv.overnightRmssdMillis - trackMin) / (trackMax - trackMin)).toFloat().coerceIn(0f, 1f)

        val status = if (hrv.overnightRmssdMillis < bandLow) HealthStatus.Attention else HealthStatus.Optimal
        val deltaText = if (baseline != null) {
            val diff = (hrv.overnightRmssdMillis - baseline).roundToInt()
            "${DashboardFormatting.formatSignedInt(diff, "ms")} vs ${baseline.roundToInt()} ms 7d"
        } else {
            "Normal band ${bandLow.roundToInt()}–${bandHigh.roundToInt()} ms"
        }
        val spark = trailing.mapNotNull { it.hrv?.overnightRmssdMillis?.toFloat() }

        return VitalTileUiModel(
            metricId = QuickStatMetricIds.OVERNIGHT_HRV,
            title = "Overnight HRV",
            value = valueMs.toString(),
            unit = "ms",
            trailingHeaderText = null,
            deltaOrSubtext = deltaText,
            category = HealthCategory.Vitals,
            status = status,
            microVisual = VitalMicroVisualUiModel.RangeAndSpark(
                markerFraction = marker,
                bandStartFraction = DEFAULT_BAND_START,
                bandEndFraction = DEFAULT_BAND_END,
                trailingSparkValues = spark
            ),
            spokenSummary = "Overnight HRV: $valueMs milliseconds. Status: ${status.defaultLabel}. $deltaText."
        )
    }

    private fun buildRestingHrTile(
        snapshot: DailyHealthSnapshot,
        trailing: List<DailyHealthSnapshot>
    ): VitalTileUiModel? {
        val rhr = snapshot.heartRate?.restingHrBpm ?: return null
        val baseline = snapshot.synthesized.rollingContext.rhr7dMeanBpm
        val low = (baseline ?: rhr.toDouble()) - DEFAULT_RHR_SPREAD_BPM
        val high = (baseline ?: rhr.toDouble()) + DEFAULT_RHR_SPREAD_BPM
        val span = (high - low).coerceAtLeast(1.0)
        val trackMin = low - span * 0.5
        val trackMax = high + span * 0.5
        val marker = ((rhr.toDouble() - trackMin) / (trackMax - trackMin)).toFloat().coerceIn(0f, 1f)

        val status = when {
            baseline != null && rhr > baseline + 3.0 -> HealthStatus.Attention
            baseline != null && rhr > baseline + 1.5 -> HealthStatus.Moderate
            else -> HealthStatus.Optimal
        }
        val deltaText = if (baseline != null) {
            val diff = rhr - baseline.roundToInt()
            "${DashboardFormatting.formatSignedInt(diff, "bpm")} vs ${baseline.roundToInt()} bpm 7d"
        } else {
            "Morning resting baseline"
        }
        val spark = trailing.mapNotNull { it.heartRate?.restingHrBpm?.toFloat() }

        return VitalTileUiModel(
            metricId = QuickStatMetricIds.RESTING_HR,
            title = "Resting HR",
            value = rhr.toString(),
            unit = "bpm",
            trailingHeaderText = null,
            deltaOrSubtext = deltaText,
            category = HealthCategory.Vitals,
            status = status,
            microVisual = VitalMicroVisualUiModel.RangeAndSpark(
                markerFraction = marker,
                bandStartFraction = DEFAULT_BAND_START,
                bandEndFraction = DEFAULT_BAND_END,
                trailingSparkValues = spark
            ),
            spokenSummary = "Resting Heart Rate: $rhr beats per minute. Status: ${status.defaultLabel}. $deltaText."
        )
    }

    private fun buildSleepTile(
        snapshot: DailyHealthSnapshot,
        trailing: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): VitalTileUiModel? {
        val sleep = snapshot.primarySleep ?: return null
        val durationText = DashboardFormatting.formatDurationHm(sleep.totalSleepSeconds)
        val effText = "${sleep.efficiencyPercent.roundToInt()}% eff"
        val deltaSec = sleep.sleepNeedDeltaSeconds(profile.targetSleepDurationSeconds)
        val status = when {
            deltaSec <= SLEEP_ATTENTION_DEFICIT_SEC -> HealthStatus.Attention
            deltaSec < SLEEP_MOD_DEFICIT_SEC -> HealthStatus.Moderate
            else -> HealthStatus.Optimal
        }
        val stages = sleep.stageBreakdown
        val totalWindow = (stages.asleepSeconds + stages.awakeSeconds).coerceAtLeast(1L).toFloat()
        val subtext = if (stages.hasStageData) {
            "Deep ${DashboardFormatting.formatDurationHm(stages.deepSeconds)} · " +
                "REM ${DashboardFormatting.formatDurationHm(stages.remSeconds)}"
        } else {
            "${DashboardFormatting.formatSignedDurationHm(deltaSec)} vs sleep need"
        }
        val spark = trailing.mapNotNull { day ->
            day.primarySleep?.totalSleepSeconds?.let { it.toFloat() / SECONDS_PER_HOUR_F }
        }

        return VitalTileUiModel(
            metricId = QuickStatMetricIds.SLEEP_DURATION,
            title = "Sleep",
            value = durationText,
            unit = null,
            trailingHeaderText = effText,
            deltaOrSubtext = subtext,
            category = HealthCategory.Sleep,
            status = status,
            microVisual = VitalMicroVisualUiModel.SleepStagesAndSpark(
                deepFraction = stages.deepSeconds.toFloat() / totalWindow,
                remFraction = stages.remSeconds.toFloat() / totalWindow,
                lightFraction = stages.lightSeconds.toFloat() / totalWindow,
                awakeFraction = stages.awakeSeconds.toFloat() / totalWindow,
                trailingSparkValues = spark
            ),
            spokenSummary = "Sleep: $durationText, $effText. Status: ${status.defaultLabel}. $subtext."
        )
    }

    private fun buildMovementTile(
        snapshot: DailyHealthSnapshot,
        trailing: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): VitalTileUiModel? {
        val vitals = snapshot.vitals
        val steps = vitals?.steps ?: return null
        val formattedSteps = DashboardFormatting.formatNumberWithCommas(steps)
        val kcalText = vitals.activeCaloriesKcal?.let { kcal ->
            "${DashboardFormatting.formatNumberWithCommas(kcal.roundToInt())} kcal"
        }
        val distPart = vitals.distanceMeters?.let {
            DashboardFormatting.formatDistance(it, profile.unitPreferences.distance)
        }
        val pctGoal = ((steps.toFloat() / STEP_GOAL_REFERENCE) * 100f).roundToInt()
        val subtext = listOfNotNull(distPart, "$pctGoal% of 10k rhythm").joinToString(" · ")
        val status = when {
            steps >= STEP_OPTIMAL_MIN -> HealthStatus.Optimal
            steps >= STEP_STEADY_MIN -> HealthStatus.Moderate
            else -> HealthStatus.Neutral
        }
        val spark = trailing.mapNotNull { it.vitals?.steps?.toFloat() }

        return VitalTileUiModel(
            metricId = QuickStatMetricIds.DAILY_STEPS,
            title = "Steps & Energy",
            value = formattedSteps,
            unit = null,
            trailingHeaderText = kcalText,
            deltaOrSubtext = subtext,
            category = HealthCategory.Load,
            status = status,
            microVisual = VitalMicroVisualUiModel.ProgressAndSpark(
                progressFraction = (steps.toFloat() / STEP_GOAL_REFERENCE).coerceIn(0f, 1f),
                trailingSparkValues = spark
            ),
            spokenSummary = buildString {
                append("Steps: $formattedSteps.")
                if (kcalText != null) append(" Active energy: $kcalText.")
                append(" $subtext.")
            }
        )
    }
}
