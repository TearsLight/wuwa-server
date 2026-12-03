package com.imzako.wuwa.login;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.Test;

class GameAccountSelectionServiceTests {

    @Test
    void activationRendersPostgresCompatibleConflictUpdate() {
        AtomicReference<String> executedSql = new AtomicReference<>();
        MockConnection connection = new MockConnection(context -> {
            executedSql.set(context.sql());
            return new MockResult[] {new MockResult(1)};
        });
        GameAccountSelectionService service = new GameAccountSelectionService(
                DSL.using(connection, SQLDialect.POSTGRES));

        service.activate(10_000_001L);

        assertThat(executedSql.get())
                .contains("on conflict (slot) do update set account_uid = ?")
                .doesNotContain("set game_account_selection.account_uid");
    }
}
