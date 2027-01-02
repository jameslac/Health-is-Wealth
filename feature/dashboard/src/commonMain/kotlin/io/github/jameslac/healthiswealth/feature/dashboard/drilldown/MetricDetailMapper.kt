package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineBandSpec
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendPoint
import io.github.jameslac.healthiswealth.core.designsystem.component.buildLineTrendSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.core.domain.time.WakeDateAttribution
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardDateFormatting
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardFormatting
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate

/**
 * Pure domain-to-UI mapper building [MetricDetailUiState] across `7D`, `30D`, and `90D` windows.
 */
object MetricDetailMapper {

    internal data class MappingInput(
        val metricId: String,
        val anchorDate: LocalDate,
        val latestDate: LocalDate,
        val window: TrendWindow,
        val windowSnapshots: List<DailyHealthSnapshot>,
        val priorSnapshots: List<DailyHealthSnapshot>,
        val profile: AthleteProfile
    )

    internal fun map(input: MappingInput): MetricDetailUiState {
        val orderedSnapshots = input.windowSnapshots.sortedBy { it.date }
        val descriptor = MetricDescriptorResolver.resolve(
            metricId = input.metricId,
            snapshots = orderedSnapshots + input.priorSnapshots,
            profile = input.profile
        )
        return if (descriptor == null) {
            MetricDetailUiState(
                selectedWindow = input.window,
                body = MetricDetailBodyState.NotFound(
                    metricId = input.metricId,
                    message = "No biometric, synthesized pillar, or active vendor signal matches '${input.metricId}' " +
                        "in the connected data feed."
                )
            )
        } else {
            MetricDetailUiState(
                selectedWindow = input.window,
                body = buildReadyBody(input, descriptor, orderedSnapshots)
            )
        }
    }

    private data class TrendSummaryStats(
        val calloutText: String,
        val accessibilitySummary: String,
        val comparisonCells: List<MetricStatCellUiModel>
    )

    private fun buildReadyBody(
        input: MappingInput,
        descriptor: ResolvedMetricDescriptor,
        orderedSnapshots: List<DailyHealthSnapshot>
    ): MetricDetailBodyState.Ready {
        val snapshotsByDate = orderedSnapshots.associateBy { it.date }
        val calendarDates = WakeDateAttribution.trailingCalendarDates(input.anchorDate, input.window.dayCount)
        val extractedByDate = extractPointsForDates(calendarDates, snapshotsByDate, descriptor, input.profile)
        val validValues = extractedByDate.values.map { it.numericValue }
        val baselineBand = descriptor.buildBaselineBand(orderedSnapshots, validValues, input.profile)
        val trendPoints = calendarDates.map { buildTrendPoint(it, input.anchorDate, extractedByDate[it]) }
        val anchorSnapshot = snapshotsByDate[input.anchorDate]
        val anchorExtracted = extractedByDate[input.anchorDate] ?: extractedByDate.entries.lastOrNull()?.value
        val anchorDateLabel = DashboardDateFormatting.formatFullDayHeader(input.anchorDate)
        val (headVal, headUnit) = splitHeadlineValue(anchorExtracted, descriptor.unitLabel)
        val stats = buildTrendSummaryStats(
            descriptor = descriptor,
            input = input,
            anchorExtracted = anchorExtracted,
            validValues = validValues,
            totalDays = calendarDates.size,
            trendPoints = trendPoints,
            baselineBand = baselineBand
        )
        return MetricDetailBodyState.Ready(
            metricId = input.metricId,
            title = descriptor.title,
            category = descriptor.category,
            tierBadge = descriptor.tierBadge,
            anchorDate = input.anchorDate,
            anchorDateLabel = anchorDateLabel,
            isHistoricalAnchor = input.anchorDate < input.latestDate,
            headlineValue = headVal,
            headlineUnit = headUnit,
            headlineStatus = anchorExtracted?.status ?: HealthStatus.Neutral,
            headlineStatusLabel = anchorExtracted?.statusLabel ?: "No record",
            headlineDeltaText = anchorExtracted?.detailNote ?: "No reading recorded on $anchorDateLabel",
            sourceSummary = "${descriptor.tierBadge.shortTag} · ${anchorExtracted?.sourceBadge ?: "Local DB"}",
            trendPoints = trendPoints,
            baselineBand = baselineBand,
            trendCalloutText = stats.calloutText,
            trendAccessibilitySummary = stats.accessibilitySummary,
            comparisonCells = stats.comparisonCells,
            companionChart = anchorSnapshot?.let {
                MetricCompanionChartMapper.buildForAnchorSnapshot(
                    canonicalId = descriptor.canonicalRouteId,
                    anchorSnapshot = it,
                    anchorDateLabel = anchorDateLabel,
                    matchedVendorMetric = anchorExtracted?.matchedVendorMetric
                )
            },
            domainNotes = descriptor.domainNotes,
            contributorItems = anchorSnapshot?.let {
                buildPillarContributors(descriptor.canonicalRouteId, it)
            }.orEmpty(),
            dailyBreakdown = buildBreakdownRows(calendarDates, input.anchorDate, snapshotsByDate, extractedByDate)
        )
    }

