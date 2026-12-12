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
}
