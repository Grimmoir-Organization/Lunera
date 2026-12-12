package org.grimmoir.lunera.core.updater

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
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
