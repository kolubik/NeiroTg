package com.radolyn.ayugram.utils;

/** When NeiroTg starts in safe mode. Pure, tested on the JVM. */
public final class AyuSafeModePlan {

    /** A crash this soon after start counts as a crash at launch. */
    public static final long EARLY_MS = 20_000;
    /** Launch crashes in a row that switch safe mode on. */
    public static final int THRESHOLD = 3;
    /** Running this long without a crash clears the count. */
    public static final long HEALTHY_MS = 30_000;

    private AyuSafeModePlan() {
    }

    public static boolean isEarly(long uptimeMs) {
        return uptimeMs >= 0 && uptimeMs < EARLY_MS;
    }

    public static boolean shouldEnter(int earlyCrashes) {
        return earlyCrashes >= THRESHOLD;
    }
}
