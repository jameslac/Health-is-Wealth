package io.github.jameslac.healthiswealth.core.domain.model.provenance

import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import kotlin.time.Instant

/**
 * Canonical identifiers for built-in wearable integrations and synthetic demo sources.
 *
 * Kept as open `String` constants rather than a closed enum so contributors adding new wearable
 * integrations (e.g., Oura, Coros, Whoop) can register a unique [DataProvenance.sourceId] without
 * modifying core domain enums.
 */
object HealthSourceIds {
    const val GARMIN_PERSONAL = "garmin_personal"
    const val POLAR = "polar"
    const val GOOGLE_HEALTH = "google_health"
    const val APPLE_HEALTH = "apple_health"
    const val HEALTH_CONNECT = "health_connect"
    const val FITBIT = "fitbit"
    const val DEMO_SYNTHETIC = "demo_synthetic"
}

/**
 * Classifies how a health data source acquires records, informing default deduplication priority.
 */
enum class SourceKind {
    /**
     * First-party wearable hardware or vendor API (e.g., Garmin Personal API, Polar AccessLink,
     * Google Health with Pixel Watch / Fitbit). Preferred over OS aggregators by default.
     */
    DIRECT_VENDOR,

    /**
     * On-device OS health repository (e.g., Apple HealthKit, Android Health Connect) that may
     * combine native watch sensors with mirrored records written by third-party wearable apps.
     */
    OS_AGGREGATOR,

    /**
     * Local-only fabricated synthetic data used exclusively in Demo Data Mode and unit tests.
     */
    SYNTHETIC_DEMO
}

/**
 * Health domain categories supporting user-configurable per-metric source priority overrides.
 */
enum class MetricDomain {
    HEART_RATE,
    HRV,
    SLEEP,
    WORKOUTS,
    DAILY_VITALS
}

/**
 * First-class origin and capture metadata attached to every Tier 1 biometric and Tier 2 vendor
 * record from day one.
 *
 * @property sourceId Identifier of the `HealthConnection` that ingested the record (see [HealthSourceIds]).
 * @property externalRecordId Optional vendor/platform primary ID for idempotent upserts and exact matching.
 * @property capturedAt Timestamp when the record was ingested or observed.
 * @property timeZone Recorded UTC offset and optional IANA zone at measurement/wake time.
 * @property sourceKind Distinguishes direct vendor APIs from OS aggregators and synthetic demo data.
 * @property originAppOrDevice Optional hardware model or upstream bundle/package identifier
 * (for example, `"Forerunner 965"`, `"Pixel Watch 4"`, or `"com.garmin.connect.mobile"`).
 */
data class DataProvenance(
    val sourceId: String,
    val externalRecordId: String? = null,
    val capturedAt: Instant,
    val timeZone: CapturedTimeZone,
    val sourceKind: SourceKind = SourceKind.DIRECT_VENDOR,
    val originAppOrDevice: String? = null
) {
    init {
        require(sourceId.isNotBlank()) { "sourceId must not be blank." }
        require(externalRecordId == null || externalRecordId.isNotBlank()) {
            "externalRecordId must not be blank when provided."
        }
    }
}

/**
 * Deterministic source-priority rules used when multiple connections report overlapping records
 * for the same day or workout time window.
 *
 * Resolution rules:
 * 1. Explicit per-domain override in [domainOverrides] for the target [MetricDomain] (lower index wins).
 * 2. Fallback global order in [defaultOrder] (lower index wins).
 * 3. For unlisted contributor sources, [SourceKind.DIRECT_VENDOR] ranks ahead of
 *    [SourceKind.OS_AGGREGATOR], which ranks ahead of [SourceKind.SYNTHETIC_DEMO].
 * 4. Remaining ties break deterministically by lexicographical [DataProvenance.sourceId] and
 *    latest [DataProvenance.capturedAt].
 */
data class SourcePriorityPolicy(
    val defaultOrder: List<String> = DEFAULT_SOURCE_ORDER,
    val domainOverrides: Map<MetricDomain, List<String>> = emptyMap()
) {
    init {
        require(defaultOrder.all { it.isNotBlank() }) { "defaultOrder must not contain blank IDs." }
    }

    /**
     * Effective ordered list of configured source IDs for [domain].
     */
    fun orderedSourcesFor(domain: MetricDomain): List<String> =
        domainOverrides[domain]?.takeIf { it.isNotEmpty() } ?: defaultOrder

    /**
     * Numeric priority rank for [provenance] within [domain]; **smaller values indicate higher priority**.
     */
    fun rankOf(provenance: DataProvenance, domain: MetricDomain): Int {
        val configuredOrder = orderedSourcesFor(domain)
        val explicitIndex = configuredOrder.indexOf(provenance.sourceId)
        return if (explicitIndex >= 0) {
            explicitIndex
        } else {
            val unlistedBase = configuredOrder.size + UNLISTED_BUCKET_OFFSET
            val kindPenalty = when (provenance.sourceKind) {
                SourceKind.DIRECT_VENDOR -> 0
                SourceKind.OS_AGGREGATOR -> KIND_STEP_PENALTY
                SourceKind.SYNTHETIC_DEMO -> KIND_STEP_PENALTY * 2
            }
            unlistedBase + kindPenalty
        }
    }

    /**
     * Comparator ordering higher-priority [DataProvenance] instances **first** (negative when [left]
     * beats [right]).
     */
    fun comparePriority(left: DataProvenance, right: DataProvenance, domain: MetricDomain): Int {
        val rankComparison = rankOf(left, domain).compareTo(rankOf(right, domain))
        val sourceIdComparison = left.sourceId.compareTo(right.sourceId)
        // Prefer the more recently captured snapshot when the same source emits an updated record.
        val capturedComparison = right.capturedAt.compareTo(left.capturedAt)
        return when {
            rankComparison != 0 -> rankComparison
            sourceIdComparison != 0 -> sourceIdComparison
            capturedComparison != 0 -> capturedComparison
            else -> (left.externalRecordId ?: "").compareTo(right.externalRecordId ?: "")
        }
    }

    companion object {
        private const val UNLISTED_BUCKET_OFFSET = 1_000
        private const val KIND_STEP_PENALTY = 100

        val DEFAULT_SOURCE_ORDER: List<String> = listOf(
            HealthSourceIds.GARMIN_PERSONAL,
            HealthSourceIds.POLAR,
            HealthSourceIds.GOOGLE_HEALTH,
            HealthSourceIds.FITBIT,
            HealthSourceIds.APPLE_HEALTH,
            HealthSourceIds.HEALTH_CONNECT,
            HealthSourceIds.DEMO_SYNTHETIC
        )

        val DEFAULT: SourcePriorityPolicy = SourcePriorityPolicy()
    }
}
