package com.imzako.wuwa.login;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.imzako.wuwa.admin.AccountException;
import com.imzako.wuwa.admin.AccountService;
import com.imzako.wuwa.config.WuwaProperties;
import com.imzako.wuwa.login.LegacyConfigService.ConfigNotFoundException;
import com.imzako.wuwa.login.LegacyConfigService.InvalidConfigPathException;
import com.imzako.wuwa.login.GameLoginBridge.GameSession;
import com.imzako.wuwa.login.GameLoginBridge.NoActiveGameAccountException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@RestController
public class LoginTakeoverController {

    private static final Logger log = LoggerFactory.getLogger(LoginTakeoverController.class);
    private static final String CREDENTIAL_PREFIX = "wuwa-auth:";

    private final LegacyConfigService configService;
    private final LegacyCdnFallbackService cdnFallbackService;
    private final GameLoginBridge gameLoginBridge;
    private final AccountService accountService;
    private final ObjectMapper objectMapper;
    private final WuwaProperties properties;
    private final AtomicLong loginSequence = new AtomicLong();

    public LoginTakeoverController(
            LegacyConfigService configService,
            LegacyCdnFallbackService cdnFallbackService,
            GameLoginBridge gameLoginBridge,
            AccountService accountService,
            ObjectMapper objectMapper,
            WuwaProperties properties) {
        this.configService = configService;
        this.cdnFallbackService = cdnFallbackService;
        this.gameLoginBridge = gameLoginBridge;
        this.accountService = accountService;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @GetMapping("/health")
    ResponseEntity<Void> health() {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/login")
    ResponseEntity<?> login(
            @RequestParam int loginType,
            @RequestParam String userId,
            @RequestParam String userName,
            @RequestParam String token,
            @RequestParam int userData,
            @RequestParam(required = false) String deviceId,
            @RequestParam(required = false) String loginTraceId,
            HttpServletRequest request) {
        if (request.getLocalPort() == properties.configPort()) {
            String query = request.getQueryString();
            String location = "http://127.0.0.1:10001/api/login"
                    + (query == null || query.isBlank() ? "" : "?" + query);
            log.info("LOGIN_TAKEOVER redirect configPort={} targetPort=10001", properties.configPort());
            return ResponseEntity.status(307).header(HttpHeaders.LOCATION, location).build();
        }

        long attempt = loginSequence.incrementAndGet();
        try {
            String ticketIdentity = authenticateGameCredentials(userId);
            GameSession session = gameLoginBridge.issue(ticketIdentity);
            log.info(
                    "LOGIN_TAKEOVER accepted attempt={} uid={} loginType={} userIdLength={} userData={} gateway={}:{}",
                    attempt,
                    session.uid(),
                    loginType,
                    userId.length(),
                    userData,
                    properties.gatewayHost(),
                    properties.gatewayPort());

            LoginResult result = new LoginResult(
                    0,
                    true,
                    null,
                    session.token(),
                    List.of(new ClientGatewayConfig(properties.gatewayHost(), properties.gatewayPort())),
                    userData,
                    0);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(result);
        } catch (AccountException exception) {
            log.warn("LOGIN_TAKEOVER rejected attempt={} reason={}", attempt, exception.code());
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(
                    new LoginResult(1, true, exception.getMessage(), null, null, userData, null));
        } catch (InvalidGameCredentialsException exception) {
            log.warn("LOGIN_TAKEOVER rejected attempt={} reason=invalid-game-credentials", attempt);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(
                    new LoginResult(1, true, "邮箱或密码格式无效", null, null, userData, null));
        } catch (NoActiveGameAccountException exception) {
            log.warn("LOGIN_TAKEOVER rejected attempt={} reason=no-active-web-account", attempt);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(
                    new LoginResult(1, true, "请先在 http://127.0.0.1:8800 注册或登录", null, null, userData, null));
        }
    }

    private String authenticateGameCredentials(String userId) {
        if (!userId.startsWith(CREDENTIAL_PREFIX)) {
            return userId;
        }
        try {
            GameCredentials credentials = objectMapper.readValue(
                    userId.substring(CREDENTIAL_PREFIX.length()),
                    GameCredentials.class);
            if (credentials.email() == null || credentials.password() == null) {
                throw new InvalidGameCredentialsException();
            }
            AccountService.Account account = accountService.login(credentials.email(), credentials.password());
            return account.email();
        } catch (JacksonException exception) {
            throw new InvalidGameCredentialsException();
        }
    }

    @GetMapping("/**")
    ResponseEntity<?> config(HttpServletRequest request) {
        if (request.getLocalPort() != properties.configPort()) {
            return ResponseEntity.notFound().build();
        }

        String path = request.getRequestURI();
        try {
            String body = configService.encryptedConfig(path);
            log.info("CONFIG_TAKEOVER served path={} sourceBytes={}", path, configService.sourceSize(path));
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
        } catch (ConfigNotFoundException exception) {
            try {
                LegacyCdnFallbackService.UpstreamResponse upstream = cdnFallbackService.fetch(
                        path, request.getHeader(HttpHeaders.RANGE));
                ResponseEntity.BodyBuilder response = ResponseEntity.status(upstream.status());
                copyHeader(upstream, response, HttpHeaders.CONTENT_TYPE);
                copyHeader(upstream, response, HttpHeaders.CONTENT_RANGE);
                copyHeader(upstream, response, HttpHeaders.ACCEPT_RANGES);
                copyHeader(upstream, response, HttpHeaders.ETAG);
                copyHeader(upstream, response, HttpHeaders.LAST_MODIFIED);
                copyHeader(upstream, response, HttpHeaders.CACHE_CONTROL);
                log.info(
                        "CONFIG_CDN_FALLBACK served path={} status={} responseBytes={}",
                        path,
                        upstream.status(),
                        upstream.body().length);
                return response.body(upstream.body());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                log.error("CONFIG_CDN_FALLBACK interrupted path={}", path, interrupted);
                return ResponseEntity.internalServerError().build();
            } catch (IOException fallbackFailure) {
                log.error("CONFIG_CDN_FALLBACK failed path={}", path, fallbackFailure);
                return ResponseEntity.status(502).build();
            }
        } catch (InvalidConfigPathException exception) {
            log.warn("CONFIG_TAKEOVER rejected path={}", path);
            return ResponseEntity.badRequest().build();
        } catch (IOException | GeneralSecurityException exception) {
            log.error("CONFIG_TAKEOVER failed path={}", path, exception);
            return ResponseEntity.internalServerError().build();
        }
    }

    private static void copyHeader(
            LegacyCdnFallbackService.UpstreamResponse upstream,
            ResponseEntity.BodyBuilder response,
            String name) {
        upstream.headers().getOrDefault(name.toLowerCase(), List.of())
                .forEach(value -> response.header(name, value));
    }

    private record ClientGatewayConfig(String host, int port) {
    }

    private record GameCredentials(String email, String password) {
    }

    private record LoginResult(
            int code,
            boolean hasRpc,
            String errMessage,
            String token,
            List<ClientGatewayConfig> udpHosts,
            int userData,
            Integer sex) {
    }

    private static final class InvalidGameCredentialsException extends RuntimeException {
    }
}
