package com.radolyn.ayugram.utils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;

import java.util.ArrayList;

/**
 * "Peek online", as AyuGram has it. Telegram hides a person's last seen from whoever hides
 * their own: the rule goes both ways. Peeking opens the account's own last seen to everyone for
 * a moment, asks for the person's status, and puts the account's own rules back at once. It
 * shows nothing the person hid from this account on purpose: a "nobody" rule still hides.
 *
 * The rules are put back exactly and then compared with the ones the server confirms. If one of
 * them cannot be rebuilt, the peek does not start, so it never leaves the settings changed.
 */
public final class AyuPeekOnline {

    public interface Callback {
        /** On the main thread: the status found, or an error text; {@code restored} false is serious. */
        void onResult(TLRPC.UserStatus status, String error, boolean restored);
    }

    /** What a dry run found, without changing anything. */
    public interface TestCallback {
        /** {@code unsupported} names a rule that could not be put back; null when all can. */
        void onResult(int rules, boolean everyone, String unsupported, String error);
    }

    private AyuPeekOnline() {
    }

    private static AyuPrivacyRules.UserResolver resolver(int account) {
        final MessagesController controller = MessagesController.getInstance(account);
        return controller::getInputUser;
    }

    /** Reads the account's last seen rules and checks each can be put back. Changes nothing. */
    public static void selfTest(int account, TestCallback callback) {
        final TL_account.getPrivacy get = new TL_account.getPrivacy();
        get.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
        ConnectionsManager.getInstance(account).sendRequest(get, (response, error) -> {
            if (!(response instanceof TL_account.privacyRules)) {
                AndroidUtilities.runOnUIThread(() -> callback.onResult(0, false, null, error != null ? error.text : "privacy"));
                return;
            }
            final TL_account.privacyRules current = (TL_account.privacyRules) response;
            final MessagesController controller = MessagesController.getInstance(account);
            controller.putUsers(current.users, false);
            controller.putChats(current.chats, false);
            final String unsupported = AyuPrivacyRules.firstUnsupported(current.rules, resolver(account));
            final boolean everyone = AyuPrivacyRules.allowsEveryone(current.rules);
            AndroidUtilities.runOnUIThread(() -> callback.onResult(current.rules.size(), everyone, unsupported, null));
        });
    }

    public static void peek(int account, long userId, Callback callback) {
        final MessagesController controller = MessagesController.getInstance(account);
        final TLRPC.InputUser target = controller.getInputUser(userId);
        if (target == null) {
            callback.onResult(null, "user", true);
            return;
        }
        // The account's current rules, fresh from the server.
        final TL_account.getPrivacy get = new TL_account.getPrivacy();
        get.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
        ConnectionsManager.getInstance(account).sendRequest(get, (response, error) -> {
            if (!(response instanceof TL_account.privacyRules)) {
                done(callback, null, error != null ? error.text : "privacy", true);
                return;
            }
            final TL_account.privacyRules current = (TL_account.privacyRules) response;
            controller.putUsers(current.users, false);
            controller.putChats(current.chats, false);
            final ArrayList<TLRPC.InputPrivacyRule> restore = AyuPrivacyRules.toInput(current.rules, resolver(account));
            if (restore == null) {
                done(callback, null, "rules", true);
                return;
            }
            if (AyuPrivacyRules.allowsEveryone(current.rules)) {
                // Already visible to everyone: nothing to open, just ask.
                fetch(account, target, status -> done(callback, status, status == null ? "status" : null, true));
                return;
            }
            final TL_account.setPrivacy open = new TL_account.setPrivacy();
            open.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
            open.rules.add(new TLRPC.TL_inputPrivacyValueAllowAll());
            ConnectionsManager.getInstance(account).sendRequest(open, (openResponse, openError) -> {
                if (openError != null) {
                    done(callback, null, openError.text, true);
                    return;
                }
                fetch(account, target, status -> restore(account, restore, current.rules, 3,
                        restored -> done(callback, status, status == null ? "status" : null, restored)));
            });
        });
    }

    private interface StatusCallback {
        void onStatus(TLRPC.UserStatus status);
    }

    private interface RestoreCallback {
        void onRestored(boolean restored);
    }

    private static void fetch(int account, TLRPC.InputUser target, StatusCallback callback) {
        final TLRPC.TL_users_getUsers request = new TLRPC.TL_users_getUsers();
        request.id.add(target);
        ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> {
            TLRPC.UserStatus status = null;
            if (response instanceof org.telegram.tgnet.Vector) {
                for (Object object : ((org.telegram.tgnet.Vector<?>) response).objects) {
                    if (object instanceof TLRPC.User) {
                        final TLRPC.User user = (TLRPC.User) object;
                        status = user.status;
                        final ArrayList<TLRPC.User> users = new ArrayList<>();
                        users.add(user);
                        MessagesController.getInstance(account).putUsers(users, false);
                    }
                }
            }
            callback.onStatus(status);
        });
    }

    /**
     * Puts the account's rules back, trying again a few times: they must not stay open. Counts
     * as done only when the rules the server confirms mean the same as the original ones.
     */
    private static void restore(int account, ArrayList<TLRPC.InputPrivacyRule> rules,
                                ArrayList<TLRPC.PrivacyRule> original, int triesLeft, RestoreCallback callback) {
        final TL_account.setPrivacy back = new TL_account.setPrivacy();
        back.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
        back.rules.addAll(rules);
        ConnectionsManager.getInstance(account).sendRequest(back, (response, error) -> {
            if (response instanceof TL_account.privacyRules
                    && AyuPrivacyRules.same(original, ((TL_account.privacyRules) response).rules)) {
                final TL_account.privacyRules saved = (TL_account.privacyRules) response;
                AndroidUtilities.runOnUIThread(() -> ContactsController.getInstance(account)
                        .setPrivacyRules(saved.rules, ContactsController.PRIVACY_RULES_TYPE_LASTSEEN));
                callback.onRestored(true);
            } else if (triesLeft > 1) {
                AndroidUtilities.runOnUIThread(() -> restore(account, rules, original, triesLeft - 1, callback), 1500);
            } else {
                FileLog.e("AyuGram: peek online could not restore last seen rules: " + (error != null ? error.text : "differ"));
                callback.onRestored(false);
            }
        });
    }

    private static void done(Callback callback, TLRPC.UserStatus status, String error, boolean restored) {
        AndroidUtilities.runOnUIThread(() -> callback.onResult(status, error, restored));
    }
}
