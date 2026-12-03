package com.imzako.wuwa.login;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.time.OffsetDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.imzako.wuwa.admin.AccountService;
import com.imzako.wuwa.admin.AccountService.Account;
import com.imzako.wuwa.config.WuwaProperties;
import com.imzako.wuwa.login.GameLoginBridge.GameSession;

import tools.jackson.databind.ObjectMapper;

class LoginTakeoverControllerTests {

    private AccountService accounts;
    private GameLoginBridge gameLoginBridge;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountService.class);
        gameLoginBridge = mock(GameLoginBridge.class);
        WuwaProperties properties = new WuwaProperties(
                5500,
                "127.0.0.1",
                8800,
                Path.of("data"),
                "127.0.0.1",
                13100,
                "https://cdn.invalid/prod/client/");
        LoginTakeoverController controller = new LoginTakeoverController(
                mock(LegacyConfigService.class),
                mock(LegacyCdnFallbackService.class),
                gameLoginBridge,
                accounts,
                new ObjectMapper(),
                properties);
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void authenticatesInjectedEmailAndPasswordBeforeIssuingTicket() throws Exception {
        when(accounts.login("pilot@example.com", "password-123"))
                .thenReturn(new Account(10_000_042L, "pilot@example.com"));
        when(gameLoginBridge.issue("pilot@example.com"))
                .thenReturn(new GameSession(10_000_042L, "a".repeat(64), OffsetDateTime.now().plusMinutes(15)));

        mvc.perform(loginRequest("wuwa-auth:{\"email\":\"pilot@example.com\",\"password\":\"password-123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.token").value("a".repeat(64)))
                .andExpect(jsonPath("$.udpHosts[0].host").value("127.0.0.1"))
                .andExpect(jsonPath("$.udpHosts[0].port").value(13100));

        verify(accounts).login("pilot@example.com", "password-123");
        verify(gameLoginBridge).issue("pilot@example.com");
    }

    @Test
    void rejectsMalformedInjectedCredentialsWithoutIssuingTicket() throws Exception {
        mvc.perform(loginRequest("wuwa-auth:not-json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.errMessage").value("邮箱或密码格式无效"));

        verify(accounts, never()).login(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        verify(gameLoginBridge, never()).issue(org.mockito.ArgumentMatchers.anyString());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder loginRequest(String userId) {
        return get("/api/login")
                .queryParam("loginType", "0")
                .queryParam("userId", userId)
                .queryParam("userName", "")
                .queryParam("token", "")
                .queryParam("userData", "0")
                .with(request -> {
                    request.setLocalPort(10001);
                    return request;
                });
    }
}
