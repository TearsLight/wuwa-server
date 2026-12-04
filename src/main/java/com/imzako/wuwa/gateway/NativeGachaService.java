package com.imzako.wuwa.gateway;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.springframework.stereotype.Service;

import com.imzako.wuwa.assets.GachaStaticData;
import com.imzako.wuwa.assets.GachaTransactionService;

/** Bridges the persisted Java gacha model to the native game protocol. */
@Service
final class NativeGachaService {

    private static final Table<?> BANNERS = table("gacha_banners");
    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> GACHA_ID = field("gacha_id", Integer.class);
    private static final Field<Integer> SELECTED_POOL_ID = field("selected_pool_id", Integer.class);
    private static final Field<Integer> DAILY_PULLS = field("daily_pulls", Integer.class);
    private static final Field<Long> TOTAL_PULLS = field("total_pulls", Long.class);
    private static final Field<OffsetDateTime> UPDATED_AT = field("updated_at", OffsetDateTime.class);

    private final DSLContext database;
    private final GachaStaticData staticData;
    private final GachaTransactionService transactions;

    NativeGachaService(
            DSLContext database,
            GachaStaticData staticData,
            GachaTransactionService transactions) {
        this.database = database;
        this.staticData = staticData;
        this.transactions = transactions;
    }

    List<Banner> banners(long uid) {
        Map<Integer, Banner> saved = new LinkedHashMap<>();
        database.select(GACHA_ID, SELECTED_POOL_ID, DAILY_PULLS, TOTAL_PULLS)
                .from(BANNERS)
                .where(PLAYER_UID.eq(uid))
                .fetch()
                .forEach(record -> saved.put(record.get(GACHA_ID), new Banner(
                        record.get(GACHA_ID),
                        record.get(SELECTED_POOL_ID),
                        record.get(DAILY_PULLS),
                        record.get(TOTAL_PULLS))));
        return staticData.gachaIds().stream()
                .filter(id -> !staticData.pools(id).isEmpty())
                .map(id -> {
                    Banner banner = saved.get(id);
                    int fallbackPool = staticData.firstPool(id);
                    if (banner == null) {
                        return new Banner(id, fallbackPool, 0, 0);
                    }
                    if (!staticData.poolBelongsToGacha(id, banner.poolId())) {
                        return new Banner(id, fallbackPool, banner.dailyPulls(), banner.totalPulls());
                    }
                    return banner;
                })
                .toList();
    }

    boolean selectPool(long uid, int gachaId, int poolId) {
        if (!staticData.poolBelongsToGacha(gachaId, poolId)) {
            return false;
        }
        database.insertInto(BANNERS)
                .columns(PLAYER_UID, GACHA_ID, SELECTED_POOL_ID)
                .values(uid, gachaId, poolId)
                .onConflict(PLAYER_UID, GACHA_ID)
                .doUpdate()
                .set(SELECTED_POOL_ID, poolId)
                .set(UPDATED_AT, OffsetDateTime.now(ZoneOffset.UTC))
                .execute();
        return true;
    }

    GachaTransactionService.GachaResult pull(
            long uid,
            UUID requestId,
            int gachaId,
            int times) {
        return transactions.pull(uid, requestId, gachaId, times);
    }

    GachaStaticData staticData() {
        return staticData;
    }

    record Banner(int gachaId, int poolId, int dailyPulls, long totalPulls) {
    }
}
