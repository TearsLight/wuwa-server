package com.imzako.wuwa.gateway;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
final class NativeReconnectRegistry {

    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ConcurrentHashMap<Long, Token> tokens = new ConcurrentHashMap<>();

    String issue(long uid) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String value = HexFormat.of().formatHex(bytes);
        tokens.put(uid, new Token(value, System.nanoTime() + TOKEN_LIFETIME.toNanos()));
        return value;
    }

    boolean validate(long uid, String supplied) {
        Token token = tokens.get(uid);
        if (token == null || token.expiresAtNanos() < System.nanoTime() || supplied == null) {
            if (token != null) {
                tokens.remove(uid, token);
            }
            return false;
        }
        return MessageDigest.isEqual(token.value().getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                supplied.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    private record Token(String value, long expiresAtNanos) {
    }
}
