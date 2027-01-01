package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.model.profile.DistanceUnit
import io.github.jameslac.healthiswealth.core.domain.model.profile.TemperatureUnit
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import kotlin.math.abs
import kotlin.math.roundToInt

internal object DashboardFormatting {
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val METERS_PER_KILOMETER = 1_000.0
    private const val METERS_PER_MILE = 1_609.344
    private const val FAHRENHEIT_DELTA_MULTIPLIER = 1.8
    private const val TENTHS_SCALE = 10.0
    private const val HUNDREDTHS_SCALE = 100.0
    private const val THOUSAND_GROUP = 1_000
    private const val GROUP_PAD_LENGTH = 3
    private const val TWO_DECIMALS_PAD = 2

    fun mapPillarBandToStatus(band: PillarBand): HealthStatus = when (band) {
        PillarBand.OPTIMAL -> HealthStatus.Optimal
        PillarBand.STEADY -> HealthStatus.Moderate
        PillarBand.ATTENTION -> HealthStatus.Attention
        PillarBand.INSUFFICIENT_DATA -> HealthStatus.Neutral
    }

    fun mapPillarBandLabel(band: PillarBand): String = when (band) {
        PillarBand.OPTIMAL -> "Optimal"
        PillarBand.STEADY -> "Steady"
        PillarBand.ATTENTION -> "Attention"
        PillarBand.INSUFFICIENT_DATA -> "No data"
    }

    fun formatDurationHm(totalSeconds: Long): String {
        val clampedMinutes = (totalSeconds.coerceAtLeast(0L) + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE
        val hours = clampedMinutes / MINUTES_PER_HOUR
        val minutes = clampedMinutes % MINUTES_PER_HOUR
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h 00m"
            else -> "${minutes}m"
        }
    }

    fun formatSignedDurationHm(deltaSeconds: Long): String {
        val sign = if (deltaSeconds >= 0L) "+" else "-"
        return "$sign${formatDurationHm(abs(deltaSeconds))}"
    }

    fun formatNumberWithCommas(value: Int): String {
        val negative = value < 0
        var remaining = abs(value)
        if (remaining < THOUSAND_GROUP) {
            return value.toString()
        }
        val groups = mutableListOf<String>()
        while (remaining >= THOUSAND_GROUP) {
            val tail = (remaining % THOUSAND_GROUP).toString().padStart(GROUP_PAD_LENGTH, '0')
            groups.add(0, tail)
            remaining /= THOUSAND_GROUP
        }
        groups.add(0, remaining.toString())
        val joined = groups.joinToString(",")
        return if (negative) "-$joined" else joined
    }

    fun formatOneDecimal(value: Double): String {
        val roundedTenths = (value * TENTHS_SCALE).roundToInt()
        val sign = if (roundedTenths < 0) "-" else ""
        val absTenths = abs(roundedTenths)
        val whole = absTenths / TENTHS_SCALE.toInt()
        val frac = absTenths % TENTHS_SCALE.toInt()
        return "$sign$whole.$frac"
    }

    fun formatTwoDecimals(value: Double): String {
        val roundedHundredths = (value * HUNDREDTHS_SCALE).roundToInt()
        val sign = if (roundedHundredths < 0) "-" else ""
        val absHundredths = abs(roundedHundredths)
        val whole = absHundredths / HUNDREDTHS_SCALE.toInt()
        val frac = (absHundredths % HUNDREDTHS_SCALE.toInt()).toString().padStart(TWO_DECIMALS_PAD, '0')
        return "$sign$whole.$frac"
    }

    fun formatSignedInt(delta: Int, unit: String): String {
        val sign = if (delta >= 0) "+" else ""
        return "$sign$delta $unit"
    }

    fun formatSignedOneDecimal(delta: Double): String {
        val roundedTenths = (delta * TENTHS_SCALE).roundToInt()
        val sign = if (roundedTenths >= 0) "+" else "-"
        val absTenths = abs(roundedTenths)
        val whole = absTenths / TENTHS_SCALE.toInt()
        val frac = absTenths % TENTHS_SCALE.toInt()
        return "$sign$whole.$frac"
    }

    fun formatDistance(meters: Double, unit: DistanceUnit): String = when (unit) {
        DistanceUnit.KILOMETERS -> "${formatOneDecimal(meters / METERS_PER_KILOMETER)} km"
        DistanceUnit.MILES -> "${formatOneDecimal(meters / METERS_PER_MILE)} mi"
    }

    fun formatTemperatureDelta(deltaCelsius: Double, unit: TemperatureUnit): String = when (unit) {
        TemperatureUnit.CELSIUS -> {
            val formatted = formatTwoDecimals(abs(deltaCelsius))
            val sign = if (deltaCelsius >= 0.0) "+" else "-"
            "$sign$formatted°C"
        }
        TemperatureUnit.FAHRENHEIT -> {
            val fahrenheit = deltaCelsius * FAHRENHEIT_DELTA_MULTIPLIER
            val formatted = formatTwoDecimals(abs(fahrenheit))
            val sign = if (fahrenheit >= 0.0) "+" else "-"
            "$sign$formatted°F"
        }
    }
}
