package com.radolyn.ayugram;

import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

/**
 * AyuGram's switches: what to keep, and what the ghost mode stops sending.
 * Read from the main thread and the storage queue, so the fields are volatile.
 */
public final class AyuConfig {

    private static final String PREFS = "ayuconfig";

    // Keeping messages.
    public static volatile boolean saveDeletedMessages;
    /** Stories their authors deleted, as far as this phone had them. */
    public static volatile boolean saveDeletedStories;
    public static volatile boolean saveMessagesHistory;
    public static volatile boolean saveMedia;
    public static volatile boolean saveReactions;
    public static volatile boolean saveForBots;
    /** One-time media (photos, videos, round videos, voice) stays after it is viewed. */
    public static volatile boolean keepOnceMedia;

    // Pre-downloading incoming media, so a deleted message still has its file.
    public static volatile boolean preloadMedia;
    public static volatile boolean preloadPhotos;
    public static volatile boolean preloadVideos;
    public static volatile boolean preloadRounds;
    public static volatile boolean preloadVoices;
    /** Private chats only: a channel's videos would cost a lot of traffic. */
    public static volatile boolean preloadPrivateOnly;
    public static volatile boolean preloadWifiOnly;
    /** Files bigger than this are left alone. */
    public static volatile int preloadMaxMb;
    /** How much the kept attachments may take, in GB; 0 means no limit. */
    public static volatile int savedLimitGb;
    /** Ask the screen for its fastest mode instead of letting it choose. */
    public static volatile boolean maxRefreshRate;
    /** Let the system take screenshots of chats, one-time media and stories. */
    public static volatile boolean allowScreenshots;
    /** Show cloud one-time photos and videos as ordinary ones, marked as one-time. */
    public static volatile boolean showOnceAsRegular;

    // Notifying when someone deletes or edits a message.
    public static volatile boolean notifyDeleted;
    public static volatile boolean notifyEdited;
    /** Private chats only: a busy group would notify all day. */
    public static volatile boolean notifyPrivateOnly;
    /** Ask for the fingerprint or device PIN before showing the archive. */
    public static volatile boolean lockArchive;
    /** Kept messages older than this many days are forgotten; 0 keeps them forever. */
    public static volatile int retentionDays;
    /** Chats nothing is kept from. */
    private static volatile Set<Long> excludedDialogs = new HashSet<>();
    /** Chats kept from, but without notifications. */
    private static volatile Set<Long> mutedDialogs = new HashSet<>();
    /** Chats where ghost mode sends messages at once instead of scheduling them. */
    private static volatile Set<Long> ghostInstantDialogs = new HashSet<>();

    // Ghost mode: each is what Telegram normally sends; ghost mode turns all three off.
    public static volatile boolean sendReadPackets;
    public static volatile boolean sendOnlinePackets;
    public static volatile boolean sendUploadProgress;
    /** Tell story authors they were viewed. Off makes stories anonymous, with or without ghost mode. */
    public static volatile boolean sendStoryViews;
    /** In ghost mode, mark a chat read on the server once the account replies in it. */
    public static volatile boolean readAfterReply;
    /**
     * Send messages as scheduled a few seconds ahead: sending a message shows the account online
     * to everyone, a scheduled message the server delivers does not. AyuGram's way out.
     */
    public static volatile boolean useScheduledMessages;
    /** Right after anything that may show the account online, tell the server it is offline. */
    public static volatile boolean sendOfflineAfterOnline;
    /** How far ahead ghost mode schedules a message, in seconds (at least 11). */
    public static volatile int scheduleDelaySec;
    /** In ghost mode, still show "typing" in groups and channels. */
    public static volatile boolean typingInGroups;
    /** Turn ghost mode on and off by the clock. */
    public static volatile boolean ghostScheduleEnabled;
    /** The schedule's window, in minutes of the day. */
    public static volatile int ghostFromMinute;
    public static volatile int ghostToMinute;

    private static boolean loaded;

