package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSessionTest {
    private val t0 = 1_800_000_000_000L
    private val session = LiveSession(startedAt = t0, programId = Programs.C25K, sessionIndex = 0, sentAtMs = t0)
    private val warmupMs = session.workout()!!.phases[0].seconds * 1000L

    @Test fun theClockGoesOnBetweenTwoPiecesOfNews() {
        val s = session.copy(activeMs = 10_000, phaseElapsedMs = 10_000).at(t0 + 2_500)
        assertEquals(12_500, s.activeMs)
        assertEquals(12_500, s.phaseElapsedMs)
    }

    @Test fun itCrossesIntoTheNextPhaseLikeTheWatchDoes() {
        val s = session.copy(phaseElapsedMs = warmupMs - 1_000).at(t0 + 3_000)
        assertEquals(1, s.phaseIndex)
        assertEquals(2_000, s.phaseElapsedMs)
    }

    @Test fun movingInTwoStepsGivesTheSameAsOne() {
        assertEquals(session.at(t0 + 400_000), session.at(t0 + 123_456).at(t0 + 400_000))
    }

    @Test fun aPausedSessionDoesNotMove() {
        val s = session.copy(activeMs = 5_000, paused = true)
        assertEquals(s, s.at(t0 + 60_000))
    }

    @Test fun aWatchClockAheadOfThePhoneNeverMovesTheSessionBack() {
        assertEquals(session, session.at(t0 - 800))
    }

    @Test fun theEndOfThePlanIsReachedWithoutNews() {
        val s = session.at(t0 + 3 * 60 * 60_000L)
        assertTrue(s.finished)
    }

    @Test fun aFreeRunOnlyCounts() {
        val s = LiveSession(startedAt = t0, sentAtMs = t0).at(t0 + 5_000)
        assertNull(s.workout())
        assertEquals(5_000, s.activeMs)
        assertEquals(0, s.phaseIndex)
    }

    @Test fun theWarmupLeftOutIsLeftOutOnBothSides() {
        assertEquals(PhaseKind.RUN, session.copy(skipWarmup = true).workout()!!.phases.first().kind)
    }

    @Test fun anUnknownSessionIsAFreeRunNotACrash() {
        assertNull(session.copy(sessionIndex = 999).workout())
        assertNull(session.copy(programId = "gone").workout())
        // a phase index from a newer version stays inside the plan
        session.copy(phaseIndex = 999).at(t0 + 1_000)
    }

    @Test fun oldNewsIsNotARunningSession() {
        assertTrue(session.fresh(t0 + LiveSession.HEARTBEAT_MS))
        assertFalse(session.fresh(t0 + LiveSession.LOST_AFTER_MS))
        assertFalse(session.copy(ended = true).fresh(t0 + 1))
    }

    @Test fun aPhoneAMomentAheadDoesNotAnnounceTwice() {
        assertTrue(LiveSession.entersPhase(announced = 1, index = 2, leftMs = 60_000))
        assertFalse(LiveSession.entersPhase(announced = 2, index = 1, leftMs = 400))
        assertFalse(LiveSession.entersPhase(announced = 2, index = 2, leftMs = 60_000))
        // a real move back, touched on either side
        assertTrue(LiveSession.entersPhase(announced = 2, index = 1, leftMs = 60_000))
        assertTrue(LiveSession.entersPhase(announced = 5, index = 0, leftMs = 100))
    }
}
