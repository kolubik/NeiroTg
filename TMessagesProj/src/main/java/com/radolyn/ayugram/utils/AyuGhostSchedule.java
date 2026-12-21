package com.radolyn.ayugram.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.radolyn.ayugram.AyuConfig;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.util.Calendar;

/**
 * Ghost mode by the clock: on when the window starts, off when it ends. Checked once a minute
 * while the app runs; between the edges a manual switch stays as the user left it.
 */
public final class AyuGhostSchedule {

    private static final String PREFS = "ayu_ghost_schedule";
    private static boolean started;

    private AyuGhostSchedule() {
    }

    public static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        Utilities.globalQueue.postRunnable(AyuGhostSchedule::tick, 5_000);
    }

    private static void tick() {
        try {
            check();
        } catch (Exception e) {
            FileLog.e("AyuGram: ghost schedule", e);
        }
        Utilities.globalQueue.postRunnable(AyuGhostSchedule::tick, 60_000);
    }

    static void check() {
        AyuConfig.load();
        final SharedPreferences prefs = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!AyuConfig.ghostScheduleEnabled) {
            prefs.edit().remove("wasInWindow").apply();
            return;
        }
        final Calendar now = Calendar.getInstance();
        final int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        final boolean in = AyuGhostPlan.inWindow(minute, AyuConfig.ghostFromMinute, AyuConfig.ghostToMinute);
        // First check after the schedule was switched on: act as if the window had just started or ended.
        final boolean was = prefs.contains("wasInWindow") ? prefs.getBoolean("wasInWindow", false) : !in;
        final int action = AyuGhostPlan.scheduleAction(was, in);
        prefs.edit().putBoolean("wasInWindow", in).apply();
        if (action > 0 && !AyuConfig.isGhostModeActive()) {
            AyuConfig.setGhostMode(true);
        } else if (action < 0 && AyuConfig.isGhostModeActive()) {
            AyuConfig.setGhostMode(false);
        }
    }

    /** Re-reads the window at once, after the user changed it. */
    public static void recheck() {
        Utilities.globalQueue.postRunnable(() -> {
            ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().remove("wasInWindow").apply();
            check();
        });
    }
}
