package com.radolyn.ayugram.utils;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The text of a crash report: what an issue needs (app and Android version, device model,
 * the stack trace) and nothing about the person: no account, no chats, no logs. Pure, tested
 * on the JVM.
 */
public final class AyuCrashReport {

    /** Reports kept on the phone; older ones are removed. */
    public static final int KEEP = 10;
    /** A trace longer than this is cut: issue forms and clipboards have limits. */
    public static final int MAX_CHARS = 30_000;
    public static final String PREFIX = "crash_";
    public static final String SUFFIX = ".txt";

    private AyuCrashReport() {
    }

    public static String format(String app, String android, String device, String thread,
                                long timeMillis, Throwable error) {
        final SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US);
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        final StringWriter trace = new StringWriter();
        if (error != null) {
            error.printStackTrace(new PrintWriter(trace));
        }
        String text = "App: " + app + "\n"
                + "Android: " + android + "\n"
                + "Device: " + device + "\n"
                + "Thread: " + thread + "\n"
                + "Time: " + utc.format(new Date(timeMillis)) + "\n\n"
                + trace.toString().trim() + "\n";
        if (text.length() > MAX_CHARS) {
            text = text.substring(0, MAX_CHARS) + "\n…\n";
        }
        return text;
    }

    /** The file name for a crash at {@code timeMillis}: sorts by time. */
    public static String fileName(long timeMillis) {
        return PREFIX + timeMillis + SUFFIX;
    }

    /** The crash time a report file name carries, or -1 for any other file. */
    public static long timeOf(String fileName) {
        if (fileName == null || !fileName.startsWith(PREFIX) || !fileName.endsWith(SUFFIX)) {
            return -1;
        }
        try {
            return Long.parseLong(fileName.substring(PREFIX.length(), fileName.length() - SUFFIX.length()));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Of these report names, the ones past the newest {@code keep} to delete. */
    public static List<String> toDelete(List<String> names, int keep) {
        final List<String> reports = new ArrayList<>();
        for (String name : names) {
            if (timeOf(name) >= 0) {
                reports.add(name);
            }
        }
        Collections.sort(reports, (a, b) -> Long.compare(timeOf(b), timeOf(a)));
        return reports.size() <= keep ? new ArrayList<>() : new ArrayList<>(reports.subList(keep, reports.size()));
    }

    /** The first line worth showing in a list: the exception and its message. */
    public static String headline(String report) {
        if (report == null) {
            return "";
        }
        final int start = report.indexOf("\n\n");
        final String body = start >= 0 ? report.substring(start + 2) : report;
        final int end = body.indexOf('\n');
        return (end >= 0 ? body.substring(0, end) : body).trim();
    }
}
