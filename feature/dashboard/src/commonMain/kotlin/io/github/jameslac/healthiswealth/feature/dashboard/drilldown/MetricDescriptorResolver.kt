package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineBandSpec
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedPillar
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetricKind
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardFormatting
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Extracted single-day measurement for a resolved metric across a multi-day trend window.
 */
internal data class ExtractedDailyMetricPoint(
    val numericValue: Float,
    val formattedValue: String,
    val unitLabel: String?,
    val status: HealthStatus,
    val statusLabel: String,
    val detailNote: String,
    val sourceBadge: String,
    val matchedVendorMetric: VendorMetric? = null
)

/**
 * Canonical or vendor-native descriptor capable of extracting daily readings, rolling baseline
 * bands, and summary statistics across `7D`, `30D`, and `90D` windows.
 */
internal data class ResolvedMetricDescriptor(
    val canonicalRouteId: String,
    val title: String,
    val shortLabel: String,
    val unitLabel: String?,
    val category: HealthCategory,
    val tierBadge: MetricTierBadge,
    val domainNotes: String,
    val fixedScaleMin: Float? = null,
    val fixedScaleMax: Float? = null,
    val vendorKind: VendorMetricKind? = null,
    val extractDay: (DailyHealthSnapshot, AthleteProfile) -> ExtractedDailyMetricPoint?,
    val formatNumericMean: (Float, AthleteProfile) -> String,
    val buildBaselineBand: (List<DailyHealthSnapshot>, List<Float>, AthleteProfile) -> BaselineBandSpec?
)

internal object MetricDescriptorResolver {
    const val VENDOR_ID_PREFIX = "vendor:"

    private val ORDERED_CANONICAL_IDS: List<String> = listOf(
        QuickStatMetricIds.DAILY_RECOVERY,
        QuickStatMetricIds.SLEEP_SCORE,
        QuickStatMetricIds.DAILY_LOAD,
        QuickStatMetricIds.OVERNIGHT_HRV,
        QuickStatMetricIds.RESTING_HR,
        QuickStatMetricIds.SLEEP_DURATION,
        QuickStatMetricIds.DAILY_STEPS,
        QuickStatMetricIds.ACTIVE_CALORIES,
        QuickStatMetricIds.VO2_MAX,
        QuickStatMetricIds.RESPIRATION_RATE,
        QuickStatMetricIds.SPO2,
        QuickStatMetricIds.SKIN_TEMP_DELTA
    )

    fun resolve(
        metricId: String,
        snapshots: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): ResolvedMetricDescriptor? = resolveCanonical(metricId, profile)
        ?: resolveVendor(metricId, snapshots)

    fun buildActiveCatalogDescriptors(
        anchorSnapshot: DailyHealthSnapshot,
        historySnapshots: List<DailyHealthSnapshot>,
        profile: AthleteProfile
    ): List<ResolvedMetricDescriptor> {
        val canonical = ORDERED_CANONICAL_IDS.mapNotNull { id ->
            val desc = resolveCanonical(id, profile) ?: return@mapNotNull null
            val hasData = desc.extractDay(anchorSnapshot, profile) != null ||
                historySnapshots.any { desc.extractDay(it, profile) != null }
            desc.takeIf { hasData }
        }
        val vendorSamples = (listOf(anchorSnapshot) + historySnapshots)
            .flatMap { it.vendorMetrics }
            .distinctBy { "${it.kind.name}:${it.vendorDisplayName}" }
            .map(::buildVendorDescriptor)
        return canonical + vendorSamples
    }

    private fun resolveCanonical(metricId: String, profile: AthleteProfile): ResolvedMetricDescriptor? =
        CanonicalPillarDescriptors.resolve(metricId)
            ?: CanonicalBiometricDescriptors.resolve(metricId, profile)

    private fun resolveVendor(metricId: String, snapshots: List<DailyHealthSnapshot>): ResolvedMetricDescriptor? {
        val allVendorMetrics = snapshots.asReversed().flatMap { it.vendorMetrics }
        val matched = when {
            metricId == QuickStatMetricIds.VENDOR_PRIMARY_SIGNAL -> allVendorMetrics.firstOrNull()
            metricId.startsWith(VENDOR_ID_PREFIX) -> {
                val kindName = metricId.removePrefix(VENDOR_ID_PREFIX)
                allVendorMetrics.firstOrNull { it.kind.name == kindName }
            }
            else -> allVendorMetrics.firstOrNull { it.id == metricId }
        }
        return matched?.let(::buildVendorDescriptor)
    }

