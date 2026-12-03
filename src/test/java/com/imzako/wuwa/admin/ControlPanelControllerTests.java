package com.imzako.wuwa.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.imzako.wuwa.admin.AccountService.Account;

class ControlPanelControllerTests {

    @Test
    void registrationCreatesBrowserSessionWithAllocatedUid() {
        AccountService accounts = mock(AccountService.class);
        when(accounts.register("pilot@example.com", "password-123", "password-123"))
                .thenReturn(new Account(10_000_042L, "pilot@example.com"));
        ControlPanelController controller = new ControlPanelController(accounts);
        MockHttpServletRequest request = new MockHttpServletRequest();

        ControlPanelController.SessionResponse response = controller.register(
                new ControlPanelController.RegisterRequest(
                        "pilot@example.com",
                        "password-123",
                        "password-123"),
                request);

        assertThat(response.authenticated()).isTrue();
        assertThat(response.uid()).isEqualTo(10_000_042L);
        assertThat(request.getSession(false)).isNotNull();
        assertThat(request.getSession(false).getAttribute(ControlPanelController.SESSION_UID))
                .isEqualTo(10_000_042L);
    }

    @Test
    void logoutInvalidatesBrowserSession() {
        ControlPanelController controller = new ControlPanelController(mock(AccountService.class));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(ControlPanelController.SESSION_UID, 10_000_042L);

        ControlPanelController.SessionResponse response = controller.logout(request);

        assertThat(response.authenticated()).isFalse();
        assertThat(request.isRequestedSessionIdValid()).isFalse();
    }
}
