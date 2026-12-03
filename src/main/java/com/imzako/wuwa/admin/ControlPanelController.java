package com.imzako.wuwa.admin;

import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.imzako.wuwa.admin.AccountService.Account;

@RestController
public class ControlPanelController {

    public static final String SESSION_UID = "controlPanelUid";
    public static final String SESSION_EMAIL = "controlPanelEmail";

    private final AccountService accounts;

    public ControlPanelController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/")
    ResponseEntity<Void> index() {
        return ResponseEntity.status(302).location(URI.create("/panel/index.html")).build();
    }

    @GetMapping("/panel/index.html")
    ResponseEntity<Resource> page() {
        return panelResource("index.html", MediaType.TEXT_HTML);
    }

    @GetMapping("/panel/styles.css")
    ResponseEntity<Resource> styles() {
        return panelResource("styles.css", MediaType.parseMediaType("text/css"));
    }

    @GetMapping("/panel/app.js")
    ResponseEntity<Resource> script() {
        return panelResource("app.js", MediaType.parseMediaType("text/javascript"));
    }

    @PostMapping("/api/auth/register")
    SessionResponse register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        Account account = accounts.register(body.email(), body.password(), body.confirmPassword());
        return establishSession(request, account);
    }

    @PostMapping("/api/auth/login")
    SessionResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        Account account = accounts.login(body.email(), body.password());
        return establishSession(request, account);
    }

    @GetMapping("/api/auth/session")
    SessionResponse session(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(SESSION_UID) == null) {
            return SessionResponse.anonymous();
        }
        return new SessionResponse(
                true,
                (Long) session.getAttribute(SESSION_UID),
                (String) session.getAttribute(SESSION_EMAIL));
    }

    @PostMapping("/api/auth/logout")
    SessionResponse logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return SessionResponse.anonymous();
    }

    private static SessionResponse establishSession(HttpServletRequest request, Account account) {
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(SESSION_UID, account.uid());
        session.setAttribute(SESSION_EMAIL, account.email());
        return new SessionResponse(true, account.uid(), account.email());
    }

    private static ResponseEntity<Resource> panelResource(String name, MediaType contentType) {
        return ResponseEntity.ok()
                .contentType(contentType)
                .body(new ClassPathResource("static/panel/" + name));
    }

    record LoginRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank String password) {
    }

    record RegisterRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank String password,
            @NotBlank String confirmPassword) {
    }

    record SessionResponse(boolean authenticated, Long uid, String email) {
        static SessionResponse anonymous() {
            return new SessionResponse(false, null, null);
        }
    }
}
