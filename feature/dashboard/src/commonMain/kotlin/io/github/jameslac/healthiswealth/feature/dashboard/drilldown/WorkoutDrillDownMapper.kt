package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurvePoint
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayReferenceLine
import io.github.jameslac.healthiswealth.core.designsystem.component.buildIntradayCurveSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.WorkoutType
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.DistanceUnit
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourceKind
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardDateFormatting
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardFormatting
import io.github.jameslac.healthiswealth.feature.dashboard.TodayVitalsMapper
import io.github.jameslac.healthiswealth.feature.dashboard.WorkoutRowUiModel
import kotlin.math.roundToInt

enum class WorkoutStreamKind(val label: String) {
    HEART_RATE("Heart Rate"),
    POWER("Power"),
    CADENCE("Cadence"),
    ELEVATION("Elevation")
}

enum class WorkoutSportFilter(val label: String) {
    ALL("All"),
    RUNNING("Run"),
    CYCLING("Ride"),
    STRENGTH("Strength"),
    OTHER("Other");

    fun matches(type: WorkoutType): Boolean = when (this) {
        ALL -> true
        RUNNING -> type == WorkoutType.RUNNING
        CYCLING -> type == WorkoutType.CYCLING
        STRENGTH -> type == WorkoutType.STRENGTH_TRAINING
        OTHER ->
            type != WorkoutType.RUNNING &&
                type != WorkoutType.CYCLING &&
                type != WorkoutType.STRENGTH_TRAINING
    }
}

@Immutable
data class WorkoutStreamChartUiModel(
    val kind: WorkoutStreamKind,
    val points: List<IntradayCurvePoint>,
    val referenceLines: List<IntradayReferenceLine>,
    val defaultCalloutText: String,
    val accessibilitySummary: String
)

@Immutable
data class WorkoutZoneBreakdownRowUiModel(
    val zoneNumber: Int,
    val zoneTitle: String,
    val bpmBoundsText: String,
    val durationText: String,
    val percentageText: String,
    val shareFraction: Float
)

@Immutable
sealed interface WorkoutDetailUiState {
    data object Loading : WorkoutDetailUiState

    @Immutable
    data class NotFound(val workoutId: String, val message: String) : WorkoutDetailUiState

    @Immutable
    data class Ready(
        val workoutId: String,
        val sportTag: String,
        val sportDisplayName: String,
        val title: String,
        val dateAndWindowText: String,
        val durationText: String,
        val summaryStats: List<MetricStatCellUiModel>,
        val streams: List<WorkoutStreamChartUiModel>,
        val zoneRows: List<WorkoutZoneBreakdownRowUiModel>,
        val provenanceItems: List<MetricStatCellUiModel>
    ) : WorkoutDetailUiState
}

@Immutable
data class WorkoutLogUiState(
    val isLoading: Boolean = true,
    val selectedFilter: WorkoutSportFilter = WorkoutSportFilter.ALL,
    val availableFilters: List<WorkoutSportFilter> = listOf(WorkoutSportFilter.ALL),
    val summarySubtitle: String = "",
    val workouts: List<WorkoutRowUiModel> = emptyList()
)

@Immutable
data class VitalsCatalogCardUiModel(
    val metricId: String,
    val title: String,
    val value: String,
    val unit: String?,
    val category: HealthCategory,
    val status: HealthStatus,
    val statusLabel: String,
    val deltaText: String,
    val subtitle: String
)

@Immutable
data class VitalsCatalogUiState(val isLoading: Boolean = true, val items: List<VitalsCatalogCardUiModel> = emptyList())

/**
 * Pure domain-to-UI mapper for `Workout Log`, `Workout Detail`, and `All Vitals & Baselines`.
 */
object WorkoutDrillDownMapper {
    private const val FEET_PER_METER = 3.28084
    private const val METERS_PER_KM = 1_000.0
    private const val METERS_PER_MILE = 1_609.344
    private const val SECONDS_PER_HOUR = 3_600.0
    private const val SECONDS_PER_MINUTE = 60L
    private const val TIME_PAD_TWO = 2
    private const val HUNDRED_PCT = 100f
    private const val MIN_STREAM_POINTS = 2

