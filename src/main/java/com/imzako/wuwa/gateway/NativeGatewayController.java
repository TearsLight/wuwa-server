package com.imzako.wuwa.gateway;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gateway")
@ConditionalOnBean(NativeGameGateway.class)
final class NativeGatewayController {

    private final NativeGameGateway gateway;

    NativeGatewayController(NativeGameGateway gateway) {
        this.gateway = gateway;
    }

    @GetMapping("/status")
    NativeGameGateway.GatewayStatus status() {
        return gateway.status();
    }
}
