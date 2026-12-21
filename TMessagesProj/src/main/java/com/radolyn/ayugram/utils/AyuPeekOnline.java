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
 * The account's rules are put back exactly. If one of them cannot be rebuilt, the peek does not
 * start, so it never leaves the privacy settings changed.
 */
public final class AyuPeekOnline {

    public interface Callback {
        /** On the main thread: the status found, or an error text; {@code restored} false is serious. */
        void onResult(TLRPC.UserStatus status, String error, boolean restored);
    }

    private AyuPeekOnline() {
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
            final ArrayList<TLRPC.InputPrivacyRule> restore = toInput(controller, current.rules);
            if (restore == null) {
                done(callback, null, "rules", true);
                return;
            }
            if (allowsEveryone(current.rules)) {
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
                fetch(account, target, status -> restore(account, restore, 3, restored -> {
                    done(callback, status, status == null ? "status" : null, restored);
                }));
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

    /** Puts the account's rules back, trying again a few times: they must not stay open. */
    private static void restore(int account, ArrayList<TLRPC.InputPrivacyRule> rules, int triesLeft, RestoreCallback callback) {
        final TL_account.setPrivacy back = new TL_account.setPrivacy();
        back.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
        back.rules.addAll(rules);
        ConnectionsManager.getInstance(account).sendRequest(back, (response, error) -> {
            if (response instanceof TL_account.privacyRules) {
                final TL_account.privacyRules saved = (TL_account.privacyRules) response;
                AndroidUtilities.runOnUIThread(() -> ContactsController.getInstance(account)
                        .setPrivacyRules(saved.rules, ContactsController.PRIVACY_RULES_TYPE_LASTSEEN));
                callback.onRestored(true);
            } else if (triesLeft > 1) {
                AndroidUtilities.runOnUIThread(() -> restore(account, rules, triesLeft - 1, callback), 1500);
            } else {
                FileLog.e("AyuGram: peek online could not restore last seen rules: " + (error != null ? error.text : "?"));
                callback.onRestored(false);
            }
        });
    }

    private static void done(Callback callback, TLRPC.UserStatus status, String error, boolean restored) {
        AndroidUtilities.runOnUIThread(() -> callback.onResult(status, error, restored));
    }

    private static boolean allowsEveryone(ArrayList<TLRPC.PrivacyRule> rules) {
        for (TLRPC.PrivacyRule rule : rules) {
            if (!(rule instanceof TLRPC.TL_privacyValueAllowAll)) {
                return false;
            }
        }
        return !rules.isEmpty();
    }

    /** The rules as input rules for setPrivacy, or null when one cannot be rebuilt exactly. */
    static ArrayList<TLRPC.InputPrivacyRule> toInput(MessagesController controller, ArrayList<TLRPC.PrivacyRule> rules) {
        final ArrayList<TLRPC.InputPrivacyRule> out = new ArrayList<>();
        for (TLRPC.PrivacyRule rule : rules) {
            final TLRPC.InputPrivacyRule input;
            if (rule instanceof TLRPC.TL_privacyValueAllowAll) {
                input = new TLRPC.TL_inputPrivacyValueAllowAll();
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowAll) {
                input = new TLRPC.TL_inputPrivacyValueDisallowAll();
            } else if (rule instanceof TLRPC.TL_privacyValueAllowContacts) {
                input = new TLRPC.TL_inputPrivacyValueAllowContacts();
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowContacts) {
                input = new TLRPC.TL_inputPrivacyValueDisallowContacts();
            } else if (rule instanceof TLRPC.TL_privacyValueAllowCloseFriends) {
                input = new TLRPC.TL_inputPrivacyValueAllowCloseFriends();
            } else if (rule instanceof TLRPC.TL_privacyValueAllowPremium) {
                input = new TLRPC.TL_inputPrivacyValueAllowPremium();
            } else if (rule instanceof TLRPC.TL_privacyValueAllowBots) {
                input = new TLRPC.TL_inputPrivacyValueAllowBots();
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowBots) {
                input = new TLRPC.TL_inputPrivacyValueDisallowBots();
            } else if (rule instanceof TLRPC.TL_privacyValueAllowUsers) {
                final TLRPC.TL_inputPrivacyValueAllowUsers users = new TLRPC.TL_inputPrivacyValueAllowUsers();
                if (!addUsers(controller, ((TLRPC.TL_privacyValueAllowUsers) rule).users, users.users)) {
                    return null;
                }
                input = users;
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowUsers) {
                final TLRPC.TL_inputPrivacyValueDisallowUsers users = new TLRPC.TL_inputPrivacyValueDisallowUsers();
                if (!addUsers(controller, ((TLRPC.TL_privacyValueDisallowUsers) rule).users, users.users)) {
                    return null;
                }
                input = users;
            } else if (rule instanceof TLRPC.TL_privacyValueAllowChatParticipants) {
                final TLRPC.TL_inputPrivacyValueAllowChatParticipants chats = new TLRPC.TL_inputPrivacyValueAllowChatParticipants();
                chats.chats.addAll(((TLRPC.TL_privacyValueAllowChatParticipants) rule).chats);
                input = chats;
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowChatParticipants) {
                final TLRPC.TL_inputPrivacyValueDisallowChatParticipants chats = new TLRPC.TL_inputPrivacyValueDisallowChatParticipants();
                chats.chats.addAll(((TLRPC.TL_privacyValueDisallowChatParticipants) rule).chats);
                input = chats;
            } else {
                // A rule type this build does not know: do not touch the settings.
                return null;
            }
            out.add(input);
        }
        return out;
    }

    private static boolean addUsers(MessagesController controller, ArrayList<Long> ids, ArrayList<TLRPC.InputUser> out) {
        for (Long id : ids) {
            final TLRPC.InputUser user = controller.getInputUser(id);
            if (user == null || user instanceof TLRPC.TL_inputUserEmpty) {
                return false;
            }
            out.add(user);
        }
        return true;
    }
}