    fun mapWorkoutLog(
        allWorkoutsDesc: List<ActivityRecord>,
        selectedFilter: WorkoutSportFilter,
        profile: AthleteProfile
    ): WorkoutLogUiState {
        val activeFilters = buildList {
            add(WorkoutSportFilter.ALL)
            for (candidate in WorkoutSportFilter.entries.drop(1)) {
                if (allWorkoutsDesc.any { candidate.matches(it.workoutType) }) {
                    add(candidate)
                }
            }
        }
        val effectiveFilter = selectedFilter.takeIf { it in activeFilters } ?: WorkoutSportFilter.ALL
        val filtered = allWorkoutsDesc.filter { effectiveFilter.matches(it.workoutType) }
        val totalDuration = DashboardFormatting.formatDurationHm(filtered.sumOf { it.durationSeconds })
        val totalMeters = filtered.mapNotNull { it.distanceMeters }.sum()
        val totalKcal = filtered.mapNotNull { it.activeCaloriesKcal }.sum().roundToInt()
        val summaryParts = buildList {
            add("${filtered.size} session(s)")
            if (filtered.isNotEmpty()) add(totalDuration)
            if (totalMeters > 0.0) {
                add(DashboardFormatting.formatDistance(totalMeters, profile.unitPreferences.distance))
            }
            if (totalKcal > 0) {
                add("${DashboardFormatting.formatNumberWithCommas(totalKcal)} kcal")
            }
        }
        return WorkoutLogUiState(
            isLoading = false,
            selectedFilter = effectiveFilter,
            availableFilters = activeFilters,
            summarySubtitle = summaryParts.joinToString(" · "),
            workouts = TodayVitalsMapper.mapWorkouts(filtered, profile)
        )
    }

    fun mapWorkoutDetail(workout: ActivityRecord?, workoutId: String, profile: AthleteProfile): WorkoutDetailUiState {
        if (workout == null) {
            return WorkoutDetailUiState.NotFound(
                workoutId = workoutId,
                message = "No recorded workout session matches ID '$workoutId' in the active data feed."
            )
        }
        val tz = workout.provenance.timeZone
        val startClock = DashboardDateFormatting.formatSyncClockTime(workout.startTime, tz)
        val endClock = DashboardDateFormatting.formatSyncClockTime(workout.endTime, tz)
        val dateText = DashboardDateFormatting.formatFullDayHeader(workout.localDate)
        val stats = buildWorkoutSummaryStats(workout, profile)
        val streams = WorkoutStreamMapper.buildAvailableStreams(workout, profile)
        val zoneRows = buildHeartRateZoneRows(workout, profile)
        val provItems = buildProvenanceRows(workout)

        return WorkoutDetailUiState.Ready(
            workoutId = workout.id,
            sportTag = DashboardDateFormatting.workoutShortTag(workout.workoutType),
            sportDisplayName = workout.workoutType.displayName,
            title = workout.title,
            dateAndWindowText = "$dateText · $startClock–$endClock (${tz.utcOffset})",
            durationText = DashboardFormatting.formatDurationHm(workout.durationSeconds),
            summaryStats = stats,
            streams = streams,
            zoneRows = zoneRows,
            provenanceItems = provItems
        )
    }

    fun mapVitalsCatalog(
        todaySnapshot: DailyHealthSnapshot,
        historySnapshots: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): VitalsCatalogUiState {
        val descriptors = MetricDescriptorResolver.buildActiveCatalogDescriptors(
            anchorSnapshot = todaySnapshot,
            historySnapshots = historySnapshots,
            profile = profile
        )
        val items = descriptors.mapNotNull { desc ->
            val pt = desc.extractDay(todaySnapshot, profile)
                ?: historySnapshots.asReversed().firstNotNullOfOrNull { desc.extractDay(it, profile) }
                ?: return@mapNotNull null
            val unit = desc.unitLabel
            val cleanVal = if (!unit.isNullOrBlank() && pt.formattedValue.endsWith(" $unit")) {
                pt.formattedValue.removeSuffix(" $unit")
            } else {
                pt.formattedValue
            }
            val cleanUnit = if (!unit.isNullOrBlank() && pt.formattedValue.endsWith(" $unit")) unit else null
            VitalsCatalogCardUiModel(
                metricId = desc.canonicalRouteId,
                title = desc.title,
                value = cleanVal,
                unit = cleanUnit,
                category = desc.category,
                status = pt.status,
                statusLabel = pt.statusLabel,
                deltaText = pt.detailNote,
                subtitle = "${desc.tierBadge.shortTag} · ${pt.sourceBadge}"
            )
        }
        return VitalsCatalogUiState(isLoading = false, items = items)
    }

