package org.grimmoir.lunera.ui.screens.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSongSearchTest {
    @Test
    fun matchesWordsAcrossMetadataFields() {
        val terms = localSongSearchTerms("  queen   rhapsody NIGHT ")
        assertTrue(matchesLocalSongSearch(terms, "Bohemian Rhapsody", listOf("Queen"), "A Night at the Opera"))
    }

    @Test
    fun requiresEveryWordToMatch() {
        val terms = localSongSearchTerms("queen rhapsody")
        assertFalse(matchesLocalSongSearch(terms, "Love of My Life", listOf("Queen"), null))
    }

    @Test
    fun handlesFilenameSeparatorsAndNonLatinText() {
        val terms = localSongSearchTerms("தமிழ்_Mix-2026")
        assertEquals(listOf("தமிழ்", "Mix", "2026"), terms)
        assertTrue(matchesLocalSongSearch(terms, "தமிழ் Mix (2026)", emptyList(), null))
    }

    @Test
    fun preservesSymbolOnlyQueriesAndClearsBlankQueries() {
        assertTrue(matchesLocalSongSearch(localSongSearchTerms("!!!"), "!!!", emptyList(), null))
        assertFalse(matchesLocalSongSearch(localSongSearchTerms("!!!"), "Quiet", emptyList(), null))
        assertEquals(emptyList<String>(), localSongSearchTerms("   "))
    }

    @Test
    fun keepsEveryMatchingIdInOrderAndRestoresAllSongsOnClear() {
        val songs = listOf(7 to "Try", 9 to "Other", 11 to "Try", 15 to "Try")
        fun ids(query: String) = filterLocalSongs(songs, localSongSearchTerms(query)) { song, words ->
            matchesLocalSongSearch(words, song.second, emptyList(), null)
        }.map { it.first }
        assertEquals(listOf(7, 11, 15), ids("try"))
        assertTrue(ids("absent").isEmpty())
        assertEquals(listOf(7, 9, 11, 15), ids(""))
    }
}
