package io.github.jameslac.healthiswealth.screens

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.DistanceUnit
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.profile.TemperatureUnit
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedPillar
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Resolves real [DailyHealthSnapshot] metrics, vendor signals, and [ActivityRecord] workouts into
 * summary models for `Trends`, `More`, `MetricDetail`, and `WorkoutDetail` ahead of Step 5 (`#26`)
 * interactive Canvas charts.
 */
internal object LiveRepositoryDrillDownResolver {
    private const val VENDOR_SHORT_LABEL_MAX = 8

    private val CANONICAL_IDS: List<String> = listOf(
        QuickStatMetricIds.DAILY_RECOVERY,
        QuickStatMetricIds.SLEEP_SCORE,
        QuickStatMetricIds.DAILY_LOAD,
        QuickStatMetricIds.OVERNIGHT_HRV,
        QuickStatMetricIds.RESTING_HR,
        QuickStatMetricIds.SLEEP_DURATION,
        QuickStatMetricIds.DAILY_STEPS,
        QuickStatMetricIds.ACTIVE_CALORIES,
        QuickStatMetricIds.RESPIRATION_RATE,
        QuickStatMetricIds.SPO2,
        QuickStatMetricIds.SKIN_TEMP_DELTA
    )

    fun buildCatalogMetrics(snapshot: DailyHealthSnapshot, profile: AthleteProfile): List<SyntheticMetricSample> {
        val canonicalSamples = CANONICAL_IDS.mapNotNull { id ->
            resolveMetricById(metricId = id, snapshot = snapshot, profile = profile, onlyIfPresent = true)
        }
        return canonicalSamples + snapshot.vendorMetrics.map(::mapVendorMetricSample)
    }

    fun resolveMetricById(
        metricId: String,
        snapshot: DailyHealthSnapshot,
        profile: AthleteProfile,
        onlyIfPresent: Boolean = false
    ): SyntheticMetricSample? = snapshot.vendorMetrics.firstOrNull { it.id == metricId }
        ?.let(::mapVendorMetricSample)
        ?: resolvePillarSample(metricId, snapshot)
        ?: BiometricDrillDownSamples.resolve(metricId, snapshot, profile, onlyIfPresent)
        ?: SYNTHETIC_DEMO_METRICS.firstOrNull { it.id == metricId }

    fun mapWorkoutSample(workout: ActivityRecord, profile: AthleteProfile): SyntheticWorkoutSample {
        val duration = DrillDownUnits.formatHm(workout.durationSeconds)
        val dist = workout.distanceMeters?.takeIf { it > 0.0 }?.let { DrillDownUnits.formatDist(it, profile) }
        val hr = workout.averageHrBpm?.let { "Avg HR $it bpm" }
        val kcal = workout.activeCaloriesKcal?.let { "${it.roundToInt()} kcal" }
        val summary = listOfNotNull(dist, hr, kcal).joinToString(" · ")
        val zoneNotes = if (workout.hrZoneDurations.isNotEmpty()) {
            workout.hrZoneDurations.joinToString(" · ") {
                "Z${it.zoneNumber}: ${DrillDownUnits.formatHm(it.durationSeconds)}"
            }
        } else {
            "No heart-rate zone breakdown attached."
        }
        return SyntheticWorkoutSample(
            id = workout.id,
            title = workout.title,
            duration = duration,
            status = HealthStatus.Optimal,
            statusLabel = workout.workoutType.displayName,
            deltaText = summary,
            subtitle = "${workout.localDate} · ${workout.provenance.originAppOrDevice ?: workout.provenance.sourceId}",
            detailNotes = "HR Zones: $zoneNotes"
        )
    }

    private fun resolvePillarSample(metricId: String, snapshot: DailyHealthSnapshot): SyntheticMetricSample? =
        when (metricId) {
            QuickStatMetricIds.DAILY_RECOVERY ->
                buildPillar(
                    metricId,
                    "Recovery",
                    "Daily Recovery",
                    HealthCategory.Recovery,
                    snapshot.synthesized.recovery
                )
            QuickStatMetricIds.SLEEP_SCORE ->
                buildPillar(metricId, "Sleep", "Sleep Pillar", HealthCategory.Sleep, snapshot.synthesized.sleep)
            QuickStatMetricIds.DAILY_LOAD ->
                buildPillar(metricId, "Load", "Day Load", HealthCategory.Load, snapshot.synthesized.load)
            else -> null
        }

