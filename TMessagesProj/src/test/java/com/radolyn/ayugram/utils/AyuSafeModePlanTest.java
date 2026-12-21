package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AyuSafeModePlanTest {

    @Test
    public void onlyCrashesRightAfterStartCount() {
        assertTrue(AyuSafeModePlan.isEarly(1_000));
        assertFalse(AyuSafeModePlan.isEarly(AyuSafeModePlan.EARLY_MS));
        assertFalse(AyuSafeModePlan.isEarly(-1));
    }

    @Test
    public void threeLaunchCrashesInARowTurnItOn() {
        assertFalse(AyuSafeModePlan.shouldEnter(2));
        assertTrue(AyuSafeModePlan.shouldEnter(3));
    }
}
