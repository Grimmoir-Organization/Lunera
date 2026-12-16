package org.grimmoir.lunera.core.updater

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test fun updateDialogHotfixUpgradesOnce() {
        assertTrue(isNewerVersion("v2.1.10.1", "2.1.10"))
        assertFalse(isNewerVersion("v2.1.10.1", "2.1.10.1"))
        assertFalse(isNewerVersion("v2.1.10", "2.1.10.1"))
        assertTrue(isNewerVersion("v2.1.11", "2.1.10.1"))
        assertTrue(InstallPolicy.matchesVersion("v2.1.10.1", "2.1.10.1"))
        assertTrue(InstalledRelease.matches("2.1.10.1", "v2.1.10.1", false))
    }

    @Test fun previousStableIsNotAnUpgrade() {
        assertFalse(isNewerVersion("Create-v1.8.3", "2.1.0"))
    }

    @Test fun comparesNumericSegments() {
        assertTrue(isNewerVersion("v2.10.0", "2.9.9"))
        assertFalse(isNewerVersion("v2.1.0", "2.1.0"))
    }

    @Test fun recognizesCurrentAndLegacyTags() {
        assertTrue(isNewerVersion("Create-v2.1.1", "2.1.0"))
        assertTrue(isNewerVersion("v2.1.1-beta", "2.1.0"))
    }
}
