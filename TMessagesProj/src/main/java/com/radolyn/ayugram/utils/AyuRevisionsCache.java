package com.radolyn.ayugram.utils;

import com.radolyn.ayugram.database.AyuStore;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which messages of a chat have earlier versions kept, so the chat can mark them without asking
 * the database while it draws. Loaded once when a chat opens, added to as edits are kept.
 */
public final class AyuRevisionsCache {

    private static final ConcurrentHashMap<String, Set<Integer>> chats = new ConcurrentHashMap<>();

    private AyuRevisionsCache() {
    }

    private static String key(int account, long dialogId) {
        return account + ":" + dialogId;
    }

    /** Reads the chat's revised message ids in the background, once per chat. */
    public static void load(int account, long dialogId) {
        final String key = key(account, dialogId);
        if (chats.containsKey(key)) {
            return;
        }
        chats.put(key, Collections.newSetFromMap(new ConcurrentHashMap<>()));
        final long userId = UserConfig.getInstance(account).getClientUserId();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                chats.get(key).addAll(AyuStore.get().getRevisedMessageIds(userId, dialogId));
            } catch (Exception e) {
                FileLog.e("AyuGram: revisions cache", e);
            }
        });
    }

    public static boolean has(int account, long dialogId, int messageId) {
        final Set<Integer> ids = chats.get(key(account, dialogId));
        return ids != null && ids.contains(messageId);
    }

    /** A new earlier version was just kept. */
    public static void add(int account, long dialogId, int messageId) {
        final Set<Integer> ids = chats.get(key(account, dialogId));
        if (ids != null) {
            ids.add(messageId);
        }
    }
}
