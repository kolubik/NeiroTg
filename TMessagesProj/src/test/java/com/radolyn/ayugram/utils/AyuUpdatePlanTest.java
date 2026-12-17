package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class AyuUpdatePlanTest {

    @Test
    public void readsTheRunNumberFromTheTag() {
        assertEquals(57, AyuUpdatePlan.buildNumber("v13.4.6-57"));
        assertEquals(-1, AyuUpdatePlan.buildNumber("v13.4.6"));
        assertEquals(-1, AyuUpdatePlan.buildNumber("v13.4.6-"));
        assertEquals(-1, AyuUpdatePlan.buildNumber(null));
    }

    @Test
    public void onlyALaterBuildIsAnUpdate() {
        assertTrue(AyuUpdatePlan.isNewer("v13.4.6-58", 57));
        assertFalse(AyuUpdatePlan.isNewer("v13.4.6-57", 57));
        assertFalse(AyuUpdatePlan.isNewer("v13.4.6-12", 57));
        assertFalse(AyuUpdatePlan.isNewer("v13.4.6", 0));
    }

    @Test
    public void picksTheArm64ApkAndNeverADevOne() {
        assertEquals("neirotg-13.4.6-arm64.apk", AyuUpdatePlan.pickApk(Arrays.asList(
                "notes.txt", "neirotg-13.4.6-arm64-dev.apk", "neirotg-13.4.6.apk", "neirotg-13.4.6-arm64.apk")));
        assertEquals("neirotg-13.4.6.apk", AyuUpdatePlan.pickApk(Arrays.asList("neirotg-13.4.6.apk")));
        assertNull(AyuUpdatePlan.pickApk(Arrays.asList("neirotg-13.4.6-arm64-dev.apk")));
        assertNull(AyuUpdatePlan.pickApk(Collections.emptyList()));
    }

    @Test
    public void automaticChecksWaitTheirInterval() {
        assertTrue(AyuUpdatePlan.due(0, AyuUpdatePlan.AUTO_INTERVAL_MS));
        assertFalse(AyuUpdatePlan.due(1000, 1000 + AyuUpdatePlan.AUTO_INTERVAL_MS - 1));
        assertTrue("a clock that went back checks again", AyuUpdatePlan.due(5000, 1000));
    }
}
