package com.trucktrack.location.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassengerDocumentCryptoTest {

    private final String key = Base64.getEncoder().encodeToString(new byte[32]);
    private final PassengerDocumentCrypto crypto = new PassengerDocumentCrypto(key, key);

    @Test
    void encryptsDocumentsWithRandomizedCiphertextAndStableFingerprint() {
        String first = crypto.encrypt("TEST-AB12");
        String second = crypto.encrypt("TEST-AB12");

        assertNotEquals(first, second);
        assertTrue(first.startsWith("v1:"));
        assertNotEquals("TESTAB12", first);
        assertTrue(crypto.fingerprint("TEST-AB12").equals(crypto.fingerprint("TEST AB12")));
        assertTrue(crypto.lastFour("TEST-AB12").equals("AB12"));
    }

    @Test
    void refusesToEncryptWhenTheExternalKeyIsNotConfigured() {
        PassengerDocumentCrypto unconfigured = new PassengerDocumentCrypto("", "");

        assertThrows(IllegalStateException.class, () -> unconfigured.encrypt("TEST-AB12"));
        assertThrows(IllegalStateException.class, () -> unconfigured.fingerprint("TEST-AB12"));
    }
}