    private fun buildVendorDescriptor(sample: VendorMetric): ResolvedMetricDescriptor {
        val category = classifyVendorCategory(sample.kind)
        val minScale = sample.minScale?.toFloat()
        val maxScale = sample.maxScale?.toFloat()
        return ResolvedMetricDescriptor(
            canonicalRouteId = "$VENDOR_ID_PREFIX${sample.kind.name}",
            title = sample.vendorDisplayName,
            shortLabel = sample.vendorDisplayName,
            unitLabel = sample.unit,
            category = category,
            tierBadge = MetricTierBadge.TIER_2_VENDOR_NATIVE,
            domainNotes = "Preserved unmodified from ${provenanceBadge(sample.provenance)} alongside " +
                "app-synthesized Tier 2 pillars so native device terminology and scales stay inspectable.",
            fixedScaleMin = minScale,
            fixedScaleMax = maxScale,
            vendorKind = sample.kind,
            extractDay = { day, _ ->
                val m = day.vendorMetrics.firstOrNull {
                    it.kind == sample.kind &&
                        (sample.kind != VendorMetricKind.CUSTOM || it.vendorDisplayName == sample.vendorDisplayName)
                }
                m?.let(::extractVendorPoint)
            },
            formatNumericMean = { mean, _ ->
                val formatted = formatVendorScalar(mean.toDouble(), sample.minScale)
                if (sample.unit.isNullOrBlank()) formatted else "$formatted ${sample.unit}"
            },
            buildBaselineBand = { _, values, _ ->
                buildRollingMeanBand(
                    values = values,
                    minHalfSpread = if ((maxScale ?: 100f) <= 10f) 0.4f else 6f,
                    unitSuffix = sample.unit?.let { " $it" }.orEmpty(),
                    fixedMin = minScale,
                    fixedMax = maxScale
                )
            }
        )
    }

    private fun extractVendorPoint(metric: VendorMetric): ExtractedDailyMetricPoint {
        val formatted = formatVendorScalar(metric.scalarValue, metric.minScale)
        val fullValue = if (metric.unit.isNullOrBlank()) formatted else "$formatted ${metric.unit}"
        val status = classifyVendorStatus(metric)
        val label = metric.statusLabel ?: status.defaultLabel
        return ExtractedDailyMetricPoint(
            numericValue = metric.scalarValue.toFloat(),
            formattedValue = fullValue,
            unitLabel = metric.unit,
            status = status,
            statusLabel = label,
            detailNote = label,
            sourceBadge = provenanceBadge(metric.provenance),
            matchedVendorMetric = metric
        )
    }

    private fun classifyVendorCategory(kind: VendorMetricKind): HealthCategory = when (kind) {
        VendorMetricKind.GARMIN_DAILY_STRESS -> HealthCategory.Vitals
        VendorMetricKind.POLAR_SLEEP_CHARGE,
        VendorMetricKind.GOOGLE_SLEEP_SCORE -> HealthCategory.Sleep
        VendorMetricKind.POLAR_CARDIO_LOAD,
        VendorMetricKind.GOOGLE_CARDIO_LOAD -> HealthCategory.Load
        else -> HealthCategory.Recovery
    }

    private fun classifyVendorStatus(metric: VendorMetric): HealthStatus {
        val min = metric.minScale
        val max = metric.maxScale
        val optimalStressMax = 30.0
        val elevatedStressMin = 42.0
        val optimalRatio = 0.72
        val moderateRatio = 0.48
        return when {
            metric.kind == VendorMetricKind.GARMIN_DAILY_STRESS -> when {
                metric.scalarValue <= optimalStressMax -> HealthStatus.Optimal
                metric.scalarValue >= elevatedStressMin -> HealthStatus.Attention
                else -> HealthStatus.Moderate
            }
            min != null && max != null && max > min -> {
                val ratio = (metric.scalarValue - min) / (max - min)
                when {
                    ratio >= optimalRatio -> HealthStatus.Optimal
                    ratio >= moderateRatio -> HealthStatus.Moderate
                    else -> HealthStatus.Attention
                }
            }
            else -> HealthStatus.Optimal
        }
    }

    internal fun formatVendorScalar(value: Double, minScale: Double?): String {
        val integerEpsilon = 0.05
        return when {
            minScale != null && minScale < 0.0 -> DashboardFormatting.formatSignedOneDecimal(value)
            abs(value - value.roundToInt().toDouble()) < integerEpsilon -> value.roundToInt().toString()
            else -> DashboardFormatting.formatTwoDecimals(value).trimEnd('0').trimEnd('.')
        }
    }
}

internal fun provenanceBadge(provenance: DataProvenance?, fallback: String = "Local Feed"): String {
    val raw = provenance?.originAppOrDevice ?: provenance?.sourceId ?: return fallback
    return raw.removePrefix("Synthetic ").trim().ifBlank { fallback }
}

