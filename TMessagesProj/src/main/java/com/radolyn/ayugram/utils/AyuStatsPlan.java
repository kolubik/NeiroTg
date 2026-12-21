package com.radolyn.ayugram.utils;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** Pure arithmetic behind the archive statistics, kept apart so it can be tested on the JVM. */
public final class AyuStatsPlan {

    private static final char[] BARS = {'▁', '▂', '▃', '▄', '▅', '▆', '▇', '█'};

    private AyuStatsPlan() {
    }

    /** Local midnight of the day {@code timeMs} falls on. */
    public static long dayStart(long timeMs, TimeZone tz) {
        final Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(timeMs);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Unix seconds of the first moment counted by {@link #perDay}. */
    public static int since(long nowMs, TimeZone tz, int days) {
        final Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(dayStart(nowMs, tz));
        c.add(Calendar.DAY_OF_MONTH, -(days - 1));
        return (int) (c.getTimeInMillis() / 1000L);
    }

    /**
     * How many of {@code timesSec} fall on each of the last {@code days} local days; the last
     * slot is today. Times outside the window are left out.
     */
    public static int[] perDay(List<Integer> timesSec, long nowMs, TimeZone tz, int days) {
        final int[] out = new int[days];
        final long[] starts = new long[days + 1];
        final Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(dayStart(nowMs, tz));
        c.add(Calendar.DAY_OF_MONTH, -(days - 1));
        for (int i = 0; i <= days; i++) {
            starts[i] = c.getTimeInMillis();
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        for (Integer t : timesSec) {
            if (t == null) {
                continue;
            }
            final long ms = t * 1000L;
            if (ms < starts[0] || ms >= starts[days]) {
                continue;
            }
            for (int i = 0; i < days; i++) {
                if (ms < starts[i + 1]) {
                    out[i]++;
                    break;
                }
            }
        }
        return out;
    }

    /** One bar per value, scaled to the largest; empty days are a dot. */
    public static String sparkline(int[] values) {
        int max = 0;
        for (int v : values) {
            max = Math.max(max, v);
        }
        final StringBuilder b = new StringBuilder(values.length);
        for (int v : values) {
            if (v <= 0 || max == 0) {
                b.append('·');
            } else {
                b.append(BARS[Math.min(BARS.length - 1, (int) Math.ceil(v * (double) BARS.length / max) - 1)]);
            }
        }
        return b.toString();
    }
}
