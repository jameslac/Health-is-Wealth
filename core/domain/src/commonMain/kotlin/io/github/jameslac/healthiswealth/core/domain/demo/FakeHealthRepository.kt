package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourcePriorityPolicy
import io.github.jameslac.healthiswealth.core.domain.repository.ConnectedSourceSummary
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

/**
 * Deterministic 30-day synthetic [HealthRepository] backing Demo Data Mode, UI previews, and
 * automated cross-platform tests.
 *
 * Supports live switching across [DemoVendorProfile] presets (Garmin, Polar, Google Health,
 * Apple Health raw-only, and Garmin + Apple Health multi-source overlap) as well as live updates
 * to [AthleteProfile] and [SourcePriorityPolicy], recomputing multi-source deduplication and
 * app-synthesized pillars deterministically in memory.
 */
class FakeHealthRepository(
    initialVendorProfile: DemoVendorProfile = DemoVendorProfile.GARMIN,
    initialAthleteProfile: AthleteProfile = AthleteProfile(),
    initialSourcePriorityPolicy: SourcePriorityPolicy = SourcePriorityPolicy.DEFAULT,
    private val anchorDate: LocalDate = SyntheticDemoDataGenerator.DEFAULT_ANCHOR_DATE,
    private val historyDays: Int = SyntheticDemoDataGenerator.DEFAULT_HISTORY_DAYS,
    private val timeZone: CapturedTimeZone = SyntheticDemoDataGenerator.DEFAULT_TIME_ZONE
) : HealthRepository {
    private val _vendorProfile = MutableStateFlow(initialVendorProfile)
    val vendorProfile: StateFlow<DemoVendorProfile> = _vendorProfile.asStateFlow()

    private val _athleteProfile = MutableStateFlow(initialAthleteProfile)
    override val athleteProfile: StateFlow<AthleteProfile> = _athleteProfile.asStateFlow()

    private val _sourcePriorityPolicy = MutableStateFlow(initialSourcePriorityPolicy)
    override val sourcePriorityPolicy: StateFlow<SourcePriorityPolicy> = _sourcePriorityPolicy.asStateFlow()

    private val computedDatasetState = MutableStateFlow(
        ResolvedDemoDataset.build(
            vendorProfile = initialVendorProfile,
            athleteProfile = initialAthleteProfile,
            priorityPolicy = initialSourcePriorityPolicy,
            anchorDate = anchorDate,
            historyDays = historyDays,
            timeZone = timeZone
        )
    )

    override val latestDate: Flow<LocalDate> = computedDatasetState.map { it.latestDate }

    override val connectedSources: Flow<List<ConnectedSourceSummary>> =
        computedDatasetState.map { it.connectedSources }

    /**
     * Switches the active synthetic wearable ecosystem (for example, Garmin Body Battery vs.
     * Polar Nightly Recharge vs. Google Health Readiness/Cardio Load vs. Apple Health raw-only).
     */
    fun setVendorProfile(profile: DemoVendorProfile) {
        _vendorProfile.value = profile
        recompute()
    }

    /**
     * Updates the local [AthleteProfile] (HR zones, sleep need, units, pinned quick-stats, or
     * customizable middle tab destinations) and recomputes synthesized pillars.
     */
    fun updateAthleteProfile(transform: (AthleteProfile) -> AthleteProfile) {
        _athleteProfile.update(transform)
        recompute()
    }

    /**
     * Updates [SourcePriorityPolicy] and re-runs multi-source deduplication across the 30-day window.
     */
    fun setSourcePriorityPolicy(policy: SourcePriorityPolicy) {
        _sourcePriorityPolicy.value = policy
        recompute()
    }

    override fun observeDailySnapshot(date: LocalDate): Flow<DailyHealthSnapshot> =
        computedDatasetState.map { dataset -> dataset.snapshotFor(date) }

    override fun observeSnapshotsInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<DailyHealthSnapshot>> =
        computedDatasetState.map { dataset -> dataset.snapshotsInRange(startDate, endDate) }

    override suspend fun getDailySnapshot(date: LocalDate): DailyHealthSnapshot =
        computedDatasetState.value.snapshotFor(date)

    override suspend fun getSnapshotsInRange(startDate: LocalDate, endDate: LocalDate): List<DailyHealthSnapshot> =
        computedDatasetState.value.snapshotsInRange(startDate, endDate)

    override suspend fun getWorkoutById(workoutId: String): ActivityRecord? =
        computedDatasetState.value.workoutsById[workoutId]

    private fun recompute() {
        computedDatasetState.value = ResolvedDemoDataset.build(
            vendorProfile = _vendorProfile.value,
            athleteProfile = _athleteProfile.value,
            priorityPolicy = _sourcePriorityPolicy.value,
            anchorDate = anchorDate,
            historyDays = historyDays,
            timeZone = timeZone
        )
    }

    companion object {
        const val DEFAULT_HISTORY_DAYS: Int = SyntheticDemoDataGenerator.DEFAULT_HISTORY_DAYS
        const val EXTENDED_HISTORY_DAYS: Int = SyntheticDemoDataGenerator.EXTENDED_HISTORY_DAYS
    }
}