    private fun buildPillar(
        id: String,
        shortLabel: String,
        title: String,
        category: HealthCategory,
        pillar: SynthesizedPillar
    ): SyntheticMetricSample = SyntheticMetricSample(
        id = id,
        shortLabel = shortLabel,
        title = title,
        value = pillar.score?.toString() ?: "—",
        unit = "/ 100",
        category = category,
        status = bandToStatus(pillar.band),
        deltaText = pillar.contributors.joinToString(" · ") { "${it.label} ${it.formattedDelta}" }
            .ifBlank { pillar.headline },
        subtitle = "App-synthesized Tier 2 pillar",
        detailNotes = pillar.headline
    )

    private fun mapVendorMetricSample(metric: VendorMetric): SyntheticMetricSample {
        val valStr = DrillDownUnits.oneDecimal(metric.scalarValue).removeSuffix(".0")
        return SyntheticMetricSample(
            id = metric.id,
            shortLabel = metric.vendorDisplayName.take(VENDOR_SHORT_LABEL_MAX),
            title = metric.vendorDisplayName,
            value = valStr,
            unit = metric.unit,
            category = HealthCategory.Recovery,
            status = HealthStatus.Optimal,
            statusLabel = metric.statusLabel,
            deltaText = metric.statusLabel ?: "Unmodified Tier 2 vendor signal",
            subtitle = "${metric.provenance.originAppOrDevice ?: metric.provenance.sourceId} · ${metric.date}",
            detailNotes = "Preserved unmodified alongside app-synthesized pillars (scale " +
                "${metric.minScale ?: "—"}..${metric.maxScale ?: "—"}, " +
                "${metric.intradaySeries.size} intraday samples)."
        )
    }

    private fun bandToStatus(band: PillarBand): HealthStatus = when (band) {
        PillarBand.OPTIMAL -> HealthStatus.Optimal
        PillarBand.STEADY -> HealthStatus.Moderate
        PillarBand.ATTENTION -> HealthStatus.Attention
        PillarBand.INSUFFICIENT_DATA -> HealthStatus.Neutral
    }
}

private object BiometricDrillDownSamples {
    private const val SKIN_TEMP_ALERT_C = 0.25

    fun resolve(
        metricId: String,
        snapshot: DailyHealthSnapshot,
        profile: AthleteProfile,
        onlyIfPresent: Boolean
    ): SyntheticMetricSample? = when (metricId) {
        QuickStatMetricIds.OVERNIGHT_HRV -> hrv(metricId, snapshot, onlyIfPresent)
        QuickStatMetricIds.RESTING_HR -> rhr(metricId, snapshot, onlyIfPresent)
        QuickStatMetricIds.SLEEP_DURATION -> sleep(metricId, snapshot, onlyIfPresent)
        QuickStatMetricIds.DAILY_STEPS -> steps(metricId, snapshot, profile, onlyIfPresent)
        QuickStatMetricIds.ACTIVE_CALORIES -> calories(metricId, snapshot, onlyIfPresent)
        QuickStatMetricIds.RESPIRATION_RATE -> respiration(metricId, snapshot, onlyIfPresent)
        QuickStatMetricIds.SPO2 -> spo2(metricId, snapshot, onlyIfPresent)
        QuickStatMetricIds.SKIN_TEMP_DELTA -> skinTemp(metricId, snapshot, profile, onlyIfPresent)
        else -> null
    }

    private fun hrv(id: String, s: DailyHealthSnapshot, req: Boolean): SyntheticMetricSample? {
        val hrv =
            s.hrv ?: return if (req) null else unavailable(id, "HRV", "Overnight HRV (RMSSD)", HealthCategory.Vitals)
        val base = hrv.sevenDayBaselineMillis ?: s.synthesized.rollingContext.hrv7dMeanMillis
        return SyntheticMetricSample(
            id = id,
            shortLabel = "HRV",
            title = "Overnight HRV (RMSSD)",
            value = hrv.overnightRmssdMillis.roundToInt().toString(),
            unit = "ms",
            category = HealthCategory.Vitals,
            status = HealthStatus.Optimal,
            deltaText = base?.let { "7-day rolling baseline ${it.roundToInt()} ms" } ?: "Tier 1 raw RMSSD",
            subtitle = hrv.provenance.originAppOrDevice ?: "Wake-date attributed",
            detailNotes = "Tier 1 overnight RMSSD summary attributed to wake date (${s.date})."
        )
    }

