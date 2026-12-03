package com.imzako.wuwa.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class LegacyCdnFallbackServiceTests {

    private HttpServer server;
    private LegacyCdnFallbackService service;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/prod/client/mix/Windows/KeyList.json", exchange -> {
            byte[] body = "{\"keys\":[]}".getBytes(StandardCharsets.UTF_8);
            assertThat(exchange.getRequestHeaders().getFirst("Range")).isEqualTo("bytes=0-11");
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.getResponseHeaders().add("Content-Range", "bytes 0-11/12");
            exchange.sendResponseHeaders(206, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        URI root = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/prod/client/");
        service = new LegacyCdnFallbackService(root, HttpClient.newHttpClient());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void proxiesMetadataAndRangeHeader() throws Exception {
        LegacyCdnFallbackService.UpstreamResponse response = service.fetch(
                "/mix/Windows/KeyList.json", "bytes=0-11");

        assertThat(response.status()).isEqualTo(206);
        assertThat(response.body()).isEqualTo("{\"keys\":[]}".getBytes(StandardCharsets.UTF_8));
        assertThat(response.headers().get("content-type")).containsExactly("application/json");
    }

    @Test
    void rejectsTraversalOutsideUpstreamRoot() {
        assertThatThrownBy(() -> service.fetch("/../secrets", null))
                .isInstanceOf(IOException.class);
    }
}
