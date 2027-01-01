package io.github.jameslac.healthiswealth.core.domain.connection

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourceKind
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Capability flags declared by a [HealthConnection] so dashboard cards, settings, and sync
 * pipelines adapt automatically to what each wearable integration provides without hardcoding
 * vendor checks in UI code.
 */
enum class Capability {
    // Tier 1 universal raw biometric capabilities
    TIER1_CONTINUOUS_HEART_RATE,
    TIER1_RESTING_HEART_RATE,
    TIER1_OVERNIGHT_HRV,
    TIER1_SLEEP_STAGES,
    TIER1_WORKOUTS,
    TIER1_WORKOUT_STREAMS,
    TIER1_DAILY_STEPS_AND_CALORIES,
    TIER1_SPO2_AND_RESPIRATION,
    TIER1_SKIN_TEMPERATURE_DELTA,

    // Tier 2 vendor-native signal capabilities
    SUPPORTS_CONTINUOUS_ENERGY,
    SUPPORTS_DAILY_STRESS,
    SUPPORTS_NIGHTLY_RECHARGE,
    SUPPORTS_DAILY_READINESS,
    SUPPORTS_VENDOR_CARDIO_LOAD,
    SUPPORTS_VENDOR_SLEEP_SCORE,
    SUPPORTS_VENDOR_RESILIENCE
}

/**
 * Structured error taxonomy for [ConnectionStatus.Error] and [SyncResult] failures, enabling
 * `SyncCoordinator` backoff (`429 Retry-After`) and actionable UI remediation.
 */
enum class ConnectionErrorReason {
    UNAUTHORIZED,
    RATE_LIMITED,
    NETWORK_UNAVAILABLE,
    SERVER_ERROR,
    PERMISSION_DENIED,
    PARSE_ERROR,
    UNSUPPORTED_PLATFORM,
    UNKNOWN
}

/**
 * Current authentication / OS-permission health of a [HealthConnection].
 */
sealed interface ConnectionStatus {
    data class Connected(
        val accountLabel: String? = null,
        val keyExpiresAt: Instant? = null,
        val lastVerifiedAt: Instant? = null
    ) : ConnectionStatus

    data object NotConfigured : ConnectionStatus

    data class CredentialsExpired(val expiredAt: Instant? = null, val message: String) : ConnectionStatus

    data class PermissionRequired(val missingScopes: Set<String>, val message: String) : ConnectionStatus

    data class Error(val reason: ConnectionErrorReason, val message: String, val retryAfterSeconds: Long? = null) :
        ConnectionStatus
}

/**
 * Normalized Tier 1 raw biometrics and Tier 2 unmodified vendor metrics returned by a
 * [HealthConnection.syncDateRange] invocation.
 */
data class SyncBatchPayload(
    val heartRateSummaries: List<DailyHeartRateSummary> = emptyList(),
    val hrvSummaries: List<HrvSummary> = emptyList(),
    val sleepSessions: List<SleepSession> = emptyList(),
    val workouts: List<ActivityRecord> = emptyList(),
    val dailyVitals: List<DailyVitals> = emptyList(),
    val vendorMetrics: List<VendorMetric> = emptyList()
) {
    val totalRecords: Int
        get() = heartRateSummaries.size +
            hrvSummaries.size +
            sleepSessions.size +
            workouts.size +
            dailyVitals.size +
            vendorMetrics.size
}

/**
 * Outcome of a date-range sync request, including [PartialSuccess] for chunked historical backfills
 * interrupted mid-range by `429` rate limits or transient offline drops.
 */
sealed interface SyncResult {
    data class Success(
        val startDate: LocalDate,
        val endDate: LocalDate,
        val syncedAt: Instant,
        val payload: SyncBatchPayload,
        val warnings: List<String> = emptyList()
    ) : SyncResult

    data class PartialSuccess(
        val startDate: LocalDate,
        val endDate: LocalDate,
        val completedThroughDate: LocalDate?,
        val payload: SyncBatchPayload,
        val failureReason: ConnectionErrorReason,
        val message: String,
        val retryAfterSeconds: Long? = null
    ) : SyncResult

    data class Failure(val reason: ConnectionErrorReason, val message: String, val retryAfterSeconds: Long? = null) :
        SyncResult
}

/**
 * Standardized pluggable contract implemented by every wearable integration (`:integrations:garmin`,
 * `:integrations:polar`, `:integrations:google-health`, `:integrations:apple-health`,
 * `:integrations:health-connect`, etc.).
 */
interface HealthConnection {
    val id: String
    val displayName: String
    val sourceKind: SourceKind
        get() = SourceKind.DIRECT_VENDOR
    val capabilities: Set<Capability>

    suspend fun verifyCredentials(): ConnectionStatus

    suspend fun syncDateRange(startDate: LocalDate, endDate: LocalDate): SyncResult
}