    private fun rhr(id: String, s: DailyHealthSnapshot, req: Boolean): SyntheticMetricSample? {
        val rhr = s.heartRate?.restingHrBpm
            ?: return if (req) null else unavailable(id, "RHR", "Resting Heart Rate", HealthCategory.Vitals)
        val base = s.synthesized.rollingContext.rhr7dMeanBpm
        return SyntheticMetricSample(
            id = id,
            shortLabel = "RHR",
            title = "Resting Heart Rate",
            value = rhr.toString(),
            unit = "bpm",
            category = HealthCategory.Vitals,
            status = HealthStatus.Optimal,
            deltaText = base?.let { "7-day rolling baseline ${it.roundToInt()} bpm" } ?: "Morning RHR",
            subtitle = s.heartRate?.provenance?.originAppOrDevice ?: "Tier 1 Heart Rate",
            detailNotes = "Tier 1 daily resting heart rate paired with intraday HR range."
        )
    }

    private fun sleep(id: String, s: DailyHealthSnapshot, req: Boolean): SyntheticMetricSample? {
        val sleep = s.primarySleep
            ?: return if (req) null else unavailable(id, "Sleep", "Sleep Duration", HealthCategory.Sleep)
        val st = sleep.stageBreakdown
        val stageText = if (st.hasStageData) {
            "Deep ${DrillDownUnits.formatHm(st.deepSeconds)} · REM ${DrillDownUnits.formatHm(st.remSeconds)}"
        } else {
            "Wake-date attributed sleep session"
        }
        return SyntheticMetricSample(
            id = id,
            shortLabel = "Sleep",
            title = "Sleep Duration",
            value = DrillDownUnits.formatHm(sleep.totalSleepSeconds),
            category = HealthCategory.Sleep,
            status = HealthStatus.Optimal,
            deltaText = "${sleep.efficiencyPercent.roundToInt()}% sleep efficiency",
            subtitle = stageText,
            detailNotes = "Attributed to local wake date (${s.date}) across DST and travel."
        )
    }

    private fun steps(id: String, s: DailyHealthSnapshot, p: AthleteProfile, req: Boolean): SyntheticMetricSample? {
        val steps = s.vitals?.steps
            ?: return if (req) null else unavailable(id, "Steps", "Daily Steps & Movement", HealthCategory.Load)
        return SyntheticMetricSample(
            id = id,
            shortLabel = "Steps",
            title = "Daily Steps & Movement",
            value = steps.toString(),
            unit = "steps",
            category = HealthCategory.Load,
            status = HealthStatus.Optimal,
            deltaText = s.vitals?.distanceMeters?.let { DrillDownUnits.formatDist(it, p) } ?: "Daily movement",
            subtitle = s.vitals?.provenance?.originAppOrDevice ?: "Tier 1 DailyVitals",
            detailNotes = "Deduplicated daily step count and total distance."
        )
    }

    private fun calories(id: String, s: DailyHealthSnapshot, req: Boolean): SyntheticMetricSample? {
        val kcal = s.vitals?.activeCaloriesKcal
            ?: return if (req) null else unavailable(id, "Energy", "Active Energy", HealthCategory.Load)
        return SyntheticMetricSample(
            id = id,
            shortLabel = "Energy",
            title = "Active Energy",
            value = kcal.roundToInt().toString(),
            unit = "kcal",
            category = HealthCategory.Load,
            status = HealthStatus.Optimal,
            deltaText = "${s.workouts.size} workout(s) contributing today",
            subtitle = s.vitals?.provenance?.originAppOrDevice ?: "Tier 1 DailyVitals",
            detailNotes = "Combined workout and active movement energy expenditure."
        )
    }

    private fun respiration(id: String, s: DailyHealthSnapshot, req: Boolean): SyntheticMetricSample? {
        val resp = s.vitals?.respirationBrpm
            ?: return if (req) null else unavailable(id, "Resp", "Respiration Rate", HealthCategory.Vitals)
        return SyntheticMetricSample(
            id = id,
            shortLabel = "Resp",
            title = "Respiration Rate",
            value = DrillDownUnits.oneDecimal(resp),
            unit = "brpm",
            category = HealthCategory.Vitals,
            status = HealthStatus.Optimal,
            deltaText = "Overnight & resting breaths per minute",
            subtitle = s.vitals?.provenance?.originAppOrDevice ?: "Tier 1 DailyVitals",
            detailNotes = "Tier 1 respiration rate captured during sleep and rest."
        )
    }

