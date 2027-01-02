package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurvePoint
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayReferenceLine
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageBlock
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTotalSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.buildIntradayCurveSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.buildSleepTimelineSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.foundation.SleepStageType
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepStageKind
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardDateFormatting
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardFormatting
import kotlin.math.roundToInt

/**
 * Maps anchor-day physiological streams into [MetricCompanionChartUiModel] (`SleepStageTimeline`
 * hypnograms and `IntradayCurveChart` curves) for `MetricDetail`.
 */
internal object MetricCompanionChartMapper {
    private const val MIN_CURVE_SAMPLES = 2

    fun buildForAnchorSnapshot(
        canonicalId: String,
        anchorSnapshot: DailyHealthSnapshot,
        anchorDateLabel: String,
        matchedVendorMetric: VendorMetric?
    ): MetricCompanionChartUiModel? = when {
        matchedVendorMetric != null && matchedVendorMetric.intradaySeries.size >= MIN_CURVE_SAMPLES ->
            mapVendorIntradayCurve(matchedVendorMetric, anchorDateLabel)
        canonicalId == QuickStatMetricIds.SLEEP_DURATION || canonicalId == QuickStatMetricIds.SLEEP_SCORE ->
            anchorSnapshot.primarySleep?.let { mapSleepHypnogram(it, anchorSnapshot.naps, anchorDateLabel) }
        canonicalId == QuickStatMetricIds.RESTING_HR ->
            anchorSnapshot.heartRate?.takeIf { it.samples.size >= MIN_CURVE_SAMPLES }
                ?.let { mapHeartRateCurve(it, anchorDateLabel) }
        canonicalId == QuickStatMetricIds.OVERNIGHT_HRV ->
            anchorSnapshot.hrv?.takeIf { it.nightlySamples.size >= MIN_CURVE_SAMPLES }
                ?.let { mapOvernightHrvCurve(it, anchorDateLabel) }
        else -> null
    }

    private fun mapSleepHypnogram(
        sleep: SleepSession,
        naps: List<SleepSession>,
        anchorDateLabel: String
    ): MetricCompanionChartUiModel.SleepHypnogram? {
        if (sleep.stages.isEmpty() && !sleep.stageBreakdown.hasStageData) return null
        val startClock = DashboardDateFormatting.formatSyncClockTime(sleep.startTime, sleep.startTimeZone)
        val wakeClock = DashboardDateFormatting.formatSyncClockTime(sleep.endTime, sleep.endTimeZone)
        val midInstant = sleep.startTime + (sleep.endTime - sleep.startTime) / 2
        val midClock = DashboardDateFormatting.formatSyncClockTime(midInstant, sleep.endTimeZone)
        val blocks = sleep.stages.map { interval ->
            val startOff = (interval.startTime - sleep.startTime).inWholeSeconds.coerceAtLeast(0L)
            val endOff = (interval.endTime - sleep.startTime).inWholeSeconds.coerceAtLeast(startOff)
            SleepStageBlock(
                stage = mapStageKind(interval.stage),
                startOffsetSeconds = startOff,
                endOffsetSeconds = endOff,
                startClockLabel = DashboardDateFormatting.formatSyncClockTime(interval.startTime, sleep.startTimeZone),
                endClockLabel = DashboardDateFormatting.formatSyncClockTime(interval.endTime, sleep.endTimeZone),
                formattedDuration = DashboardFormatting.formatDurationHm(interval.durationSeconds)
            )
        }
        val bd = sleep.stageBreakdown
        val totals = listOf(
            SleepStageTotalSummary(SleepStageType.Deep, DashboardFormatting.formatDurationHm(bd.deepSeconds)),
            SleepStageTotalSummary(SleepStageType.Rem, DashboardFormatting.formatDurationHm(bd.remSeconds)),
            SleepStageTotalSummary(SleepStageType.Light, DashboardFormatting.formatDurationHm(bd.lightSeconds)),
            SleepStageTotalSummary(SleepStageType.Awake, DashboardFormatting.formatDurationHm(bd.awakeSeconds))
        )
        val totalAsleep = DashboardFormatting.formatDurationHm(sleep.totalSleepSeconds)
        val napNote = naps.takeIf { it.isNotEmpty() }?.let { list ->
            val napDur = DashboardFormatting.formatDurationHm(list.sumOf { it.totalSleepSeconds })
            "+$napDur daytime nap recorded (${list.size} session)"
        }
        return MetricCompanionChartUiModel.SleepHypnogram(
            sectionTitle = "Overnight Sleep Hypnogram ($anchorDateLabel)",
            sectionSubtitle = "Tap or drag horizontally to inspect individual Awake, REM, Light & Deep cycles",
            blocks = blocks,
            sleepStartLabel = startClock,
            midSleepLabel = midClock,
            wakeTimeLabel = wakeClock,
            stageTotals = totals,
            defaultCalloutText = "$totalAsleep asleep · ${sleep.efficiencyPercent.roundToInt()}% efficiency",
            napCallout = napNote,
            accessibilitySummary = buildSleepTimelineSpeechSummary(
                sleepStartLabel = startClock,
                wakeTimeLabel = wakeClock,
                totalAsleepLabel = totalAsleep,
                stageTotals = totals,
                intervalCount = blocks.size
            )
        )
    }

