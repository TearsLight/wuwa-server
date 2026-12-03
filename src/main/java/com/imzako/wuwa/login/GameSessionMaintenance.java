package com.imzako.wuwa.login;

import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record2;
import org.jooq.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GameSessionMaintenance {

    private static final Logger log = LoggerFactory.getLogger(GameSessionMaintenance.class);
    private static final Table<?> SESSIONS = table("player_sessions");
    private static final Field<String> TOKEN = field("token", String.class);
    private static final Field<String> STATUS = field("status", String.class);
    private static final Field<OffsetDateTime> EXPIRES_AT = field("expires_at", OffsetDateTime.class);
    private static final Field<OffsetDateTime> CLOSED_AT = field("closed_at", OffsetDateTime.class);

    private final DSLContext database;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public GameSessionMaintenance(DSLContext database) {
        this.database = database;
    }

    @Scheduled(fixedDelay = 1000)
    public void updateTicketStates() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<Record2<String, OffsetDateTime>> pending;
        try {
            pending = database.select(TOKEN, EXPIRES_AT)
                    .from(SESSIONS)
                    .where(STATUS.eq("PENDING"))
                    .fetch();
        } catch (RuntimeException exception) {
            log.debug("GAME_SESSION maintenance skipped: database unavailable");
            return;
        }

        for (Record2<String, OffsetDateTime> ticket : pending) {
            String token = ticket.value1();
            if (!ticket.value2().isAfter(now)) {
                database.update(SESSIONS)
                        .set(STATUS, "EXPIRED")
                        .set(CLOSED_AT, currentOffsetDateTime())
                        .where(TOKEN.eq(token).and(STATUS.eq("PENDING")))
                        .execute();
            }
        }
    }
}