    private fun spo2(id: String, s: DailyHealthSnapshot, req: Boolean): SyntheticMetricSample? {
        val spo2 = s.vitals?.spo2Percent
            ?: return if (req) null else unavailable(id, "SpO2", "Blood Oxygen (SpO2)", HealthCategory.Vitals)
        return SyntheticMetricSample(
            id = id,
            shortLabel = "SpO2",
            title = "Blood Oxygen (SpO2)",
            value = spo2.roundToInt().toString(),
            unit = "%",
            category = HealthCategory.Vitals,
            status = HealthStatus.Optimal,
            deltaText = "Overnight pulse oximetry average",
            subtitle = s.vitals?.provenance?.originAppOrDevice ?: "Tier 1 DailyVitals",
            detailNotes = "Tier 1 blood oxygen saturation percentage."
        )
    }

    private fun skinTemp(id: String, s: DailyHealthSnapshot, p: AthleteProfile, req: Boolean): SyntheticMetricSample? {
        val temp = s.vitals?.skinTemperatureDeltaCelsius
            ?: return if (req) null else unavailable(id, "Temp", "Skin Temperature Delta", HealthCategory.Vitals)
        return SyntheticMetricSample(
            id = id,
            shortLabel = "Temp",
            title = "Skin Temperature Delta",
            value = DrillDownUnits.formatTemp(temp, p),
            category = HealthCategory.Vitals,
            status = if (abs(temp) < SKIN_TEMP_ALERT_C) HealthStatus.Optimal else HealthStatus.Attention,
            deltaText = "Deviation from personal overnight baseline",
            subtitle = s.vitals?.provenance?.originAppOrDevice ?: "Tier 1 DailyVitals",
            detailNotes = "Omitted automatically when a connected wearable lacks a skin-temp sensor."
        )
    }

    private fun unavailable(id: String, short: String, title: String, cat: HealthCategory): SyntheticMetricSample =
        SyntheticMetricSample(
            id = id,
            shortLabel = short,
            title = title,
            value = "—",
            category = cat,
            status = HealthStatus.Neutral,
            deltaText = "No record in active feed",
            subtitle = "Tier 1 Biometrics",
            detailNotes = "Factor not provided by the active data source for this date."
        )
}

private object DrillDownUnits {
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val METERS_PER_KM = 1_000.0
    private const val METERS_PER_MI = 1_609.344
    private const val FAHRENHEIT_DELTA_FACTOR = 1.8
    private const val TENTHS_FACTOR = 10.0
    private const val TENTHS_DIVISOR = 10

    fun formatHm(seconds: Long): String {
        val mins = (seconds.coerceAtLeast(0L) + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE
        val h = mins / MINUTES_PER_HOUR
        val m = mins % MINUTES_PER_HOUR
        return if (h > 0L) "${h}h ${m}m" else "${m}m"
    }

    fun formatDist(meters: Double, profile: AthleteProfile): String =
        if (profile.unitPreferences.distance == DistanceUnit.MILES) {
            "${oneDecimal(meters / METERS_PER_MI)} mi"
        } else {
            "${oneDecimal(meters / METERS_PER_KM)} km"
        }

    fun formatTemp(deltaC: Double, profile: AthleteProfile): String {
        val value = if (profile.unitPreferences.temperature == TemperatureUnit.FAHRENHEIT) {
            deltaC * FAHRENHEIT_DELTA_FACTOR
        } else {
            deltaC
        }
        val unit = if (profile.unitPreferences.temperature == TemperatureUnit.FAHRENHEIT) "°F" else "°C"
        val sign = if (value >= 0.0) "+" else ""
        return "$sign${oneDecimal(value)}$unit"
    }

    fun oneDecimal(v: Double): String {
        val tenths = (v * TENTHS_FACTOR).roundToInt()
        val sign = if (tenths < 0) "-" else ""
        val absT = abs(tenths)
        return "$sign${absT / TENTHS_DIVISOR}.${absT % TENTHS_DIVISOR}"
    }
}
