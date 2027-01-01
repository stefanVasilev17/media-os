package com.architecturalthinking.mediaos.publishing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/** AES-GCM for the YouTube token. Without a key the calendar works, but YouTube cannot be connected. */
@Component
class PublishingCrypto {
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    PublishingCrypto(@Value("${mediaos.publishing.encryption-key:}") String keyBase64) {
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(keyBase64.strip()); }
        catch (IllegalArgumentException e) { bytes = new byte[0]; }
        key = bytes.length == 32 ? new SecretKeySpec(bytes, "AES") : null;
    }

    boolean ready() { return key != null; }

    String encrypt(String value) {
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, iv, 0).doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] all = new byte[12 + sealed.length];
            System.arraycopy(iv, 0, all, 0, 12);
            System.arraycopy(sealed, 0, all, 12, sealed.length);
            return "v1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(all);
        } catch (GeneralSecurityException e) { throw new IllegalStateException("Publishing encryption failed.", e); }
    }

    String decrypt(String value) {
        if (value == null || !value.startsWith("v1:")) throw new IllegalStateException("Unknown publishing secret format.");
        try {
            byte[] all = Base64.getUrlDecoder().decode(value.substring(3));
            return new String(cipher(Cipher.DECRYPT_MODE, all, 0).doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | RuntimeException e) { throw new IllegalStateException("Publishing decryption failed.", e); }
    }

    private Cipher cipher(int mode, byte[] iv, int offset) throws GeneralSecurityException {
        if (key == null) throw new IllegalStateException("Publishing encryption key is not configured.");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(128, iv, offset, 12));
        return cipher;
    }
}
