package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchSyncTest {
    @Test fun theWatchAddsWhatItRanToWhatThePhoneSent() {
        assertEquals(setOf(0, 1, 2, 3), WatchSync.doneOnWatch(setOf(0, 1, 2), setOf(3)))
    }

    @Test fun aSessionDoneOnBothSidesCountsOnce() {
        assertEquals(setOf(0, 1), WatchSync.doneOnWatch(setOf(0, 1), setOf(1)))
    }

    @Test fun theNextSessionOnTheWatchFollowsWhatItRan() {
        val progress = ProgramProgress(27, WatchSync.doneOnWatch(setOf(0, 1, 2), setOf(3)))
        assertEquals(4, progress.currentIndex)
    }

    @Test fun aSessionSentTwiceIsKeptOnce() {
        assertTrue(WatchSync.alreadyKept(1_700_000_000_400, listOf(1_700_000_000_000)))
        assertFalse(WatchSync.alreadyKept(1_700_000_005_000, listOf(1_700_000_000_000)))
    }

    @Test fun theWatchLetsGoOfWhatThePhoneKept() {
        val received = mapOf(5_000L to 0, 9_000L to 4)
        assertTrue(WatchSync.canLetGo(5_400, null, received))
        assertFalse(WatchSync.canLetGo(7_000, null, received))
    }

    @Test fun aFeelingThePhoneLacksKeepsTheSessionWaiting() {
        assertFalse(WatchSync.canLetGo(5_000, 3, mapOf(5_000L to 0)))
        assertTrue(WatchSync.canLetGo(5_000, 3, mapOf(5_000L to 3)))
    }
}
