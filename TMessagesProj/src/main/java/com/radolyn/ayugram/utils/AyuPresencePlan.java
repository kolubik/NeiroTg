package com.radolyn.ayugram.utils;

import java.util.List;

/**
 * The account's own online history: what kinds of entries there are, and the summary since
 * ghost mode was last turned on. Pure, tested on the JVM.
 */
public final class AyuPresencePlan {

    public static final int GHOST_ON = 1;
    public static final int GHOST_OFF = 2;
    /** The server said the account is online (value: until when, unix seconds). */
    public static final int SERVER_ONLINE = 3;
    /** The server said the account is offline (value: last seen, unix seconds). */
    public static final int SERVER_OFFLINE = 4;
    /** This phone told the server "online" (ghost mode off). */
    public static final int SENT_ONLINE = 5;
    /** This phone told the server "offline" after it had said "online". */
    public static final int SENT_OFFLINE = 6;
    /** A message went out at once while the online status was hidden: it shows the sender online. */
    public static final int VISIBLE_SEND = 7;
    /** A check asked for by the user found the account online / offline (value as above). */
    public static final int CHECK_ONLINE = 8;
    public static final int CHECK_OFFLINE = 9;
    /** The server shows only "recently" and the like: the exact time is hidden. */
    public static final int SERVER_HIDDEN = 10;

    /** One entry of the history. */
    public static final class Entry {
        public final long timeMs;
        public final int kind;
        public final long value;

        public Entry(long timeMs, int kind, long value) {
            this.timeMs = timeMs;
            this.kind = kind;
            this.value = value;
        }
    }

    /** What happened since ghost mode was turned on. */
    public static final class Summary {
        /** Ghost mode is on, per the latest of its entries. */
        public final boolean ghostOn;
        /** When it was turned on, 0 when off or unknown. */
        public final long ghostSinceMs;
        /** Times the server showed the account online since then. */
        public final int seenOnline;
        /** Messages since then that went out at once and could show the account online. */
        public final int visibleSends;
        /** The latest moment the server showed the account online since then, 0 if never. */
        public final long lastSeenOnlineMs;

        Summary(boolean ghostOn, long ghostSinceMs, int seenOnline, int visibleSends, long lastSeenOnlineMs) {
            this.ghostOn = ghostOn;
            this.ghostSinceMs = ghostSinceMs;
            this.seenOnline = seenOnline;
            this.visibleSends = visibleSends;
            this.lastSeenOnlineMs = lastSeenOnlineMs;
        }
    }

    private AyuPresencePlan() {
    }

    /** Summary of entries given newest first. */
    public static Summary summary(List<Entry> newestFirst) {
        long ghostSince = 0;
        boolean ghostOn = false;
        for (Entry entry : newestFirst) {
            if (entry.kind == GHOST_ON) {
                ghostOn = true;
                ghostSince = entry.timeMs;
                break;
            }
            if (entry.kind == GHOST_OFF) {
                break;
            }
        }
        int seenOnline = 0;
        int visibleSends = 0;
        long lastOnline = 0;
        if (ghostOn) {
            for (Entry entry : newestFirst) {
                if (entry.timeMs < ghostSince) {
                    break;
                }
                if (entry.kind == SERVER_ONLINE || entry.kind == CHECK_ONLINE) {
                    seenOnline++;
                    lastOnline = Math.max(lastOnline, entry.timeMs);
                } else if (entry.kind == VISIBLE_SEND) {
                    visibleSends++;
                }
            }
        }
        return new Summary(ghostOn, ghostSince, seenOnline, visibleSends, lastOnline);
    }

    /**
     * Whether a status entry is worth keeping: only changes are, since the server repeats the
     * same status every minute or so.
     */
    public static boolean isChange(int previousKind, int kind) {
        return previousKind != kind;
    }
}
