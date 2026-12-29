package com.playrang.recharge;

import static org.junit.Assert.*;
import com.playrang.recharge.core.Crypto;
import com.playrang.recharge.core.Lockout;
import com.playrang.recharge.core.Store;
import org.junit.Test;

public class CoreTest {
    @Test public void pinHashRoundTrip() {
        byte[] salt = Crypto.salt();
        byte[] h = Crypto.hash("4826", salt, Crypto.ITERATIONS);
        assertTrue(Crypto.matches("4826", salt, Crypto.ITERATIONS, h));
        assertFalse(Crypto.matches("4827", salt, Crypto.ITERATIONS, h));
        assertFalse(Crypto.matches("4826", Crypto.salt(), Crypto.ITERATIONS, h));
        assertArrayEquals(h, Crypto.unhex(Crypto.hex(h)));
    }
    @Test public void pinRules() {
        assertTrue(Crypto.isGoodPin("4826"));
        assertFalse(Crypto.isGoodPin("1111")); assertFalse(Crypto.isGoodPin("1234")); assertFalse(Crypto.isGoodPin("4321"));
        assertFalse(Crypto.isGoodPin("12a4")); assertFalse(Crypto.isGoodPin("123"));
        assertTrue(Crypto.isGoodPassword("abc123")); assertFalse(Crypto.isGoodPassword("abcdef")); assertFalse(Crypto.isGoodPassword("a1"));
    }
    @Test public void lockoutAfterFiveThenThirtySeconds() {
        Lockout l = new Lockout(0, 0); long t = 1_000_000L;
        for (int i = 4; i >= 1; i--) assertEquals(i, l.fail(t));
        assertEquals(0, l.fail(t));
        assertEquals(30_000L, l.remaining(t));
        assertEquals(1_000L, l.remaining(t + 29_000L));
        assertEquals(0L, l.remaining(t + 30_000L));
        // clock moved back: still at most 30 s
        Lockout k = new Lockout(0, t + 30_000L); assertEquals(30_000L, k.remaining(t - 999_999L));
    }
    @Test public void rupeeFormat() {
        assertEquals("₹349", Store.rupees(34900));
        assertEquals("₹4.91", Store.rupees(491));
        assertEquals("₹1,00,000", Store.rupees(10000000));
        assertEquals("₹12,345.50", Store.rupees(1234550));
    }
    @Test public void allUsedStringKeysExist() throws Exception {
        java.io.File dir = new java.io.File("src/main/java/com/playrang/recharge");
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("(?:\\b[sf]|I18n\\.s)\\(\"([a-z0-9_]+)\"");
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (String f : new String[]{"MainActivity.java", "Catalog.java"}) {
            String src = new String(java.nio.file.Files.readAllBytes(new java.io.File(dir, f).toPath()), "UTF-8");
            java.util.regex.Matcher m = p.matcher(src);
            while (m.find()) if (!I18n.keys().contains(m.group(1))) missing.add(m.group(1));
            java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("\"(intro[1-4]_[td])\"").matcher(src);
            while (m2.find()) if (!I18n.keys().contains(m2.group(1))) missing.add(m2.group(1));
        }
        assertTrue("missing strings: " + missing, missing.isEmpty());
    }
}
