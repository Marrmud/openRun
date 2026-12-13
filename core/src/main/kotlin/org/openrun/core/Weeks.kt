package org.openrun.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Weeks start on Monday. A streak counts the weeks with at least one session (D58): a light week keeps it, the weekly
 * goal is shown apart, and the week in progress never breaks it (it only adds to it once it has a session).
 */
object Weeks {
    fun startOfWeek(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Monday to Sunday of the week of [d]. */
    fun daysOf(d: LocalDate): List<LocalDate> = startOfWeek(d).let { m -> List(7) { m.plusDays(it.toLong()) } }

    fun runsInWeekOf(d: LocalDate, runDates: List<LocalDate>): Int {
        val start = startOfWeek(d)
        return runDates.count { startOfWeek(it) == start }
    }

    fun streak(runDates: List<LocalDate>, today: LocalDate): Int {
        val weeks = runDates.map { startOfWeek(it) }.toSet()
        var cursor = startOfWeek(today)
        var streak = if (cursor in weeks) 1 else 0
        cursor = cursor.minusWeeks(1)
        while (cursor in weeks) {
            streak++
            cursor = cursor.minusWeeks(1)
        }
        return streak
    }

    /**
     * Sessions per week over the last [over] full weeks, the one in progress left out (it would pull the figure down
     * every Monday). Weeks before the first session do not count; null until there is a full week to look at.
     */
    fun averagePerWeek(runDates: List<LocalDate>, today: LocalDate, over: Int = 4): Double? {
        val first = startOfWeek(runDates.minOrNull() ?: return null)
        val current = startOfWeek(today)
        val weeks = (1..over).map { current.minusWeeks(it.toLong()) }.filter { it >= first }
        if (weeks.isEmpty()) return null
        return runDates.count { startOfWeek(it) in weeks }.toDouble() / weeks.size
    }
}
