package com.eighteenChen.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class NotifyCredentialCryptoService {

    private static final String PREFIX = "gcm:v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final String masterKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public NotifyCredentialCryptoService(
            @Value("${miosen.messaging.credential-master-key:}") String masterKey) {
        this.masterKey = masterKey;
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return null;
        }
        byte[] iv = new byte[IV_LENGTH];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return PREFIX + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(
                            cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_ENCRYPT_FAILED", e);
        }
    }

    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) {
            return null;
        }
        if (!ciphertext.startsWith(PREFIX)) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_FORMAT_UNSUPPORTED");
        }
        String[] parts = ciphertext.split(":", 4);
        if (parts.length != 4) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_FORMAT_INVALID");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[2]);
            byte[] encrypted = Base64.getDecoder().decode(parts[3]);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_AUTH_FAILED", e);
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_DECRYPT_FAILED", e);
        }
    }

    private SecretKeySpec key() {
        if (masterKey == null || masterKey.isBlank()) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_MASTER_KEY_MISSING");
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(masterKey.trim());
            if (decoded.length != 32) {
                throw new IllegalStateException("NOTIFY_CREDENTIAL_MASTER_KEY_INVALID");
            }
            return new SecretKeySpec(decoded, "AES");
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("NOTIFY_CREDENTIAL_MASTER_KEY_INVALID", e);
        }
    }
}
