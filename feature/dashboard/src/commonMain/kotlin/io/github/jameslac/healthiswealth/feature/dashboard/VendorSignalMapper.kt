package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.connection.Capability
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetricKind
import io.github.jameslac.healthiswealth.core.domain.repository.ConnectedSourceSummary
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Capability-driven mapper translating unmodified Tier 2 [VendorMetric] entries into
 * [VendorSignalsSectionUiModel] without any hardcoded vendor-profile branching.
 */
internal object VendorSignalMapper {
    private const val MIN_SPARKLINE_POINTS = 3
    private const val DEFAULT_WEEKLY_LOAD_CEILING = 700.0f
    private const val TARGET_CEILING_HEADROOM = 1.25f
    private const val HIGH_SCORE_OPTIMAL_RATIO = 0.72f
    private const val MODERATE_SCORE_RATIO = 0.48f
    private const val LOW_STRESS_OPTIMAL_MAX = 30.0
    private const val ELEVATED_STRESS_MIN = 42.0
    private const val PRODUCTIVE_RATIO_MAX = 1.30
    private const val MAINTAINING_RATIO_MIN = 0.85
    private const val INTEGER_EPSILON = 0.05

    fun mapSection(
        snapshot: DailyHealthSnapshot,
        connectedSources: List<ConnectedSourceSummary>
    ): VendorSignalsSectionUiModel? {
        val visibleMetrics = snapshot.vendorMetrics.filter { metric ->
            isMetricSupportedByCapabilities(metric.kind, snapshot.activeCapabilities)
        }
        if (visibleMetrics.isEmpty()) return null

        val primarySourceId = visibleMetrics.first().provenance.sourceId
        val matchedSource = connectedSources.firstOrNull { it.sourceId == primarySourceId }
        val originLabel = visibleMetrics.first().provenance.originAppOrDevice
            ?: matchedSource?.displayName
            ?: "Connected Wearable"

        return VendorSignalsSectionUiModel(
            sectionTitle = "Device Signals",
            sourceAttribution = originLabel,
            items = visibleMetrics.map(::mapSingleVendorMetric)
        )
    }

    private fun isMetricSupportedByCapabilities(kind: VendorMetricKind, capabilities: Set<Capability>): Boolean {
        if (capabilities.isEmpty()) return true
        return when (kind) {
            VendorMetricKind.GARMIN_BODY_BATTERY -> Capability.SUPPORTS_CONTINUOUS_ENERGY in capabilities
            VendorMetricKind.GARMIN_DAILY_STRESS -> Capability.SUPPORTS_DAILY_STRESS in capabilities
            VendorMetricKind.POLAR_NIGHTLY_RECHARGE,
            VendorMetricKind.POLAR_ANS_CHARGE -> Capability.SUPPORTS_NIGHTLY_RECHARGE in capabilities
            VendorMetricKind.POLAR_SLEEP_CHARGE,
            VendorMetricKind.GOOGLE_SLEEP_SCORE -> Capability.SUPPORTS_VENDOR_SLEEP_SCORE in capabilities
            VendorMetricKind.POLAR_CARDIO_LOAD,
            VendorMetricKind.GOOGLE_CARDIO_LOAD -> Capability.SUPPORTS_VENDOR_CARDIO_LOAD in capabilities
            VendorMetricKind.GOOGLE_DAILY_READINESS,
            VendorMetricKind.GARMIN_TRAINING_READINESS -> Capability.SUPPORTS_DAILY_READINESS in capabilities
            VendorMetricKind.GOOGLE_RESILIENCE -> Capability.SUPPORTS_VENDOR_RESILIENCE in capabilities
            VendorMetricKind.CUSTOM -> true
        }
    }

    private fun mapSingleVendorMetric(metric: VendorMetric): VendorSignalItemUiModel {
        val category = classifyCategory(metric.kind)
        val status = classifyStatus(metric)
        val formattedValue = formatMetricScalar(metric)
        val visual = buildVisual(metric)
        val spoken = buildList {
            val valuePart = if (metric.unit.isNullOrBlank()) {
                formattedValue
            } else {
                "$formattedValue ${metric.unit}"
            }
            add("${metric.vendorDisplayName}: $valuePart")
            if (!metric.statusLabel.isNullOrBlank()) add(metric.statusLabel.orEmpty())
        }.joinToString(". ")

        return VendorSignalItemUiModel(
            metricId = metric.id,
            title = metric.vendorDisplayName,
            formattedValue = formattedValue,
            unitLabel = metric.unit,
            statusLabel = metric.statusLabel,
            status = status,
            category = category,
            visual = visual,
            spokenSummary = spoken
        )
    }

