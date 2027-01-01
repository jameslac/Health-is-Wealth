package io.github.jameslac.healthiswealth.core.domain.repository

import io.github.jameslac.healthiswealth.core.domain.connection.Capability
import io.github.jameslac.healthiswealth.core.domain.connection.ConnectionStatus
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourceKind
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourcePriorityPolicy
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedSummary
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetric
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/**
 * Lightweight descriptor of an active or configured wearable data source for status banners,
 * provenance badges, and capability-driven UI surfaces.
 */
data class ConnectedSourceSummary(
    val sourceId: String,
    val displayName: String,
    val sourceKind: SourceKind,
    val capabilities: Set<Capability>,
    val status: ConnectionStatus,
    val lastSyncedAt: Instant? = null
)

/**
 * Deduplicated, wake-date-aligned daily view combining Tier 1 raw biometrics, Tier 2 unmodified
 * vendor-native metrics, and our transparent [SynthesizedSummary].
 */
data class DailyHealthSnapshot(
    val date: LocalDate,
    val heartRate: DailyHeartRateSummary?,
    val hrv: HrvSummary?,
    val primarySleep: SleepSession?,
    val naps: List<SleepSession> = emptyList(),
    val workouts: List<ActivityRecord> = emptyList(),
    val vitals: DailyVitals?,
    val vendorMetrics: List<VendorMetric> = emptyList(),
    val synthesized: SynthesizedSummary,
    val activeCapabilities: Set<Capability> = emptySet(),
    val deduplicatedOverlapCount: Int = 0
)

/**
 * Read-side domain repository consumed by `:composeApp`, `:feature:dashboard`, and future
 * `:feature:ai-coach` / `:feature:challenges` modules.
 *
 * Exposes both reactive [Flow] streams (so UI screens and the persistent Quick-Stats header stay
 * live across syncs, profile edits, or Demo vendor switches) and `suspend` point-in-time queries
 * (for batch assemblers, drill-downs, and one-shot calculations).
 */
interface HealthRepository {
    val latestDate: Flow<LocalDate>
    val athleteProfile: Flow<AthleteProfile>
    val sourcePriorityPolicy: Flow<SourcePriorityPolicy>
    val connectedSources: Flow<List<ConnectedSourceSummary>>

    fun observeDailySnapshot(date: LocalDate): Flow<DailyHealthSnapshot>

    fun observeSnapshotsInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<DailyHealthSnapshot>>

    suspend fun getLatestDate(): LocalDate = latestDate.first()

    suspend fun getDailySnapshot(date: LocalDate): DailyHealthSnapshot

    suspend fun getSnapshotsInRange(startDate: LocalDate, endDate: LocalDate): List<DailyHealthSnapshot>

    suspend fun getWorkoutById(workoutId: String): ActivityRecord?

    suspend fun getAthleteProfile(): AthleteProfile = athleteProfile.first()

    suspend fun getSourcePriorityPolicy(): SourcePriorityPolicy = sourcePriorityPolicy.first()

    suspend fun getConnectedSources(): List<ConnectedSourceSummary> = connectedSources.first()
}
