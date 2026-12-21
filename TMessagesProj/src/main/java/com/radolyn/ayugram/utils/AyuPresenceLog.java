package com.radolyn.ayugram.utils;

import android.util.SparseIntArray;

import com.radolyn.ayugram.database.AyuStore;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

/**
 * Records when the account itself showed online: what the server reported for it, what this
 * phone sent, ghost mode going on and off, and messages that went out while hidden. Kept on the
 * phone only, for the "My online" screen. Only changes are recorded, not every repeat.
 */
public final class AyuPresenceLog {

    /** Latest server-status kind per account, to keep changes only. */
    private static final SparseIntArray lastServer = new SparseIntArray();
    /** Latest sent-status kind per account. */
    private static final SparseIntArray lastSent = new SparseIntArray();

    private AyuPresenceLog() {
    }

    /** Ghost mode applies to every account, so its entries belong to none (user id 0). */
    public static void onGhostMode(boolean on) {
        write(0, on ? AyuPresencePlan.GHOST_ON : AyuPresencePlan.GHOST_OFF, 0);
    }

    /** The server's word on the account's own status (updateUserStatus for itself). */
    public static void onServerStatus(int account, TLRPC.UserStatus status) {
        final int kind = kindOf(status, false);
        synchronized (lastServer) {
            if (!AyuPresencePlan.isChange(lastServer.get(account, 0), kind)) {
                return;
            }
            lastServer.put(account, kind);
        }
        write(userId(account), kind, valueOf(status));
    }

    /** What this phone just told the server; logged when it says "online", and when it stops. */
    public static void onStatusSent(int account, boolean offline) {
        final int kind = offline ? AyuPresencePlan.SENT_OFFLINE : AyuPresencePlan.SENT_ONLINE;
        synchronized (lastSent) {
            final int previous = lastSent.get(account, 0);
            // An offline status with no online one before it is ghost mode at work: nothing to note.
            if (!AyuPresencePlan.isChange(previous, kind) || offline && previous != AyuPresencePlan.SENT_ONLINE) {
                lastSent.put(account, kind);
                return;
            }
            lastSent.put(account, kind);
        }
        write(userId(account), kind, 0);
    }

    public static void onVisibleSend(int account) {
        write(userId(account), AyuPresencePlan.VISIBLE_SEND, 0);
    }

    /** The result of a check the user asked for. */
    public static void onCheck(int account, TLRPC.UserStatus status) {
        final int kind = status instanceof TLRPC.TL_userStatusOnline
                ? AyuPresencePlan.CHECK_ONLINE : AyuPresencePlan.CHECK_OFFLINE;
        write(userId(account), kind, valueOf(status));
    }

    static int kindOf(TLRPC.UserStatus status, boolean check) {
        if (status instanceof TLRPC.TL_userStatusOnline) {
            return check ? AyuPresencePlan.CHECK_ONLINE : AyuPresencePlan.SERVER_ONLINE;
        }
        if (status instanceof TLRPC.TL_userStatusOffline) {
            return check ? AyuPresencePlan.CHECK_OFFLINE : AyuPresencePlan.SERVER_OFFLINE;
        }
        return AyuPresencePlan.SERVER_HIDDEN;
    }

    private static long valueOf(TLRPC.UserStatus status) {
        if (status instanceof TLRPC.TL_userStatusOnline) {
            return status.expires;
        }
        if (status instanceof TLRPC.TL_userStatusOffline) {
            return status.expires;
        }
        return 0;
    }

    private static long userId(int account) {
        return UserConfig.getInstance(account).getClientUserId();
    }

    private static void write(long userId, int kind, long value) {
        final long now = System.currentTimeMillis();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                AyuStore.get().insertPresence(userId, now, kind, value);
            } catch (Exception e) {
                FileLog.e("AyuGram: presence log", e);
            }
        });
    }
}