    private fun buildWorkoutSummaryStats(
        workout: ActivityRecord,
        profile: AthleteProfile
    ): List<MetricStatCellUiModel> = buildList {
        val unitPref = profile.unitPreferences.distance
        add(
            MetricStatCellUiModel(
                label = "Duration",
                value = DashboardFormatting.formatDurationHm(workout.durationSeconds),
                supportingText = workout.workoutType.displayName
            )
        )
        workout.distanceMeters?.takeIf { it > 0.0 }?.let { meters ->
            add(
                MetricStatCellUiModel(
                    label = "Distance",
                    value = DashboardFormatting.formatDistance(meters, unitPref),
                    supportingText = formatPaceOrSpeed(workout.workoutType, meters, workout.durationSeconds, unitPref)
                )
            )
        }
        if (workout.averageHrBpm != null || workout.maxHrBpm != null) {
            val avgPart = workout.averageHrBpm?.let { "$it bpm" } ?: "—"
            val maxPart = workout.maxHrBpm?.let { "Max $it bpm" }
            add(MetricStatCellUiModel(label = "Avg Heart Rate", value = avgPart, supportingText = maxPart))
        }
        workout.activeCaloriesKcal?.let { active ->
            val totalNote = workout.totalCaloriesKcal?.let { "Total ${it.roundToInt()} kcal" }
            add(
                MetricStatCellUiModel(
                    label = "Active Energy",
                    value = "${DashboardFormatting.formatNumberWithCommas(active.roundToInt())} kcal",
                    supportingText = totalNote
                )
            )
        }
        workout.averagePowerWatts?.let { watts ->
            add(MetricStatCellUiModel("Avg Power", "$watts W", "Sensor stream"))
        }
        workout.averageCadenceRpm?.let { cad ->
            val cadUnit = if (workout.workoutType == WorkoutType.RUNNING) "spm" else "rpm"
            add(MetricStatCellUiModel("Avg Cadence", "$cad $cadUnit", workout.workoutType.displayName))
        }
        workout.elevationGainMeters?.let { elevM ->
            val elevText = if (unitPref == DistanceUnit.MILES) {
                "${(elevM * FEET_PER_METER).roundToInt()} ft"
            } else {
                "${elevM.roundToInt()} m"
            }
            add(MetricStatCellUiModel("Elevation Gain", elevText, "Total ascent"))
        }
    }

    private fun formatPaceOrSpeed(
        type: WorkoutType,
        meters: Double,
        durationSeconds: Long,
        unit: DistanceUnit
    ): String {
        if (durationSeconds <= 0L || meters <= 0.0) return ""
        return if (type == WorkoutType.CYCLING) {
            val distUnits = if (unit == DistanceUnit.MILES) meters / METERS_PER_MILE else meters / METERS_PER_KM
            val speed = distUnits / (durationSeconds.toDouble() / SECONDS_PER_HOUR)
            val suffix = if (unit == DistanceUnit.MILES) "mph" else "km/h"
            "Avg ${DashboardFormatting.formatOneDecimal(speed)} $suffix"
        } else {
            val distUnits = if (unit == DistanceUnit.MILES) meters / METERS_PER_MILE else meters / METERS_PER_KM
            val secPerUnit = (durationSeconds.toDouble() / distUnits.coerceAtLeast(0.01)).roundToInt().toLong()
            val mins = secPerUnit / SECONDS_PER_MINUTE
            val secs = (secPerUnit % SECONDS_PER_MINUTE).toString().padStart(TIME_PAD_TWO, '0')
            val suffix = if (unit == DistanceUnit.MILES) "/mi" else "/km"
            "Pace $mins:$secs $suffix"
        }
    }

    private fun buildHeartRateZoneRows(
        workout: ActivityRecord,
        profile: AthleteProfile
    ): List<WorkoutZoneBreakdownRowUiModel> {
        if (workout.hrZoneDurations.isEmpty()) return emptyList()
        val zoneConfig = profile.resolvedHeartRateZones()
        val totalSec = workout.hrZoneDurations.sumOf { it.durationSeconds }.coerceAtLeast(1L)
        return zoneConfig.zones.map { zone ->
            val sec = workout.hrZoneDurations.firstOrNull { it.zoneNumber == zone.zoneNumber }?.durationSeconds ?: 0L
            val fraction = sec.toFloat() / totalSec.toFloat()
            val pct = (fraction * HUNDRED_PCT).roundToInt()
            WorkoutZoneBreakdownRowUiModel(
                zoneNumber = zone.zoneNumber,
                zoneTitle = "Zone ${zone.zoneNumber} · ${zone.label}",
                bpmBoundsText = "${zone.minBpm}–${zone.maxBpm} bpm",
                durationText = DashboardFormatting.formatDurationHm(sec),
                percentageText = "$pct%",
                shareFraction = fraction
            )
        }
    }