    private fun buildVisual(metric: VendorMetric): VendorSignalVisualUiModel {
        val min = metric.minScale
        val max = metric.maxScale
        val targetLow = metric.metadata["weeklyTargetLow"]?.toFloatOrNull()
        val targetHigh = metric.metadata["weeklyTargetHigh"]?.toFloatOrNull()
        val weeklyAccum = metric.metadata["weeklyAccumulatedLoad"]?.toFloatOrNull()

        return when {
            metric.intradaySeries.size >= MIN_SPARKLINE_POINTS -> buildSparklineVisual(metric)
            min != null && max != null && min < 0.0 && max > 0.0 -> {
                val maxAbs = max(abs(min), abs(max)).toFloat()
                VendorSignalVisualUiModel.ZeroCenteredBar(
                    value = metric.scalarValue.toFloat(),
                    maxAbs = maxAbs,
                    minLabel = min.roundToInt().toString(),
                    maxLabel = "+${max.roundToInt()}"
                )
            }
            targetLow != null && targetHigh != null && weeklyAccum != null -> {
                val ceiling = max(DEFAULT_WEEKLY_LOAD_CEILING, targetHigh * TARGET_CEILING_HEADROOM)
                VendorSignalVisualUiModel.TargetBracketBar(
                    progressFraction = (weeklyAccum / ceiling).coerceIn(0f, 1f),
                    targetStartFraction = (targetLow / ceiling).coerceIn(0f, 1f),
                    targetEndFraction = (targetHigh / ceiling).coerceIn(0f, 1f),
                    footnote = "7d target ${targetLow.roundToInt()}–${targetHigh.roundToInt()} pts"
                )
            }
            min != null && max != null && max > min -> {
                val progress = ((metric.scalarValue - min) / (max - min)).toFloat().coerceIn(0f, 1f)
                VendorSignalVisualUiModel.BoundedBar(
                    progressFraction = progress,
                    footnote = metric.statusLabel
                )
            }
            else -> VendorSignalVisualUiModel.ScalarOnly(footnote = metric.statusLabel)
        }
    }

    private fun buildSparklineVisual(metric: VendorMetric): VendorSignalVisualUiModel.IntradaySparkline {
        val charged = metric.metadata["charged"]
        val drained = metric.metadata["drained"]
        val currentEnd = metric.metadata["currentEnd"]
        val startNote = if (charged != null && drained != null) {
            "Charged $charged · Drained $drained"
        } else {
            "24h intraday stream"
        }
        val endNote = currentEnd?.let { "End $it" } ?: ""
        return VendorSignalVisualUiModel.IntradaySparkline(
            points = metric.intradaySeries.map { it.value.toFloat() },
            minScale = (metric.minScale ?: 0.0).toFloat(),
            maxScale = (metric.maxScale ?: 100.0).toFloat(),
            startFootnote = startNote,
            endFootnote = endNote
        )
    }

    private fun formatMetricScalar(metric: VendorMetric): String {
        val v = metric.scalarValue
        return when {
            metric.minScale != null && metric.minScale!! < 0.0 -> DashboardFormatting.formatSignedOneDecimal(v)
            abs(v - v.roundToInt().toDouble()) < INTEGER_EPSILON -> v.roundToInt().toString()
            else -> DashboardFormatting.formatTwoDecimals(v).trimEnd('0').trimEnd('.')
        }
    }

    private fun classifyCategory(kind: VendorMetricKind): HealthCategory = when (kind) {
        VendorMetricKind.GARMIN_BODY_BATTERY,
        VendorMetricKind.GARMIN_TRAINING_READINESS,
        VendorMetricKind.POLAR_NIGHTLY_RECHARGE,
        VendorMetricKind.POLAR_ANS_CHARGE,
        VendorMetricKind.GOOGLE_DAILY_READINESS,
        VendorMetricKind.GOOGLE_RESILIENCE,
        VendorMetricKind.CUSTOM -> HealthCategory.Recovery
        VendorMetricKind.GARMIN_DAILY_STRESS -> HealthCategory.Vitals
        VendorMetricKind.POLAR_SLEEP_CHARGE,
        VendorMetricKind.GOOGLE_SLEEP_SCORE -> HealthCategory.Sleep
        VendorMetricKind.POLAR_CARDIO_LOAD,
        VendorMetricKind.GOOGLE_CARDIO_LOAD -> HealthCategory.Load
    }

    private fun classifyStatus(metric: VendorMetric): HealthStatus = when (metric.kind) {
        VendorMetricKind.GARMIN_DAILY_STRESS -> classifyStressStatus(metric.scalarValue)
        VendorMetricKind.POLAR_CARDIO_LOAD -> classifyLoadRatioStatus(metric.scalarValue)
        else -> classifyScaledStatus(metric)
    }

    private fun classifyStressStatus(stress: Double): HealthStatus = when {
        stress <= LOW_STRESS_OPTIMAL_MAX -> HealthStatus.Optimal
        stress >= ELEVATED_STRESS_MIN -> HealthStatus.Attention
        else -> HealthStatus.Moderate
    }

    private fun classifyLoadRatioStatus(ratio: Double): HealthStatus = when {
        ratio > PRODUCTIVE_RATIO_MAX -> HealthStatus.Attention
        ratio >= MAINTAINING_RATIO_MIN -> HealthStatus.Optimal
        else -> HealthStatus.Moderate
    }

    private fun classifyScaledStatus(metric: VendorMetric): HealthStatus {
        val min = metric.minScale
        val max = metric.maxScale
        return if (min != null && max != null && max > min) {
            val ratio = ((metric.scalarValue - min) / (max - min)).toFloat()
            when {
                ratio >= HIGH_SCORE_OPTIMAL_RATIO -> HealthStatus.Optimal
                ratio >= MODERATE_SCORE_RATIO -> HealthStatus.Moderate
                else -> HealthStatus.Attention
            }
        } else {
            HealthStatus.Optimal
        }
    }
}
