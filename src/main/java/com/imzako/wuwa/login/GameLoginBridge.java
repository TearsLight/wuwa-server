package com.imzako.wuwa.login;

import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Table;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.imzako.wuwa.login.GameAccountSelectionService.SelectedAccount;

@Service
public class GameLoginBridge {

    private static final Table<?> SESSIONS = table("player_sessions");
    private static final Field<String> TOKEN = field("token", String.class);
    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<String> CLIENT_USER_ID_HASH = field("client_user_id_hash", String.class);
    private static final Field<String> STATUS = field("status", String.class);
    private static final Field<OffsetDateTime> EXPIRES_AT = field("expires_at", OffsetDateTime.class);
    private static final Field<OffsetDateTime> CLOSED_AT = field("closed_at", OffsetDateTime.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final DSLContext database;
    private final GameAccountSelectionService selection;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public GameLoginBridge(
            DSLContext database,
            GameAccountSelectionService selection) {
        this.database = database;
        this.selection = selection;
    }

    @Transactional
    public GameSession issue(String clientUserId) {
        SelectedAccount account = selection.current().orElseThrow(NoActiveGameAccountException::new);
        String token = newToken();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime expiresAt = now.plusMinutes(15);

        database.update(SESSIONS)
                .set(STATUS, "CLOSED")
                .set(CLOSED_AT, currentOffsetDateTime())
                .where(PLAYER_UID.eq(account.uid()).and(STATUS.in("PENDING", "ACTIVE")))
                .execute();

        database.insertInto(SESSIONS)
                .columns(TOKEN, PLAYER_UID, CLIENT_USER_ID_HASH, STATUS, EXPIRES_AT)
                .values(token, account.uid(), sha256(clientUserId), "PENDING", expiresAt)
                .execute();
        return new GameSession(account.uid(), token, expiresAt);
    }

    /**
     * Consumes the one-time HTTP login ticket directly from PostgreSQL.
     *
     * <p>This is the native Java gateway boundary. It deliberately does not
     * inspect or mutate the legacy Zig account-link directory.</p>
     */
    @Transactional
    public long consume(String token) {
        if (token == null || token.length() != 64) {
            throw new InvalidGameTicketException();
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        Record1<Long> pending = database.select(PLAYER_UID)
                .from(SESSIONS)
                .where(TOKEN.eq(token)
                        .and(STATUS.eq("PENDING"))
                        .and(EXPIRES_AT.gt(now)))
                .forUpdate()
                .fetchOne();
        if (pending == null) {
            throw new InvalidGameTicketException();
        }

        int changed = database.update(SESSIONS)
                .set(STATUS, "ACTIVE")
                .set(field("consumed_at", OffsetDateTime.class), now)
                .where(TOKEN.eq(token).and(STATUS.eq("PENDING")))
                .execute();
        if (changed != 1) {
            throw new InvalidGameTicketException();
        }
        return pending.value1();
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record GameSession(long uid, String token, OffsetDateTime expiresAt) {
    }

    public static final class NoActiveGameAccountException extends RuntimeException {
    }

    public static final class InvalidGameTicketException extends RuntimeException {
    }
}
