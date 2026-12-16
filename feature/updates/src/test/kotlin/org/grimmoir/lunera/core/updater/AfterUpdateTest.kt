package org.grimmoir.lunera.core.updater

import org.junit.Assert.*
import org.junit.Test

class AfterUpdateTest {
    @Test fun cleanInstallAndMissingDataStayQuiet() {
        assertFalse(AfterUpdate.shouldShow(5, 5, 20111, 0))
        assertFalse(AfterUpdate.shouldShow(0, 6, 20111, 0))
    }

    @Test fun upgradingFromOlderClientWithoutPreferences() {
        assertTrue(AfterUpdate.shouldShow(3, 9, 20111, 0))
    }

    @Test fun acknowledgementSurvivesRestartAndAllowsNextVersion() {
        assertFalse(AfterUpdate.shouldShow(3, 9, 20111, 20111))
        assertFalse(AfterUpdate.shouldShow(3, 9, 20110, 20111))
        assertTrue(AfterUpdate.shouldShow(3, 10, 20112, 20111))
    }

    @Test fun onlyRecentSelfUpdateOnUnlockedScreenMayReturn() {
        assertTrue(AfterUpdate.canReturn(true, true, false, 500))
        assertFalse(AfterUpdate.canReturn(false, true, false, 500))
        assertFalse(AfterUpdate.canReturn(true, false, false, 500))
        assertFalse(AfterUpdate.canReturn(true, true, true, 500))
        assertFalse(AfterUpdate.canReturn(true, true, false, 60001))
        assertFalse(AfterUpdate.canReturn(true, true, false, -1))
    }
}
