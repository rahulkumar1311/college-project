package com.rahul.jodaan.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Pure Java PBKDF2WithHmacSHA256 password hashing with random salt.
 */
public final class PasswordHasher {

    private static final int ITERATIONS = 65_536;
    private static final int KEY_LENGTH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {}

    public static String generateSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String hashPassword(String password, String saltBase64) {
        if (password == null || saltBase64 == null) {
            throw new IllegalArgumentException("Password and salt must not be null");
        }
        try {
            byte[] salt = Base64.getDecoder().decode(saltBase64);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 hashing failed", e);
        }
    }

    public static boolean verifyPassword(String password, String saltBase64, String expectedHash) {
        if (password == null || expectedHash == null) return false;
        if (saltBase64 == null || saltBase64.isBlank()) {
            // Legacy SHA-256 fallback for demo seed accounts before activation
            String sha = com.rahul.jodaan.repository.DatabaseManager.sha256(password);
            return MessageDigest.isEqual(sha.getBytes(), expectedHash.getBytes());
        }
        String computed = hashPassword(password, saltBase64);
        return MessageDigest.isEqual(computed.getBytes(), expectedHash.getBytes());
    }
}
