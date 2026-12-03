package com.imzako.wuwa.login;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Compatibility endpoints used by the client's telemetry SDK.
 *
 * <p>The local server does not collect telemetry, but the SDK still expects its
 * configuration and upload requests to complete successfully. Returning an
 * empty JSON object disables optional remote configuration without leaving the
 * client's HTTP retry queue permanently pending.</p>
 */
@RestController
@RequestMapping("/TDCfg")
final class TelemetryConfigController {

    @GetMapping(value = "/config", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> config() {
        return Map.of();
    }

    @PostMapping(value = "/sync", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> sync(@RequestBody(required = false) byte[] ignoredPayload) {
        return Map.of();
    }
}
