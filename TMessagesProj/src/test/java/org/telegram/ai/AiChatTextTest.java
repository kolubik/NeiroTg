package org.telegram.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

public class AiChatTextTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    /** 2026-12-17 10:00 UTC. */
    private static final int T = 1_797_501_600;

    @Test
    public void linesRunInOrderWithTimeAndAuthor() {
        List<AiChatText.Line> lines = new ArrayList<>();
        lines.add(new AiChatText.Line("Anna", T, "hi\n  there"));
        lines.add(new AiChatText.Line("Me", T + 60, "hello"));
        assertEquals("[10:00] Anna: hi there\n[10:01] Me: hello", AiChatText.transcript(lines, 1000, UTC));
    }

    @Test
    public void emptyTextsAreSkipped() {
        List<AiChatText.Line> lines = new ArrayList<>();
        lines.add(new AiChatText.Line("Anna", T, "   "));
        lines.add(new AiChatText.Line("Anna", T, null));
        assertEquals("", AiChatText.transcript(lines, 1000, UTC));
    }

    @Test
    public void overTheLimitTheOldestLinesGo() {
        List<AiChatText.Line> lines = new ArrayList<>();
        lines.add(new AiChatText.Line("Old", T, "first message that is long enough"));
        lines.add(new AiChatText.Line("New", T + 60, "latest"));
        String out = AiChatText.transcript(lines, 30, UTC);
        assertTrue(out.contains("New: latest"));
        assertFalse(out.contains("Old"));
    }
}
