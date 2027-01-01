package io.github.jameslac.healthiswealth.core.domain.demo

import io.github.jameslac.healthiswealth.core.domain.connection.Capability
import io.github.jameslac.healthiswealth.core.domain.connection.ConnectionStatus
import io.github.jameslac.healthiswealth.core.domain.model.provenance.HealthSourceIds
import io.github.jameslac.healthiswealth.core.domain.model.provenance.SourceKind
import io.github.jameslac.healthiswealth.core.domain.repository.ConnectedSourceSummary
import kotlin.time.Instant

/**
 * Switchable synthetic wearable profiles supported by `FakeHealthRepository` during Demo Data Mode,
 * UI previews, and automated tests.
 *
 * Strictly fabricated: zero personal exports or real user health records are used.
 */
enum class DemoVendorProfile(val id: String, val displayName: String, val description: String) {
    /**
     * Garmin Connect Personal API simulation: Tier 1 biometrics, `.FIT`-style workout streams,
     * continuous 24-hour intraday `Body Battery` curve, and daily `Stress`.
     */
    GARMIN(
        id = "garmin",
        displayName = "Garmin Connect",
        description = "Tier 1 biometrics + .FIT workout streams + continuous Body Battery & Stress."
    ),

    /**
     * Polar AccessLink v3 simulation: Tier 1 biometrics, structured HR-zone workouts, morning
     * `Nightly Recharge`, `ANS Charge` (-10 to +10), `Sleep Charge`, and `Cardio Load`.
     */
    POLAR(
        id = "polar",
        displayName = "Polar Flow",
        description = "Tier 1 biometrics + Nightly Recharge, ANS Charge, Sleep Charge & Cardio Load."
    ),

    /**
     * Google Health (Pixel Watch / Fitbit) simulation: Tier 1 biometrics, `Daily Readiness Score`,
     * daily `Cardio Load` toward a personalized weekly cardio target, `Sleep Score`, and `Resilience`.
     */
    GOOGLE_HEALTH(
        id = "google_health",
        displayName = "Google Health",
        description = "Pixel Watch / Fitbit Tier 1 biometrics + Daily Readiness, Cardio Load, Sleep Score & Resilience."
    ),

    /**
     * Apple HealthKit simulation: rich on-device Tier 1 raw biometrics and workouts with **zero**
     * Tier 2 vendor-native metrics, exercising pure App-Synthesized Pillar views.
     */
    APPLE_HEALTH(
        id = "apple_health",
        displayName = "Apple HealthKit (Raw Only)",
        description = "On-device Tier 1 raw biometrics & workouts with zero vendor-native Tier 2 scores."
    ),

    /**
     * Concurrent Garmin Personal API + Apple HealthKit feeds containing mirrored workouts,
     * overlapping daily steps, and duplicate sleep summaries resolved live by `SourcePriorityPolicy`.
     */
    GARMIN_AND_APPLE_HEALTH_OVERLAP(
        id = "garmin_apple_overlap",
        displayName = "Garmin + Apple Health (Multi-Source Overlap)",
        description = "Concurrent Garmin and mirrored Apple Health feeds exercising multi-source deduplication."
    );

    internal fun connectedSources(lastSyncedAt: Instant): List<ConnectedSourceSummary> = when (this) {
        GARMIN -> listOf(garminSourceSummary(lastSyncedAt))
        POLAR -> listOf(polarSourceSummary(lastSyncedAt))
        GOOGLE_HEALTH -> listOf(googleHealthSourceSummary(lastSyncedAt))
        APPLE_HEALTH -> listOf(appleHealthSourceSummary(lastSyncedAt))
        GARMIN_AND_APPLE_HEALTH_OVERLAP -> listOf(
            garminSourceSummary(lastSyncedAt),
            appleHealthSourceSummary(lastSyncedAt)
        )
    }

