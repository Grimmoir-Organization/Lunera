package org.grimmoir.lunera.core.updater;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReminderPolicyTest {
    private final ReminderPolicy rules = ReminderPolicy.INSTANCE;
    private final long start = 1_800_000_000_000L;
    private final long deadline = start + ReminderPolicy.DAY;

    @Test public void laterExpiresAt24Hours() {
        assertEquals(86_400_000L, ReminderPolicy.DAY);
        assertFalse(rules.eligible("v3", false, false, "v3", deadline, start));
        assertFalse(rules.eligible("v3", false, false, "v3", deadline, deadline - 1));
        assertTrue(rules.eligible("v3", false, false, "v3", deadline, deadline));
    }

    @Test public void snoozeIsPerVersion() {
        assertFalse(rules.eligible("v3", true, true, "v3", deadline, start));
        assertTrue(rules.eligible("v4", true, true, "v3", deadline, start));
    }

    @Test public void channelPreferenceAppliesEvenAfterSnooze() {
        assertFalse(rules.eligible("v3", true, false, "v3", deadline, deadline));
        assertTrue(rules.eligible("v3", false, false, null, 0, start));
        assertTrue(rules.eligible("v3", true, true, null, 0, start));
    }

    @Test public void labelsUseReleaseMetadata() {
        assertEquals("Pre-release", rules.label(true));
        assertEquals("Stable release", rules.label(false));
    }
}
