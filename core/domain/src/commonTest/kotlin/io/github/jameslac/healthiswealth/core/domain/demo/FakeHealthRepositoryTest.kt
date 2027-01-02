package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.connection.Capability
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthSourceIds
import io.github.jameslac.healthiswealth.core.domain.model.provenance.MetricDomain
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourcePriorityPolicy
import io.github.jameslac.healthiswealth.core.domain.model.signals.VendorMetricKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

class FakeHealthRepositoryTest {

    @Test
    fun `generates deterministic 30-day history across two independent repository instances`() = runTest {
        val anchor = LocalDate(2027, 1, 1)
        val start = anchor.minus(29, DateTimeUnit.DAY)
        val repoA = FakeHealthRepository(initialVendorProfile = DemoVendorProfile.GARMIN, anchorDate = anchor)
        val repoB = FakeHealthRepository(initialVendorProfile = DemoVendorProfile.GARMIN, anchorDate = anchor)

        val rangeA = repoA.getSnapshotsInRange(start, anchor)
        val rangeB = repoB.getSnapshotsInRange(start, anchor)

        assertEquals(30, rangeA.size)
        assertEquals(rangeA, rangeB)

        val today = rangeA.last()
        assertEquals(anchor, today.date)
        assertNotNull(today.synthesized.recovery.score)
        assertNotNull(today.synthesized.sleep.score)
        assertNotNull(today.synthesized.load.score)
        assertTrue(today.workouts.isNotEmpty())
        assertNotNull(repoA.getWorkoutById(today.workouts.first().id))
    }

    @Test
    fun `switching across Garmin Polar Google Health and Apple Health updates capabilities and vendor metrics`() =
        runTest {
            val anchor = LocalDate(2027, 1, 1)
            val repo = FakeHealthRepository(initialVendorProfile = DemoVendorProfile.GARMIN, anchorDate = anchor)

            // 1. Garmin: continuous intraday Body Battery + Stress
            val garminToday = repo.observeDailySnapshot(anchor).first()
            assertTrue(Capability.SUPPORTS_CONTINUOUS_ENERGY in garminToday.activeCapabilities)
            val bodyBattery = garminToday.vendorMetrics.firstOrNull {
                it.kind == VendorMetricKind.GARMIN_BODY_BATTERY
            }
            assertNotNull(bodyBattery)
            assertEquals(25, bodyBattery.intradaySeries.size)

            // 2. Polar: Nightly Recharge + ANS Charge + Sleep Charge + Cardio Load
            repo.setVendorProfile(DemoVendorProfile.POLAR)
            val polarToday = repo.observeDailySnapshot(anchor).first()
            assertTrue(Capability.SUPPORTS_NIGHTLY_RECHARGE in polarToday.activeCapabilities)
            assertFalse(Capability.SUPPORTS_CONTINUOUS_ENERGY in polarToday.activeCapabilities)
            assertTrue(polarToday.vendorMetrics.any { it.kind == VendorMetricKind.POLAR_NIGHTLY_RECHARGE })
            assertTrue(polarToday.vendorMetrics.any { it.kind == VendorMetricKind.POLAR_ANS_CHARGE })
            assertNull(polarToday.vitals?.skinTemperatureDeltaCelsius)

            // 3. Google Health: Daily Readiness + Cardio Load (with weekly target metadata) + Sleep Score + Resilience
            repo.setVendorProfile(DemoVendorProfile.GOOGLE_HEALTH)
            val googleToday = repo.observeDailySnapshot(anchor).first()
            assertTrue(Capability.SUPPORTS_DAILY_READINESS in googleToday.activeCapabilities)
            assertTrue(Capability.SUPPORTS_VENDOR_CARDIO_LOAD in googleToday.activeCapabilities)
            assertTrue(Capability.SUPPORTS_VENDOR_RESILIENCE in googleToday.activeCapabilities)
            val googleCardioLoad = googleToday.vendorMetrics.firstOrNull {
                it.kind == VendorMetricKind.GOOGLE_CARDIO_LOAD
            }
            assertNotNull(googleCardioLoad)
            assertEquals("420", googleCardioLoad.metadata["weeklyTargetLow"])
            assertEquals("560", googleCardioLoad.metadata["weeklyTargetHigh"])

            // 4. Apple Health: raw Tier 1 biometrics only, zero VendorMetrics, synthesized pillars still populated
            repo.setVendorProfile(DemoVendorProfile.APPLE_HEALTH)
            val appleToday = repo.observeDailySnapshot(anchor).first()
            assertTrue(appleToday.vendorMetrics.isEmpty())
            assertNotNull(appleToday.synthesized.recovery.score)
            assertNotNull(appleToday.synthesized.sleep.score)
            assertNotNull(appleToday.synthesized.load.score)
        }

