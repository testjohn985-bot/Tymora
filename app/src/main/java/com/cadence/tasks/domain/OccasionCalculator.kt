package com.cadence.tasks.domain

import com.cadence.tasks.data.model.RecurrenceType
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.temporal.ChronoUnit

object OccasionCalculator {

    /**
     * Finds the next calendar date for a person's birthday.
     * Handles Feb 29 leap-day birthdays in non-leap years by falling back to Feb 28.
     */
    fun nextBirthdayDate(
        birthMonth: Int,
        birthDay: Int,
        referenceDate: LocalDate = LocalDate.now()
    ): LocalDate {
        val safeMonth = birthMonth.coerceIn(1, 12)
        val candidateYear = referenceDate.year
        val thisYearDate = resolveSafeDate(candidateYear, safeMonth, birthDay)

        return if (!thisYearDate.isBefore(referenceDate)) {
            thisYearDate
        } else {
            resolveSafeDate(candidateYear + 1, safeMonth, birthDay)
        }
    }

    private fun resolveSafeDate(year: Int, month: Int, day: Int): LocalDate {
        val maxDays = Month.of(month).length(Year.isLeap(year.toLong()))
        val safeDay = day.coerceIn(1, maxDays)
        return LocalDate.of(year, month, safeDay)
    }

    fun daysUntilBirthday(
        birthMonth: Int,
        birthDay: Int,
        referenceDate: LocalDate = LocalDate.now()
    ): Long {
        val nextDate = nextBirthdayDate(birthMonth, birthDay, referenceDate)
        return ChronoUnit.DAYS.between(referenceDate, nextDate)
    }

    fun turningAge(
        birthYear: Int?,
        nextBirthdayDate: LocalDate
    ): Int? {
        if (birthYear == null || birthYear <= 0) return null
        val age = nextBirthdayDate.year - birthYear
        return if (age >= 0) age else null
    }

    fun formatBirthdayCountdown(days: Long): String {
        return when {
            days == 0L -> "Today! 🎂"
            days == 1L -> "Tomorrow 🎉"
            days in 2..6 -> "In $days days"
            days in 7..13 -> "Next week (${days}d)"
            days in 14..30 -> "In $days days"
            else -> "In $days days"
        }
    }

    fun nextEventDate(
        eventDate: LocalDate,
        recurrenceType: RecurrenceType,
        referenceDate: LocalDate = LocalDate.now()
    ): LocalDate {
        return when (recurrenceType) {
            RecurrenceType.NONE -> eventDate
            RecurrenceType.YEARLY -> {
                val safeThisYear = resolveSafeDate(referenceDate.year, eventDate.monthValue, eventDate.dayOfMonth)
                if (!safeThisYear.isBefore(referenceDate)) safeThisYear
                else resolveSafeDate(referenceDate.year + 1, eventDate.monthValue, eventDate.dayOfMonth)
            }
            RecurrenceType.MONTHLY -> {
                var candidate = resolveSafeDate(referenceDate.year, referenceDate.monthValue, eventDate.dayOfMonth)
                if (candidate.isBefore(referenceDate)) {
                    val nextMonth = referenceDate.plusMonths(1)
                    candidate = resolveSafeDate(nextMonth.year, nextMonth.monthValue, eventDate.dayOfMonth)
                }
                candidate
            }
            RecurrenceType.WEEKLY -> {
                var candidate = eventDate
                while (candidate.isBefore(referenceDate)) {
                    candidate = candidate.plusWeeks(1)
                }
                candidate
            }
            RecurrenceType.DAILY, RecurrenceType.CUSTOM -> {
                if (eventDate.isBefore(referenceDate)) referenceDate else eventDate
            }
        }
    }

    fun daysUntilEvent(
        targetDate: LocalDate,
        referenceDate: LocalDate = LocalDate.now()
    ): Long {
        return ChronoUnit.DAYS.between(referenceDate, targetDate)
    }

    fun formatEventCountdown(days: Long): String {
        return when {
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            days == -1L -> "Yesterday"
            days > 1L -> "In $days days"
            else -> "${-days} days ago"
        }
    }
}
