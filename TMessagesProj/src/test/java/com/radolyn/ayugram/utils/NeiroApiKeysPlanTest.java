package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NeiroApiKeysPlanTest {

    @Test
    public void apiIdIsAPositiveNumber() {
        assertEquals(1234567, NeiroApiKeysPlan.parseId(" 1234567 "));
        assertEquals(0, NeiroApiKeysPlan.parseId("0"));
        assertEquals(0, NeiroApiKeysPlan.parseId("-5"));
        assertEquals(0, NeiroApiKeysPlan.parseId("12a"));
        assertEquals(0, NeiroApiKeysPlan.parseId("99999999999"));
        assertEquals(0, NeiroApiKeysPlan.parseId(null));
    }

    @Test
    public void apiHashIs32HexDigits() {
        assertEquals("0123456789abcdef0123456789abcdef",
                NeiroApiKeysPlan.parseHash(" 0123456789ABCDEF0123456789abcdef "));
        assertNull(NeiroApiKeysPlan.parseHash("0123456789abcdef"));
        assertNull(NeiroApiKeysPlan.parseHash("0123456789abcdef0123456789abcdeg"));
        assertNull(NeiroApiKeysPlan.parseHash(null));
    }

    @Test
    public void ownKeysWinOnlyAsAValidPair() {
        assertTrue(NeiroApiKeysPlan.useOwn(5, "0123456789abcdef0123456789abcdef"));
        assertFalse(NeiroApiKeysPlan.useOwn(0, "0123456789abcdef0123456789abcdef"));
        assertFalse(NeiroApiKeysPlan.useOwn(5, "short"));
    }
}
