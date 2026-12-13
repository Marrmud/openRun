package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeeksTest {
    // 2026-10-25 is a Sunday; the week is Mon 19 to Sun 25
    private val sunday = LocalDate.of(2026, 10, 25)
    private fun d(day: Int, month: Int = 10) = LocalDate.of(2026, month, day)

    @Test fun weeksStartOnMonday() {
        assertEquals(d(19), Weeks.startOfWeek(sunday))
        assertEquals(d(19), Weeks.startOfWeek(d(19)))
        assertEquals(d(19), Weeks.startOfWeek(d(22)))
        assertEquals(d(26), Weeks.startOfWeek(d(26)))
    }

    @Test fun aWeekHasSevenDaysFromMonday() {
        val days = Weeks.daysOf(sunday)
        assertEquals(7, days.size)
        assertEquals(d(19), days.first())
        assertEquals(d(25), days.last())
    }

    @Test fun runsOfTheWeekAreCounted() {
        val runs = listOf(d(17), d(19), d(22), d(24), d(26))
        assertEquals(3, Weeks.runsInWeekOf(sunday, runs))
    }

    @Test fun noRunsNoStreak() {
        assertEquals(0, Weeks.streak(emptyList(), sunday))
    }

    @Test fun oneSessionKeepsTheWeek() {
        assertEquals(3, Weeks.streak(listOf(d(6), d(13), d(15), d(17), d(25)), sunday))
    }

    @Test fun theWeekInProgressNeverBreaksTheStreak() {
        // nothing yet this week: the two before still count
        assertEquals(2, Weeks.streak(listOf(d(6), d(13)), sunday))
    }

    @Test fun aWeekWithoutASessionBreaksIt() {
        assertEquals(1, Weeks.streak(listOf(d(5), d(7), d(22)), sunday))
    }

    @Test fun theStreakCrossesTheNewYear() {
        val runs = listOf(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 5))
        assertEquals(3, Weeks.streak(runs, LocalDate.of(2027, 1, 6)))
    }

    @Test fun theAverageLooksAtFullWeeksOnly() {
        // 12-18: three, 5-11: two; the single run of this week is left out, and the weeks before the first run too
        assertEquals(2.5, Weeks.averagePerWeek(listOf(d(5), d(7), d(12), d(14), d(17), d(19)), sunday)!!, 1e-9)
    }

    @Test fun anEmptyWeekCountsInTheAverage() {
        assertEquals(1.0, Weeks.averagePerWeek(listOf(d(5), d(7)), sunday)!!, 1e-9)
    }

    @Test fun noAverageBeforeAFullWeek() {
        assertNull(Weeks.averagePerWeek(emptyList(), sunday))
        assertNull(Weeks.averagePerWeek(listOf(d(20), d(22)), sunday))
    }
}
