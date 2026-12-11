package com.cadence.tasks.domain

import com.cadence.tasks.data.model.RecurrenceType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

object RecurrenceCalculator {

    fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun hasDay(mask: Int, dayOfWeek: DayOfWeek): Boolean = (mask and dayBit(dayOfWeek)) != 0

    fun toggleDay(mask: Int, dayOfWeek: DayOfWeek): Int = mask xor dayBit(dayOfWeek)

    fun selectedDays(mask: Int): List<DayOfWeek> =
        DayOfWeek.entries.filter { hasDay(mask, it) }

    /**
     * Computes the next occurrence strictly after [referenceNowMillis] (or one step after [currentDueMillis]
     * when [currentDueMillis] is already in the future).
     */
    fun computeNextOccurrenceMillis(
        currentDueMillis: Long,
        type: RecurrenceType,
        interval: Int,
        daysMask: Int,
        referenceNowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (type == RecurrenceType.NONE) return null
        val safeInterval = interval.coerceAtLeast(1)
        var candidate = Instant.ofEpochMilli(currentDueMillis).atZone(zoneId).toLocalDateTime()
        val threshold = Instant.ofEpochMilli(maxOf(currentDueMillis, referenceNowMillis))
            .atZone(zoneId)
            .toLocalDateTime()

        var guard = 0
        do {
            candidate = stepOnce(candidate, type, safeInterval, daysMask)
            guard++
        } while (!candidate.isAfter(threshold) && guard < 1000)

        return candidate.atZone(zoneId).toInstant().toEpochMilli()
    }

    private fun stepOnce(
        from: LocalDateTime,
        type: RecurrenceType,
        interval: Int,
        daysMask: Int
    ): LocalDateTime {
        return when (type) {
            RecurrenceType.NONE -> from
            RecurrenceType.DAILY -> from.plusDays(interval.toLong())
            RecurrenceType.WEEKLY -> {
                if (daysMask == 0) {
                    from.plusWeeks(interval.toLong())
                } else {
                    advanceBySelectedWeekdays(from, interval, daysMask)
                }
            }
            RecurrenceType.MONTHLY -> from.plusMonths(interval.toLong())
            RecurrenceType.YEARLY -> from.plusYears(interval.toLong())
            RecurrenceType.CUSTOM -> {
                if (daysMask != 0) {
                    advanceBySelectedWeekdays(from, interval, daysMask)
                } else {
                    from.plusDays(interval.toLong())
                }
            }
        }
    }

    private fun advanceBySelectedWeekdays(
        from: LocalDateTime,
        weekInterval: Int,
        daysMask: Int
    ): LocalDateTime {
        // Look ahead up to 7 days inside the current week for another selected weekday
        var cursor = from.plusDays(1)
        while (cursor.dayOfWeek != DayOfWeek.MONDAY) {
            if (hasDay(daysMask, cursor.dayOfWeek)) {
                return cursor
            }
            cursor = cursor.plusDays(1)
        }
        // Jump (weekInterval - 1) additional weeks to the Monday of the target week, then find first selected day
        var weekStart = cursor.plusWeeks((weekInterval - 1).toLong())
        for (offset in 0 until 7) {
            val day = weekStart.plusDays(offset.toLong())
            if (hasDay(daysMask, day.dayOfWeek)) {
                return day
            }
        }
        return from.plusWeeks(weekInterval.toLong())
    }

    fun formatRecurrenceSummary(
        type: RecurrenceType,
        interval: Int,
        daysMask: Int
    ): String {
        val safeInterval = interval.coerceAtLeast(1)
        return when (type) {
            RecurrenceType.NONE -> "Does not repeat"
            RecurrenceType.DAILY -> if (safeInterval == 1) "Every day" else "Every $safeInterval days"
            RecurrenceType.WEEKLY -> {
                val days = selectedDays(daysMask)
                val base = if (safeInterval == 1) "Weekly" else "Every $safeInterval weeks"
                if (days.isEmpty()) base else "$base on ${days.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }}"
            }
            RecurrenceType.MONTHLY -> if (safeInterval == 1) "Every month" else "Every $safeInterval months"
            RecurrenceType.YEARLY -> if (safeInterval == 1) "Yearly (same date)" else "Every $safeInterval years"
            RecurrenceType.CUSTOM -> {
                val days = selectedDays(daysMask)
                if (days.isNotEmpty()) {
                    val base = if (safeInterval == 1) "Every week" else "Every $safeInterval weeks"
                    "$base (${days.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }})"
                } else {
                    if (safeInterval == 1) "Every day" else "Every $safeInterval days"
                }
            }
        }
    }
}
