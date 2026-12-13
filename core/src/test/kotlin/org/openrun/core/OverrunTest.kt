package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverrunTest {
    private val min = 60_000L

    @Test fun nothingWhileThePlanIsNotOver() {
        assertNull(Overrun.since(null, 50 * min))
        assertFalse(Overrun.forgotten(null))
        assertFalse(Overrun.nudgeCrossed(null, null))
        assertFalse(Overrun.nudgeCrossed(5 * min, null))
    }

    @Test fun theTimeNeverGoesNegative() {
        assertEquals(4 * min, Overrun.since(30 * min, 34 * min))
        assertEquals(0L, Overrun.since(30 * min, 29 * min))
    }

    @Test fun tenMinutesStillBeforeItCountsAsForgotten() {
        assertFalse(Overrun.forgotten(9 * min))
        assertTrue(Overrun.forgotten(10 * min))
        assertTrue(Overrun.forgotten(4 * 60 * min))
    }

    @Test fun remindersComeSoonThenLessAndLess() {
        val due = (0..80 * 60).filter { s -> s > 0 && Overrun.nudgeCrossed((s - 1) * 1000L, s * 1000L) }
        assertEquals(listOf(30, 120, 300, 600, 600 + 1800, 600 + 3600), due)
    }

    @Test fun manyRemindersMissedMakeOne() {
        assertTrue(Overrun.nudgeCrossed(1 * min, 120 * min))
    }

    @Test fun runningAgainStartsTheRemindersOver() {
        assertFalse(Overrun.nudgeCrossed(4 * min, 0))
        assertTrue(Overrun.nudgeCrossed(0, 30_000))
        // the reading before was from the previous stop: it does not hide the new one
        assertTrue(Overrun.nudgeCrossed(4 * min, 31_000))
    }

    @Test fun aWalkIsNotARun() {
        assertFalse(Overrun.isRunning(118, 1.5))
        assertFalse(Overrun.isRunning(null, null))
        assertTrue(Overrun.isRunning(160, null))
        assertTrue(Overrun.isRunning(null, 2.3))
    }

    @Test fun someoneStillRunningIsNeverIdle() {
        var x = Extra(endedAt = 0)
        for (s in 1..20 * 60) { x = x.seen(running = true, nowMs = s * 1000L); assertEquals(0L, x.idleMs(s * 1000L)) }
        // then they stop: the idle time counts from there, and so does the cut
        assertEquals(20 * min, x.stillSince)
        assertEquals(0L, x.idleMs(20 * min + 5_000))
        assertEquals(40_000L, x.idleMs(20 * min + 40_000))
    }

    @Test fun someoneWhoStopsAtTheEndIsIdleFromTheEnd() {
        val x = Extra(endedAt = 5 * min).seen(running = false, nowMs = 6 * min)
        assertEquals(5 * min, x.stillSince)
        assertEquals(3_000L, x.idleMs(5 * min + 3_000))
    }
}
