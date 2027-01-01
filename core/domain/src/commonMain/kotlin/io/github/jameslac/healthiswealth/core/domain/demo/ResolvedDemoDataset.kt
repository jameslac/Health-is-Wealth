package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.connection.Capability
import io.github.jameslac.healthiswealth.core.domain.connection.SyncBatchPayload
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthDataDeduplicator
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourcePriorityPolicy
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarConfidence
import io.github.jameslac.healthiswealth.core.domain.model.signals.RollingBaselineContext
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedPillar
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedSummary
import io.github.jameslac.healthiswealth.core.domain.repository.ConnectedSourceSummary
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import io.github.jameslac.healthiswealth.core.domain.scoring.DailyBiometricInputs
import io.github.jameslac.healthiswealth.core.domain.scoring.SynthesizedPillarCalculator
import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import io.github.jameslac.healthiswealth.core.domain.time.WakeDateAttribution
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toInstant

/**
 * Immutable in-memory snapshot of deduplicated and synthesized multi-day demo data backing
 * [FakeHealthRepository].
 */
internal class ResolvedDemoDataset(
    val latestDate: LocalDate,
    val snapshotsByDate: Map<LocalDate, DailyHealthSnapshot>,
    val workoutsById: Map<String, ActivityRecord>,
    val connectedSources: List<ConnectedSourceSummary>,
    private val activeCapabilities: Set<Capability>
) {
    fun snapshotFor(date: LocalDate): DailyHealthSnapshot =
        snapshotsByDate[date] ?: emptySnapshot(date, activeCapabilities)

    fun snapshotsInRange(startDate: LocalDate, endDate: LocalDate): List<DailyHealthSnapshot> {
        require(endDate >= startDate) {
            "endDate ($endDate) must be >= startDate ($startDate)."
        }
        return snapshotsByDate.values.filter { it.date in startDate..endDate }
    }

    private fun emptySnapshot(date: LocalDate, capabilities: Set<Capability>): DailyHealthSnapshot {
        val emptyPillar = SynthesizedPillar(
            score = null,
            band = PillarBand.INSUFFICIENT_DATA,
            confidence = PillarConfidence.NONE,
            headline = "No records for date"
        )
        return DailyHealthSnapshot(
            date = date,
            heartRate = null,
            hrv = null,
            primarySleep = null,
            naps = emptyList(),
            workouts = emptyList(),
            vitals = null,
            vendorMetrics = emptyList(),
            synthesized = SynthesizedSummary(
                date = date,
                recovery = emptyPillar,
                sleep = emptyPillar,
                load = emptyPillar,
                rollingContext = RollingBaselineContext()
            ),
            activeCapabilities = capabilities
        )
    }

    companion object {
        private const val SYNC_HOUR = 19

        @Suppress("LongParameterList")
        fun build(
            vendorProfile: DemoVendorProfile,
            athleteProfile: AthleteProfile,
            priorityPolicy: SourcePriorityPolicy,
            anchorDate: LocalDate,
            historyDays: Int,
            timeZone: CapturedTimeZone
        ): ResolvedDemoDataset {
            val rawBatch = SyntheticDemoDataGenerator.generateBatch(
                profile = vendorProfile,
                anchorDate = anchorDate,
                historyDays = historyDays,
                timeZone = timeZone
            )
            val dates = WakeDateAttribution.trailingCalendarDates(anchorDate, historyDays)
            val syncedAt = LocalDateTime(anchorDate.year, anchorDate.month, anchorDate.day, SYNC_HOUR, 0, 0)
                .toInstant(timeZone.utcOffset.asTimeZone())
            val sources = vendorProfile.connectedSources(syncedAt)
            val capabilities: Set<Capability> = sources.flatMapTo(linkedSetOf()) { it.capabilities }

            val deduplicatedDays = deduplicateAllDates(dates, rawBatch, priorityPolicy)
            val inputs = deduplicatedDays.map { it.input }
            val synthesizedByDate = SynthesizedPillarCalculator
                .synthesizeHistory(inputs, athleteProfile)
                .associateBy { it.date }
            val vendorByDate = rawBatch.vendorMetrics.groupBy { it.date }

            val snapshotsByDate = LinkedHashMap<LocalDate, DailyHealthSnapshot>(dates.size)
            val workoutsById = LinkedHashMap<String, ActivityRecord>()

            for (day in deduplicatedDays) {
                val input = day.input
                input.workouts.forEach { workout -> workoutsById[workout.id] = workout }
                snapshotsByDate[input.date] = DailyHealthSnapshot(
                    date = input.date,
                    heartRate = input.heartRate,
                    hrv = input.hrv,
                    primarySleep = input.primarySleep,
                    naps = input.naps,
                    workouts = input.workouts,
                    vitals = input.vitals,
                    vendorMetrics = vendorByDate[input.date].orEmpty(),
                    synthesized = synthesizedByDate.getValue(input.date),
                    activeCapabilities = capabilities,
                    deduplicatedOverlapCount = day.suppressedCount
                )
            }

            return ResolvedDemoDataset(
                latestDate = anchorDate,
                snapshotsByDate = snapshotsByDate,
                workoutsById = workoutsById,
                connectedSources = sources,
                activeCapabilities = capabilities
            )
        }

        private fun deduplicateAllDates(
            dates: List<LocalDate>,
            rawBatch: SyncBatchPayload,
            priorityPolicy: SourcePriorityPolicy
        ): List<DeduplicatedDay> {
            val hrByDate = rawBatch.heartRateSummaries.groupBy { it.date }
            val hrvByDate = rawBatch.hrvSummaries.groupBy { it.wakeDate }
            val sleepByDate = rawBatch.sleepSessions.groupBy { it.wakeDate }
            val workoutsByDate = rawBatch.workouts.groupBy { it.localDate }
            val vitalsByDate = rawBatch.dailyVitals.groupBy { it.date }

            return dates.map { date ->
                val hrDedup = HealthDataDeduplicator.selectDailyHeartRate(hrByDate[date].orEmpty(), priorityPolicy)
                val hrvDedup = HealthDataDeduplicator.selectHrvSummary(hrvByDate[date].orEmpty(), priorityPolicy)
                val sleepDedup =
                    HealthDataDeduplicator.deduplicateSleepForWakeDate(sleepByDate[date].orEmpty(), priorityPolicy)
                val workoutDedup =
                    HealthDataDeduplicator.deduplicateWorkouts(workoutsByDate[date].orEmpty(), priorityPolicy)
                val vitalsDedup =
                    HealthDataDeduplicator.selectDailyVitals(vitalsByDate[date].orEmpty(), priorityPolicy)

                DeduplicatedDay(
                    input = DailyBiometricInputs(
                        date = date,
                        heartRate = hrDedup.primary,
                        hrv = hrvDedup.primary,
                        primarySleep = sleepDedup.primarySleep,
                        naps = sleepDedup.naps,
                        workouts = workoutDedup.accepted,
                        vitals = vitalsDedup.primary
                    ),
                    suppressedCount = hrDedup.suppressedCount +
                        hrvDedup.suppressedCount +
                        sleepDedup.suppressedCount +
                        workoutDedup.suppressedCount +
                        vitalsDedup.suppressedCount
                )
            }
        }

        private data class DeduplicatedDay(val input: DailyBiometricInputs, val suppressedCount: Int)
    }
}