    @Suppress("LongParameterList")
    private fun buildTrendSummaryStats(
        descriptor: ResolvedMetricDescriptor,
        input: MappingInput,
        anchorExtracted: ExtractedDailyMetricPoint?,
        validValues: List<Float>,
        totalDays: Int,
        trendPoints: List<LineTrendPoint>,
        baselineBand: BaselineBandSpec?
    ): TrendSummaryStats {
        val meanPart = validValues.takeIf { it.isNotEmpty() }
            ?.let { descriptor.formatNumericMean(it.average().toFloat(), input.profile) } ?: "No data"
        val trendCallout = "${input.window.label} avg: $meanPart (${validValues.size}/${totalDays}d)"
        val speech = buildLineTrendSpeechSummary(
            metricTitle = descriptor.title,
            windowLabel = input.window.label,
            points = trendPoints,
            baselineBand = baselineBand,
            summaryHeadline = trendCallout
        )
        val cells = buildComparisonCells(
            descriptor = descriptor,
            input = input,
            anchorExtracted = anchorExtracted,
            validValues = validValues,
            totalDays = totalDays,
            baselineBandLabel = baselineBand?.label
        )
        return TrendSummaryStats(
            calloutText = trendCallout,
            accessibilitySummary = speech,
            comparisonCells = cells
        )
    }

    private fun extractPointsForDates(
        calendarDates: List<LocalDate>,
        snapshotsByDate: Map<LocalDate, DailyHealthSnapshot>,
        descriptor: ResolvedMetricDescriptor,
        profile: AthleteProfile
    ): Map<LocalDate, ExtractedDailyMetricPoint> {
        val extracted = LinkedHashMap<LocalDate, ExtractedDailyMetricPoint>(calendarDates.size)
        for (date in calendarDates) {
            val day = snapshotsByDate[date] ?: continue
            descriptor.extractDay(day, profile)?.let { extracted[date] = it }
        }
        return extracted
    }

    private fun buildTrendPoint(
        date: LocalDate,
        anchorDate: LocalDate,
        extracted: ExtractedDailyMetricPoint?
    ): LineTrendPoint {
        val shortDate = DashboardDateFormatting.formatFullDayHeader(date).substringAfter(", ")
        return if (extracted != null) {
            LineTrendPoint(
                xLabel = shortDate,
                value = extracted.numericValue,
                formattedValue = extracted.formattedValue,
                status = extracted.status,
                detailNote = extracted.detailNote,
                isHighlightedAnchor = date == anchorDate
            )
        } else {
            LineTrendPoint(
                xLabel = shortDate,
                value = null,
                formattedValue = "No record",
                status = HealthStatus.Neutral,
                detailNote = "Unrecorded day",
                isHighlightedAnchor = date == anchorDate
            )
        }
    }

