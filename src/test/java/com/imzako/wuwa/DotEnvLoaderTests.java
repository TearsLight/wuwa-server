package com.imzako.wuwa;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DotEnvLoaderTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void readsQuotesCommentsAndVariableExpansion() throws Exception {
        Path file = temporaryDirectory.resolve(".env");
        Files.writeString(file, """
                # local runtime
                JAVA_HOME=E:\\DevEnv\\Java\\jdk-21
                PATH=${JAVA_HOME}\\bin;${PATH}
                SPRING_DATASOURCE_USERNAME='wuwa'
                """);

        Map<String, String> values = DotEnvLoader.read(file, Map.of("PATH", "system-path"));

        assertThat(values.get("JAVA_HOME")).isEqualTo("E:\\DevEnv\\Java\\jdk-21");
        assertThat(values.get("PATH")).isEqualTo("E:\\DevEnv\\Java\\jdk-21\\bin;system-path");
        assertThat(values.get("SPRING_DATASOURCE_USERNAME")).isEqualTo("wuwa");
    }
}
