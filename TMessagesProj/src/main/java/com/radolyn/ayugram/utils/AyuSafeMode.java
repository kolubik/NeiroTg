package com.radolyn.ayugram.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.Utilities;

/**
 * Safe mode: after three crashes in a row right after launch, NeiroTg starts without its own
 * background work (media pre-download, update check, ghost schedule), so a broken feature cannot
 * keep the app from opening, and offers the crash report. One run of half a minute without a
 * crash clears the count; the next launch is normal again.
 */
public final class AyuSafeMode {

    private static final String PREFS = "neirotg_safe_mode";
    private static long startedAt;
    private static volatile boolean active;
    private static boolean announced;

    private AyuSafeMode() {
    }

    /** As the app starts, before NeiroTg's own background work. */
    public static void init(Context context) {
        startedAt = SystemClock.elapsedRealtime();
        final SharedPreferences prefs = prefs(context);
        active = AyuSafeModePlan.shouldEnter(prefs.getInt("early", 0));
        Utilities.globalQueue.postRunnable(() -> prefs.edit().putInt("early", 0).apply(), AyuSafeModePlan.HEALTHY_MS);
    }

    /** From the crash handler: counts a crash that came right after launch. */
    public static void onCrash() {
        final Context context = ApplicationLoader.applicationContext;
        if (context == null || !AyuSafeModePlan.isEarly(SystemClock.elapsedRealtime() - startedAt)) {
            return;
        }
        final SharedPreferences prefs = prefs(context);
        // commit, not apply: the process is about to die.
        prefs.edit().putInt("early", prefs.getInt("early", 0) + 1).commit();
    }

    public static boolean isActive() {
        return active;
    }

    /** True once per run in safe mode, for the notice. */
    public static synchronized boolean takeAnnouncement() {
        if (!active || announced) {
            return false;
        }
        announced = true;
        return true;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