    private fun buildProvenanceRows(workout: ActivityRecord): List<MetricStatCellUiModel> {
        val prov = workout.provenance
        val kindLabel = when (prov.sourceKind) {
            SourceKind.DIRECT_VENDOR -> "Direct Wearable Integration"
            SourceKind.OS_AGGREGATOR -> "OS Health Aggregator"
            SourceKind.SYNTHETIC_DEMO -> "Synthetic Demo Feed"
        }
        val tzText = listOfNotNull(prov.timeZone.utcOffset.toString(), prov.timeZone.ianaZoneId)
            .joinToString(" · ")
        return buildList {
            add(
                MetricStatCellUiModel(
                    label = "Origin Device / App",
                    value = prov.originAppOrDevice ?: prov.sourceId,
                    supportingText = kindLabel
                )
            )
            add(
                MetricStatCellUiModel(
                    label = "Captured Timezone",
                    value = tzText,
                    supportingText = "Source ID: ${prov.sourceId}"
                )
            )
            prov.externalRecordId?.let { extId ->
                add(
                    MetricStatCellUiModel(
                        label = "External Record ID",
                        value = extId,
                        supportingText = "Used for overlap deduplication"
                    )
                )
            }
        }
    }

    internal fun formatElapsedMmSs(elapsedSeconds: Long): String {
        val mins = elapsedSeconds.coerceAtLeast(0L) / SECONDS_PER_MINUTE
        val secs = (elapsedSeconds.coerceAtLeast(0L) % SECONDS_PER_MINUTE).toString().padStart(TIME_PAD_TWO, '0')
        return "$mins:$secs"
    }

    private object WorkoutStreamMapper {
        fun buildAvailableStreams(workout: ActivityRecord, profile: AthleteProfile): List<WorkoutStreamChartUiModel> {
            if (workout.samples.size < MIN_STREAM_POINTS) return emptyList()
            val totalSec = workout.durationSeconds.coerceAtLeast(
                workout.samples.maxOf { it.elapsedSeconds }.coerceAtLeast(1L)
            ).toFloat()
            return buildList {
                buildHrStream(workout, profile, totalSec)?.let(::add)
                buildPowerStream(workout, totalSec)?.let(::add)
                buildCadenceStream(workout, totalSec)?.let(::add)
                buildElevationStream(workout, profile, totalSec)?.let(::add)
            }
        }

        private fun buildHrStream(
            workout: ActivityRecord,
            profile: AthleteProfile,
            totalSec: Float
        ): WorkoutStreamChartUiModel? {
            val pts = workout.samples.mapNotNull { s ->
                val hr = s.heartRateBpm ?: return@mapNotNull null
                val zone = profile.resolvedHeartRateZones().zoneForBpm(hr)
                IntradayCurvePoint(
                    elapsedFraction = (s.elapsedSeconds.toFloat() / totalSec).coerceIn(0f, 1f),
                    timeLabel = formatElapsedMmSs(s.elapsedSeconds),
                    value = hr.toFloat(),
                    formattedValue = "$hr bpm",
                    footnote = if (zone > 0) "Zone $zone" else "Warm-up"
                )
            }
            if (pts.size < MIN_STREAM_POINTS) return null
            val z4Min = profile.resolvedHeartRateZones().zones.firstOrNull { it.zoneNumber == 4 }?.minBpm
            val refs = buildList {
                workout.averageHrBpm?.let {
                    add(IntradayReferenceLine(it.toFloat(), "Avg $it bpm", StrokePatternCue.Dashed))
                }
                z4Min?.let {
                    add(IntradayReferenceLine(it.toFloat(), "Z4 Threshold $it bpm", StrokePatternCue.Dotted))
                }
            }
            val avg = workout.averageHrBpm?.let { "Avg $it bpm" } ?: "${pts.size} samples"
            val max = workout.maxHrBpm?.let { "Max $it bpm" }
            return WorkoutStreamChartUiModel(
                kind = WorkoutStreamKind.HEART_RATE,
                points = pts,
                referenceLines = refs,
                defaultCalloutText = listOfNotNull(avg, max).joinToString(" · "),
                accessibilitySummary = buildIntradayCurveSpeechSummary("Workout Heart Rate", pts, refs)
            )
        }