    @Test
    fun `multi-source overlap profile deduplicates mirrored records and responds to priority overrides`() = runTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(
            initialVendorProfile = DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP,
            anchorDate = anchor
        )

        val defaultSnapshot = repo.getDailySnapshot(anchor)
        assertEquals(2, repo.getConnectedSources().size)
        assertEquals(1, defaultSnapshot.workouts.size)
        assertTrue(defaultSnapshot.deduplicatedOverlapCount >= 3)
        assertEquals(HealthSourceIds.GARMIN_PERSONAL, defaultSnapshot.workouts.single().provenance.sourceId)
        assertEquals(HealthSourceIds.GARMIN_PERSONAL, defaultSnapshot.vitals?.provenance?.sourceId)

        // Override DAILY_VITALS to prefer Apple Health steps while keeping Garmin for WORKOUTS
        repo.setSourcePriorityPolicy(
            SourcePriorityPolicy(
                domainOverrides = mapOf(
                    MetricDomain.DAILY_VITALS to listOf(
                        HealthSourceIds.APPLE_HEALTH,
                        HealthSourceIds.GARMIN_PERSONAL
                    )
                )
            )
        )
        val overriddenSnapshot = repo.observeDailySnapshot(anchor).first()
        assertEquals(HealthSourceIds.APPLE_HEALTH, overriddenSnapshot.vitals?.provenance?.sourceId)
        assertEquals(HealthSourceIds.GARMIN_PERSONAL, overriddenSnapshot.workouts.single().provenance.sourceId)
    }

    @Test
    fun `out-of-window date returns graceful empty snapshot with null pillar scores`() = runTest {
        val repo = FakeHealthRepository(anchorDate = LocalDate(2027, 1, 1))
        val farPast = repo.getDailySnapshot(LocalDate(2025, 6, 15))
        assertNull(farPast.synthesized.recovery.score)
        assertNull(farPast.primarySleep)
        assertTrue(farPast.workouts.isEmpty())
    }

    @Test
    fun `extended 90-day history preserves anchor physiology nap day and exact ultradian sleep stage sums`() = runTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo30 = FakeHealthRepository(anchorDate = anchor, historyDays = FakeHealthRepository.DEFAULT_HISTORY_DAYS)
        val repo90 = FakeHealthRepository(anchorDate = anchor, historyDays = FakeHealthRepository.EXTENDED_HISTORY_DAYS)

        val range90 = repo90.getSnapshotsInRange(anchor.minus(89, DateTimeUnit.DAY), anchor)
        assertEquals(90, range90.size)

        // Anchor day, Dec 28 nap day, and Dec 24 overreach day keep identical raw biometrics across 30d and 90d
        for (checkDate in listOf(anchor, LocalDate(2026, 12, 28), LocalDate(2026, 12, 24))) {
            val s30 = repo30.getDailySnapshot(checkDate)
            val s90 = repo90.getDailySnapshot(checkDate)
            assertEquals(s30.hrv?.overnightRmssdMillis, s90.hrv?.overnightRmssdMillis)
            assertEquals(s30.heartRate?.restingHrBpm, s90.heartRate?.restingHrBpm)
            assertEquals(s30.primarySleep?.totalSleepSeconds, s90.primarySleep?.totalSleepSeconds)
            assertEquals(s30.naps.size, s90.naps.size)
        }

        // Ultradian sleep intervals cover multiple cycles and sum strictly to stageBreakdown + inBedSeconds
        val sleep = assertNotNull(repo90.getDailySnapshot(anchor).primarySleep)
        assertTrue(sleep.stages.size >= 10)
        assertEquals(sleep.inBedSeconds, sleep.stages.sumOf { it.durationSeconds })
    }
}
