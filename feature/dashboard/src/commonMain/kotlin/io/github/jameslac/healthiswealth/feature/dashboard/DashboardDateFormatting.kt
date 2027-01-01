package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.domain.model.biometrics.WorkoutType
import io.github.jameslac.healthiswealth.core.domain.time.CapturedTimeZone
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toLocalDateTime

internal object DashboardDateFormatting {
    private const val TIME_PAD_LENGTH = 2

    fun formatFullDayHeader(date: LocalDate): String =
        "${shortDayOfWeek(date.dayOfWeek)}, ${shortMonth(date.month)} ${date.day}"

    fun formatRelativeDayLabel(selectedDate: LocalDate, latestDate: LocalDate): String {
        val epochDiff = latestDate.toEpochDays() - selectedDate.toEpochDays()
        return when {
            epochDiff == 0L -> "Today"
            epochDiff == 1L -> "Yesterday"
            epochDiff > 1L -> "$epochDiff days ago"
            else -> "${selectedDate.year}"
        }
    }

    fun formatSyncClockTime(instant: Instant, timeZone: CapturedTimeZone?): String {
        val zone = timeZone?.utcOffset?.asTimeZone() ?: CapturedTimeZone.UTC.utcOffset.asTimeZone()
        val local = instant.toLocalDateTime(zone)
        val hh = local.hour.toString().padStart(TIME_PAD_LENGTH, '0')
        val mm = local.minute.toString().padStart(TIME_PAD_LENGTH, '0')
        return "$hh:$mm"
    }

    fun workoutShortTag(type: WorkoutType): String = when (type) {
        WorkoutType.RUNNING -> "RUN"
        WorkoutType.CYCLING -> "RIDE"
        WorkoutType.STRENGTH_TRAINING -> "LIFT"
        WorkoutType.SWIMMING -> "SWIM"
        WorkoutType.WALKING -> "WALK"
        WorkoutType.HIKING -> "HIKE"
        WorkoutType.HIIT -> "HIIT"
        WorkoutType.ROWING -> "ROW"
        WorkoutType.YOGA_MOBILITY -> "FLOW"
        WorkoutType.OTHER -> "WORK"
    }

    private fun shortDayOfWeek(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    private fun shortMonth(month: Month): String = when (month) {
        Month.JANUARY -> "Jan"
        Month.FEBRUARY -> "Feb"
        Month.MARCH -> "Mar"
        Month.APRIL -> "Apr"
        Month.MAY -> "May"
        Month.JUNE -> "Jun"
        Month.JULY -> "Jul"
        Month.AUGUST -> "Aug"
        Month.SEPTEMBER -> "Sep"
        Month.OCTOBER -> "Oct"
        Month.NOVEMBER -> "Nov"
        Month.DECEMBER -> "Dec"
    }
}
