package org.grimmoir.lunera.playback

import org.junit.Assert.*
import org.junit.Test

class LocalListenTrackerTest {
    private val plays = mutableListOf<String>()
    private val totals = mutableMapOf<String,Long>()
    private val tracker = LocalListenTracker({ plays.add(it) }, { id, ms -> totals[id] = totals.getOrDefault(id,0L) + ms })
    @Test fun playsFromEverySourceIncludingShortSongs() {
        tracker.update("excluded-podcast",true,true,0)
        tracker.update("album",true,true,400)
        tracker.update("music",true,true,500)
        tracker.update(null,false,true,800)
        assertEquals(listOf("excluded-podcast","album","music"),plays)
        assertEquals(400L,totals["excluded-podcast"])
        assertEquals(100L,totals["album"])
        assertEquals(300L,totals["music"])
    }
    @Test fun pauseResumeAndBufferingDoNotDuplicateOrInflateTime() {
        tracker.update("a",false,true,0)
        assertTrue(plays.isEmpty())
        tracker.update("a",true,false,10)
        tracker.update("a",true,false,20)
        tracker.update("a",false,false,200)
        tracker.update("a",true,false,1200)
        tracker.update(null,false,false,1300)
        tracker.update(null,false,false,1400)
        assertEquals(listOf("a"),plays)
        assertEquals(290L,totals["a"])
    }
    @Test fun replayCountsAndPausedHistoryDoesNot() {
        tracker.update(null,true,true,0)
        tracker.update("a",true,true,50)
        tracker.update("a",true,true,100)
        tracker.update(null,false,true,200)
        assertEquals(listOf("a","a"),plays)
        assertEquals(150L,totals["a"])
    }
}
