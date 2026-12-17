package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class AyuCrashReportTest {

    @Test
    public void reportCarriesVersionsDeviceAndTrace() {
        String report = AyuCrashReport.format("NeiroTg 13.4.6 (7421)", "16 (API 36)", "samsung SM-X",
                "main", 0L, new IllegalStateException("boom"));
        assertTrue(report.startsWith("App: NeiroTg 13.4.6 (7421)\nAndroid: 16 (API 36)\nDevice: samsung SM-X\nThread: main\n"));
        assertTrue(report.contains("Time: 1970-01-01 00:00:00 UTC"));
        assertTrue(report.contains("java.lang.IllegalStateException: boom"));
        assertEquals("java.lang.IllegalStateException: boom", AyuCrashReport.headline(report));
    }

    @Test
    public void longReportsAreCut() {
        StringBuilder message = new StringBuilder();
        for (int i = 0; i < AyuCrashReport.MAX_CHARS; i++) {
            message.append('x');
        }
        String report = AyuCrashReport.format("a", "b", "c", "d", 0L, new RuntimeException(message.toString()));
        assertTrue(report.length() <= AyuCrashReport.MAX_CHARS + 5);
    }

    @Test
    public void fileNamesRoundTripAndOthersAreIgnored() {
        assertEquals(1234L, AyuCrashReport.timeOf(AyuCrashReport.fileName(1234L)));
        assertEquals(-1L, AyuCrashReport.timeOf("crash_x.txt"));
        assertEquals(-1L, AyuCrashReport.timeOf("notes.txt"));
    }

    @Test
    public void keepsOnlyTheNewestReports() {
        List<String> names = Arrays.asList("crash_1.txt", "crash_3.txt", "other.txt", "crash_2.txt");
        assertEquals(Arrays.asList("crash_1.txt"), AyuCrashReport.toDelete(names, 2));
        assertTrue(AyuCrashReport.toDelete(names, 3).isEmpty());
    }
}
