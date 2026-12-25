package com.ems.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Hashes passwords with salted PBKDF2-HMAC-SHA256 from the JDK.
 *
 * <p>Version 1.0.0 stored a single round of salted SHA-256. Those hashes can still be
 * verified so that old accounts keep working; AuthService replaces them at the next login.
 */
public final class PasswordHasher {
    private static final String PREFIX = "pbkdf2";
    private static final int ITERATIONS = 600_000;
    private static final int KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    public static String newSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** Returns "pbkdf2:iterations:hash". */
    public static String hash(String password, String salt) {
        return PREFIX + ":" + ITERATIONS + ":" + pbkdf2(password, salt, ITERATIONS);
    }

    public static boolean verify(String password, String salt, String storedHash) {
        String actual;
        if (isLegacy(storedHash)) {
            actual = legacySha256(password, salt);
        } else {
            int iterations = Integer.parseInt(storedHash.split(":")[1]);
            actual = PREFIX + ":" + iterations + ":" + pbkdf2(password, salt, iterations);
        }
        return MessageDigest.isEqual(
                actual.getBytes(StandardCharsets.UTF_8), storedHash.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isLegacy(String storedHash) {
        return !storedHash.startsWith(PREFIX + ":");
    }

    private static String pbkdf2(String password, String salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(), Base64.getDecoder().decode(salt), iterations, KEY_BITS);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(key);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 is not available", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static String legacySha256(String password, String salt) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((salt + password).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
