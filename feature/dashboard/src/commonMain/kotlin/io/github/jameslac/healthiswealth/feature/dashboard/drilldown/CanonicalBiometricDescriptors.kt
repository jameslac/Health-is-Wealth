package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineBandSpec
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.profile.TemperatureUnit
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardFormatting
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tier 1 universal biometric descriptors powering `MetricDetail`, `Trends`, and `VitalsCatalog`.
 */
internal object CanonicalBiometricDescriptors {
    private const val SECONDS_PER_HOUR_F = 3_600f
    private const val SLEEP_ATTENTION_DEFICIT_SEC = -3_600L
    private const val SLEEP_MOD_DEFICIT_SEC = -900L
    private const val STEP_OPTIMAL_MIN = 8_500
    private const val STEP_STEADY_MIN = 5_000
    private const val SPO2_NORMAL_LOW = 95f
    private const val SPO2_MAX = 100f
    private const val SKIN_TEMP_ALERT_C = 0.25
    private const val FAHRENHEIT_DELTA_MULT = 1.8f

    fun resolve(metricId: String, profile: AthleteProfile): ResolvedMetricDescriptor? = when (metricId) {
        QuickStatMetricIds.OVERNIGHT_HRV -> hrvDescriptor()
        QuickStatMetricIds.RESTING_HR -> restingHrDescriptor()
        QuickStatMetricIds.SLEEP_DURATION -> sleepDurationDescriptor()
        QuickStatMetricIds.DAILY_STEPS -> stepsDescriptor()
        QuickStatMetricIds.ACTIVE_CALORIES -> activeCaloriesDescriptor()
        QuickStatMetricIds.RESPIRATION_RATE -> respirationDescriptor()
        QuickStatMetricIds.SPO2 -> spo2Descriptor()
        QuickStatMetricIds.SKIN_TEMP_DELTA -> skinTempDescriptor(profile)
        QuickStatMetricIds.VO2_MAX -> vo2MaxDescriptor()
        else -> null
    }

