package io.github.jameslac.healthiswealth.core.domain.model.profile

import kotlin.math.roundToInt

enum class DistanceUnit {
    KILOMETERS,
    MILES
}

enum class WeightUnit {
    KILOGRAMS,
    POUNDS
}

enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT
}

/**
 * Display unit preferences across distance, body weight, and skin/ambient temperature deltas.
 */
data class UnitPreferences(
    val distance: DistanceUnit = DistanceUnit.KILOMETERS,
    val weight: WeightUnit = WeightUnit.KILOGRAMS,
    val temperature: TemperatureUnit = TemperatureUnit.CELSIUS
) {
    companion object {
        val METRIC: UnitPreferences = UnitPreferences(
            distance = DistanceUnit.KILOMETERS,
            weight = WeightUnit.KILOGRAMS,
            temperature = TemperatureUnit.CELSIUS
        )

        val IMPERIAL: UnitPreferences = UnitPreferences(
            distance = DistanceUnit.MILES,
            weight = WeightUnit.POUNDS,
            temperature = TemperatureUnit.FAHRENHEIT
        )
    }
}

/**
 * Inclusive BPM boundary for one of the 5 standard aerobic/anaerobic training zones (`1..5`).
 */
data class HeartRateZone(val zoneNumber: Int, val label: String, val minBpm: Int, val maxBpm: Int) {
    init {
        require(zoneNumber in MIN_ZONE_NUMBER..MAX_ZONE_NUMBER) {
            "zoneNumber ($zoneNumber) must be between $MIN_ZONE_NUMBER and $MAX_ZONE_NUMBER."
        }
        require(minBpm >= 0 && maxBpm >= minBpm) {
            "Invalid HR zone bounds: minBpm=$minBpm, maxBpm=$maxBpm."
        }
    }

    companion object {
        const val MIN_ZONE_NUMBER = 1
        const val MAX_ZONE_NUMBER = 5
    }
}

/**
 * Resolves 5-zone heart-rate thresholds from explicit custom zones, Karvonen Heart-Rate Reserve
 * (when both max and resting HR are configured), or percentage of max HR.
 */
data class HeartRateZoneConfig(val zones: List<HeartRateZone>) {
    init {
        require(zones.size == EXPECTED_ZONE_COUNT) {
            "HeartRateZoneConfig requires exactly $EXPECTED_ZONE_COUNT zones."
        }
        val numbers = zones.map { it.zoneNumber }
        require(numbers == EXPECTED_ZONE_NUMBERS) {
            "HeartRateZoneConfig zones must be ordered 1..5, found $numbers."
        }
    }

    /**
     * Classifies [bpm] into zone `1..5`, or `0` when [bpm] is below Zone 1's lower threshold.
     */
    fun zoneForBpm(bpm: Int): Int = zones.lastOrNull { bpm >= it.minBpm }?.zoneNumber ?: 0

    companion object {
        private const val EXPECTED_ZONE_COUNT = 5
        private val EXPECTED_ZONE_NUMBERS = listOf(1, 2, 3, 4, 5)

        private const val Z1_FRACTION = 0.50
        private const val Z2_FRACTION = 0.60
        private const val Z3_FRACTION = 0.70
        private const val Z4_FRACTION = 0.80
        private const val Z5_FRACTION = 0.90

        /**
         * Derives 5 training zones using Karvonen HR Reserve when [restingHrBpm] is valid, or
         * standard `% maxHrBpm` percentages otherwise.
         */
        fun fromPhysiology(maxHrBpm: Int, restingHrBpm: Int? = null): HeartRateZoneConfig {
            require(maxHrBpm in MIN_VALID_MAX_HR..MAX_VALID_MAX_HR) {
                "maxHrBpm ($maxHrBpm) must be in $MIN_VALID_MAX_HR..$MAX_VALID_MAX_HR."
            }
            val validResting = restingHrBpm?.takeIf { it in MIN_VALID_RESTING_HR until maxHrBpm }

            fun threshold(fraction: Double): Int = if (validResting != null) {
                (validResting + (maxHrBpm - validResting) * fraction).roundToInt()
            } else {
                (maxHrBpm * fraction).roundToInt()
            }

            val z1Min = threshold(Z1_FRACTION)
            val z2Min = threshold(Z2_FRACTION)
            val z3Min = threshold(Z3_FRACTION)
            val z4Min = threshold(Z4_FRACTION)
            val z5Min = threshold(Z5_FRACTION)

            return HeartRateZoneConfig(
                zones = listOf(
                    HeartRateZone(
                        zoneNumber = 1,
                        label = "Recovery",
                        minBpm = z1Min,
                        maxBpm = (z2Min - 1).coerceAtLeast(z1Min)
                    ),
                    HeartRateZone(
                        zoneNumber = 2,
                        label = "Aerobic Base",
                        minBpm = z2Min,
                        maxBpm = (z3Min - 1).coerceAtLeast(z2Min)
                    ),
                    HeartRateZone(
                        zoneNumber = 3,
                        label = "Tempo",
                        minBpm = z3Min,
                        maxBpm = (z4Min - 1).coerceAtLeast(z3Min)
                    ),
                    HeartRateZone(
                        zoneNumber = 4,
                        label = "Threshold",
                        minBpm = z4Min,
                        maxBpm = (z5Min - 1).coerceAtLeast(z4Min)
                    ),
                    HeartRateZone(
                        zoneNumber = 5,
                        label = "Anaerobic",
                        minBpm = z5Min,
                        maxBpm = maxHrBpm.coerceAtLeast(z5Min)
                    )
                )
            )
        }

        const val DEFAULT_MAX_HR_BPM = 190
        const val DEFAULT_RESTING_HR_BPM = 58
        private const val MIN_VALID_MAX_HR = 100
        private const val MAX_VALID_MAX_HR = 240
        private const val MIN_VALID_RESTING_HR = 25
    }
}

