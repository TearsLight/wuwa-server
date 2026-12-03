package com.imzako.wuwa.gateway;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;

import javax.crypto.Cipher;

final class ClientKeyEncryptor {

    private final PublicKey key;

    ClientKeyEncryptor(byte[] pkcs1Der) {
        this.key = parsePkcs1(pkcs1Der);
    }

    byte[] encrypt(byte[] sessionKey) {
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            return cipher.doFinal(sessionKey);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to encrypt the game session key", exception);
        }
    }

    private static PublicKey parsePkcs1(byte[] der) {
        try {
            DerCursor root = new DerCursor(der);
            DerCursor sequence = root.sequence();
            BigInteger modulus = sequence.integer();
            BigInteger exponent = sequence.integer();
            sequence.requireFinished();
            root.requireFinished();
            return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(modulus, exponent));
        } catch (GeneralSecurityException exception) {
            throw new IllegalArgumentException("Invalid RSA client public key", exception);
        }
    }

    private static final class DerCursor {

        private final byte[] input;
        private final int end;
        private int position;

        private DerCursor(byte[] input) {
            this(input, 0, input.length);
        }

        private DerCursor(byte[] input, int position, int end) {
            this.input = input;
            this.position = position;
            this.end = end;
        }

        private DerCursor sequence() {
            expect(0x30);
            int length = length();
            require(length);
            DerCursor child = new DerCursor(input, position, position + length);
            position += length;
            return child;
        }

        private BigInteger integer() {
            expect(0x02);
            int length = length();
            require(length);
            byte[] value = java.util.Arrays.copyOfRange(input, position, position + length);
            position += length;
            return new BigInteger(1, value);
        }

        private int length() {
            require(1);
            int first = Byte.toUnsignedInt(input[position++]);
            if (first < 0x80) {
                return first;
            }
            int count = first & 0x7F;
            if (count == 0 || count > 4) {
                throw new IllegalArgumentException("Unsupported DER length");
            }
            require(count);
            int result = 0;
            for (int index = 0; index < count; index++) {
                result = (result << 8) | Byte.toUnsignedInt(input[position++]);
            }
            return result;
        }

        private void expect(int tag) {
            require(1);
            if (Byte.toUnsignedInt(input[position++]) != tag) {
                throw new IllegalArgumentException("Unexpected DER tag");
            }
        }

        private void require(int count) {
            if (count < 0 || position + count > end) {
                throw new IllegalArgumentException("Truncated DER key");
            }
        }

        private void requireFinished() {
            if (position != end) {
                throw new IllegalArgumentException("Trailing DER key data");
            }
        }
    }
}