    private fun hrvDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.OVERNIGHT_HRV,
        title = "Overnight HRV (RMSSD)",
        shortLabel = "Overnight HRV",
        unitLabel = "ms",
        category = HealthCategory.Vitals,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Overnight root-mean-square of successive RR interval differences (RMSSD), " +
            "attributed consistently to local wake date so travel and DST never shift rolling baselines.",
        extractDay = { day, _ ->
            val hrv = day.hrv ?: return@ResolvedMetricDescriptor null
            val ms = hrv.overnightRmssdMillis.roundToInt()
            val base = hrv.sevenDayBaselineMillis ?: day.synthesized.rollingContext.hrv7dMeanMillis
            val low = hrv.vendorBaselineLowMillis ?: base?.minus(4.0)
            val status = if (low != null && hrv.overnightRmssdMillis < low) {
                HealthStatus.Attention
            } else {
                HealthStatus.Optimal
            }
            val note = base?.let {
                "${DashboardFormatting.formatSignedInt(ms - it.roundToInt(), "ms")} vs ${it.roundToInt()} ms 7d"
            } ?: "Overnight RMSSD"
            ExtractedDailyMetricPoint(
                numericValue = hrv.overnightRmssdMillis.toFloat(),
                formattedValue = "$ms ms",
                unitLabel = "ms",
                status = status,
                statusLabel = status.defaultLabel,
                detailNote = note,
                sourceBadge = provenanceBadge(hrv.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${mean.roundToInt()} ms" },
        buildBaselineBand = { snapshots, values, _ ->
            val anchorHrv = snapshots.lastOrNull { it.hrv != null }?.hrv
            val vLow = anchorHrv?.vendorBaselineLowMillis?.toFloat()
            val vHigh = anchorHrv?.vendorBaselineHighMillis?.toFloat()
            if (vLow != null && vHigh != null && vHigh > vLow) {
                BaselineBandSpec(vLow, vHigh, "Personal band ${vLow.roundToInt()}–${vHigh.roundToInt()} ms")
            } else {
                buildRollingMeanBand(values, minHalfSpread = 4f, unitSuffix = " ms")
            }
        }
    )

    private fun restingHrDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.RESTING_HR,
        title = "Resting Heart Rate",
        shortLabel = "Resting HR",
        unitLabel = "bpm",
        category = HealthCategory.Vitals,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Daily morning resting heart rate paired with 24-hour continuous intraday heart-rate " +
            "samples when provided by the connected wearable.",
        extractDay = { day, _ ->
            val rhr = day.heartRate?.restingHrBpm ?: return@ResolvedMetricDescriptor null
            val base = day.synthesized.rollingContext.rhr7dMeanBpm
            val status = when {
                base != null && rhr > base + 3.0 -> HealthStatus.Attention
                base != null && rhr > base + 1.5 -> HealthStatus.Moderate
                else -> HealthStatus.Optimal
            }
            val note = base?.let {
                "${DashboardFormatting.formatSignedInt(rhr - it.roundToInt(), "bpm")} vs ${it.roundToInt()} bpm 7d"
            } ?: "Morning resting HR"
            ExtractedDailyMetricPoint(
                numericValue = rhr.toFloat(),
                formattedValue = "$rhr bpm",
                unitLabel = "bpm",
                status = status,
                statusLabel = status.defaultLabel,
                detailNote = note,
                sourceBadge = provenanceBadge(day.heartRate?.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${mean.roundToInt()} bpm" },
        buildBaselineBand = { _, values, _ ->
            buildRollingMeanBand(values, minHalfSpread = 2.5f, unitSuffix = " bpm")
        }
    )

    private fun sleepDurationDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.SLEEP_DURATION,
        title = "Sleep Duration & Stages",
        shortLabel = "Sleep Duration",
        unitLabel = null,
        category = HealthCategory.Sleep,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Primary overnight sleep session attributed to local wake date with onset and wake " +
            "UTC offsets preserved, paired with 4-stage hypnogram intervals (Awake, REM, Light, Deep).",
        extractDay = { day, profile ->
            val sleep = day.primarySleep ?: return@ResolvedMetricDescriptor null
            val formatted = DashboardFormatting.formatDurationHm(sleep.totalSleepSeconds)
            val deltaSec = sleep.sleepNeedDeltaSeconds(profile.targetSleepDurationSeconds)
            val status = when {
                deltaSec <= SLEEP_ATTENTION_DEFICIT_SEC -> HealthStatus.Attention
                deltaSec < SLEEP_MOD_DEFICIT_SEC -> HealthStatus.Moderate
                else -> HealthStatus.Optimal
            }
            val note = "${sleep.efficiencyPercent.roundToInt()}% eff · " +
                "${DashboardFormatting.formatSignedDurationHm(deltaSec)} vs need"
            ExtractedDailyMetricPoint(
                numericValue = sleep.totalSleepSeconds.toFloat() / SECONDS_PER_HOUR_F,
                formattedValue = formatted,
                unitLabel = null,
                status = status,
                statusLabel = status.defaultLabel,
                detailNote = note,
                sourceBadge = provenanceBadge(sleep.provenance)
            )
        },
        formatNumericMean = { meanHours, _ ->
            DashboardFormatting.formatDurationHm((meanHours * SECONDS_PER_HOUR_F).toLong())
        },
        buildBaselineBand = { _, _, profile ->
            val targetHours = profile.targetSleepDurationSeconds.toFloat() / SECONDS_PER_HOUR_F
            val lowHours = (targetHours - 0.5f).coerceAtLeast(4f)
            val highHours = targetHours + 0.5f
            val targetLabel = DashboardFormatting.formatDurationHm(profile.targetSleepDurationSeconds)
            BaselineBandSpec(
                low = lowHours,
                high = highHours,
                label = "Sleep need target $targetLabel (±30m)"
            )
        }
    )

    private fun stepsDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.DAILY_STEPS,
        title = "Daily Steps & Movement",
        shortLabel = "Daily Steps",
        unitLabel = "steps",
        category = HealthCategory.Load,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Deduplicated daily step count and ambulatory distance resolved through " +
            "per-domain SourcePriorityPolicy when multiple sources overlap.",
        extractDay = { day, profile ->
            val steps = day.vitals?.steps ?: return@ResolvedMetricDescriptor null
            val formatted = DashboardFormatting.formatNumberWithCommas(steps)
            val status = when {
                steps >= STEP_OPTIMAL_MIN -> HealthStatus.Optimal
                steps >= STEP_STEADY_MIN -> HealthStatus.Moderate
                else -> HealthStatus.Neutral
            }
            val dist = day.vitals?.distanceMeters?.let {
                DashboardFormatting.formatDistance(it, profile.unitPreferences.distance)
            } ?: "Daily movement"
            ExtractedDailyMetricPoint(
                numericValue = steps.toFloat(),
                formattedValue = "$formatted steps",
                unitLabel = "steps",
                status = status,
                statusLabel = status.defaultLabel,
                detailNote = dist,
                sourceBadge = provenanceBadge(day.vitals?.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${DashboardFormatting.formatNumberWithCommas(mean.roundToInt())} steps" },
        buildBaselineBand = { _, values, _ ->
            buildRollingMeanBand(
                values = values,
                minHalfSpread = 1_200f,
                unitSuffix = " steps",
                fixedMin = 0f,
                formatter = { DashboardFormatting.formatNumberWithCommas(it.roundToInt()) }
            )
        }
    )

    private fun activeCaloriesDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.ACTIVE_CALORIES,
        title = "Active Energy",
        shortLabel = "Active Energy",
        unitLabel = "kcal",
        category = HealthCategory.Load,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Combined active workout expenditure and non-exercise movement calories.",
        extractDay = { day, _ ->
            val kcal = day.vitals?.activeCaloriesKcal?.roundToInt() ?: return@ResolvedMetricDescriptor null
            val formatted = "${DashboardFormatting.formatNumberWithCommas(kcal)} kcal"
            ExtractedDailyMetricPoint(
                numericValue = kcal.toFloat(),
                formattedValue = formatted,
                unitLabel = "kcal",
                status = HealthStatus.Optimal,
                statusLabel = HealthStatus.Optimal.defaultLabel,
                detailNote = "${day.workouts.size} workout(s)",
                sourceBadge = provenanceBadge(day.vitals?.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${DashboardFormatting.formatNumberWithCommas(mean.roundToInt())} kcal" },
        buildBaselineBand = { _, values, _ ->
            buildRollingMeanBand(values, minHalfSpread = 90f, unitSuffix = " kcal", fixedMin = 0f)
        }
    )

    private fun respirationDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.RESPIRATION_RATE,
        title = "Respiration Rate",
        shortLabel = "Respiration",
        unitLabel = "brpm",
        category = HealthCategory.Vitals,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Overnight and resting respiratory rate in breaths per minute (brpm).",
        extractDay = { day, _ ->
            val resp = day.vitals?.respirationBrpm ?: return@ResolvedMetricDescriptor null
            val formatted = "${DashboardFormatting.formatOneDecimal(resp)} brpm"
            ExtractedDailyMetricPoint(
                numericValue = resp.toFloat(),
                formattedValue = formatted,
                unitLabel = "brpm",
                status = HealthStatus.Optimal,
                statusLabel = HealthStatus.Optimal.defaultLabel,
                detailNote = "Overnight average",
                sourceBadge = provenanceBadge(day.vitals?.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${DashboardFormatting.formatOneDecimal(mean.toDouble())} brpm" },
        buildBaselineBand = { _, values, _ ->
            buildRollingMeanBand(
                values = values,
                minHalfSpread = 0.5f,
                unitSuffix = " brpm",
                formatter = { DashboardFormatting.formatOneDecimal(it.toDouble()) }
            )
        }
    )

    private fun spo2Descriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.SPO2,
        title = "Blood Oxygen (SpO2)",
        shortLabel = "SpO2",
        unitLabel = "%",
        category = HealthCategory.Vitals,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Overnight pulse oximetry oxygen saturation percentage.",
        fixedScaleMin = 90f,
        fixedScaleMax = SPO2_MAX,
        extractDay = { day, _ ->
            val spo2 = day.vitals?.spo2Percent ?: return@ResolvedMetricDescriptor null
            val rounded = spo2.roundToInt()
            val status = if (spo2 >= SPO2_NORMAL_LOW) HealthStatus.Optimal else HealthStatus.Attention
            ExtractedDailyMetricPoint(
                numericValue = spo2.toFloat(),
                formattedValue = "$rounded%",
                unitLabel = "%",
                status = status,
                statusLabel = status.defaultLabel,
                detailNote = "Pulse oximetry",
                sourceBadge = provenanceBadge(day.vitals?.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${mean.roundToInt()}%" },
        buildBaselineBand = { _, _, _ ->
            BaselineBandSpec(
                SPO2_NORMAL_LOW,
                SPO2_MAX,
                "Normal range 95–100%",
                fixedScaleMin = 90f,
                fixedScaleMax = SPO2_MAX
            )
        }
    )

    private fun skinTempDescriptor(profile: AthleteProfile): ResolvedMetricDescriptor {
        val useFahrenheit = profile.unitPreferences.temperature == TemperatureUnit.FAHRENHEIT
        val unitText = if (useFahrenheit) "°F" else "°C"
        val bandHalf = if (useFahrenheit) {
            SKIN_TEMP_ALERT_C.toFloat() * FAHRENHEIT_DELTA_MULT
        } else {
            SKIN_TEMP_ALERT_C.toFloat()
        }
        return ResolvedMetricDescriptor(
            canonicalRouteId = QuickStatMetricIds.SKIN_TEMP_DELTA,
            title = "Skin Temperature Delta",
            shortLabel = "Skin Temp",
            unitLabel = unitText,
            category = HealthCategory.Vitals,
            tierBadge = MetricTierBadge.TIER_1_RAW,
            domainNotes = "Overnight skin temperature deviation from personal baseline. Automatically omitted " +
                "when a wearable lacks a skin-temperature sensor.",
            extractDay = { day, p ->
                val deltaC = day.vitals?.skinTemperatureDeltaCelsius ?: return@ResolvedMetricDescriptor null
                val displayNum = if (p.unitPreferences.temperature == TemperatureUnit.FAHRENHEIT) {
                    deltaC.toFloat() * FAHRENHEIT_DELTA_MULT
                } else {
                    deltaC.toFloat()
                }
                val formatted = DashboardFormatting.formatTemperatureDelta(deltaC, p.unitPreferences.temperature)
                val status = if (abs(deltaC) < SKIN_TEMP_ALERT_C) HealthStatus.Optimal else HealthStatus.Attention
                ExtractedDailyMetricPoint(
                    numericValue = displayNum,
                    formattedValue = formatted,
                    unitLabel = null,
                    status = status,
                    statusLabel = status.defaultLabel,
                    detailNote = if (status == HealthStatus.Optimal) "Within personal band" else "Elevated deviation",
                    sourceBadge = provenanceBadge(day.vitals?.provenance)
                )
            },
            formatNumericMean = { mean, p ->
                val celsius = if (p.unitPreferences.temperature == TemperatureUnit.FAHRENHEIT) {
                    (mean / FAHRENHEIT_DELTA_MULT).toDouble()
                } else {
                    mean.toDouble()
                }
                DashboardFormatting.formatTemperatureDelta(celsius, p.unitPreferences.temperature)
            },
            buildBaselineBand = { _, _, p ->
                val lowText = DashboardFormatting.formatTemperatureDelta(
                    -SKIN_TEMP_ALERT_C,
                    p.unitPreferences.temperature
                )
                val highText = DashboardFormatting.formatTemperatureDelta(
                    SKIN_TEMP_ALERT_C,
                    p.unitPreferences.temperature
                )
                BaselineBandSpec(-bandHalf, bandHalf, "Normal band $lowText to $highText")
            }
        )
    }

    private fun vo2MaxDescriptor(): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = QuickStatMetricIds.VO2_MAX,
        title = "VO2max Aerobic Capacity",
        shortLabel = "VO2max",
        unitLabel = "mL/kg/min",
        category = HealthCategory.Load,
        tierBadge = MetricTierBadge.TIER_1_RAW,
        domainNotes = "Estimated maximal aerobic oxygen uptake in mL/kg/min tracked across multi-week training blocks.",
        extractDay = { day, _ ->
            val vo2 = day.vitals?.vo2MaxMlKgMin ?: return@ResolvedMetricDescriptor null
            val formatted = "${DashboardFormatting.formatOneDecimal(vo2)} mL/kg/min"
            ExtractedDailyMetricPoint(
                numericValue = vo2.toFloat(),
                formattedValue = formatted,
                unitLabel = "mL/kg/min",
                status = HealthStatus.Optimal,
                statusLabel = HealthStatus.Optimal.defaultLabel,
                detailNote = "Aerobic fitness estimate",
                sourceBadge = provenanceBadge(day.vitals?.provenance)
            )
        },
        formatNumericMean = { mean, _ -> "${DashboardFormatting.formatOneDecimal(mean.toDouble())} mL/kg/min" },
        buildBaselineBand = { _, values, _ ->
            buildRollingMeanBand(
                values = values,
                minHalfSpread = 0.4f,
                unitSuffix = " mL/kg/min",
                formatter = { DashboardFormatting.formatOneDecimal(it.toDouble()) }
            )
        }
    )
}
