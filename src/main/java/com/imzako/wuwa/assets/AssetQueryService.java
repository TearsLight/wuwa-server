package com.imzako.wuwa.assets;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AssetQueryService {

    private static final Table<?> ASSET_STATE = table("player_asset_state");
    private static final Table<?> ROLES = table("player_roles");
    private static final Table<?> WEAPONS = table("player_weapons");
    private static final Table<?> ITEMS = table("player_items");
    private static final Table<?> CURRENCIES = table("player_currencies");
    private static final Table<?> FORMATIONS = table("formations");
    private static final Table<?> FORMATION_SLOTS = table("formation_slots");
    private static final Table<?> ECHOES = table("player_echoes");
    private static final Table<?> PRESETS = table("echo_presets");
    private static final Table<?> PRESET_SLOTS = table("echo_preset_slots");
    private static final Table<?> GACHA_BANNERS = table("gacha_banners");
    private static final Table<?> GACHA_STATES = table("gacha_states");
    private static final Table<?> GACHA_HISTORY = table("gacha_history");

    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Long> ASSET_REVISION = field("asset_revision", Long.class);
    private static final Field<OffsetDateTime> LAST_IMPORTED_AT = field("last_imported_at", OffsetDateTime.class);
    private static final Field<Integer> ROLE_ID = field("role_id", Integer.class);
    private static final Field<Integer> LEVEL = field("level", Integer.class);
    private static final Field<Integer> EQUIPPED_WEAPON_UID = field("equipped_weapon_uid", Integer.class);
    private static final Field<Integer> FAVOR = field("favor", Integer.class);
    private static final Field<Integer> WEAPON_UID = field("weapon_uid", Integer.class);
    private static final Field<Integer> ITEM_ID = field("item_id", Integer.class);
    private static final Field<Integer> EQUIPPED_ROLE_ID = field("equipped_role_id", Integer.class);
    private static final Field<Long> QUANTITY = field("quantity", Long.class);
    private static final Field<String> CURRENCY_CODE = field("currency_code", String.class);
    private static final Field<Long> AMOUNT = field("amount", Long.class);
    private static final Field<Short> FORMATION_INDEX = field("formation_index", Short.class);
    private static final Field<String> FORMATION_NAME = field("name", String.class);
    private static final Field<Integer> CURRENT_ROLE_ID = field("current_role_id", Integer.class);
    private static final Field<Boolean> IS_CURRENT = field("is_current", Boolean.class);
    private static final Field<Short> SLOT_INDEX = field("slot_index", Short.class);
    private static final Field<Integer> ECHO_UID = field("echo_uid", Integer.class);
    private static final Field<Short> EQUIPPED_SLOT = field("equipped_slot", Short.class);
    private static final Field<Integer> PRESET_UID = field("preset_uid", Integer.class);
    private static final Field<String> NAME = field("name", String.class);
    private static final Field<Integer> GACHA_ID = field("gacha_id", Integer.class);
    private static final Field<Integer> SELECTED_POOL_ID = field("selected_pool_id", Integer.class);
    private static final Field<Integer> POOL_ID = field("pool_id", Integer.class);
    private static final Field<Integer> DAILY_PULLS = field("daily_pulls", Integer.class);
    private static final Field<Long> TOTAL_PULLS = field("total_pulls", Long.class);
    private static final Field<Integer> BUCKET_ID = field("bucket_id", Integer.class);
    private static final Field<Integer> PITY_FIVE = field("pity_five", Integer.class);
    private static final Field<Integer> PITY_FOUR = field("pity_four", Integer.class);
    private static final Field<Boolean> GUARANTEE_FIVE = field("guarantee_five", Boolean.class);
    private static final Field<Boolean> GUARANTEE_FOUR = field("guarantee_four", Boolean.class);
    private static final Field<UUID> REQUEST_ID = field("request_id", UUID.class);
    private static final Field<String> REWARD_KIND = field("reward_kind", String.class);
    private static final Field<Integer> REWARD_ID = field("reward_id", Integer.class);
    private static final Field<Integer> REWARD_UID = field("reward_uid", Integer.class);
    private static final Field<Short> RARITY = field("rarity", Short.class);
    private static final Field<Boolean> FEATURED = field("featured", Boolean.class);
    private static final Field<OffsetDateTime> CREATED_AT = field("created_at", OffsetDateTime.class);

    private final DSLContext database;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public AssetQueryService(DSLContext database) {
        this.database = database;
    }

    public AssetSnapshot snapshot(long uid) {
        var state = database.select(ASSET_REVISION, LAST_IMPORTED_AT)
                .from(ASSET_STATE)
                .where(PLAYER_UID.eq(uid))
                .fetchOne();
        if (state == null) {
            throw new AssetException(HttpStatus.NOT_FOUND, "ASSETS_NOT_FOUND", "玩家资产尚未建立");
        }

        List<RoleSummary> roles = database.select(ROLE_ID, LEVEL, EQUIPPED_WEAPON_UID, FAVOR)
                .from(ROLES)
                .where(PLAYER_UID.eq(uid))
                .orderBy(ROLE_ID)
                .fetch(record -> new RoleSummary(
                        record.get(ROLE_ID),
                        record.get(LEVEL),
                        record.get(EQUIPPED_WEAPON_UID),
                        record.get(FAVOR)));
        List<WeaponSummary> weapons = database.select(WEAPON_UID, ITEM_ID, LEVEL, EQUIPPED_ROLE_ID)
                .from(WEAPONS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(WEAPON_UID)
                .fetch(record -> new WeaponSummary(
                        record.get(WEAPON_UID),
                        record.get(ITEM_ID),
                        record.get(LEVEL),
                        record.get(EQUIPPED_ROLE_ID)));
        List<ItemSummary> items = database.select(ITEM_ID, QUANTITY)
                .from(ITEMS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(ITEM_ID)
                .fetch(record -> new ItemSummary(record.get(ITEM_ID), record.get(QUANTITY)));
        List<CurrencySummary> currencies = database.select(CURRENCY_CODE, ITEM_ID, AMOUNT)
                .from(CURRENCIES)
                .where(PLAYER_UID.eq(uid))
                .orderBy(CURRENCY_CODE)
                .fetch(record -> new CurrencySummary(
                        record.get(CURRENCY_CODE), record.get(ITEM_ID), record.get(AMOUNT)));
        List<FormationSummary> formations = database.select(
                        FORMATION_INDEX, FORMATION_NAME, CURRENT_ROLE_ID, IS_CURRENT)
                .from(FORMATIONS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(FORMATION_INDEX)
                .fetch(record -> {
                    int index = record.get(FORMATION_INDEX);
                    List<Integer> roleIds = database.select(ROLE_ID)
                            .from(FORMATION_SLOTS)
                            .where(PLAYER_UID.eq(uid).and(FORMATION_INDEX.eq((short) index)))
                            .orderBy(SLOT_INDEX)
                            .fetch(ROLE_ID);
                    return new FormationSummary(
                            index,
                            record.get(FORMATION_NAME),
                            record.get(CURRENT_ROLE_ID),
                            record.get(IS_CURRENT),
                            roleIds);
                });
        List<EchoSummary> echoes = database.select(
                        ECHO_UID, ITEM_ID, LEVEL, EQUIPPED_ROLE_ID, EQUIPPED_SLOT)
                .from(ECHOES)
                .where(PLAYER_UID.eq(uid))
                .orderBy(ECHO_UID)
                .fetch(record -> new EchoSummary(
                        record.get(ECHO_UID), record.get(ITEM_ID), record.get(LEVEL),
                        record.get(EQUIPPED_ROLE_ID), record.get(EQUIPPED_SLOT)));
        List<EchoPresetSummary> echoPresets = database.select(PRESET_UID, NAME)
                .from(PRESETS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(PRESET_UID)
                .fetch(record -> {
                    List<Integer> echoUids = database.select(ECHO_UID)
                            .from(PRESET_SLOTS)
                            .where(PLAYER_UID.eq(uid).and(PRESET_UID.eq(record.get(PRESET_UID))))
                            .orderBy(SLOT_INDEX)
                            .fetch(ECHO_UID);
                    return new EchoPresetSummary(record.get(PRESET_UID), record.get(NAME), echoUids);
                });
        List<GachaBannerSummary> gachaBanners = database.select(
                        GACHA_ID, SELECTED_POOL_ID, DAILY_PULLS, TOTAL_PULLS)
                .from(GACHA_BANNERS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(GACHA_ID)
                .fetch(record -> new GachaBannerSummary(
                        record.get(GACHA_ID), record.get(SELECTED_POOL_ID),
                        record.get(DAILY_PULLS), record.get(TOTAL_PULLS)));
        List<GachaStateSummary> gachaStates = database.select(
                        BUCKET_ID, PITY_FIVE, PITY_FOUR, GUARANTEE_FIVE, GUARANTEE_FOUR)
                .from(GACHA_STATES)
                .where(PLAYER_UID.eq(uid))
                .orderBy(BUCKET_ID)
                .fetch(record -> new GachaStateSummary(
                        record.get(BUCKET_ID), record.get(PITY_FIVE), record.get(PITY_FOUR),
                        record.get(GUARANTEE_FIVE), record.get(GUARANTEE_FOUR)));
        List<GachaHistorySummary> gachaHistory = database.select(
                        REQUEST_ID, GACHA_ID, POOL_ID,
                        REWARD_KIND, REWARD_ID, REWARD_UID, RARITY, FEATURED, CREATED_AT)
                .from(GACHA_HISTORY)
                .where(PLAYER_UID.eq(uid))
                .orderBy(CREATED_AT.desc())
                .limit(30)
                .fetch(record -> new GachaHistorySummary(
                        record.get(REQUEST_ID), record.get(GACHA_ID), record.get(POOL_ID),
                        record.get(REWARD_KIND), record.get(REWARD_ID), record.get(REWARD_UID),
                        record.get(RARITY), record.get(FEATURED), record.get(CREATED_AT)));

        return new AssetSnapshot(
                uid,
                state.get(ASSET_REVISION),
                state.get(LAST_IMPORTED_AT),
                roles,
                weapons,
                items,
                currencies,
                formations,
                echoes,
                echoPresets,
                gachaBanners,
                gachaStates,
                gachaHistory);
    }

    public record AssetSnapshot(
            long uid,
            long revision,
            OffsetDateTime lastImportedAt,
            List<RoleSummary> roles,
            List<WeaponSummary> weapons,
            List<ItemSummary> items,
            List<CurrencySummary> currencies,
            List<FormationSummary> formations,
            List<EchoSummary> echoes,
            List<EchoPresetSummary> echoPresets,
            List<GachaBannerSummary> gachaBanners,
            List<GachaStateSummary> gachaStates,
            List<GachaHistorySummary> gachaHistory) {
    }

    public record RoleSummary(int roleId, int level, Integer weaponUid, int favor) {
    }

    public record WeaponSummary(int weaponUid, int itemId, int level, Integer roleId) {
    }

    public record ItemSummary(int itemId, long quantity) {
    }

    public record CurrencySummary(String code, Integer itemId, long amount) {
    }

    public record FormationSummary(
            int index,
            String name,
            int currentRoleId,
            boolean current,
            List<Integer> roleIds) {
    }

    public record EchoSummary(int echoUid, int itemId, int level, Integer roleId, int slot) {
    }

    public record EchoPresetSummary(int presetUid, String name, List<Integer> echoUids) {
    }

    public record GachaBannerSummary(int gachaId, int poolId, int dailyPulls, long totalPulls) {
    }

    public record GachaStateSummary(
            int bucketId,
            int pityFive,
            int pityFour,
            boolean guaranteeFive,
            boolean guaranteeFour) {
    }

    public record GachaHistorySummary(
            UUID requestId,
            int gachaId,
            int poolId,
            String kind,
            int itemId,
            Integer instanceUid,
            int rarity,
            boolean featured,
            OffsetDateTime createdAt) {
    }
}
