package org.grimmoir.lunera.ui.screens.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryStateTest {
    @Test fun coldStartNeverShowsSetup() {
        assertEquals(LibraryState.Loading, libraryState(0, 0, null))
        assertEquals(LibraryState.Loading, libraryState(429, 0, null))
        assertEquals(LibraryState.Ready, libraryState(429, 429, null))
    }
    @Test fun savedRowsSurviveScanFailure() {
        assertEquals(LibraryState.Ready, libraryState(429, 297, false))
        assertEquals(LibraryState.Failed, libraryState(0, 0, false))
    }
    @Test fun genuineEmptyAndFilteredAreDifferent() {
        assertEquals(LibraryState.Empty, libraryState(0, 0, true))
        assertEquals(LibraryState.Filtered, libraryState(429, 0, true))
    }
}
