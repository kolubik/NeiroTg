package com.radolyn.ayugram.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Looks for a newer build in the GitHub releases of the repository this APK was built from.
 * One unauthenticated request to api.github.com, carrying nothing about the user; at most
 * twice a day on its own, and only for builds made by GitHub Actions (local builds have no
 * repository to ask).
 */
public final class AyuUpdates {

    private static final String PREFS = "neirotg_updates";
    private static final String CHANNEL = "neirotg_updates";
    private static final int NOTIFICATION_ID = 0x4e544701;

    /** A release newer than the running build. */
    public static final class Release {
        public final String tag;
        public final String title;
        public final String pageUrl;
        /** The APK's direct download link, or null when the release has none. */
        public final String apkUrl;

        Release(String tag, String title, String pageUrl, String apkUrl) {
            this.tag = tag;
            this.title = title;
            this.pageUrl = pageUrl;
            this.apkUrl = apkUrl;
        }
    }

    public interface Callback {
        /** {@code release} is null when the running build is the latest; {@code error} on failure. */
        void onResult(Release release, String error);
    }

    private AyuUpdates() {
    }

    /** True when this build knows where its releases are. */
    public static boolean available() {
        return !TextUtils.isEmpty(BuildConfig.NEIRO_UPDATE_REPO);
    }

    public static String repository() {
        return BuildConfig.NEIRO_UPDATE_REPO;
    }

    public static boolean autoEnabled() {
        return prefs().getBoolean("auto", true);
    }

    public static void setAutoEnabled(boolean on) {
        prefs().edit().putBoolean("auto", on).apply();
    }

    /** Called once the app has started: checks in the background when it is due. */
    public static void checkLaterIfDue() {
        if (!available() || !autoEnabled()) {
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            final long now = System.currentTimeMillis();
            if (!AyuUpdatePlan.due(prefs().getLong("last", 0), now)) {
                return;
            }
            prefs().edit().putLong("last", now).apply();
            final Release release;
            try {
                release = fetch();
            } catch (Exception e) {
                FileLog.e("NeiroTg: update check", e);
                return;
            }
            if (release != null && !release.tag.equals(prefs().getString("notified", null))) {
                prefs().edit().putString("notified", release.tag).apply();
                notifyRelease(release);
            }
        }, 30_000);
    }

    /** Checks now, for the button in the settings; the callback runs on the main thread. */
    public static void checkNow(Callback callback) {
        Utilities.globalQueue.postRunnable(() -> {
            Release release = null;
            String error = null;
            try {
                release = fetch();
                prefs().edit().putLong("last", System.currentTimeMillis()).apply();
            } catch (Exception e) {
                error = String.valueOf(e.getMessage());
            }
            final Release result = release;
            final String failure = error;
            org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> callback.onResult(result, failure));
        });
    }

    /** The newest release when it is a later build than this one, else null. */
    private static Release fetch() throws Exception {
        if (!available()) {
            return null;
        }
        final URL url = new URL("https://api.github.com/repos/" + repository() + "/releases/latest");
        final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "NeiroTg-updater");
            final int code = connection.getResponseCode();
            if (code == 404) {
                return null; // No release published yet.
            }
            if (code != 200) {
                throw new java.io.IOException("GitHub answered " + code);
            }
            final String body;
            try (InputStream in = connection.getInputStream()) {
                final ByteArrayOutputStream out = new ByteArrayOutputStream();
                AyuFiles.copy(in, out);
                body = out.toString("UTF-8");
            }
            final JSONObject json = new JSONObject(body);
            final String tag = json.optString("tag_name", "");
            if (!AyuUpdatePlan.isNewer(tag, BuildConfig.NEIRO_BUILD)) {
                return null;
            }
            final JSONArray assets = json.optJSONArray("assets");
            final List<String> names = new ArrayList<>();
            final List<String> links = new ArrayList<>();
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    final JSONObject asset = assets.getJSONObject(i);
                    names.add(asset.optString("name"));
                    links.add(asset.optString("browser_download_url"));
                }
            }
            final String apk = AyuUpdatePlan.pickApk(names);
            final String apkUrl = apk != null ? links.get(names.indexOf(apk)) : null;
            return new Release(tag, json.optString("name", tag), json.optString("html_url"), apkUrl);
        } finally {
            connection.disconnect();
        }
    }

    /** Opens the download in the browser, which saves the APK for the system installer. */
    public static void open(Context context, Release release) {
        final String link = release.apkUrl != null ? release.apkUrl : release.pageUrl;
        if (!TextUtils.isEmpty(link)) {
            org.telegram.messenger.browser.Browser.openUrl(context, link);
        }
    }

    private static void notifyRelease(Release release) {
        try {
            final Context context = ApplicationLoader.applicationContext;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                final NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (manager != null && manager.getNotificationChannel(CHANNEL) == null) {
                    manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                            LocaleController.getString(R.string.NeiroUpdateChannel), NotificationManager.IMPORTANCE_LOW));
                }
            }
            final String link = release.apkUrl != null ? release.apkUrl : release.pageUrl;
            final PendingIntent open = PendingIntent.getActivity(context, NOTIFICATION_ID,
                    new Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            final NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.notification)
                    .setContentTitle(LocaleController.getString(R.string.NeiroUpdateTitle))
                    .setContentText(LocaleController.formatString(R.string.NeiroUpdateText, release.title))
                    .setAutoCancel(true)
                    .setContentIntent(open);
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
        } catch (SecurityException e) {
            FileLog.e("NeiroTg: no notification permission for the update", e);
        } catch (Exception e) {
            FileLog.e("NeiroTg: update notification", e);
        }
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
