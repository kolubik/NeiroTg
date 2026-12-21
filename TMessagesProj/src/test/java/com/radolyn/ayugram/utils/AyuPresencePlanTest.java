package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class AyuPresencePlanTest {

    private static AyuPresencePlan.Entry e(long t, int kind) {
        return new AyuPresencePlan.Entry(t, kind, 0);
    }

    @Test
    public void countsOnlyWhatHappenedSinceGhostModeWentOn() {
        List<AyuPresencePlan.Entry> oldestFirst = Arrays.asList(
                e(100, AyuPresencePlan.SERVER_ONLINE),      // before ghost mode: not counted
                e(200, AyuPresencePlan.GHOST_ON),
                e(300, AyuPresencePlan.SERVER_ONLINE),
                e(400, AyuPresencePlan.VISIBLE_SEND),
                e(500, AyuPresencePlan.SERVER_OFFLINE),
                e(600, AyuPresencePlan.CHECK_ONLINE));
        List<AyuPresencePlan.Entry> newestFirst = new ArrayList<>(oldestFirst);
        Collections.reverse(newestFirst);

        AyuPresencePlan.Summary s = AyuPresencePlan.summary(newestFirst);
        assertTrue(s.ghostOn);
        assertEquals(200, s.ghostSinceMs);
        assertEquals(2, s.seenOnline);
        assertEquals(1, s.visibleSends);
        assertEquals(600, s.lastSeenOnlineMs);
    }

    @Test
    public void ghostOffMeansNoSummary() {
        List<AyuPresencePlan.Entry> newestFirst = Arrays.asList(
                e(300, AyuPresencePlan.GHOST_OFF), e(200, AyuPresencePlan.SERVER_ONLINE), e(100, AyuPresencePlan.GHOST_ON));
        AyuPresencePlan.Summary s = AyuPresencePlan.summary(newestFirst);
        assertFalse(s.ghostOn);
        assertEquals(0, s.seenOnline);
    }

    @Test
    public void onlyChangesAreKept() {
        assertTrue(AyuPresencePlan.isChange(AyuPresencePlan.SERVER_OFFLINE, AyuPresencePlan.SERVER_ONLINE));
        assertFalse(AyuPresencePlan.isChange(AyuPresencePlan.SERVER_ONLINE, AyuPresencePlan.SERVER_ONLINE));
    }
}
