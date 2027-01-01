package io.github.jameslac.healthiswealth.core.domain.time

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.ActivityRecord
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.DailyVitals
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.SleepSession
import io.github.jameslac.healthiswealth.core.domain.model.biometrics.WorkoutType
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.PinnableTabDestination
import io.github.jameslac.healthiswealth.core.domain.model.provenance.DataProvenance
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthDataDeduplicator
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthSourceIds
import io.github.jameslac.healthiswealth.core.domain.model.provenance.MetricDomain
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourceKind
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourcePriorityPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class TimeAndProvenanceTest {

    @Test
    fun `spring forward DST sleep preserves exact physical duration and wake date`() {
        // US Pacific springs forward on 2027-03-14 at 02:00 PST (-08:00) -> 03:00 PDT (-07:00).
        // 23:00 PST (07:00Z) to 07:30 PDT (14:30Z) is 7h 30m of real elapsed time (not 8h 30m).
        val start = Instant.parse("2027-03-14T07:00:00Z")
        val end = Instant.parse("2027-03-14T14:30:00Z")
        val startZone = CapturedTimeZone.fromZoneAt(start, "America/Los_Angeles")
        val endZone = CapturedTimeZone.fromZoneAt(end, "America/Los_Angeles")

        assertEquals(-28_800, startZone.utcOffsetSeconds)
        assertEquals(-25_200, endZone.utcOffsetSeconds)

        val session = SleepSession(
            id = "sleep-dst-spring",
            startTime = start,
            endTime = end,
            startTimeZone = startZone,
            endTimeZone = endZone,
            totalSleepSeconds = 25_200L,
            provenance = DataProvenance(
                sourceId = HealthSourceIds.GARMIN_PERSONAL,
                capturedAt = end,
                timeZone = endZone
            )
        )

        assertEquals(LocalDate(2027, 3, 14), session.wakeDate)
        assertEquals(27_000L, session.elapsedWindowSeconds)
    }

    @Test
    fun `fall back DST sleep preserves 25 hour night physical duration and calendar baseline window`() {
        // US Pacific falls back on 2027-11-07 at 02:00 PDT (-07:00) -> 01:00 PST (-08:00).
        // 23:30 PDT (06:30Z) to 06:30 PST (14:30Z) is 8h 00m of physical time (not 7h 00m).
        val start = Instant.parse("2027-11-07T06:30:00Z")
        val end = Instant.parse("2027-11-07T14:30:00Z")
        val startZone = CapturedTimeZone.fromZoneAt(start, "America/Los_Angeles")
        val endZone = CapturedTimeZone.fromZoneAt(end, "America/Los_Angeles")

        val session = SleepSession(
            id = "sleep-dst-fall",
            startTime = start,
            endTime = end,
            startTimeZone = startZone,
            endTimeZone = endZone,
            totalSleepSeconds = 27_600L,
            provenance = DataProvenance(
                sourceId = HealthSourceIds.POLAR,
                capturedAt = end,
                timeZone = endZone
            )
        )

        assertEquals(LocalDate(2027, 11, 7), session.wakeDate)
        assertEquals(28_800L, session.elapsedWindowSeconds)

        val prior7 = WakeDateAttribution.priorCalendarDates(LocalDate(2027, 11, 9), windowDays = 7)
        assertEquals(7, prior7.size)
        assertEquals(LocalDate(2027, 11, 2), prior7.first())
        assertEquals(LocalDate(2027, 11, 8), prior7.last())
    }

    @Test
    fun `eastbound cross-timezone flight attributes sleep to destination wake date`() {
        // Depart SFO at 2027-05-10 19:00 PDT (-07:00 -> 2027-05-11T02:00:00Z),
        // wake landing in London at 2027-05-11 09:30 BST (+01:00 -> 2027-05-11T08:30:00Z).
        val sleepOnset = Instant.parse("2027-05-11T02:00:00Z")
        val wake = Instant.parse("2027-05-11T08:30:00Z")
        val departureZone = CapturedTimeZone.fromOffsetHours(-7, "America/Los_Angeles")
        val arrivalZone = CapturedTimeZone.fromOffsetHours(1, "Europe/London")

        assertEquals(LocalDate(2027, 5, 10), departureZone.localDateAt(sleepOnset))
        assertEquals(LocalDate(2027, 5, 11), WakeDateAttribution.attributeToWakeDate(wake, arrivalZone))
    }

    @Test
    fun `unknown IANA timezone falls back cleanly to recorded UTC offset`() {
        val zone = CapturedTimeZone(utcOffsetSeconds = 19_800, ianaZoneId = "Unknown/Future_Zone")
        assertEquals("+05:30", zone.formattedOffset)
        assertNotNull(zone.resolveTimeZone())
        assertEquals(
            LocalDate(2027, 1, 2),
            zone.localDateAt(Instant.parse("2027-01-01T20:00:00Z"))
        )
    }

    @Test
    fun `workout deduplicator suppresses mirrored aggregator duplicates and respects domain overrides`() {
        val tz = CapturedTimeZone.fromOffsetHours(-8, "America/Los_Angeles")
        val captured = Instant.parse("2027-01-01T18:00:00Z")
        val garminRun = ActivityRecord(
            id = "garmin-run-1",
            workoutType = WorkoutType.RUNNING,
            title = "Threshold Run",
            startTime = Instant.parse("2027-01-01T15:00:00Z"),
            endTime = Instant.parse("2027-01-01T15:48:00Z"),
            distanceMeters = 9_500.0,
            averageHrBpm = 165,
            provenance = DataProvenance(
                sourceId = HealthSourceIds.GARMIN_PERSONAL,
                externalRecordId = "g-101",
                capturedAt = captured,
                timeZone = tz,
                sourceKind = SourceKind.DIRECT_VENDOR
            )
        )
        val mirroredHealthKitRun = ActivityRecord(
            id = "hk-run-1",
            workoutType = WorkoutType.OTHER,
            title = "Running",
            startTime = Instant.parse("2027-01-01T15:00:45Z"),
            endTime = Instant.parse("2027-01-01T15:48:15Z"),
            distanceMeters = 9_480.0,
            averageHrBpm = 164,
            provenance = DataProvenance(
                sourceId = HealthSourceIds.APPLE_HEALTH,
                externalRecordId = "hk-uuid-99",
                capturedAt = captured,
                timeZone = tz,
                sourceKind = SourceKind.OS_AGGREGATOR,
                originAppOrDevice = "com.garmin.connect.mobile"
            )
        )

        val defaultDedup = HealthDataDeduplicator.deduplicateWorkouts(
            listOf(mirroredHealthKitRun, garminRun)
        )
        assertEquals(1, defaultDedup.accepted.size)
        assertEquals(1, defaultDedup.suppressedCount)
        assertEquals(HealthSourceIds.GARMIN_PERSONAL, defaultDedup.accepted.single().provenance.sourceId)

        val overridePolicy = SourcePriorityPolicy(
            domainOverrides = mapOf(
                MetricDomain.WORKOUTS to listOf(HealthSourceIds.APPLE_HEALTH, HealthSourceIds.GARMIN_PERSONAL)
            )
        )
        val overriddenDedup = HealthDataDeduplicator.deduplicateWorkouts(
            listOf(mirroredHealthKitRun, garminRun),
            policy = overridePolicy
        )
        assertEquals(1, overriddenDedup.accepted.size)
        assertEquals(HealthSourceIds.APPLE_HEALTH, overriddenDedup.accepted.single().provenance.sourceId)
    }

    @Test
    fun `workout deduplicator preserves back-to-back brick sessions from same wearable source`() {
        val tz = CapturedTimeZone.UTC
        val captured = Instant.parse("2027-01-01T12:00:00Z")
        val bike = ActivityRecord(
            id = "brick-bike",
            workoutType = WorkoutType.CYCLING,
            title = "Brick Ride",
            startTime = Instant.parse("2027-01-01T08:00:00Z"),
            endTime = Instant.parse("2027-01-01T09:15:00Z"),
            provenance = DataProvenance(
                sourceId = HealthSourceIds.GARMIN_PERSONAL,
                externalRecordId = "g-bike",
                capturedAt = captured,
                timeZone = tz
            )
        )
        val runOffBike = ActivityRecord(
            id = "brick-run",
            workoutType = WorkoutType.RUNNING,
            title = "Brick Transition Run",
            startTime = Instant.parse("2027-01-01T09:17:00Z"),
            endTime = Instant.parse("2027-01-01T09:47:00Z"),
            provenance = DataProvenance(
                sourceId = HealthSourceIds.GARMIN_PERSONAL,
                externalRecordId = "g-run",
                capturedAt = captured,
                timeZone = tz
            )
        )

        val dedup = HealthDataDeduplicator.deduplicateWorkouts(listOf(runOffBike, bike))
        assertEquals(listOf("brick-bike", "brick-run"), dedup.accepted.map { it.id })
        assertEquals(0, dedup.suppressedCount)
    }

    @Test
    fun `daily vitals deduplicator never sums overlapping step counts`() {
        val tz = CapturedTimeZone.UTC
        val captured = Instant.parse("2027-01-01T20:00:00Z")
        val date = LocalDate(2027, 1, 1)
        val googleSteps = DailyVitals(
            date = date,
            steps = 10_400,
            activeCaloriesKcal = 520.0,
            provenance = DataProvenance(
                sourceId = HealthSourceIds.GOOGLE_HEALTH,
                capturedAt = captured,
                timeZone = tz,
                sourceKind = SourceKind.DIRECT_VENDOR
            )
        )
        val healthConnectSteps = DailyVitals(
            date = date,
            steps = 10_385,
            activeCaloriesKcal = 518.0,
            provenance = DataProvenance(
                sourceId = HealthSourceIds.HEALTH_CONNECT,
                capturedAt = captured,
                timeZone = tz,
                sourceKind = SourceKind.OS_AGGREGATOR
            )
        )

        val resolved = HealthDataDeduplicator.selectDailyVitals(listOf(healthConnectSteps, googleSteps))
        assertEquals(10_400, resolved.primary?.steps)
        assertEquals(1, resolved.suppressedCount)
    }

    @Test
    fun `athlete profile enforces 1 to 3 distinct customizable middle tab slots`() {
        val validThreeMiddle = AthleteProfile(
            customMiddleTabDestinations = listOf(
                PinnableTabDestination.TRENDS,
                PinnableTabDestination.WORKOUT_LOG,
                PinnableTabDestination.AI_COACH
            )
        )
        assertEquals(3, validThreeMiddle.customMiddleTabDestinations.size)
        assertEquals(5, validThreeMiddle.resolvedHeartRateZones().zones.size)

        assertFailsWith<IllegalArgumentException> {
            AthleteProfile(customMiddleTabDestinations = emptyList())
        }
        assertFailsWith<IllegalArgumentException> {
            AthleteProfile(
                customMiddleTabDestinations = listOf(
                    PinnableTabDestination.TRENDS,
                    PinnableTabDestination.WORKOUT_LOG,
                    PinnableTabDestination.AI_COACH,
                    PinnableTabDestination.CHALLENGES
                )
            )
        }
        assertFailsWith<IllegalArgumentException> {
            AthleteProfile(
                customMiddleTabDestinations = listOf(
                    PinnableTabDestination.TRENDS,
                    PinnableTabDestination.TRENDS
                )
            )
        }
    }
}
