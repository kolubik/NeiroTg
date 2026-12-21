package com.radolyn.ayugram.ui;

import com.radolyn.ayugram.database.AyuStore;
import com.radolyn.ayugram.utils.AyuStatsPlan;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.List;
import java.util.TimeZone;

/**
 * Counts what the archive holds: totals, whose deleted messages were caught most often and
 * how many were caught on each of the last two weeks' days. It counts only what this phone
 * saw, so it says nothing about why anything was deleted.
 */
public final class AyuArchiveStatsDialog {

    private static final int DAYS = 14;
    private static final int TOP = 5;

    private AyuArchiveStatsDialog() {
    }

    /** {@code dialogId} 0 counts every chat. */
    public static void show(BaseFragment fragment, long dialogId) {
        final int account = fragment.getCurrentAccount();
        final long userId = UserConfig.getInstance(account).getClientUserId();
        final long now = System.currentTimeMillis();
        final TimeZone tz = TimeZone.getDefault();
        Utilities.globalQueue.postRunnable(() -> {
            final AyuStore store = AyuStore.get();
            final int[] totals = store.totals(userId, dialogId);
            final List<long[]> top = store.topDeletedAuthors(userId, dialogId, TOP);
            final int[] days = AyuStatsPlan.perDay(store.deletedTimes(userId, dialogId,
                    AyuStatsPlan.since(now, tz, DAYS)), now, tz, DAYS);
            AndroidUtilities.runOnUIThread(() -> present(fragment, account, totals, top, days));
        });
    }

    private static void present(BaseFragment fragment, int account, int[] totals, List<long[]> top, int[] days) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        final StringBuilder b = new StringBuilder();
        b.append(LocaleController.formatString(R.string.NeiroStatsTotals, totals[0], totals[1], totals[2]));
        b.append("\n\n").append(LocaleController.getString(R.string.NeiroStatsTop)).append('\n');
        if (top.isEmpty()) {
            b.append(LocaleController.getString(R.string.NeiroStatsNone)).append('\n');
        }
        for (int i = 0; i < top.size(); i++) {
            b.append(i + 1).append(". ").append(name(account, top.get(i)[0])).append(" — ").append(top.get(i)[1]).append('\n');
        }
        int sum = 0;
        for (int d : days) {
            sum += d;
        }
        b.append('\n').append(LocaleController.formatString(R.string.NeiroStatsDays, DAYS, sum)).append('\n');
        b.append(AyuStatsPlan.sparkline(days));
        new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle(LocaleController.getString(R.string.NeiroStatsTitle))
                .setMessage(b.toString())
                .setPositiveButton(LocaleController.getString(R.string.OK), null)
                .show();
    }

    private static String name(int account, long id) {
        if (DialogObject.isUserDialog(id)) {
            final TLRPC.User user = MessagesController.getInstance(account).getUser(id);
            if (user != null) {
                return ContactsController.formatName(user.first_name, user.last_name);
            }
        } else {
            final TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-id);
            if (chat != null) {
                return chat.title;
            }
        }
        return LocaleController.getString(R.string.NeiroStatsUnknown);
    }
}
