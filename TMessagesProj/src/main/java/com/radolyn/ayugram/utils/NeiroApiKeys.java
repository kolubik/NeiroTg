package com.radolyn.ayugram.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.BuildVars;
import org.telegram.ui.LaunchActivity;

/**
 * The Telegram API keys NeiroTg runs with. A public build carries none: each user enters their
 * own api_id and api_hash from my.telegram.org once, and they stay on that phone. A build made
 * with keys in local.properties uses those, unless the user entered their own.
 */
public final class NeiroApiKeys {

    private static final String PREFS = "neirotg_api";

    private NeiroApiKeys() {
    }

    private static SharedPreferences prefs() {
        final Context context = ApplicationLoader.applicationContext;
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The api_id to run with: the user's own when set, else the built-in one (0 when none). */
    public static int appId(int builtIn) {
        final SharedPreferences p = prefs();
        if (p != null) {
            final int id = p.getInt("id", 0);
            if (NeiroApiKeysPlan.useOwn(id, p.getString("hash", null))) {
                return id;
            }
        }
        return builtIn;
    }

    public static String appHash(String builtIn) {
        final SharedPreferences p = prefs();
        if (p != null) {
            final String hash = p.getString("hash", null);
            if (NeiroApiKeysPlan.useOwn(p.getInt("id", 0), hash)) {
                return hash;
            }
        }
        return builtIn;
    }

    /** Re-reads the keys into BuildVars: called as the app starts, before any connection. */
    public static void apply() {
        BuildVars.APP_ID = appId(BuildConfig.AYU_APP_ID);
        BuildVars.APP_HASH = appHash(BuildConfig.AYU_APP_HASH);
    }

    /** True when the app has keys it can log in with. */
    public static boolean ready() {
        return NeiroApiKeysPlan.validId(BuildVars.APP_ID) && NeiroApiKeysPlan.validHash(BuildVars.APP_HASH);
    }

    /** True when the build itself carries keys, so the user's own are optional. */
    public static boolean builtIn() {
        return NeiroApiKeysPlan.validId(BuildConfig.AYU_APP_ID) && NeiroApiKeysPlan.validHash(BuildConfig.AYU_APP_HASH);
    }

    /** True when the user entered keys of their own. */
    public static boolean hasOwn() {
        final SharedPreferences p = prefs();
        return p != null && NeiroApiKeysPlan.useOwn(p.getInt("id", 0), p.getString("hash", null));
    }

    public static int ownId() {
        final SharedPreferences p = prefs();
        return p == null ? 0 : p.getInt("id", 0);
    }

    public static void saveOwn(int id, String hash) {
        prefs().edit().putInt("id", id).putString("hash", hash).commit();
    }

    public static void clearOwn() {
        prefs().edit().clear().commit();
    }

    /**
     * Starts the app again in a fresh process: the connection takes its api_id when it is
     * created, so new keys only apply after a restart.
     */
    public static void restart(Activity activity) {
        final Intent intent = new Intent(activity, LaunchActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finishAffinity();
        Runtime.getRuntime().exit(0);
    }
}
