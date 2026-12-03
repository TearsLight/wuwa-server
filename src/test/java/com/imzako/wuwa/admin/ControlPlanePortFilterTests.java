package com.imzako.wuwa.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.imzako.wuwa.config.WuwaProperties;

class ControlPlanePortFilterTests {

    @Test
    void gatewayStatusIsAvailableOnControlPort() throws Exception {
        var filter = new ControlPlanePortFilter(properties());
        var request = new MockHttpServletRequest("GET", "/api/gateway/status");
        request.setLocalPort(8800);
        var response = new MockHttpServletResponse();
        var invoked = new AtomicBoolean();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) -> invoked.set(true));

        assertThat(invoked).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void progressApiIsAvailableOnControlPort() throws Exception {
        var filter = new ControlPlanePortFilter(properties());
        var request = new MockHttpServletRequest("GET", "/api/progress");
        request.setLocalPort(8800);
        var response = new MockHttpServletResponse();
        var invoked = new AtomicBoolean();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) -> invoked.set(true));

        assertThat(invoked).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void progressApiIsHiddenFromGamePorts() throws Exception {
        var filter = new ControlPlanePortFilter(properties());
        var request = new MockHttpServletRequest("GET", "/api/progress");
        request.setLocalPort(10001);
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(404);
    }

    private static WuwaProperties properties() {
        return new WuwaProperties(
                10001,
                "127.0.0.1",
                8800,
                Path.of("state"),
                "127.0.0.1",
                13100,
                "https://example.invalid");
    }
}
