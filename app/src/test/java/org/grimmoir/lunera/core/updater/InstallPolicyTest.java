package org.grimmoir.lunera.core.updater;

import org.junit.Test;
import static org.junit.Assert.*;

public class InstallPolicyTest {
    private final InstallPolicy policy = InstallPolicy.INSTANCE;

    @Test public void onlyRequestedJobCanInstall() {
        assertTrue(policy.canOpen("v2", "v2", "a", "a", true, false));
        assertFalse(policy.canOpen(null, "v2", "a", "a", true, false));
        assertFalse(policy.canOpen("v2", "v3", "a", "a", true, false));
        assertFalse(policy.canOpen("v2", "v2", "b", "a", true, false));
        assertFalse(policy.canOpen("v2", "v2", null, null, true, false));
    }

    @Test public void waitsForForegroundAndPermissionResult() {
        assertFalse(policy.canOpen("v2", "v2", "a", "a", false, false));
        assertFalse(policy.canOpen("v2", "v2", "a", "a", true, true));
    }

    @Test public void apkMustMatchRelease() {
        assertTrue(policy.matchesVersion("v2.1.7", "2.1.7"));
        assertFalse(policy.matchesVersion("v2.1.7", "2.1.6"));
        assertFalse(policy.matchesVersion("v2.1.7", null));
    }
}
