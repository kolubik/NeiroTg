package org.telegram.ai;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Builds the chat transcript the AI summary reads. Pure, tested on the JVM. */
public final class AiChatText {

    /** One message of the transcript. */
    public static final class Line {
        public final String author;
        public final int date;
        public final String text;

        public Line(String author, int date, String text) {
            this.author = author;
            this.date = date;
            this.text = text;
        }
    }

    private AiChatText() {
    }

    /**
     * "[HH:mm] Author: text" per line, in the given (time) order. When it would pass
     * {@code maxChars}, the oldest lines go first: the latest messages are what a summary is for.
     */
    public static String transcript(List<Line> lines, int maxChars) {
        return transcript(lines, maxChars, TimeZone.getDefault());
    }

    static String transcript(List<Line> lines, int maxChars, TimeZone zone) {
        final SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.US);
        time.setTimeZone(zone);
        final StringBuilder out = new StringBuilder();
        for (int i = lines.size() - 1; i >= 0; i--) {
            final Line line = lines.get(i);
            final String text = line.text == null ? "" : line.text.replaceAll("\\s+", " ").trim();
            if (text.isEmpty()) {
                continue;
            }
            final String entry = "[" + time.format(new Date(line.date * 1000L)) + "] "
                    + (line.author == null ? "?" : line.author) + ": " + text + "\n";
            if (out.length() + entry.length() > maxChars) {
                break;
            }
            out.insert(0, entry);
        }
        return out.toString().trim();
    }
}
