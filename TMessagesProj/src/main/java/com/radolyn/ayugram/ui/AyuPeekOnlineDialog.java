package com.radolyn.ayugram.ui;

import android.content.Context;
import android.content.SharedPreferences;

import com.radolyn.ayugram.utils.AyuPeekOnline;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

/** The "Peek online" menu item: explains it once, runs it, and shows what it found. */
public final class AyuPeekOnlineDialog {

    private static final String PREFS = "ayu_peek_online";

    private AyuPeekOnlineDialog() {
    }

    public static void show(BaseFragment fragment, TLRPC.User user) {
        if (fragment.getParentActivity() == null || user == null) {
            return;
        }
        final SharedPreferences prefs = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean("explained", false)) {
            run(fragment, user);
            return;
        }
        new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle(LocaleController.getString(R.string.AyuPeekOnline))
                .setMessage(LocaleController.getString(R.string.AyuPeekOnlineExplain))
                .setPositiveButton(LocaleController.getString(R.string.AyuPeekOnlineGo), (d, w) -> {
                    prefs.edit().putBoolean("explained", true).apply();
                    run(fragment, user);
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .show();
    }

    private static void run(BaseFragment fragment, TLRPC.User user) {
        final AlertDialog progress = new AlertDialog(fragment.getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(false);
        progress.show();
        AyuPeekOnline.peek(fragment.getCurrentAccount(), user.id, (status, error, restored) -> {
            try {
                progress.dismiss();
            } catch (Exception ignore) {
            }
            if (fragment.getParentActivity() == null) {
                return;
            }
            final String name = UserObject.getUserName(user);
            final StringBuilder message = new StringBuilder();
            if (status != null) {
                message.append(LocaleController.formatString(R.string.AyuPeekOnlineResult, name, describe(status)));
                if (!(status instanceof TLRPC.TL_userStatusOnline) && !(status instanceof TLRPC.TL_userStatusOffline)) {
                    message.append("\n\n").append(LocaleController.getString(R.string.AyuPeekOnlineStillHidden));
                }
            } else {
                message.append(LocaleController.formatString(R.string.AyuPeekOnlineFailed, error != null ? error : "—"));
            }
            if (!restored) {
                message.append("\n\n").append(LocaleController.getString(R.string.AyuPeekOnlineNotRestored));
            }
            new AlertDialog.Builder(fragment.getParentActivity())
                    .setTitle(LocaleController.getString(R.string.AyuPeekOnline))
                    .setMessage(message.toString())
                    .setPositiveButton(LocaleController.getString(R.string.OK), null)
                    .show();
        });
    }

    private static String describe(TLRPC.UserStatus status) {
        if (status instanceof TLRPC.TL_userStatusOnline) {
            return LocaleController.getString(R.string.Online);
        }
        if (status instanceof TLRPC.TL_userStatusOffline) {
            return LocaleController.formatString(R.string.AyuPeekOnlineLastSeen,
                    LocaleController.formatDateAudio(status.expires, true));
        }
        if (status instanceof TLRPC.TL_userStatusRecently) {
            return LocaleController.getString(R.string.Lately);
        }
        if (status instanceof TLRPC.TL_userStatusLastWeek) {
            return LocaleController.getString(R.string.WithinAWeek);
        }
        if (status instanceof TLRPC.TL_userStatusLastMonth) {
            return LocaleController.getString(R.string.WithinAMonth);
        }
        return LocaleController.getString(R.string.ALongTimeAgo);
    }
}
