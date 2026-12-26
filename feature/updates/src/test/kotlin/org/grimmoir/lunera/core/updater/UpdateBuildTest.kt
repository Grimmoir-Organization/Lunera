package org.grimmoir.lunera.core.updater

import org.junit.Assert.*
import org.junit.Test

class UpdateBuildTest {
    private val tag = "v2.2.0.4"
    private fun newer(code: Int, version: String = tag) =
        ReminderPolicy.newer(version, code, "2.2.0.4", 20125)

    @Test fun replacementHasNewCode() {
        assertTrue(newer(20126))
        assertFalse(newer(20125))
        assertFalse(newer(20124))
    }

    @Test fun parseOfficialReleaseTitle() {
        assertEquals(20125, ReminderPolicy.buildNumber("Lunera 2.2.0.4 Preview (20125)", ""))
        assertEquals(20126, ReminderPolicy.buildNumber("Lunera 2.2.0.4 (Build 20126)", ""))
    }

    @Test fun releaseBodyFallback() {
        assertEquals(20125, ReminderPolicy.buildNumber("Preview", "Changes\nBuild **20125** replaces 20124."))
        assertEquals(20126, ReminderPolicy.buildNumber("Preview (20126)", "Build **20125** replaces 20124."))
    }

    @Test fun ignoreIncidentalNumbers() {
        assertEquals(0, ReminderPolicy.buildNumber("Lunera 2.2.0.4", "Upgrading from build 20123"))
        assertEquals(0, ReminderPolicy.buildNumber("Preview (99999999999999)", ""))
        assertFalse(newer(0))
    }

    @Test fun noVersionOrBuildDowngrades() {
        assertFalse(newer(20126, "v2.2.0.3"))
        assertFalse(newer(20124, "v2.2.0.5"))
        assertTrue(newer(0, "v2.2.0.5"))
    }

    @Test fun snoozingOneBuildDoesNotHideNext() {
        val old = ReminderPolicy.key(tag, 20125)
        val fresh = ReminderPolicy.key(tag, 20126)
        assertNotEquals(old, fresh)
        assertFalse(ReminderPolicy.eligible(old, true, true, old, 200, 100))
        assertTrue(ReminderPolicy.eligible(fresh, true, true, old, 200, 100))
        assertFalse(ReminderPolicy.eligible(fresh, true, false, old, 200, 100))
        assertTrue(ReminderPolicy.eligible(old, true, true, old, 200, 200))
    }
}
