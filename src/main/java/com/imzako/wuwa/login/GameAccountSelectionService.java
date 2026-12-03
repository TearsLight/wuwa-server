package com.imzako.wuwa.login;

import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record2;
import org.jooq.Table;
import org.springframework.stereotype.Service;

@Service
public class GameAccountSelectionService {

    private static final Table<?> SELECTION = table("game_account_selection");
    private static final Table<?> ACCOUNTS = table("accounts");
    // PostgreSQL rejects a qualified target column on the left side of an
    // ON CONFLICT DO UPDATE assignment ("table.column = ..."). Keep the
    // mutation fields unqualified so jOOQ renders valid PostgreSQL UPSERT SQL.
    private static final Field<Short> SLOT = field("slot", Short.class);
    private static final Field<Long> SELECTED_UID = field("account_uid", Long.class);
    private static final Field<java.time.OffsetDateTime> UPDATED_AT =
            field("updated_at", java.time.OffsetDateTime.class);
    private static final Field<Long> ACCOUNT_UID = field("accounts.uid", Long.class);
    private static final Field<String> EMAIL = field("accounts.email", String.class);

    private final DSLContext database;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public GameAccountSelectionService(DSLContext database) {
        this.database = database;
    }

    public void activate(long uid) {
        database.insertInto(SELECTION)
                .columns(SLOT, SELECTED_UID, UPDATED_AT)
                .values((short) 1, uid, OffsetDateTime.now(ZoneOffset.UTC))
                .onConflict(SLOT)
                .doUpdate()
                .set(SELECTED_UID, uid)
                .set(UPDATED_AT, currentOffsetDateTime())
                .execute();
    }

    public Optional<SelectedAccount> current() {
        Record2<Long, String> selected = database.select(ACCOUNT_UID, EMAIL)
                .from(SELECTION)
                .join(ACCOUNTS).on(ACCOUNT_UID.eq(SELECTED_UID))
                .where(SLOT.eq((short) 1))
                .fetchOne();
        if (selected == null) {
            return Optional.empty();
        }
        return Optional.of(new SelectedAccount(selected.value1(), selected.value2()));
    }

    public record SelectedAccount(long uid, String email) {
    }
}
