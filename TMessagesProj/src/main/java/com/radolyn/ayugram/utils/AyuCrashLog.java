package com.radolyn.ayugram.utils;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Keeps a report of each crash on the phone, so it can be read and sent with an issue: the app
 * sends nothing anywhere by itself. Chained in front of whatever handler was there before, so
 * Android still shows its crash dialog and Telegram's own logging still runs.
 */
public final class AyuCrashLog {

    private static File folder;

    private AyuCrashLog() {
    }

    public static void install(Context context, String appVersion) {
        try {
            folder = new File(context.getFilesDir(), "crash_reports");
            final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
                try {
                    AyuSafeMode.onCrash();
                    write(appVersion, thread, error);
                } catch (Throwable ignore) {
                    // Writing the report must never hide the crash itself.
                }
                if (previous != null) {
                    previous.uncaughtException(thread, error);
                }
            });
        } catch (Throwable ignore) {
        }
    }

    private static void write(String appVersion, Thread thread, Throwable error) throws Exception {
        if (folder == null || !folder.exists() && !folder.mkdirs()) {
            return;
        }
        final long now = System.currentTimeMillis();
        final String report = AyuCrashReport.format(
                appVersion,
                Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")",
                Build.MANUFACTURER + " " + Build.MODEL,
                thread != null ? thread.getName() : "?",
                now,
                error);
        try (Writer out = new OutputStreamWriter(new FileOutputStream(
                new File(folder, AyuCrashReport.fileName(now))), StandardCharsets.UTF_8)) {
            out.write(report);
        }
        final String[] names = folder.list();
        if (names != null) {
            for (String old : AyuCrashReport.toDelete(Arrays.asList(names), AyuCrashReport.KEEP)) {
                new File(folder, old).delete();
            }
        }
    }

    /** Saved reports, newest first. */
    public static List<File> reports(Context context) {
        final File dir = new File(context.getFilesDir(), "crash_reports");
        final List<File> out = new ArrayList<>();
        final File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (AyuCrashReport.timeOf(file.getName()) >= 0) {
                    out.add(file);
                }
            }
        }
        Collections.sort(out, (a, b) -> Long.compare(
                AyuCrashReport.timeOf(b.getName()), AyuCrashReport.timeOf(a.getName())));
        return out;
    }

    public static String read(File file) {
        try (java.io.InputStream in = new java.io.FileInputStream(file)) {
            final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            AyuFiles.copy(in, out);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public static void clear(Context context) {
        for (File file : reports(context)) {
            file.delete();
        }
    }
}
