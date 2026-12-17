package com.radolyn.ayugram.utils;

/**
 * What a Telegram api_id and api_hash look like, for the keys a user types in. Pure, tested on
 * the JVM.
 */
public final class NeiroApiKeysPlan {

    private NeiroApiKeysPlan() {
    }

    /** The api_id as a number, or 0 when it is not a positive whole number. */
    public static int parseId(String value) {
        if (value == null) {
            return 0;
        }
        final String trimmed = value.trim();
        if (!trimmed.matches("[0-9]{1,10}")) {
            return 0;
        }
        try {
            final long id = Long.parseLong(trimmed);
            return id > 0 && id <= Integer.MAX_VALUE ? (int) id : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean validId(int id) {
        return id > 0;
    }

    /** The api_hash, trimmed and lower-cased, or null when it is not 32 hex digits. */
    public static String parseHash(String value) {
        if (value == null) {
            return null;
        }
        final String trimmed = value.trim().toLowerCase(java.util.Locale.US);
        return trimmed.matches("[0-9a-f]{32}") ? trimmed : null;
    }

    public static boolean validHash(String hash) {
        return parseHash(hash) != null;
    }

    /**
     * Which keys the app runs with: the user's own when they entered a valid pair, else the
     * ones built in when those are valid, else none (the app then asks for them).
     */
    public static boolean useOwn(int ownId, String ownHash) {
        return validId(ownId) && validHash(ownHash);
    }
}
