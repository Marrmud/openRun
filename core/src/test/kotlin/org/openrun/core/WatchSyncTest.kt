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
}
