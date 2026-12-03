package com.imzako.wuwa.login;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

import com.imzako.wuwa.config.WuwaProperties;

@Service
public class LegacyConfigService {

    private static final int AES_KEY_BYTES = 32;
    private static final int AES_IV_BYTES = 16;

    private final Path indexRoot;
    private final SecretKeySpec key;
    private final IvParameterSpec iv;

    public LegacyConfigService(WuwaProperties properties) throws IOException {
        Path dataRoot = properties.dataRoot().toAbsolutePath().normalize();
        this.indexRoot = dataRoot.resolve("cfg/index").normalize();
        this.key = new SecretKeySpec(readBase64(dataRoot.resolve("cfg/key"), AES_KEY_BYTES), "AES");
        this.iv = new IvParameterSpec(readBase64(dataRoot.resolve("cfg/iv"), AES_IV_BYTES));
    }

    public String encryptedConfig(String requestPath) throws IOException, GeneralSecurityException {
        Path source = resolveConfigPath(requestPath);
        byte[] content = Files.readAllBytes(source);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key, iv);
        return Base64.getEncoder().encodeToString(cipher.doFinal(content));
    }

    public long sourceSize(String requestPath) throws IOException {
        return Files.size(resolveConfigPath(requestPath));
    }

    private Path resolveConfigPath(String requestPath) throws IOException {
        if (requestPath == null || requestPath.isBlank() || "/".equals(requestPath)
                || requestPath.startsWith("//")) {
            throw new InvalidConfigPathException(requestPath);
        }

        String relativePath = requestPath.startsWith("/") ? requestPath.substring(1) : requestPath;
        Path source = indexRoot.resolve(relativePath).normalize();
        if (!source.startsWith(indexRoot)) {
            throw new InvalidConfigPathException(requestPath);
        }
        if (!Files.isRegularFile(source)) {
            throw new ConfigNotFoundException(requestPath);
        }
        return source;
    }

    private static byte[] readBase64(Path path, int expectedBytes) throws IOException {
        String encoded = Files.readString(path, StandardCharsets.US_ASCII).trim();
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid Base64 data in " + path, exception);
        }
        if (decoded.length != expectedBytes) {
            throw new IOException("Invalid decoded length for " + path + ": " + decoded.length);
        }
        return decoded;
    }

    public static final class ConfigNotFoundException extends IOException {
        public ConfigNotFoundException(String requestPath) {
            super("Config file not found: " + requestPath);
        }
    }

    public static final class InvalidConfigPathException extends IOException {
        public InvalidConfigPathException(String requestPath) {
            super("Invalid config path: " + requestPath);
        }
    }
}