        private fun buildPowerStream(workout: ActivityRecord, totalSec: Float): WorkoutStreamChartUiModel? {
            val pts = workout.samples.mapNotNull { s ->
                val w = s.powerWatts ?: return@mapNotNull null
                IntradayCurvePoint(
                    elapsedFraction = (s.elapsedSeconds.toFloat() / totalSec).coerceIn(0f, 1f),
                    timeLabel = formatElapsedMmSs(s.elapsedSeconds),
                    value = w.toFloat(),
                    formattedValue = "$w W",
                    footnote = "Mechanical output"
                )
            }
            if (pts.size < MIN_STREAM_POINTS) return null
            val refs = workout.averagePowerWatts?.let {
                listOf(IntradayReferenceLine(it.toFloat(), "Avg $it W", StrokePatternCue.Dashed))
            }.orEmpty()
            return WorkoutStreamChartUiModel(
                kind = WorkoutStreamKind.POWER,
                points = pts,
                referenceLines = refs,
                defaultCalloutText = workout.averagePowerWatts?.let { "Avg $it W" } ?: "Power stream",
                accessibilitySummary = buildIntradayCurveSpeechSummary("Workout Power", pts, refs)
            )
        }

        private fun buildCadenceStream(workout: ActivityRecord, totalSec: Float): WorkoutStreamChartUiModel? {
            val cadUnit = if (workout.workoutType == WorkoutType.RUNNING) "spm" else "rpm"
            val pts = workout.samples.mapNotNull { s ->
                val c = s.cadenceRpm ?: return@mapNotNull null
                IntradayCurvePoint(
                    elapsedFraction = (s.elapsedSeconds.toFloat() / totalSec).coerceIn(0f, 1f),
                    timeLabel = formatElapsedMmSs(s.elapsedSeconds),
                    value = c.toFloat(),
                    formattedValue = "$c $cadUnit",
                    footnote = "Cadence"
                )
            }
            if (pts.size < MIN_STREAM_POINTS) return null
            return WorkoutStreamChartUiModel(
                kind = WorkoutStreamKind.CADENCE,
                points = pts,
                referenceLines = emptyList(),
                defaultCalloutText = workout.averageCadenceRpm?.let { "Avg $it $cadUnit" } ?: "Cadence stream",
                accessibilitySummary = buildIntradayCurveSpeechSummary("Workout Cadence", pts)
            )
        }

        private fun buildElevationStream(
            workout: ActivityRecord,
            profile: AthleteProfile,
            totalSec: Float
        ): WorkoutStreamChartUiModel? {
            val useFeet = profile.unitPreferences.distance == DistanceUnit.MILES
            val unitSuffix = if (useFeet) "ft" else "m"
            val pts = workout.samples.mapNotNull { s ->
                val elevM = s.elevationMeters ?: return@mapNotNull null
                val converted = if (useFeet) (elevM * FEET_PER_METER).toFloat() else elevM.toFloat()
                IntradayCurvePoint(
                    elapsedFraction = (s.elapsedSeconds.toFloat() / totalSec).coerceIn(0f, 1f),
                    timeLabel = formatElapsedMmSs(s.elapsedSeconds),
                    value = converted,
                    formattedValue = "${converted.roundToInt()} $unitSuffix",
                    footnote = "Elevation profile"
                )
            }
            if (pts.size < MIN_STREAM_POINTS) return null
            return WorkoutStreamChartUiModel(
                kind = WorkoutStreamKind.ELEVATION,
                points = pts,
                referenceLines = emptyList(),
                defaultCalloutText = workout.elevationGainMeters?.let { gainM ->
                    val gain = if (useFeet) (gainM * FEET_PER_METER).roundToInt() else gainM.roundToInt()
                    "+$gain $unitSuffix elevation gain"
                } ?: "Elevation profile",
                accessibilitySummary = buildIntradayCurveSpeechSummary("Workout Elevation", pts)
            )
        }
    }
}