    private AyuConfig() {
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        final SharedPreferences p = prefs();
        saveDeletedMessages = p.getBoolean("saveDeletedMessages", true);
        saveDeletedStories = p.getBoolean("saveDeletedStories", true);
        saveMessagesHistory = p.getBoolean("saveMessagesHistory", true);
        saveMedia = p.getBoolean("saveMedia", true);
        saveReactions = p.getBoolean("saveReactions", true);
        saveForBots = p.getBoolean("saveForBots", false);
        keepOnceMedia = p.getBoolean("keepOnceMedia", true);
        preloadMedia = p.getBoolean("preloadMedia", true);
        preloadPhotos = p.getBoolean("preloadPhotos", true);
        preloadVideos = p.getBoolean("preloadVideos", true);
        preloadRounds = p.getBoolean("preloadRounds", true);
        preloadVoices = p.getBoolean("preloadVoices", true);
        preloadPrivateOnly = p.getBoolean("preloadPrivateOnly", true);
        preloadWifiOnly = p.getBoolean("preloadWifiOnly", false);
        preloadMaxMb = p.getInt("preloadMaxMb", 30);
        savedLimitGb = p.getInt("savedLimitGb", 2);
        maxRefreshRate = p.getBoolean("maxRefreshRate", true);
        allowScreenshots = p.getBoolean("allowScreenshots", true);
        showOnceAsRegular = p.getBoolean("showOnceAsRegular", true);
        notifyDeleted = p.getBoolean("notifyDeleted", true);
        notifyEdited = p.getBoolean("notifyEdited", false);
        notifyPrivateOnly = p.getBoolean("notifyPrivateOnly", true);
        lockArchive = p.getBoolean("lockArchive", false);
        retentionDays = p.getInt("retentionDays", 0);
        excludedDialogs = readIds(p, "excludedDialogs");
        mutedDialogs = readIds(p, "notifyMutedDialogs");
        ghostInstantDialogs = readIds(p, "ghostInstantDialogs");
        sendReadPackets = p.getBoolean("sendReadPackets", true);
        sendOnlinePackets = p.getBoolean("sendOnlinePackets", true);
        sendUploadProgress = p.getBoolean("sendUploadProgress", true);
        // Stories used to follow read receipts: keep that for whoever had ghost mode on.
        sendStoryViews = p.contains("sendStoryViews") ? p.getBoolean("sendStoryViews", true) : sendReadPackets;
        readAfterReply = p.getBoolean("readAfterReply", true);
        // Whoever already had the online status hidden gets the two new ghost parts with it.
        useScheduledMessages = p.contains("useScheduledMessages")
                ? p.getBoolean("useScheduledMessages", false) : !sendOnlinePackets;
        scheduleDelaySec = com.radolyn.ayugram.utils.AyuGhostPlan.clampDelay(p.getInt("scheduleDelaySec", 12));
        typingInGroups = p.getBoolean("typingInGroups", false);
        ghostScheduleEnabled = p.getBoolean("ghostScheduleEnabled", false);
        ghostFromMinute = p.getInt("ghostFromMinute", 23 * 60);
        ghostToMinute = p.getInt("ghostToMinute", 8 * 60);
        sendOfflineAfterOnline = p.contains("sendOfflineAfterOnline")
                ? p.getBoolean("sendOfflineAfterOnline", false) : !sendOnlinePackets;
        loaded = true;
    }

    public static void set(String key, boolean value) {
        load();
        prefs().edit().putBoolean(key, value).apply();
        switch (key) {
            case "saveDeletedMessages": saveDeletedMessages = value; break;
            case "saveDeletedStories": saveDeletedStories = value; break;
            case "saveMessagesHistory": saveMessagesHistory = value; break;
            case "saveMedia": saveMedia = value; break;
            case "saveReactions": saveReactions = value; break;
            case "saveForBots": saveForBots = value; break;
            case "keepOnceMedia": keepOnceMedia = value; break;
            case "preloadMedia": preloadMedia = value; break;
            case "preloadPhotos": preloadPhotos = value; break;
            case "preloadVideos": preloadVideos = value; break;
            case "preloadRounds": preloadRounds = value; break;
            case "preloadVoices": preloadVoices = value; break;
            case "preloadPrivateOnly": preloadPrivateOnly = value; break;
            case "preloadWifiOnly": preloadWifiOnly = value; break;
            case "maxRefreshRate": maxRefreshRate = value; break;
            case "allowScreenshots": allowScreenshots = value; break;
            case "showOnceAsRegular": showOnceAsRegular = value; break;
            case "notifyDeleted": notifyDeleted = value; break;
            case "notifyEdited": notifyEdited = value; break;
            case "notifyPrivateOnly": notifyPrivateOnly = value; break;
            case "lockArchive": lockArchive = value; break;
            case "sendReadPackets": sendReadPackets = value; break;
            case "sendOnlinePackets": sendOnlinePackets = value; break;
            case "sendUploadProgress": sendUploadProgress = value; break;
            case "sendStoryViews": sendStoryViews = value; break;
            case "readAfterReply": readAfterReply = value; break;
            case "useScheduledMessages": useScheduledMessages = value; break;
            case "sendOfflineAfterOnline": sendOfflineAfterOnline = value; break;
            case "typingInGroups": typingInGroups = value; break;
            case "ghostScheduleEnabled": ghostScheduleEnabled = value; break;
            default: throw new IllegalArgumentException(key);
        }
    }

