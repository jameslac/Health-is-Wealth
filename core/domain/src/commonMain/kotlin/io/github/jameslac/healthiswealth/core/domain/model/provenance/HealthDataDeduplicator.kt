package io.github.jameslac.healthiswealth.core.domain.model.provenance

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyHeartRateSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.HrvSummary
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.WorkoutType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Result of resolving overlapping multi-source records for a single metric slot.
 */
data class SingleRecordDeduplication<out T>(val primary: T?, val suppressedCount: Int = 0)

/**
 * Result of resolving overlapping multi-source list records (such as workouts or naps).
 */
data class ListRecordDeduplication<out T>(val accepted: List<T>, val suppressedCount: Int = 0)

/**
 * Resolved sleep sessions for a single wake date, separating the winning primary overnight sleep
 * from deduplicated daytime naps.
 */
data class SleepDayDeduplication(
    val primarySleep: SleepSession?,
    val naps: List<SleepSession>,
    val suppressedCount: Int = 0
)

/**
 * Deterministic multi-source deduplication engine shared by `FakeHealthRepository` (Milestone 1)
 * and `LocalHealthRepository` (Milestone 2).
 *
 * Prevents double-counted steps, active calories, sleep sessions, and mirrored workouts when
 * multiple connections overlap (for example, Garmin Connect or Google Health writing sessions into
 * Apple HealthKit or Android Health Connect).
 */
object HealthDataDeduplicator {
    private const val MIN_OVERLAP_FRACTION = 0.60
    private const val MAX_START_TIME_DIFF_SECONDS = 300L
    private const val MIN_DURATION_SIMILARITY_RATIO = 0.80
    private const val NAP_MAX_START_DIFF_SECONDS = 600L
    private const val NAP_MIN_OVERLAP_FRACTION = 0.50

    fun selectDailyHeartRate(
        candidates: List<DailyHeartRateSummary>,
        policy: SourcePriorityPolicy = SourcePriorityPolicy.DEFAULT
    ): SingleRecordDeduplication<DailyHeartRateSummary> =
        selectTopByPriority(candidates, MetricDomain.HEART_RATE, policy) { it.provenance }

    fun selectHrvSummary(
        candidates: List<HrvSummary>,
        policy: SourcePriorityPolicy = SourcePriorityPolicy.DEFAULT
    ): SingleRecordDeduplication<HrvSummary> =
        selectTopByPriority(candidates, MetricDomain.HRV, policy) { it.provenance }

    fun selectDailyVitals(
        candidates: List<DailyVitals>,
        policy: SourcePriorityPolicy = SourcePriorityPolicy.DEFAULT
    ): SingleRecordDeduplication<DailyVitals> =
        selectTopByPriority(candidates, MetricDomain.DAILY_VITALS, policy) { it.provenance }

    /**
     * Resolves primary overnight sleep and daytime naps for a single wake date according to
     * [MetricDomain.SLEEP] source priority.
     */
    fun deduplicateSleepForWakeDate(
        candidates: List<SleepSession>,
        policy: SourcePriorityPolicy = SourcePriorityPolicy.DEFAULT
    ): SleepDayDeduplication {
        if (candidates.isEmpty()) {
            return SleepDayDeduplication(primarySleep = null, naps = emptyList(), suppressedCount = 0)
        }
        val uniqueExternal = collapseExactExternalDuplicates(candidates) { it.provenance }
        val exactDuplicatesRemoved = candidates.size - uniqueExternal.size

        val (primaryCandidates, napCandidates) = uniqueExternal.partition { it.isPrimarySleep }
        val primarySorted = primaryCandidates.sortedWith { left, right ->
            policy.comparePriority(left.provenance, right.provenance, MetricDomain.SLEEP)
        }
        val winningPrimary = primarySorted.firstOrNull()
        val suppressedPrimaries = (primarySorted.size - 1).coerceAtLeast(0)

        val napSorted = napCandidates.sortedWith { left, right ->
            val priority = policy.comparePriority(left.provenance, right.provenance, MetricDomain.SLEEP)
            if (priority != 0) priority else left.startTime.compareTo(right.startTime)
        }
        val acceptedNaps = mutableListOf<SleepSession>()
        var suppressedNaps = 0
        for (nap in napSorted) {
            val overlapsPrimary = winningPrimary != null &&
                temporalOverlapFraction(
                    nap.startTime.epochSeconds,
                    nap.endTime.epochSeconds,
                    winningPrimary.startTime.epochSeconds,
                    winningPrimary.endTime.epochSeconds
                ) >=
                NAP_MIN_OVERLAP_FRACTION
            val overlapsAcceptedNap = acceptedNaps.any { existing ->
                existing.provenance.sourceId != nap.provenance.sourceId &&
                    isOverlappingNap(existing, nap)
            }
            if (overlapsPrimary || overlapsAcceptedNap) {
                suppressedNaps += 1
            } else {
                acceptedNaps += nap
            }
        }

        return SleepDayDeduplication(
            primarySleep = winningPrimary,
            naps = acceptedNaps.sortedBy { it.startTime },
            suppressedCount = exactDuplicatesRemoved + suppressedPrimaries + suppressedNaps
        )
    }