    private fun mapVendorIntradayCurve(
        metric: VendorMetric,
        anchorDateLabel: String
    ): MetricCompanionChartUiModel.IntradayCurve {
        val series = metric.intradaySeries
        val firstTs = series.first().timestamp
        val totalSec = (series.last().timestamp - firstTs).inWholeSeconds.coerceAtLeast(1L).toFloat()
        val unitPart = metric.unit?.let { " $it" }.orEmpty()
        val points = series.mapIndexed { idx, sample ->
            val frac = ((sample.timestamp - firstTs).inWholeSeconds.toFloat() / totalSec).coerceIn(0f, 1f)
            val clock = if (idx == series.lastIndex && frac >= 0.99f) {
                "24:00"
            } else {
                DashboardDateFormatting.formatSyncClockTime(sample.timestamp, metric.provenance.timeZone)
            }
            val scalarText = MetricDescriptorResolver.formatVendorScalar(sample.value, metric.minScale)
            IntradayCurvePoint(
                elapsedFraction = frac,
                timeLabel = clock,
                value = sample.value.toFloat(),
                formattedValue = "$scalarText$unitPart",
                footnote = metric.vendorDisplayName
            )
        }
        val charged = metric.metadata["charged"]
        val drained = metric.metadata["drained"]
        val callout = if (charged != null && drained != null) {
            "Charged $charged · Drained $drained"
        } else {
            "${series.size} intraday samples"
        }
        return MetricCompanionChartUiModel.IntradayCurve(
            sectionTitle = "${metric.vendorDisplayName} 24h Curve ($anchorDateLabel)",
            sectionSubtitle = "Tap or drag horizontally to scrub intraday readings (▲ Peak · ▼ Low)",
            points = points,
            fixedScaleMin = metric.minScale?.toFloat(),
            fixedScaleMax = metric.maxScale?.toFloat(),
            referenceLines = emptyList(),
            defaultCalloutText = callout,
            accessibilitySummary = buildIntradayCurveSpeechSummary(metric.vendorDisplayName, points)
        )
    }

    private fun mapHeartRateCurve(
        hr: DailyHeartRateSummary,
        anchorDateLabel: String
    ): MetricCompanionChartUiModel.IntradayCurve {
        val samples = hr.samples
        val firstTs = samples.first().timestamp
        val totalSec = (samples.last().timestamp - firstTs).inWholeSeconds.coerceAtLeast(1L).toFloat()
        val points = samples.map { sample ->
            val frac = ((sample.timestamp - firstTs).inWholeSeconds.toFloat() / totalSec).coerceIn(0f, 1f)
            IntradayCurvePoint(
                elapsedFraction = frac,
                timeLabel = DashboardDateFormatting.formatSyncClockTime(sample.timestamp, hr.provenance.timeZone),
                value = sample.bpm.toFloat(),
                formattedValue = "${sample.bpm} bpm",
                footnote = hr.restingHrBpm?.let { "RHR $it bpm" }
            )
        }
        val refs = buildList {
            hr.restingHrBpm?.let { rhr ->
                add(IntradayReferenceLine(rhr.toFloat(), "Resting $rhr bpm", StrokePatternCue.Dashed))
            }
            hr.averageHrBpm?.let { avg ->
                add(IntradayReferenceLine(avg.toFloat(), "Avg $avg bpm", StrokePatternCue.Dotted))
            }
        }
        val rangeSummary = listOfNotNull(
            hr.minHrBpm?.let { "Min $it" },
            hr.averageHrBpm?.let { "Avg $it" },
            hr.maxHrBpm?.let { "Max $it bpm" }
        ).joinToString(" · ")
        return MetricCompanionChartUiModel.IntradayCurve(
            sectionTitle = "24-Hour Heart Rate Stream ($anchorDateLabel)",
            sectionSubtitle = "Continuous Tier 1 samples with resting and daily average thresholds",
            points = points,
            fixedScaleMin = null,
            fixedScaleMax = null,
            referenceLines = refs,
            defaultCalloutText = rangeSummary,
            accessibilitySummary = buildIntradayCurveSpeechSummary("Daily Heart Rate", points, refs)
        )
    }

    private fun mapOvernightHrvCurve(
        hrv: HrvSummary,
        anchorDateLabel: String
    ): MetricCompanionChartUiModel.IntradayCurve {
        val samples = hrv.nightlySamples
        val firstTs = samples.first().timestamp
        val totalSec = (samples.last().timestamp - firstTs).inWholeSeconds.coerceAtLeast(1L).toFloat()
        val points = samples.map { sample ->
            val frac = ((sample.timestamp - firstTs).inWholeSeconds.toFloat() / totalSec).coerceIn(0f, 1f)
            val ms = sample.rmssdMillis.roundToInt()
            IntradayCurvePoint(
                elapsedFraction = frac,
                timeLabel = DashboardDateFormatting.formatSyncClockTime(sample.timestamp, hrv.provenance.timeZone),
                value = sample.rmssdMillis.toFloat(),
                formattedValue = "$ms ms",
                footnote = "Overnight RMSSD"
            )
        }
        val refs = hrv.sevenDayBaselineMillis?.let { base ->
            listOf(IntradayReferenceLine(base.toFloat(), "7d Baseline ${base.roundToInt()} ms"))
        }.orEmpty()
        return MetricCompanionChartUiModel.IntradayCurve(
            sectionTitle = "Overnight HRV Timeline ($anchorDateLabel)",
            sectionSubtitle = "Sleep-window RMSSD readings contributing to morning recovery",
            points = points,
            fixedScaleMin = null,
            fixedScaleMax = null,
            referenceLines = refs,
            defaultCalloutText = "Overnight mean ${hrv.overnightRmssdMillis.roundToInt()} ms",
            accessibilitySummary = buildIntradayCurveSpeechSummary("Overnight HRV", points, refs)
        )
    }

    private fun mapStageKind(kind: SleepStageKind): SleepStageType = when (kind) {
        SleepStageKind.DEEP -> SleepStageType.Deep
        SleepStageKind.REM -> SleepStageType.Rem
        SleepStageKind.LIGHT -> SleepStageType.Light
        SleepStageKind.AWAKE -> SleepStageType.Awake
    }
}
