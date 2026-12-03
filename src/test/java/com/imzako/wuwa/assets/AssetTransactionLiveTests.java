package com.imzako.wuwa.assets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.imzako.wuwa.WuwaServerApplication;

@EnabledIfEnvironmentVariable(named = "WUWA_LIVE_DB_TEST", matches = "true")
@SpringBootTest(
        classes = WuwaServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "wuwa.legacy-sync-interval-ms=3600000")
class AssetTransactionLiveTests {

    private static final long UID = 10_000_001L;
    private static final int ITEM_ID = 50_001;

    @Autowired
    AssetTransactionService transactions;

    @Autowired
    DSLContext database;

    @Test
    void commitsBalancedAdjustmentsAndRollsBackInsufficientDeduction() {
        long original = quantity();
        try {
            assertThat(transactions.adjustItem(UID, ITEM_ID, 1)).isEqualTo(original + 1);
            assertThat(transactions.adjustItem(UID, ITEM_ID, -1)).isEqualTo(original);

            assertThatThrownBy(() -> transactions.adjustItem(UID, ITEM_ID, -(original + 1)))
                    .isInstanceOf(AssetException.class)
                    .hasMessage("物品数量不足");
            assertThat(quantity()).isEqualTo(original);
        } finally {
            long current = quantity();
            if (current != original) {
                transactions.adjustItem(UID, ITEM_ID, original - current);
            }
        }
    }

    private long quantity() {
        Long quantity = database.select(field("quantity", Long.class))
                .from(table("player_items"))
                .where(field("player_uid", Long.class).eq(UID)
                        .and(field("item_id", Integer.class).eq(ITEM_ID)))
                .fetchOne(field("quantity", Long.class));
        return quantity == null ? 0 : quantity;
    }
}
