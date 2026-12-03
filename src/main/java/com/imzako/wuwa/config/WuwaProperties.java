package com.imzako.wuwa.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("wuwa")
public record WuwaProperties(
        int configPort,
        String controlHost,
        int controlPort,
        Path dataRoot,
        String gatewayHost,
        int gatewayPort,
        String upstreamCdnUrl) {
}
