package com.playrang.recharge.core;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PBKDF2 hashing for the PIN, password and security answer. Pure Java so it is unit-testable. */
public final class Crypto {
    private Crypto() {}
    public static final int ITERATIONS = 12000;
    private static final SecureRandom RNG = new SecureRandom();

    public static byte[] salt() { byte[] s = new byte[16]; RNG.nextBytes(s); return s; }

    public static byte[] hash(String secret, byte[] salt, int iterations) {
        char[] chars = secret.toCharArray();
        try {
            KeySpec spec = new PBEKeySpec(chars, salt, iterations, 256);
            // PBKDF2WithHmacSHA1 exists on every Android version from API 21; SHA256 needs API 26.
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
            return f.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 unavailable", e);
        } finally {
            java.util.Arrays.fill(chars, '\0');
        }
    }

    public static boolean matches(String secret, byte[] salt, int iterations, byte[] expected) {
        if (salt == null || expected == null) return false;
        return MessageDigest.isEqual(hash(secret, salt, iterations), expected);
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }
    public static byte[] unhex(String s) {
        if (s == null || (s.length() & 1) == 1) return null;
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return out;
    }

    public static String otp() { return String.format("%06d", RNG.nextInt(1000000)); }

    /** 4 digits, not all the same, not a simple run like 1234 / 4321. */
    public static boolean isGoodPin(String p) {
        if (p == null || !p.matches("\\d{4}")) return false;
        boolean same = true; for (int i = 1; i < 4; i++) if (p.charAt(i) != p.charAt(0)) same = false;
        if (same) return false;
        if ("0123456789".contains(p) || "9876543210".contains(p)) return false;
        return true;
    }
    /** At least 6 characters with a letter and a digit. */
    public static boolean isGoodPassword(String p) {
        return p != null && p.length() >= 6 && p.matches(".*[A-Za-z].*") && p.matches(".*\\d.*");
    }
    public static String normAnswer(String a) { return a == null ? "" : a.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " "); }
}
