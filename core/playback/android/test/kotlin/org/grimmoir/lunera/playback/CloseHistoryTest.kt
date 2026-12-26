package org.grimmoir.lunera.playback

import org.junit.Assert.*
import org.junit.Test

class CloseHistoryTest {
    private val plays = mutableListOf<String>()
    private val durations = mutableListOf<Long>()
    private val tracker = LocalListenTracker({ plays.add(it) }, { _, ms -> durations.add(ms) })

    @Test fun closeBeforeBatchedCallback() {
        tracker.finish("a", true, 50)
        tracker.update(null, false, true, 55)
        assertEquals(listOf("a"), plays)
    }

    @Test fun closeAndDestroyAreIdempotent() {
        tracker.update("a", true, true, 10)
        tracker.finish("a", true, 50)
        tracker.finish(null, false, 60)
        assertEquals(listOf("a"), plays)
        assertEquals(listOf(40L), durations)
    }

    @Test fun closeDuringTransition() {
        tracker.update("a", true, true, 10)
        tracker.finish("b", true, 50)
        assertEquals(listOf("a", "b"), plays)
        assertEquals(listOf(40L), durations)
    }

    @Test fun pausedAndPrivatePlaybackDoNotAddPlays() {
        tracker.finish("a", false, 10)
        tracker.finish(null, true, 20)
        assertTrue(plays.isEmpty())
    }
}
