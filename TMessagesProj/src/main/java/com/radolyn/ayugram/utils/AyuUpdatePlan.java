package com.radolyn.ayugram.utils;

import java.util.List;

/**
 * Reading a GitHub release as an update: which build it is and which file to download. Release
 * tags are written by the workflow as "v&lt;version&gt;-&lt;run number&gt;". Pure, tested on the JVM.
 */
public final class AyuUpdatePlan {

    /** Do not ask GitHub more often than this on its own. */
    public static final long AUTO_INTERVAL_MS = 12 * 60 * 60 * 1000L;

    private AyuUpdatePlan() {
    }

    /** The run number at the end of a release tag, or -1 when the tag has none. */
    public static int buildNumber(String tag) {
        if (tag == null) {
            return -1;
        }
        final int dash = tag.lastIndexOf('-');
        if (dash < 0 || dash == tag.length() - 1) {
            return -1;
        }
        try {
            return Integer.parseInt(tag.substring(dash + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** True when the release is a later build than the one running. */
    public static boolean isNewer(String tag, int currentBuild) {
        final int build = buildNumber(tag);
        return build > 0 && build > currentBuild;
    }

    /** The APK among a release's files: the arm64 one when there are several; null when none. */
    public static String pickApk(List<String> names) {
        String any = null;
        for (String name : names) {
            if (name == null || !name.toLowerCase(java.util.Locale.US).endsWith(".apk")) {
                continue;
            }
            if (name.contains("-dev")) {
                continue; // Never offer a build signed with the public dev key.
            }
            if (name.contains("arm64")) {
                return name;
            }
            if (any == null) {
                any = name;
            }
        }
        return any;
    }

    /** True when an automatic check is due. */
    public static boolean due(long lastCheckMs, long nowMs) {
        return nowMs - lastCheckMs >= AUTO_INTERVAL_MS || nowMs < lastCheckMs;
    }
}