internal fun buildRollingMeanBand(
    values: List<Float>,
    minHalfSpread: Float,
    unitSuffix: String,
    fixedMin: Float? = null,
    fixedMax: Float? = null,
    formatter: ((Float) -> String)? = null
): BaselineBandSpec? {
    if (values.size < 2) return null
    val mean = values.average().toFloat()
    val meanAbsDev = values.map { abs(it - mean) }.average().toFloat()
    val spread = maxOf(minHalfSpread, meanAbsDev * 1.25f)
    val low = (mean - spread).let { if (fixedMin != null) maxOf(fixedMin, it) else it }
    val high = (mean + spread).let { if (fixedMax != null) minOf(fixedMax, it) else it }
    val lowText = formatter?.invoke(low) ?: low.roundToInt().toString()
    val highText = formatter?.invoke(high) ?: high.roundToInt().toString()
    return BaselineBandSpec(
        low = low,
        high = high,
        label = "Rolling band $lowText–$highText$unitSuffix",
        fixedScaleMin = fixedMin,
        fixedScaleMax = fixedMax
    )
}

private object CanonicalPillarDescriptors {
    private const val PILLAR_OPTIMAL_FLOOR = 75f
    private const val PILLAR_MAX = 100f

    fun resolve(metricId: String): ResolvedMetricDescriptor? = when (metricId) {
        QuickStatMetricIds.DAILY_RECOVERY -> pillarDescriptor(
            id = metricId,
            title = "Daily Recovery",
            short = "Recovery",
            category = HealthCategory.Recovery,
            notes = "Synthesized locally from overnight HRV vs. rolling baseline, morning Resting HR, " +
                "and Sleep Pillar restoration without requiring proprietary vendor cloud scores."
        ) { it.synthesized.recovery }
        QuickStatMetricIds.SLEEP_SCORE -> pillarDescriptor(
            id = metricId,
            title = "Sleep Pillar",
            short = "Sleep Score",
            category = HealthCategory.Sleep,
            notes = "Synthesized locally from sleep duration vs. personal sleep need (50%), sleep " +
                "efficiency (25%), and Deep + REM restorative stage share (25%)."
        ) { it.synthesized.sleep }
        QuickStatMetricIds.DAILY_LOAD -> pillarDescriptor(
            id = metricId,
            title = "Day Load",
            short = "Day Load",
            category = HealthCategory.Load,
            notes = "Synthesized locally from heart-rate zone training impulse (TRIMP) and daily " +
                "active movement relative to recovery readiness."
        ) { it.synthesized.load }
        else -> null
    }

    private fun pillarDescriptor(
        id: String,
        title: String,
        short: String,
        category: HealthCategory,
        notes: String,
        selector: (DailyHealthSnapshot) -> SynthesizedPillar
    ): ResolvedMetricDescriptor = ResolvedMetricDescriptor(
        canonicalRouteId = id,
        title = title,
        shortLabel = short,
        unitLabel = "/ 100",
        category = category,
        tierBadge = MetricTierBadge.TIER_2_SYNTHESIZED,
        domainNotes = notes,
        fixedScaleMin = 0f,
        fixedScaleMax = PILLAR_MAX,
        extractDay = { day, _ ->
            val pillar = selector(day)
            val score = pillar.score ?: return@ResolvedMetricDescriptor null
            val status = DashboardFormatting.mapPillarBandToStatus(pillar.band)
            val bandLabel = DashboardFormatting.mapPillarBandLabel(pillar.band)
            val src = provenanceBadge(
                day.primarySleep?.provenance ?: day.hrv?.provenance ?: day.vitals?.provenance,
                fallback = "Synthesized"
            )
            ExtractedDailyMetricPoint(
                numericValue = score.toFloat(),
                formattedValue = "$score / 100",
                unitLabel = "/ 100",
                status = status,
                statusLabel = bandLabel,
                detailNote = pillar.headline,
                sourceBadge = src
            )
        },
        formatNumericMean = { mean, _ -> "${mean.roundToInt()} / 100" },
        buildBaselineBand = { _, values, _ ->
            if (id == QuickStatMetricIds.DAILY_LOAD) {
                buildRollingMeanBand(
                    values,
                    minHalfSpread = 8f,
                    unitSuffix = " / 100",
                    fixedMin = 0f,
                    fixedMax = PILLAR_MAX
                )
            } else {
                BaselineBandSpec(
                    low = PILLAR_OPTIMAL_FLOOR,
                    high = PILLAR_MAX,
                    label = "Optimal zone 75–100",
                    fixedScaleMin = 0f,
                    fixedScaleMax = PILLAR_MAX
                )
            }
        }
    )
}
