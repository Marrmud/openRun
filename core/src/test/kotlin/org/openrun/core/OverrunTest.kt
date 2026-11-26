package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverrunTest {
    private val min = 60_000L

    @Test fun nothingWhileThePlanIsNotOver() {
        assertNull(Overrun.sinceEnd(null, 50 * min))
        assertFalse(Overrun.forgotten(null))
        assertFalse(Overrun.nudgeCrossed(null, null))
    }

    @Test fun theTimeSinceTheEndCountsFromTheEndOfThePlan() {
        assertEquals(4 * min, Overrun.sinceEnd(30 * min, 34 * min))
        assertEquals(0L, Overrun.sinceEnd(30 * min, 29 * min)) // never negative
    }

    @Test fun tenMinutesOfGraceBeforeAnythingIsAsked() {
        assertFalse(Overrun.forgotten(9 * min))
        assertTrue(Overrun.forgotten(10 * min))
        assertTrue(Overrun.forgotten(4 * 60 * min))
    }

    @Test fun theFirstNudgeComesAtTheEndOfTheGrace() {
        assertFalse(Overrun.nudgeCrossed(8 * min, 9 * min))
        assertTrue(Overrun.nudgeCrossed(9 * min + 59_000, 10 * min))
        assertFalse(Overrun.nudgeCrossed(10 * min, 11 * min))
    }

    @Test fun thenOneNudgeEveryHalfHour() {
        assertFalse(Overrun.nudgeCrossed(20 * min, 39 * min))
        assertTrue(Overrun.nudgeCrossed(39 * min, 40 * min))
        assertTrue(Overrun.nudgeCrossed(69 * min, 70 * min))
    }

    @Test fun aSessionOpenedLongAfterItsEndIsNudgedOnceNotForEverySlotMissed() {
        // the app was asleep: one reading jumps from 2 min to 2 h past the end
        assertTrue(Overrun.nudgeCrossed(2 * min, 120 * min))
    }
}