    companion object {
        val GARMIN_CAPABILITIES: Set<Capability> = setOf(
            Capability.TIER1_CONTINUOUS_HEART_RATE,
            Capability.TIER1_RESTING_HEART_RATE,
            Capability.TIER1_OVERNIGHT_HRV,
            Capability.TIER1_SLEEP_STAGES,
            Capability.TIER1_WORKOUTS,
            Capability.TIER1_WORKOUT_STREAMS,
            Capability.TIER1_DAILY_STEPS_AND_CALORIES,
            Capability.TIER1_SPO2_AND_RESPIRATION,
            Capability.TIER1_SKIN_TEMPERATURE_DELTA,
            Capability.SUPPORTS_CONTINUOUS_ENERGY,
            Capability.SUPPORTS_DAILY_STRESS
        )

        val POLAR_CAPABILITIES: Set<Capability> = setOf(
            Capability.TIER1_CONTINUOUS_HEART_RATE,
            Capability.TIER1_RESTING_HEART_RATE,
            Capability.TIER1_OVERNIGHT_HRV,
            Capability.TIER1_SLEEP_STAGES,
            Capability.TIER1_WORKOUTS,
            Capability.TIER1_WORKOUT_STREAMS,
            Capability.TIER1_DAILY_STEPS_AND_CALORIES,
            Capability.TIER1_SPO2_AND_RESPIRATION,
            Capability.SUPPORTS_NIGHTLY_RECHARGE,
            Capability.SUPPORTS_VENDOR_SLEEP_SCORE,
            Capability.SUPPORTS_VENDOR_CARDIO_LOAD
        )

        val GOOGLE_HEALTH_CAPABILITIES: Set<Capability> = setOf(
            Capability.TIER1_CONTINUOUS_HEART_RATE,
            Capability.TIER1_RESTING_HEART_RATE,
            Capability.TIER1_OVERNIGHT_HRV,
            Capability.TIER1_SLEEP_STAGES,
            Capability.TIER1_WORKOUTS,
            Capability.TIER1_DAILY_STEPS_AND_CALORIES,
            Capability.TIER1_SPO2_AND_RESPIRATION,
            Capability.TIER1_SKIN_TEMPERATURE_DELTA,
            Capability.SUPPORTS_DAILY_READINESS,
            Capability.SUPPORTS_VENDOR_CARDIO_LOAD,
            Capability.SUPPORTS_VENDOR_SLEEP_SCORE,
            Capability.SUPPORTS_VENDOR_RESILIENCE
        )

        val APPLE_HEALTH_CAPABILITIES: Set<Capability> = setOf(
            Capability.TIER1_CONTINUOUS_HEART_RATE,
            Capability.TIER1_RESTING_HEART_RATE,
            Capability.TIER1_OVERNIGHT_HRV,
            Capability.TIER1_SLEEP_STAGES,
            Capability.TIER1_WORKOUTS,
            Capability.TIER1_DAILY_STEPS_AND_CALORIES,
            Capability.TIER1_SPO2_AND_RESPIRATION,
            Capability.TIER1_SKIN_TEMPERATURE_DELTA
        )

        private fun garminSourceSummary(syncedAt: Instant) = ConnectedSourceSummary(
            sourceId = HealthSourceIds.GARMIN_PERSONAL,
            displayName = "Garmin Connect (Synthetic Demo)",
            sourceKind = SourceKind.DIRECT_VENDOR,
            capabilities = GARMIN_CAPABILITIES,
            status = ConnectionStatus.Connected(
                accountLabel = "Synthetic Forerunner 965",
                lastVerifiedAt = syncedAt
            ),
            lastSyncedAt = syncedAt
        )

        private fun polarSourceSummary(syncedAt: Instant) = ConnectedSourceSummary(
            sourceId = HealthSourceIds.POLAR,
            displayName = "Polar AccessLink (Synthetic Demo)",
            sourceKind = SourceKind.DIRECT_VENDOR,
            capabilities = POLAR_CAPABILITIES,
            status = ConnectionStatus.Connected(
                accountLabel = "Synthetic Vantage V3",
                lastVerifiedAt = syncedAt
            ),
            lastSyncedAt = syncedAt
        )

        private fun googleHealthSourceSummary(syncedAt: Instant) = ConnectedSourceSummary(
            sourceId = HealthSourceIds.GOOGLE_HEALTH,
            displayName = "Google Health (Synthetic Demo)",
            sourceKind = SourceKind.DIRECT_VENDOR,
            capabilities = GOOGLE_HEALTH_CAPABILITIES,
            status = ConnectionStatus.Connected(
                accountLabel = "Synthetic Pixel Watch 4",
                lastVerifiedAt = syncedAt
            ),
            lastSyncedAt = syncedAt
        )

        private fun appleHealthSourceSummary(syncedAt: Instant) = ConnectedSourceSummary(
            sourceId = HealthSourceIds.APPLE_HEALTH,
            displayName = "Apple HealthKit (Synthetic Demo)",
            sourceKind = SourceKind.OS_AGGREGATOR,
            capabilities = APPLE_HEALTH_CAPABILITIES,
            status = ConnectionStatus.Connected(
                accountLabel = "Synthetic Apple Watch",
                lastVerifiedAt = syncedAt
            ),
            lastSyncedAt = syncedAt
        )
    }
}
