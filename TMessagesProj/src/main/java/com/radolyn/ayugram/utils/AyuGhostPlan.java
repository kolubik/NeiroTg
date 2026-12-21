package com.radolyn.ayugram.utils;

/** Ghost mode rules apart from any I/O: the scheduling delay and the night window. Pure, tested on the JVM. */
public final class AyuGhostPlan {

    /** The server sends a message scheduled less than 10 seconds ahead at once; 11 keeps a margin. */
    public static final int MIN_DELAY_SEC = 11;
    public static final int MAX_DELAY_SEC = 60;
    public static final int[] DELAY_OPTIONS = {11, 12, 15, 20, 30};

    private AyuGhostPlan() {
    }

    public static int clampDelay(int seconds) {
        return Math.max(MIN_DELAY_SEC, Math.min(MAX_DELAY_SEC, seconds));
    }

    /**
     * Whether a minute of the day (0..1439) falls in the window from {@code fromMinute} to
     * {@code toMinute}; a window may run past midnight (22:00 to 07:00). Equal ends mean no window.
     */
    public static boolean inWindow(int minuteOfDay, int fromMinute, int toMinute) {
        if (fromMinute == toMinute) {
            return false;
        }
        if (fromMinute < toMinute) {
            return minuteOfDay >= fromMinute && minuteOfDay < toMinute;
        }
        return minuteOfDay >= fromMinute || minuteOfDay < toMinute;
    }

    /**
     * What the schedule should do now: turn ghost mode on (1), off (-1) or leave it (0). It acts
     * only when the window starts or ends, so a manual switch inside the window is respected.
     */
    public static int scheduleAction(boolean wasInWindow, boolean inWindow) {
        if (inWindow == wasInWindow) {
            return 0;
        }
        return inWindow ? 1 : -1;
    }

    /**
     * Whether ghost settings leave a gap: the online status is hidden, yet messages go out at
     * once, which shows the sender online all the same.
     */
    public static boolean sendingShowsOnline(boolean sendOnlinePackets, boolean useScheduledMessages) {
        return !sendOnlinePackets && !useScheduledMessages;
    }
}
