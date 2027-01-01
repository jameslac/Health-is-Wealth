package io.github.jameslac.healthiswealth.core.domain.time

import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.IllegalTimeZoneException
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.offsetIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Exact timezone context captured alongside a biometric timestamp.
 *
 * Wearable APIs differ in what timezone metadata they report: some return an IANA zone ID
 * (e.g., `"America/Los_Angeles"`), while others only emit a fixed UTC offset in seconds
 * (e.g., `-28800` inside `.FIT` `time_offset` messages or REST JSON payloads). Storing
 * [utcOffsetSeconds] unconditionally alongside an optional [ianaZoneId] ensures wall-clock
 * attribution stays exact and unambiguous across DST fall-back hours and cross-timezone travel.
 */
data class CapturedTimeZone(val utcOffsetSeconds: Int, val ianaZoneId: String? = null) {
    init {
        require(utcOffsetSeconds in MIN_UTC_OFFSET_SECONDS..MAX_UTC_OFFSET_SECONDS) {
            "utcOffsetSeconds ($utcOffsetSeconds) must be within ±18 hours."
        }
        require(ianaZoneId == null || ianaZoneId.isNotBlank()) {
            "ianaZoneId must not be blank when provided."
        }
    }

    val utcOffset: UtcOffset
        get() = UtcOffset(seconds = utcOffsetSeconds)

    /**
     * Converts [instant] to the exact local wall-clock [LocalDateTime] using the recorded
     * [utcOffset], avoiding DST fall-back ambiguity.
     */
    fun localDateTimeAt(instant: Instant): LocalDateTime = instant.toLocalDateTime(utcOffset.asTimeZone())

    /**
     * Converts [instant] to the local calendar [LocalDate] under the recorded [utcOffset].
     */
    fun localDateAt(instant: Instant): LocalDate = localDateTimeAt(instant).date

    /**
     * Resolves [ianaZoneId] into a [TimeZone] when present and recognized by the host TZDB,
     * falling back safely to [utcOffset] so unknown or legacy zone identifiers never crash sync.
     */
    fun resolveTimeZone(): TimeZone {
        val candidate = ianaZoneId ?: return utcOffset.asTimeZone()
        return try {
            TimeZoneContext.System.get(candidate)
        } catch (_: IllegalTimeZoneException) {
            utcOffset.asTimeZone()
        }
    }

    /**
     * ISO-8601 offset string (e.g., `"+00:00"`, `"-08:00"`, `"+05:30"`).
     */
    val formattedOffset: String
        get() {
            val sign = if (utcOffsetSeconds < 0) "-" else "+"
            val totalAbsSeconds = abs(utcOffsetSeconds)
            val hours = totalAbsSeconds / SECONDS_PER_HOUR
            val minutes = (totalAbsSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
            val seconds = totalAbsSeconds % SECONDS_PER_MINUTE
            val hh = hours.toString().padStart(PAD_WIDTH, '0')
            val mm = minutes.toString().padStart(PAD_WIDTH, '0')
            return if (seconds == 0) {
                "$sign$hh:$mm"
            } else {
                val ss = seconds.toString().padStart(PAD_WIDTH, '0')
                "$sign$hh:$mm:$ss"
            }
        }

    companion object {
        private const val SECONDS_PER_MINUTE = 60
        private const val SECONDS_PER_HOUR = 3_600
        private const val MIN_UTC_OFFSET_SECONDS = -18 * SECONDS_PER_HOUR
        private const val MAX_UTC_OFFSET_SECONDS = 18 * SECONDS_PER_HOUR
        private const val PAD_WIDTH = 2

        val UTC: CapturedTimeZone = CapturedTimeZone(utcOffsetSeconds = 0, ianaZoneId = "UTC")

        /**
         * Captures both the effective UTC offset at [instant] and the [ianaZoneId].
         */
        fun fromZoneAt(instant: Instant, ianaZoneId: String): CapturedTimeZone {
            val zone = TimeZoneContext.System.get(ianaZoneId)
            return CapturedTimeZone(
                utcOffsetSeconds = instant.offsetIn(zone).totalSeconds,
                ianaZoneId = zone.id
            )
        }

        /**
         * Convenience factory for whole-hour UTC offsets (e.g., `-8` for PST).
         */
        fun fromOffsetHours(offsetHours: Int, ianaZoneId: String? = null): CapturedTimeZone = CapturedTimeZone(
            utcOffsetSeconds = offsetHours * SECONDS_PER_HOUR,
            ianaZoneId = ianaZoneId
        )
    }
}

/**
 * Canonical wake-date attribution and calendar-window utilities.
 *
 * Overnight sleep sessions and morning readiness/HRV summaries always attribute to the local
 * calendar date on which the user **woke up** ([endTime] converted via [endTimeZone]). Rolling
 * 7-day and 30-day baselines operate over calendar [LocalDate] sequences rather than subtracting
 * fixed 24-hour epoch multiples, preventing 23-hour/25-hour DST transitions or flights from
 * double-counting or skipping baseline days.
 */
object WakeDateAttribution {
    /**
     * Returns the canonical wake [LocalDate] for a session ending at [endTime] in [endTimeZone].
     */
    fun attributeToWakeDate(endTime: Instant, endTimeZone: CapturedTimeZone): LocalDate =
        endTimeZone.localDateAt(endTime)

    /**
     * Returns an ascending list of [windowDays] calendar dates ending on [endDateInclusive].
     */
    fun trailingCalendarDates(endDateInclusive: LocalDate, windowDays: Int): List<LocalDate> {
        require(windowDays > 0) { "windowDays ($windowDays) must be positive." }
        val startDate = endDateInclusive.minus(windowDays - 1, DateTimeUnit.DAY)
        return List(windowDays) { offset ->
            startDate.plus(offset, DateTimeUnit.DAY)
        }
    }

    /**
     * Returns an ascending list of [windowDays] calendar dates strictly preceding
     * [referenceDateExclusive] (useful for comparing today's reading against a prior rolling
     * baseline without self-inclusion bias).
     */
    fun priorCalendarDates(referenceDateExclusive: LocalDate, windowDays: Int): List<LocalDate> {
        require(windowDays > 0) { "windowDays ($windowDays) must be positive." }
        val lastPriorDate = referenceDateExclusive.minus(1, DateTimeUnit.DAY)
        return trailingCalendarDates(endDateInclusive = lastPriorDate, windowDays = windowDays)
    }
}