    /** The current value, defaults included (an unset key is not "off"). */
    public static boolean get(String key) {
        load();
        switch (key) {
            case "saveDeletedMessages": return saveDeletedMessages;
            case "saveDeletedStories": return saveDeletedStories;
            case "saveMessagesHistory": return saveMessagesHistory;
            case "saveMedia": return saveMedia;
            case "saveReactions": return saveReactions;
            case "saveForBots": return saveForBots;
            case "keepOnceMedia": return keepOnceMedia;
            case "preloadMedia": return preloadMedia;
            case "preloadPhotos": return preloadPhotos;
            case "preloadVideos": return preloadVideos;
            case "preloadRounds": return preloadRounds;
            case "preloadVoices": return preloadVoices;
            case "preloadPrivateOnly": return preloadPrivateOnly;
            case "preloadWifiOnly": return preloadWifiOnly;
            case "maxRefreshRate": return maxRefreshRate;
            case "allowScreenshots": return allowScreenshots;
            case "showOnceAsRegular": return showOnceAsRegular;
            case "notifyDeleted": return notifyDeleted;
            case "notifyEdited": return notifyEdited;
            case "notifyPrivateOnly": return notifyPrivateOnly;
            case "lockArchive": return lockArchive;
            case "sendReadPackets": return sendReadPackets;
            case "sendOnlinePackets": return sendOnlinePackets;
            case "sendUploadProgress": return sendUploadProgress;
            case "sendStoryViews": return sendStoryViews;
            case "readAfterReply": return readAfterReply;
            case "useScheduledMessages": return useScheduledMessages;
            case "sendOfflineAfterOnline": return sendOfflineAfterOnline;
            case "typingInGroups": return typingInGroups;
            case "ghostScheduleEnabled": return ghostScheduleEnabled;
            default: throw new IllegalArgumentException(key);
        }
    }

    public static void setPreloadMaxMb(int mb) {
        load();
        preloadMaxMb = Math.max(1, mb);
        prefs().edit().putInt("preloadMaxMb", preloadMaxMb).apply();
    }

    public static void setSavedLimitGb(int gb) {
        load();
        savedLimitGb = Math.max(0, gb);
        prefs().edit().putInt("savedLimitGb", savedLimitGb).apply();
    }

    public static void setScheduleDelaySec(int seconds) {
        load();
        scheduleDelaySec = com.radolyn.ayugram.utils.AyuGhostPlan.clampDelay(seconds);
        prefs().edit().putInt("scheduleDelaySec", scheduleDelaySec).apply();
    }

    public static void setGhostWindow(int fromMinute, int toMinute) {
        load();
        ghostFromMinute = fromMinute;
        ghostToMinute = toMinute;
        prefs().edit().putInt("ghostFromMinute", fromMinute).putInt("ghostToMinute", toMinute).apply();
    }

    /** One-time notes (the ghost delay, peek online), keyed by name. */
    public static boolean noteShown(String key) {
        return prefs().getBoolean("note_" + key, false);
    }

    public static void markNoteShown(String key) {
        prefs().edit().putBoolean("note_" + key, true).apply();
    }

    public static void setRetentionDays(int days) {
        load();
        retentionDays = Math.max(0, days);
        prefs().edit().putInt("retentionDays", retentionDays).apply();
    }

    // ------------------------------------------------------------ per-chat sets

    private static Set<Long> readIds(SharedPreferences p, String key) {
        final Set<Long> ids = new HashSet<>();
        final Set<String> stored = p.getStringSet(key, null);
        if (stored != null) {
            for (String value : stored) {
                try {
                    ids.add(Long.parseLong(value));
                } catch (NumberFormatException ignore) {
                }
            }
        }
        return ids;
    }