/**
 * Canonical metric identifiers for the persistent Quick-Stats top utility bar and metric drill-downs.
 *
 * Kept as stable string IDs matching `:composeApp`'s `QuickStatBadgeItem.metricId` and
 * `MetricDetailRoute.metricId`, while allowing vendor-specific metric IDs to be pinned as well.
 */
object QuickStatMetricIds {
    const val DAILY_RECOVERY = "daily_recovery"
    const val SLEEP_SCORE = "sleep_score"
    const val DAILY_LOAD = "day_strain_load"
    const val VENDOR_PRIMARY_SIGNAL = "vendor_primary_signal"

    const val OVERNIGHT_HRV = "overnight_hrv"
    const val RESTING_HR = "resting_hr"
    const val SLEEP_DURATION = "sleep_duration"
    const val DAILY_STEPS = "daily_steps"
    const val ACTIVE_CALORIES = "active_calories"
    const val SPO2 = "spo2"
    const val RESPIRATION_RATE = "respiration_rate"
    const val SKIN_TEMP_DELTA = "skin_temp_delta"
    const val VO2_MAX = "vo2_max"

    val DEFAULT_PINNED_ORDER: List<String> = listOf(
        DAILY_RECOVERY,
        OVERNIGHT_HRV,
        SLEEP_DURATION,
        DAILY_LOAD
    )
}

/**
 * Catalog destinations from `More` that users can promote into the 1–3 customizable middle slots
 * of the primary navigation bar/rail between anchored `Today` and `More`.
 */
enum class PinnableTabDestination(val id: String) {
    TRENDS("trends"),
    WORKOUT_LOG("workout_log"),
    VITALS_CATALOG("vitals_catalog"),
    SLEEP("sleep"),
    AI_COACH("ai_coach"),
    CHALLENGES("challenges"),
    WEARABLE_CONNECTIONS("wearable_connections"),
    ATHLETE_PROFILE("athlete_profile");

    companion object {
        fun fromId(id: String): PinnableTabDestination? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Local athlete physiology fallbacks, unit preferences, and customizable shell layout preferences.
 *
 * Never leaves the device; used on-device by synthesized pillar calculators when a wearable
 * omits pre-computed HR zones or personalized sleep need, and by `:composeApp` to drive the
 * persistent Quick-Stats header and customizable primary tab bar.
 */
data class AthleteProfile(
    val maxHeartRateBpm: Int = HeartRateZoneConfig.DEFAULT_MAX_HR_BPM,
    val restingHeartRateBpm: Int? = HeartRateZoneConfig.DEFAULT_RESTING_HR_BPM,
    val customHeartRateZones: HeartRateZoneConfig? = null,
    val targetSleepDurationSeconds: Long = DEFAULT_TARGET_SLEEP_SECONDS,
    val unitPreferences: UnitPreferences = UnitPreferences.METRIC,
    val pinnedQuickStatMetricIds: List<String> = QuickStatMetricIds.DEFAULT_PINNED_ORDER,
    val customMiddleTabDestinations: List<PinnableTabDestination> = DEFAULT_MIDDLE_TABS
) {
    init {
        require(targetSleepDurationSeconds in MIN_TARGET_SLEEP_SECONDS..MAX_TARGET_SLEEP_SECONDS) {
            "targetSleepDurationSeconds ($targetSleepDurationSeconds) must be between 4h and 14h."
        }
        require(pinnedQuickStatMetricIds.isNotEmpty() && pinnedQuickStatMetricIds.all { it.isNotBlank() }) {
            "pinnedQuickStatMetricIds must contain at least one non-blank metric ID."
        }
        require(pinnedQuickStatMetricIds.distinct().size == pinnedQuickStatMetricIds.size) {
            "pinnedQuickStatMetricIds must not contain duplicate metric IDs."
        }
        require(customMiddleTabDestinations.size in MIN_CUSTOM_MIDDLE_TABS..MAX_CUSTOM_MIDDLE_TABS) {
            "customMiddleTabDestinations size (${customMiddleTabDestinations.size}) must be within " +
                "$MIN_CUSTOM_MIDDLE_TABS..$MAX_CUSTOM_MIDDLE_TABS so total primary tabs stay within 3..5."
        }
        require(customMiddleTabDestinations.distinct().size == customMiddleTabDestinations.size) {
            "customMiddleTabDestinations must not contain duplicate destinations."
        }
    }

    /**
     * Returns [customHeartRateZones] if explicitly configured, or derives 5 training zones from
     * [maxHeartRateBpm] and [restingHeartRateBpm].
     */
    fun resolvedHeartRateZones(): HeartRateZoneConfig = customHeartRateZones ?: HeartRateZoneConfig.fromPhysiology(
        maxHrBpm = maxHeartRateBpm,
        restingHrBpm = restingHeartRateBpm
    )

    companion object {
        const val MIN_CUSTOM_MIDDLE_TABS = 1
        const val MAX_CUSTOM_MIDDLE_TABS = 3

        // 7h 45m default sleep need
        const val DEFAULT_TARGET_SLEEP_SECONDS = 27_900L
        private const val MIN_TARGET_SLEEP_SECONDS = 14_400L
        private const val MAX_TARGET_SLEEP_SECONDS = 50_400L

        val DEFAULT_MIDDLE_TABS: List<PinnableTabDestination> = listOf(
            PinnableTabDestination.TRENDS
        )
    }
}