    /**
     * Resolves overlapping workouts across multiple wearable sources while preserving distinct
     * back-to-back sessions (such as brick workouts) recorded by the same source.
     */
    fun deduplicateWorkouts(
        candidates: List<ActivityRecord>,
        policy: SourcePriorityPolicy = SourcePriorityPolicy.DEFAULT
    ): ListRecordDeduplication<ActivityRecord> {
        if (candidates.size <= 1) {
            return ListRecordDeduplication(accepted = candidates, suppressedCount = 0)
        }
        val uniqueExternal = collapseExactExternalDuplicates(candidates) { it.provenance }
        val exactDuplicatesRemoved = candidates.size - uniqueExternal.size

        val prioritySorted = uniqueExternal.sortedWith { left, right ->
            val priority = policy.comparePriority(left.provenance, right.provenance, MetricDomain.WORKOUTS)
            if (priority != 0) priority else left.startTime.compareTo(right.startTime)
        }

        val accepted = mutableListOf<ActivityRecord>()
        var crossSourceSuppressed = 0
        for (candidate in prioritySorted) {
            val duplicatesAccepted = accepted.any { winner ->
                isCrossSourceDuplicateWorkout(winner = winner, candidate = candidate)
            }
            if (duplicatesAccepted) {
                crossSourceSuppressed += 1
            } else {
                accepted += candidate
            }
        }

        return ListRecordDeduplication(
            accepted = accepted.sortedBy { it.startTime },
            suppressedCount = exactDuplicatesRemoved + crossSourceSuppressed
        )
    }

    fun isCrossSourceDuplicateWorkout(winner: ActivityRecord, candidate: ActivityRecord): Boolean {
        val isDistinctCompatible = winner.provenance.sourceId != candidate.provenance.sourceId &&
            areCompatibleWorkoutTypes(winner.workoutType, candidate.workoutType)
        if (!isDistinctCompatible) {
            return false
        }
        val overlapFraction = temporalOverlapFraction(
            startA = winner.startTime.epochSeconds,
            endA = winner.endTime.epochSeconds,
            startB = candidate.startTime.epochSeconds,
            endB = candidate.endTime.epochSeconds
        )
        val startDiffSeconds = abs(winner.startTime.epochSeconds - candidate.startTime.epochSeconds)
        val minDuration = min(winner.durationSeconds, candidate.durationSeconds)
        val maxDuration = max(winner.durationSeconds, candidate.durationSeconds).coerceAtLeast(1L)
        val durationSimilarity = minDuration.toDouble() / maxDuration.toDouble()
        return overlapFraction >= MIN_OVERLAP_FRACTION ||
            (
                startDiffSeconds <= MAX_START_TIME_DIFF_SECONDS &&
                    durationSimilarity >= MIN_DURATION_SIMILARITY_RATIO
                )
    }

    private fun areCompatibleWorkoutTypes(left: WorkoutType, right: WorkoutType): Boolean =
        left == right || left == WorkoutType.OTHER || right == WorkoutType.OTHER

    private fun isOverlappingNap(existing: SleepSession, candidate: SleepSession): Boolean {
        val overlap = temporalOverlapFraction(
            startA = existing.startTime.epochSeconds,
            endA = existing.endTime.epochSeconds,
            startB = candidate.startTime.epochSeconds,
            endB = candidate.endTime.epochSeconds
        )
        val startDiff = abs(existing.startTime.epochSeconds - candidate.startTime.epochSeconds)
        return overlap >= NAP_MIN_OVERLAP_FRACTION || startDiff <= NAP_MAX_START_DIFF_SECONDS
    }

    private fun temporalOverlapFraction(startA: Long, endA: Long, startB: Long, endB: Long): Double {
        val overlapStart = max(startA, startB)
        val overlapEnd = min(endA, endB)
        val overlapSeconds = (overlapEnd - overlapStart).coerceAtLeast(0L)
        if (overlapSeconds == 0L) return 0.0
        val shorterWindow = min((endA - startA).coerceAtLeast(1L), (endB - startB).coerceAtLeast(1L))
        return overlapSeconds.toDouble() / shorterWindow.toDouble()
    }

    private fun <T> selectTopByPriority(
        candidates: List<T>,
        domain: MetricDomain,
        policy: SourcePriorityPolicy,
        provenanceOf: (T) -> DataProvenance
    ): SingleRecordDeduplication<T> {
        if (candidates.isEmpty()) {
            return SingleRecordDeduplication(primary = null, suppressedCount = 0)
        }
        val sorted = candidates.sortedWith { left, right ->
            policy.comparePriority(provenanceOf(left), provenanceOf(right), domain)
        }
        return SingleRecordDeduplication(
            primary = sorted.first(),
            suppressedCount = sorted.size - 1
        )
    }

    private fun <T> collapseExactExternalDuplicates(records: List<T>, provenanceOf: (T) -> DataProvenance): List<T> {
        val result = mutableListOf<T>()
        val keyedWinners = linkedMapOf<Pair<String, String>, T>()
        for (record in records) {
            val provenance = provenanceOf(record)
            val externalId = provenance.externalRecordId
            if (externalId == null) {
                result += record
            } else {
                val key = provenance.sourceId to externalId
                val existing = keyedWinners[key]
                if (existing == null || provenance.capturedAt > provenanceOf(existing).capturedAt) {
                    keyedWinners[key] = record
                }
            }
        }
        result.addAll(keyedWinners.values)
        return result
    }
}
