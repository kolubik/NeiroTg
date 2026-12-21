package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AyuGhostPlanTest {

    @Test
    public void delayStaysWhereTheServerStillSchedules() {
        assertEquals(11, AyuGhostPlan.clampDelay(3));
        assertEquals(15, AyuGhostPlan.clampDelay(15));
        assertEquals(60, AyuGhostPlan.clampDelay(600));
        for (int option : AyuGhostPlan.DELAY_OPTIONS) {
            assertEquals(option, AyuGhostPlan.clampDelay(option));
        }
    }

    @Test
    public void windowsWithinADay() {
        assertTrue(AyuGhostPlan.inWindow(9 * 60, 8 * 60, 18 * 60));
        assertFalse(AyuGhostPlan.inWindow(18 * 60, 8 * 60, 18 * 60));
        assertFalse(AyuGhostPlan.inWindow(7 * 60, 8 * 60, 18 * 60));
    }

    @Test
    public void windowsPastMidnight() {
        assertTrue(AyuGhostPlan.inWindow(23 * 60, 22 * 60, 7 * 60));
        assertTrue(AyuGhostPlan.inWindow(3 * 60, 22 * 60, 7 * 60));
        assertFalse(AyuGhostPlan.inWindow(12 * 60, 22 * 60, 7 * 60));
        assertFalse("equal ends: no window", AyuGhostPlan.inWindow(5, 60, 60));
    }

    @Test
    public void scheduleActsOnlyAtTheEdges() {
        assertEquals(1, AyuGhostPlan.scheduleAction(false, true));
        assertEquals(-1, AyuGhostPlan.scheduleAction(true, false));
        assertEquals(0, AyuGhostPlan.scheduleAction(true, true));
        assertEquals(0, AyuGhostPlan.scheduleAction(false, false));
    }

    @Test
    public void hiddenOnlineWithoutSchedulingIsAGap() {
        assertTrue(AyuGhostPlan.sendingShowsOnline(false, false));
        assertFalse(AyuGhostPlan.sendingShowsOnline(false, true));
        assertFalse("online not hidden: nothing to give away", AyuGhostPlan.sendingShowsOnline(true, false));
    }
}