    @Suppress("LongParameterList")
    private fun buildComparisonCells(
        descriptor: ResolvedMetricDescriptor,
        input: MappingInput,
        anchorExtracted: ExtractedDailyMetricPoint?,
        validValues: List<Float>,
        totalDays: Int,
        baselineBandLabel: String?
    ): List<MetricStatCellUiModel> {
        val windowMean = validValues.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val windowMeanText = windowMean?.let { descriptor.formatNumericMean(it, input.profile) } ?: "—"
        val priorValues = input.priorSnapshots.mapNotNull {
            descriptor.extractDay(it, input.profile)?.numericValue
        }
        val priorMean = priorValues.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val deltaCell = computePeriodDeltaCell(descriptor, windowMean, priorMean, priorValues.size)

        val bandShort = baselineBandLabel
            ?.removePrefix("Personal band ")
            ?.removePrefix("Rolling band ")
            ?.removePrefix("Normal range ")
            ?.removePrefix("Normal band ")
            ?.removePrefix("Optimal zone ")
            ?.removePrefix("Sleep need target ")
            ?: "Calibrating"

        return listOf(
            MetricStatCellUiModel(
                label = "Anchor (${DashboardDateFormatting.formatRelativeDayLabel(
                    input.anchorDate,
                    input.latestDate
                )})",
                value = anchorExtracted?.formattedValue ?: "—",
                supportingText = anchorExtracted?.statusLabel ?: "No record"
            ),
            MetricStatCellUiModel(
                label = "${input.window.label} Window Mean",
                value = windowMeanText,
                supportingText = "${validValues.size} of $totalDays days recorded"
            ),
            MetricStatCellUiModel(
                label = "Baseline Band",
                value = bandShort,
                supportingText = descriptor.tierBadge.shortTag
            ),
            deltaCell
        )
    }

    private fun computePeriodDeltaCell(
        descriptor: ResolvedMetricDescriptor,
        windowMean: Float?,
        priorMean: Float?,
        priorCount: Int
    ): MetricStatCellUiModel {
        if (windowMean == null || priorMean == null) {
            return MetricStatCellUiModel(
                label = "vs. Prior Period",
                value = "Baseline only",
                supportingText = "No prior window history yet"
            )
        }
        val rawDiff = windowMean - priorMean
        val formattedDiff = when (descriptor.canonicalRouteId) {
            QuickStatMetricIds.SLEEP_DURATION ->
                DashboardFormatting.formatSignedDurationHm((rawDiff * 3_600f).toLong())
            QuickStatMetricIds.DAILY_STEPS ->
                "${if (rawDiff >= 0f) "+" else ""}${DashboardFormatting.formatNumberWithCommas(rawDiff.roundToInt())}"
            QuickStatMetricIds.VO2_MAX,
            QuickStatMetricIds.RESPIRATION_RATE,
            QuickStatMetricIds.SKIN_TEMP_DELTA ->
                "${DashboardFormatting.formatSignedOneDecimal(rawDiff.toDouble())}${descriptor.unitLabel?.let {
                    " $it"
                }.orEmpty()}"
            else -> {
                val unit = descriptor.unitLabel.orEmpty()
                if (unit.isBlank() || unit == "/ 100") {
                    "${if (rawDiff.roundToInt() >= 0) "+" else ""}${rawDiff.roundToInt()} pts"
                } else {
                    DashboardFormatting.formatSignedInt(rawDiff.roundToInt(), unit)
                }
            }
        }
        return MetricStatCellUiModel(
            label = "vs. Prior Window",
            value = formattedDiff,
            supportingText = "Compared across $priorCount prior day(s)"
        )
    }

    private fun buildBreakdownRows(
        calendarDates: List<LocalDate>,
        anchorDate: LocalDate,
        snapshotsByDate: Map<LocalDate, DailyHealthSnapshot>,
        extractedByDate: Map<LocalDate, ExtractedDailyMetricPoint>
    ): List<DailyMetricBreakdownRowUiModel> = calendarDates
        .asReversed()
        .mapNotNull { date ->
            val point = extractedByDate[date] ?: return@mapNotNull null
            val overlapCount = snapshotsByDate[date]?.deduplicatedOverlapCount ?: 0
            val badge = if (overlapCount > 0) {
                "${point.sourceBadge} · Merged"
            } else {
                point.sourceBadge
            }
            DailyMetricBreakdownRowUiModel(
                dateIso = date.toString(),
                dateLabel = DashboardDateFormatting.formatFullDayHeader(date),
                formattedValue = point.formattedValue,
                deltaOrStatusText = point.detailNote,
                sourceBadge = badge,
                status = point.status,
                isAnchorDate = date == anchorDate
            )
        }

    private fun buildPillarContributors(
        canonicalId: String,
        snapshot: DailyHealthSnapshot
    ): List<MetricStatCellUiModel> {
        val pillar = when (canonicalId) {
            QuickStatMetricIds.DAILY_RECOVERY -> snapshot.synthesized.recovery
            QuickStatMetricIds.SLEEP_SCORE -> snapshot.synthesized.sleep
            QuickStatMetricIds.DAILY_LOAD -> snapshot.synthesized.load
            else -> return emptyList()
        }
        return pillar.contributors.map { contributor ->
            val weightPct = (contributor.weight * 100.0).roundToInt()
            MetricStatCellUiModel(
                label = "${contributor.label} ($weightPct%)",
                value = contributor.formattedDelta,
                supportingText = "Factor sub-score ${contributor.subScore} / 100"
            )
        }
    }

    private fun splitHeadlineValue(extracted: ExtractedDailyMetricPoint?, defaultUnit: String?): Pair<String, String?> {
        if (extracted == null) return "—" to defaultUnit
        val unit = extracted.unitLabel
        return if (!unit.isNullOrBlank() && extracted.formattedValue.endsWith(" $unit")) {
            extracted.formattedValue.removeSuffix(" $unit") to unit
        } else {
            extracted.formattedValue to null
        }
    }
}