    private static Set<Long> writeIds(String key, Set<Long> current, long dialogId, boolean add) {
        // Copy on write: readers on other threads keep a set nobody changes under them.
        final Set<Long> next = new HashSet<>(current);
        if (add) {
            next.add(dialogId);
        } else {
            next.remove(dialogId);
        }
        final Set<String> stored = new HashSet<>();
        for (Long id : next) {
            stored.add(String.valueOf(id));
        }
        prefs().edit().putStringSet(key, stored).apply();
        return next;
    }

    /** True when nothing from the chat is kept. */
    public static boolean isExcluded(long dialogId) {
        load();
        return excludedDialogs.contains(dialogId);
    }

    public static synchronized void setExcluded(long dialogId, boolean excluded) {
        load();
        excludedDialogs = writeIds("excludedDialogs", excludedDialogs, dialogId, excluded);
    }

    public static Set<Long> excludedDialogs() {
        load();
        return new HashSet<>(excludedDialogs);
    }

    /** True when the chat's deletions and edits are kept quietly. */
    public static boolean isNotifyMuted(long dialogId) {
        load();
        return mutedDialogs.contains(dialogId);
    }

    public static synchronized void setNotifyMuted(long dialogId, boolean muted) {
        load();
        mutedDialogs = writeIds("notifyMutedDialogs", mutedDialogs, dialogId, muted);
    }

    /** True when ghost mode sends to this chat at once (it then shows you online there). */
    public static boolean isGhostInstant(long dialogId) {
        load();
        return ghostInstantDialogs.contains(dialogId);
    }

    public static synchronized void setGhostInstant(long dialogId, boolean instant) {
        load();
        ghostInstantDialogs = writeIds("ghostInstantDialogs", ghostInstantDialogs, dialogId, instant);
    }

    public static Set<Long> ghostInstantDialogs() {
        load();
        return new HashSet<>(ghostInstantDialogs);
    }

    /**
     * True when the client should not ask Android to block screenshots.
     *
     * Safe to call from any thread and from a window's own setup, which is why
     * it swallows a failure: a missing preferences file must never keep a window
     * from opening.
     */
    public static boolean allowScreenshots() {
        try {
            load();
            return allowScreenshots;
        } catch (Throwable e) {
            return false;
        }
    }

    /** True when a cloud one-time photo or video is shown like an ordinary one. */
    public static boolean showOnceAsRegular() {
        try {
            load();
            return showOnceAsRegular;
        } catch (Throwable e) {
            return false;
        }
    }

    /** True when one-time media must survive being viewed. Safe to call from any thread. */
    public static boolean keepOnceMedia() {
        load();
        return keepOnceMedia;
    }

    /** How many files the preloader has asked for, for the diagnostics line. */
    public static void countPreloaded(int n) { bump("diagPreloaded", n); }

    // Diagnostics shown in AyuGram settings: where in the chain deleted messages stop.
    public static void countDeletesSeen(int n) { bump("diagDeletesSeen", n); }
    public static void countDeletesFound(int n) { bump("diagDeletesFound", n); }

    private static synchronized void bump(String key, int n) {
        if (n <= 0) {
            return;
        }
        final SharedPreferences p = prefs();
        p.edit().putInt(key, p.getInt(key, 0) + n).apply();
    }

    public static int diag(String key) {
        return prefs().getInt(key, 0);
    }

    public static boolean isGhostModeActive() {
        load();
        return !sendReadPackets && !sendOnlinePackets && !sendUploadProgress;
    }

    public static void setGhostMode(boolean on) {
        set("sendReadPackets", !on);
        set("sendOnlinePackets", !on);
        set("sendUploadProgress", !on);
        set("sendStoryViews", !on);
        set("useScheduledMessages", on);
        set("sendOfflineAfterOnline", on);
        com.radolyn.ayugram.utils.AyuPresenceLog.onGhostMode(on);
    }

    public static boolean saveDeletedMessageFor(int accountId, long dialogId) {
        load();
        return saveDeletedMessages && !excludedDialogs.contains(dialogId) && notABot(accountId, dialogId);
    }

    public static boolean saveEditedMessageFor(int accountId, long dialogId) {
        load();
        return saveMessagesHistory && !excludedDialogs.contains(dialogId) && notABot(accountId, dialogId);
    }

    private static boolean notABot(int accountId, long dialogId) {
        if (saveForBots || dialogId <= 0) {
            return true;
        }
        final TLRPC.User user = MessagesController.getInstance(accountId).getUser(dialogId);
        return user == null || !user.bot;
    }
}
