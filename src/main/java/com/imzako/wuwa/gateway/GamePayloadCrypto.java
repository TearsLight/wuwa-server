package com.imzako.wuwa.gateway;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

final class GamePayloadCrypto {

    private static final String CIPHER = "AES/ECB/PKCS5Padding";

    private GamePayloadCrypto() {
    }

    static byte[] encrypt(byte[] plaintext, byte[] key, long sequence) {
        if (plaintext.length == 0) {
            return plaintext;
        }
        byte[] transformed = Arrays.copyOf(plaintext, plaintext.length);
        transformed[(int) (sequence % transformed.length)] ^= key[(int) (sequence % key.length)];
        return crypt(Cipher.ENCRYPT_MODE, transformed, key);
    }

    static byte[] decrypt(byte[] ciphertext, byte[] key, long sequence) {
        if (ciphertext.length == 0) {
            return ciphertext;
        }
        byte[] plaintext = crypt(Cipher.DECRYPT_MODE, ciphertext, key);
        plaintext[(int) (sequence % plaintext.length)] ^= key[(int) (sequence % key.length)];
        return plaintext;
    }

    private static byte[] crypt(int mode, byte[] input, byte[] key) {
        if (key.length != 32) {
            throw new IllegalArgumentException("The game session key must contain 32 bytes");
        }
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(mode, new SecretKeySpec(key, "AES"));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Game payload encryption is unavailable", exception);
        }
    }
}
