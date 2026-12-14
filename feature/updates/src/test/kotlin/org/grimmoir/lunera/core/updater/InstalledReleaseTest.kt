package org.grimmoir.lunera.core.updater

import org.junit.Assert.*
import org.junit.Test

class InstalledReleaseTest {
    private val version = "2.1.9"

    @Test fun exactTagOnly() {
        for (tag in listOf("2.1.9", "v2.1.9", "Create-v2.1.9"))
            assertTrue(InstalledRelease.matches(version, tag, false))
        for (tag in listOf("v2.1.90", "v2.1.8", "v2.1.9-rc", "b2.1.9", ""))
            assertFalse(InstalledRelease.matches(version, tag, false))
        assertFalse(InstalledRelease.matches(version, "v2.1.9", true))
    }

    @Test fun noGuessBeforeFirstCheck() {
        assertEquals("Lunera 2.1.9", InstalledRelease.title(version, null))
    }

    @Test fun promotionWithoutVersionBump() {
        assertEquals("Lunera 2.1.9 · Pre-release", InstalledRelease.title(version, true))
        assertEquals("Lunera 2.1.9 · Stable release", InstalledRelease.title(version, false))
    }

    @Test fun differentVersionsNeverShareChannel() {
        assertNotEquals(InstalledRelease.cacheKey(version), InstalledRelease.cacheKey("2.1.8"))
    }
}
