package org.grimmoir.lunera.ui.screens.library

import org.grimmoir.lunera.playback.ShuffleOrderPolicy
import org.junit.Assert.*
import org.junit.Test

class AllSongsPolicyTest {
    private val music = "primary:Music"
    private val albums = "primary:Albums"
    private val podcasts = "primary:Podcasts"
    private val folders = mapOf(music to listOf("a","b"), albums to listOf("c"), podcasts to listOf("d","e"))
    private val sorted = listOf("e","b","d","c","a")
    private fun project(vararg exclude: String) = AllSongsPolicy.filter(sorted, folders, exclude.toSet()) { it }
    @Test fun firstRunIncludesEverything() { assertEquals(sorted,project()) }
    @Test fun podcastsRemainInFolders() {
        assertEquals(listOf("b","c","a"),project(podcasts))
        assertEquals(listOf("d","e"),folders[podcasts])
        assertEquals(sorted,project())
    }
    @Test fun allExcludedMeansEmpty() { assertTrue(project(music,albums,podcasts).isEmpty()) }
    @Test fun coldStartDoesNotExposeHiddenSongs() {
        assertTrue(AllSongsPolicy.filter(sorted, emptyMap(), setOf(podcasts)) { it }.isEmpty())
    }
    @Test fun sameNameOnSdCardIsIndependent() {
        val more = folders + ("sd:Music" to listOf("sd"))
        assertEquals(listOf("sd"),AllSongsPolicy.filter(listOf("a","sd"),more,setOf(music)){it})
    }
    @Test fun newlyScannedFoldersAreIncluded() {
        val more = folders + ("primary:New" to listOf("new"))
        assertEquals(listOf("new","b","c","a"),AllSongsPolicy.filter(listOf("new")+sorted,more,setOf(podcasts)){it})
    }
    @Test fun queueScopeChangesEvenWhenCurrentSongMatches() {
        assertFalse(AllSongsPolicy.sameQueue(project(podcasts), sorted.size, sorted::get))
        assertFalse(AllSongsPolicy.sameQueue(listOf("a","b"), 2, listOf("b","a")::get))
        assertTrue(AllSongsPolicy.sameQueue(sorted, sorted.size, sorted::get))
    }
    @Test fun bothShuffleModesStayInFolder() {
        for (source in listOf(project(podcasts), folders.getValue(podcasts))) {
            for (index in source.indices) for (first in listOf(false,true)) {
                val order = ShuffleOrderPolicy.create(index,source.size,source.size,first).map(source::get)
                assertEquals(source[index],order.first())
                assertEquals(source.toSet(),order.toSet())
                assertEquals(source.size,order.size)
            }
        }
    }
}
