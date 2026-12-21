package com.radolyn.ayugram.utils;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Turning the account's privacy rules into the form setPrivacy takes, and comparing two sets of
 * rules: what "peek online" relies on to put the account's last seen settings back exactly.
 * Free of Android, tested on the JVM.
 */
public final class AyuPrivacyRules {

    /** Finds the input form of a user id; null when the user is not known. */
    public interface UserResolver {
        TLRPC.InputUser resolve(long userId);
    }

    private AyuPrivacyRules() {
    }

    /** The rules as input rules, or null when one of them cannot be rebuilt exactly. */
    public static ArrayList<TLRPC.InputPrivacyRule> toInput(List<TLRPC.PrivacyRule> rules, UserResolver users) {
        final ArrayList<TLRPC.InputPrivacyRule> out = new ArrayList<>();
        for (TLRPC.PrivacyRule rule : rules) {
            final TLRPC.InputPrivacyRule input = toInput(rule, users);
            if (input == null) {
                return null;
            }
            out.add(input);
        }
        return out;
    }

    /** The first rule that cannot be rebuilt, named for a report; null when all can. */
    public static String firstUnsupported(List<TLRPC.PrivacyRule> rules, UserResolver users) {
        for (TLRPC.PrivacyRule rule : rules) {
            if (toInput(rule, users) == null) {
                return rule == null ? "null" : rule.getClass().getSimpleName();
            }
        }
        return null;
    }

    static TLRPC.InputPrivacyRule toInput(TLRPC.PrivacyRule rule, UserResolver users) {
        if (rule instanceof TLRPC.TL_privacyValueAllowAll) {
            return new TLRPC.TL_inputPrivacyValueAllowAll();
        } else if (rule instanceof TLRPC.TL_privacyValueDisallowAll) {
            return new TLRPC.TL_inputPrivacyValueDisallowAll();
        } else if (rule instanceof TLRPC.TL_privacyValueAllowContacts) {
            return new TLRPC.TL_inputPrivacyValueAllowContacts();
        } else if (rule instanceof TLRPC.TL_privacyValueDisallowContacts) {
            return new TLRPC.TL_inputPrivacyValueDisallowContacts();
        } else if (rule instanceof TLRPC.TL_privacyValueAllowCloseFriends) {
            return new TLRPC.TL_inputPrivacyValueAllowCloseFriends();
        } else if (rule instanceof TLRPC.TL_privacyValueAllowPremium) {
            return new TLRPC.TL_inputPrivacyValueAllowPremium();
        } else if (rule instanceof TLRPC.TL_privacyValueAllowBots) {
            return new TLRPC.TL_inputPrivacyValueAllowBots();
        } else if (rule instanceof TLRPC.TL_privacyValueDisallowBots) {
            return new TLRPC.TL_inputPrivacyValueDisallowBots();
        } else if (rule instanceof TLRPC.TL_privacyValueAllowUsers) {
            final TLRPC.TL_inputPrivacyValueAllowUsers input = new TLRPC.TL_inputPrivacyValueAllowUsers();
            return addUsers(((TLRPC.TL_privacyValueAllowUsers) rule).users, input.users, users) ? input : null;
        } else if (rule instanceof TLRPC.TL_privacyValueDisallowUsers) {
            final TLRPC.TL_inputPrivacyValueDisallowUsers input = new TLRPC.TL_inputPrivacyValueDisallowUsers();
            return addUsers(((TLRPC.TL_privacyValueDisallowUsers) rule).users, input.users, users) ? input : null;
        } else if (rule instanceof TLRPC.TL_privacyValueAllowChatParticipants) {
            final TLRPC.TL_inputPrivacyValueAllowChatParticipants input = new TLRPC.TL_inputPrivacyValueAllowChatParticipants();
            input.chats.addAll(((TLRPC.TL_privacyValueAllowChatParticipants) rule).chats);
            return input;
        } else if (rule instanceof TLRPC.TL_privacyValueDisallowChatParticipants) {
            final TLRPC.TL_inputPrivacyValueDisallowChatParticipants input = new TLRPC.TL_inputPrivacyValueDisallowChatParticipants();
            input.chats.addAll(((TLRPC.TL_privacyValueDisallowChatParticipants) rule).chats);
            return input;
        }
        return null;
    }

    private static boolean addUsers(List<Long> ids, List<TLRPC.InputUser> out, UserResolver users) {
        for (Long id : ids) {
            final TLRPC.InputUser user = id == null ? null : users.resolve(id);
            if (user == null || user instanceof TLRPC.TL_inputUserEmpty) {
                return false;
            }
            out.add(user);
        }
        return true;
    }

    /** Whether two sets of rules mean the same: same kinds, same users and chats, in any order. */
    public static boolean same(List<TLRPC.PrivacyRule> a, List<TLRPC.PrivacyRule> b) {
        return signature(a).equals(signature(b));
    }

    static List<String> signature(List<TLRPC.PrivacyRule> rules) {
        final List<String> out = new ArrayList<>();
        if (rules == null) {
            return out;
        }
        for (TLRPC.PrivacyRule rule : rules) {
            final StringBuilder sig = new StringBuilder(rule == null ? "null" : rule.getClass().getSimpleName());
            final List<Long> ids = new ArrayList<>();
            if (rule instanceof TLRPC.TL_privacyValueAllowUsers) {
                ids.addAll(((TLRPC.TL_privacyValueAllowUsers) rule).users);
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowUsers) {
                ids.addAll(((TLRPC.TL_privacyValueDisallowUsers) rule).users);
            } else if (rule instanceof TLRPC.TL_privacyValueAllowChatParticipants) {
                ids.addAll(((TLRPC.TL_privacyValueAllowChatParticipants) rule).chats);
            } else if (rule instanceof TLRPC.TL_privacyValueDisallowChatParticipants) {
                ids.addAll(((TLRPC.TL_privacyValueDisallowChatParticipants) rule).chats);
            }
            Collections.sort(ids);
            sig.append(ids);
            out.add(sig.toString());
        }
        Collections.sort(out);
        return out;
    }

    /** True when the rules already let everyone see the last seen. */
    public static boolean allowsEveryone(List<TLRPC.PrivacyRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return false;
        }
        for (TLRPC.PrivacyRule rule : rules) {
            if (!(rule instanceof TLRPC.TL_privacyValueAllowAll)) {
                return false;
            }
        }
        return true;
    }
}
