package com.imzako.wuwa;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@EnabledIfEnvironmentVariable(named = "WUWA_TESTCONTAINERS", matches = "true")
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class WuwaServerApplicationTests {

    @Test
    void contextLoads() {
    }

}
