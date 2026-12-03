package com.imzako.wuwa.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.imzako.wuwa.config.WuwaProperties;

class LegacyConfigServiceTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void encryptsLegacyConfigWithConfiguredKeyAndIv() throws Exception {
        byte[] key = sequentialBytes(32, 1);
        byte[] iv = sequentialBytes(16, 33);
        Path config = prepareState(key, iv).resolve("cfg/index/mix/Windows/config.json");
        Files.createDirectories(config.getParent());
        Files.writeString(config, "{\"LoginServers\":[]}", StandardCharsets.UTF_8);

        LegacyConfigService service = new LegacyConfigService(properties());
        byte[] encrypted = Base64.getDecoder().decode(service.encryptedConfig("/mix/Windows/config.json"));

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        assertThat(cipher.doFinal(encrypted))
                .isEqualTo(Files.readAllBytes(config));
    }

    @Test
    void rejectsTraversalOutsideConfigIndex() throws Exception {
        prepareState(sequentialBytes(32, 1), sequentialBytes(16, 33));
        LegacyConfigService service = new LegacyConfigService(properties());

        assertThatThrownBy(() -> service.encryptedConfig("/../key"))
                .isInstanceOf(LegacyConfigService.InvalidConfigPathException.class);
    }

    private Path prepareState(byte[] key, byte[] iv) throws Exception {
        Path state = temporaryDirectory.resolve("state");
        Files.createDirectories(state.resolve("cfg/index"));
        Files.writeString(state.resolve("cfg/key"), Base64.getEncoder().encodeToString(key));
        Files.writeString(state.resolve("cfg/iv"), Base64.getEncoder().encodeToString(iv));
        return state;
    }

    private WuwaProperties properties() {
        return new WuwaProperties(
                5500,
                "127.0.0.1",
                8800,
                temporaryDirectory.resolve("state"),
                "127.0.0.1",
                13100,
                "https://cdn.invalid/prod/client/");
    }

    private static byte[] sequentialBytes(int length, int start) {
        byte[] bytes = new byte[length];
        for (int index = 0; index < length; index++) {
            bytes[index] = (byte) (start + index);
        }
        return bytes;
    }
}
