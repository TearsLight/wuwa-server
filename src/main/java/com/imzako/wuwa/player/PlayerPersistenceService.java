package com.imzako.wuwa.player;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerPersistenceService {

    private static final long OPENING_QUEST_ID = 139000025L;
    private static final int OPENING_QUEST_REWARD_ID = 20110;
    private static final Table<?> PLAYERS = table("players");
    private static final Table<?> LAST_SCENES = table("player_last_scene");
    private static final Table<?> ASSET_STATE = table("player_asset_state");
    private static final Table<?> CURRENCIES = table("player_currencies");
    private static final Table<?> QUESTS = table("quest_progress");
    private static final Table<?> QUEST_NODES = table("quest_node_progress");
    private static final Field<Long> UID = field("uid", Long.class);
    private static final Field<String> DISPLAY_NAME = field("display_name", String.class);
    private static final Field<Integer> LEVEL = field("level", Integer.class);
    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> INSTANCE_ID = field("instance_id", Integer.class);
    private static final Field<Double> POSITION_X = field("position_x", Double.class);
    private static final Field<Double> POSITION_Y = field("position_y", Double.class);
    private static final Field<Double> POSITION_Z = field("position_z", Double.class);
    private static final Field<Double> ROTATION_X = field("rotation_x", Double.class);
    private static final Field<Double> ROTATION_Y = field("rotation_y", Double.class);
    private static final Field<Double> ROTATION_Z = field("rotation_z", Double.class);
    private static final Field<Long> ASSET_PLAYER_UID = field("player_uid", Long.class);
    private static final Field<String> CURRENCY_CODE = field("currency_code", String.class);
    private static final Field<Integer> CURRENCY_ITEM_ID = field("item_id", Integer.class);
    private static final Field<Long> CURRENCY_AMOUNT = field("amount", Long.class);
    private static final Field<Long> QUEST_ID = field("quest_id", Long.class);
    private static final Field<String> QUEST_STATUS = field("status", String.class);
    private static final Field<Long> CURRENT_NODE_ID = field("current_node_id", Long.class);
    private static final Field<Integer> REWARD_ID = field("reward_id", Integer.class);
    private static final Field<Long> NODE_ID = field("node_id", Long.class);

    private final DSLContext database;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public PlayerPersistenceService(DSLContext database) {
        this.database = database;
    }

    @Transactional
    public void createForAccount(long uid, String email) {
        // New players start with the neutral example name instead of deriving
        // one from the e-mail address.
        String displayName = "漂泊者";

        database.insertInto(PLAYERS)
                .columns(UID, DISPLAY_NAME, LEVEL)
                .values(uid, displayName, 1)
                .onConflict(UID)
                .doNothing()
                .execute();

        database.insertInto(LAST_SCENES)
                .columns(
                        PLAYER_UID, INSTANCE_ID,
                        POSITION_X, POSITION_Y, POSITION_Z,
                        ROTATION_X, ROTATION_Y, ROTATION_Z)
                .values(uid, 8, -143_200.0, 63_380.0, 7_610.0, 0.0, 45.0, 0.0)
                .onConflict(PLAYER_UID)
                .doNothing()
                .execute();

        database.insertInto(ASSET_STATE)
                .columns(ASSET_PLAYER_UID)
                .values(uid)
                .onConflict(ASSET_PLAYER_UID)
                .doNothing()
                .execute();

        seedCurrencies(uid);
        seedOpeningQuest(uid);
    }

    private void seedCurrencies(long uid) {
        String[] codes = {"CASH_COIN", "COIN", "RARE_COIN"};
        for (int index = 0; index < codes.length; index++) {
            database.insertInto(CURRENCIES)
                    .columns(PLAYER_UID, CURRENCY_CODE, CURRENCY_ITEM_ID, CURRENCY_AMOUNT)
                    .values(uid, codes[index], index + 1, 0L)
                    .onConflict(PLAYER_UID, CURRENCY_CODE)
                    .doNothing()
                    .execute();
        }
    }

    private void seedOpeningQuest(long uid) {
        database.insertInto(QUESTS)
                .columns(PLAYER_UID, QUEST_ID, QUEST_STATUS, CURRENT_NODE_ID, REWARD_ID)
                .values(uid, OPENING_QUEST_ID, "ACTIVE", 1L, OPENING_QUEST_REWARD_ID)
                .onConflict(PLAYER_UID, QUEST_ID)
                .doNothing()
                .execute();
        database.insertInto(QUEST_NODES)
                .columns(PLAYER_UID, QUEST_ID, NODE_ID, QUEST_STATUS)
                .values(uid, OPENING_QUEST_ID, 1L, "ACTIVE")
                .onConflict(PLAYER_UID, QUEST_ID, NODE_ID)
                .doNothing()
                .execute();
    }
}
