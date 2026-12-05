package com.trucktrack.location.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public class PassengerDocumentCrypto {

    private static final int NONCE_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private final byte[] encryptionKey;
    private final byte[] fingerprintKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public PassengerDocumentCrypto(
            @Value("${passenger.document-encryption-key:}") String encryptionKey,
            @Value("${passenger.document-fingerprint-key:}") String fingerprintKey) {
        this.encryptionKey = decodeKey(encryptionKey, "PASSENGER_ID_ENCRYPTION_KEY");
        this.fingerprintKey = decodeKey(fingerprintKey, "PASSENGER_ID_FINGERPRINT_KEY");
    }

    public String encrypt(String document) {
        byte[] key = requireKey(encryptionKey, "PASSENGER_ID_ENCRYPTION_KEY");
        byte[] nonce = new byte[NONCE_LENGTH_BYTES];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"),
                new GCMParameterSpec(GCM_TAG_LENGTH_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(normalize(document).getBytes(StandardCharsets.UTF_8));
            byte[] payload = Arrays.copyOf(nonce, nonce.length + ciphertext.length);
            System.arraycopy(ciphertext, 0, payload, nonce.length, ciphertext.length);
            return "v1:" + Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to encrypt passenger document.", ex);
        }
    }

    public String fingerprint(String document) {
        byte[] key = requireKey(fingerprintKey, "PASSENGER_ID_FINGERPRINT_KEY");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return java.util.HexFormat.of().formatHex(
                mac.doFinal(normalize(document).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to fingerprint passenger document.", ex);
        }
    }

    public String lastFour(String document) {
        String normalized = normalize(document);
        return normalized.substring(Math.max(0, normalized.length() - 4));
    }

    public String normalize(String document) {
        return document.replaceAll("[^A-Za-z0-9]", "").toUpperCase(java.util.Locale.ROOT);
    }

    private static byte[] decodeKey(String encodedKey, String propertyName) {
        if (encodedKey == null || encodedKey.isBlank()) {
            return new byte[0];
        }
        try {
            byte[] key = Base64.getDecoder().decode(encodedKey);
            if (key.length != 32) {
                throw new IllegalArgumentException(propertyName + " must decode to exactly 32 bytes.");
            }
            return key;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(propertyName + " must be a Base64-encoded 32-byte key.", ex);
        }
    }

    private static byte[] requireKey(byte[] key, String propertyName) {
        if (key.length != 32) {
            throw new IllegalStateException(propertyName + " must be configured before passenger documents are accepted.");
        }
        return key;
    }
}
