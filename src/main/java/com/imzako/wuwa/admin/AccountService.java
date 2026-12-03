package com.imzako.wuwa.admin;

import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Record3;
import org.jooq.Table;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.imzako.wuwa.login.GameAccountSelectionService;
import com.imzako.wuwa.player.PlayerPersistenceService;

@Service
public class AccountService {

    private static final Table<?> ACCOUNTS = table("accounts");
    private static final Field<Long> UID = field("uid", Long.class);
    private static final Field<String> EMAIL = field("email", String.class);
    private static final Field<String> EMAIL_NORMALIZED = field("email_normalized", String.class);
    private static final Field<String> PASSWORD_HASH = field("password_hash", String.class);
    private static final Field<OffsetDateTime> UPDATED_AT = field("updated_at", OffsetDateTime.class);
    private static final Field<OffsetDateTime> LAST_LOGIN_AT = field("last_login_at", OffsetDateTime.class);

    private final DSLContext database;
    private final PasswordEncoder passwordEncoder;
    private final GameAccountSelectionService gameAccountSelection;
    private final PlayerPersistenceService players;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public AccountService(
            DSLContext database,
            PasswordEncoder passwordEncoder,
            GameAccountSelectionService gameAccountSelection,
            PlayerPersistenceService players) {
        this.database = database;
        this.passwordEncoder = passwordEncoder;
        this.gameAccountSelection = gameAccountSelection;
        this.players = players;
    }

    @Transactional
    public Account register(String email, String password, String confirmation) {
        String normalizedEmail = normalizeEmail(email);
        validatePassword(password);
        if (!password.equals(confirmation)) {
            throw new AccountException(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH", "两次输入的密码不一致");
        }

        Record created = database.insertInto(ACCOUNTS)
                .columns(EMAIL, EMAIL_NORMALIZED, PASSWORD_HASH, LAST_LOGIN_AT)
                .values(email.trim(), normalizedEmail, passwordEncoder.encode(password), OffsetDateTime.now(ZoneOffset.UTC))
                .onConflict(EMAIL_NORMALIZED)
                .doNothing()
                .returning(UID, EMAIL, EMAIL_NORMALIZED)
                .fetchOne();

        if (created == null) {
            throw new AccountException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "该邮箱已注册");
        }

        Account account = new Account(created.get(UID), created.get(EMAIL));
        players.createForAccount(account.uid(), account.email());
        gameAccountSelection.activate(account.uid());
        return account;
    }

    @Transactional
    public Account login(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        Record3<Long, String, String> stored = database.select(UID, EMAIL, PASSWORD_HASH)
                .from(ACCOUNTS)
                .where(EMAIL_NORMALIZED.eq(normalizedEmail))
                .fetchOne();

        if (stored == null || !passwordEncoder.matches(password, stored.value3())) {
            throw new AccountException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "邮箱或密码错误");
        }

        database.update(ACCOUNTS)
                .set(LAST_LOGIN_AT, currentOffsetDateTime())
                .set(UPDATED_AT, currentOffsetDateTime())
                .where(UID.eq(stored.value1()))
                .execute();

        Account account = new Account(stored.value1(), stored.value2());
        players.createForAccount(account.uid(), account.email());
        gameAccountSelection.activate(account.uid());
        return account;
    }

    private static String normalizeEmail(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalized.isBlank() || normalized.length() > 320) {
            throw new AccountException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", "请输入有效邮箱");
        }
        return normalized;
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new AccountException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "密码至少需要 8 个字符");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AccountException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_LONG", "密码不能超过 72 个字节");
        }
    }

    public record Account(long uid, String email) {
    }
}
