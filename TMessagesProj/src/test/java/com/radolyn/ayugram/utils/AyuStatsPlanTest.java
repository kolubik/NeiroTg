package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

public class AyuStatsPlanTest {

    private static final TimeZone TZ = TimeZone.getTimeZone("Europe/Moscow");

    private static int at(int year, int month, int day, int hour) {
        final Calendar c = Calendar.getInstance(TZ);
        c.clear();
        c.set(year, month - 1, day, hour, 0, 0);
        return (int) (c.getTimeInMillis() / 1000L);
    }

    @Test
    public void countsLandOnTheirLocalDayWithTodayLast() {
        final long now = at(2026, 3, 10, 12) * 1000L;
        final List<Integer> times = Arrays.asList(
                at(2026, 3, 10, 1),   // today
                at(2026, 3, 10, 11),  // today
                at(2026, 3, 9, 23),   // yesterday, late
                at(2026, 3, 8, 0),    // two days ago, at midnight
                at(2026, 3, 7, 23),   // outside a 3-day window
                at(2026, 3, 10, 13)); // later than now but still today
        assertArrayEquals(new int[]{1, 1, 3}, AyuStatsPlan.perDay(times, now, TZ, 3));
    }

    @Test
    public void theWindowStartsAtLocalMidnight() {
        final long now = at(2026, 3, 10, 12) * 1000L;
        assertEquals(at(2026, 3, 8, 0), AyuStatsPlan.since(now, TZ, 3));
    }

    @Test
    public void nothingKeptIsAllDots() {
        final int[] days = AyuStatsPlan.perDay(Collections.emptyList(), System.currentTimeMillis(), TZ, 14);
        assertEquals(14, days.length);
        assertEquals("··············", AyuStatsPlan.sparkline(days));
    }

    @Test
    public void barsScaleToTheBusiestDay() {
        assertEquals("·▁█▄", AyuStatsPlan.sparkline(new int[]{0, 1, 8, 4}));
    }

    @Test
    public void nullTimesAreSkipped() {
        final List<Integer> times = new ArrayList<>();
        times.add(null);
        times.add(at(2026, 3, 10, 5));
        assertArrayEquals(new int[]{1}, AyuStatsPlan.perDay(times, at(2026, 3, 10, 6) * 1000L, TZ, 1));
    }
}
