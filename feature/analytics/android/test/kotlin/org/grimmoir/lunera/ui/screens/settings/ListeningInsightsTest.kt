package org.grimmoir.lunera.ui.screens.settings

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ListeningInsightsTest {
    private val today = LocalDate.of(2026, 12, 21)
    private fun song(id: String, ago: Long, ms: Long, hour: Int = 22) =
        Listen(id, "Echo", today.minusDays(ago).atTime(hour, 0), ms, id, "Music", listOf("Artist"), null)

    @Test fun periodsExcludeFutureEventsAndKeepDuplicateTitlesSeparate() {
        val rows = listOf(song("a", 0, 500), song("b", 6, 1000), song("c", 7, 700), song("d", -1, 900))
        val week = insights(rows, today, 7)
        assertEquals(1500L, week.ms)
        assertEquals(2, week.tracks)
        assertEquals(2, week.rotation[0].size)
        assertEquals(2, week.rotation[1].size)
        assertEquals(1500L, week.rotation[2].single().ms)
        assertEquals(2200L, insights(rows, today, 0).ms)
        assertEquals(500L, insights(rows, today, 1).ms)
    }

    @Test fun heatmapAndStreakUseLocalDatesAndOnlyKnownBackdrops() {
        val data = insights(listOf(song("a", 0, 1000).copy(backdrop = "Custom video"),
            song("a", 1, 500, 7), song("b", 3, 100)), today, 30)
        assertEquals(2, data.streak)
        assertEquals(1000L, data.cells[21].ms)
        assertEquals(500L, data.cells[6].ms)
        assertEquals(3, data.peak)
        assertEquals(1000L, data.pairedTime)
        assertEquals("Custom video", data.backdrop?.name)
        assertEquals(0, insights(emptyList(), today, 0).streak)
    }

    @Test fun clockBoundaries() {
        assertEquals(listOf(3, 0, 0, 1, 1, 2, 2, 3), listOf(5, 6, 11, 12, 16, 17, 20, 21).map(::activitySlot))
    }
}
