package com.imzako.wuwa.assets;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.Table;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.imzako.wuwa.assets.GachaStaticData.RewardDefinition;
import com.imzako.wuwa.assets.GachaStaticData.RewardKind;
import com.imzako.wuwa.assets.GachaStaticData.View;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class GachaTransactionService {

    private static final int RATE_DENOMINATOR = 10_000;
    private static final int FIVE_STAR_BASE_RATE = 80;
    private static final int FOUR_STAR_BASE_RATE = 600;

    private static final Table<?> ASSET_STATE = table("player_asset_state");
    private static final Table<?> ROLES = table("player_roles");
    private static final Table<?> WEAPONS = table("player_weapons");
    private static final Table<?> ITEMS = table("player_items");
    private static final Table<?> BANNERS = table("gacha_banners");
    private static final Table<?> STATES = table("gacha_states");
    private static final Table<?> REQUESTS = table("gacha_requests");
    private static final Table<?> HISTORY = table("gacha_history");

    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Long> ASSET_REVISION = field("asset_revision", Long.class);
    private static final Field<OffsetDateTime> UPDATED_AT = field("updated_at", OffsetDateTime.class);

    private static final Field<Integer> ITEM_ID = field("item_id", Integer.class);
    private static final Field<Long> QUANTITY = field("quantity", Long.class);
    private static final Field<Integer> ROLE_ID = field("role_id", Integer.class);
    private static final Field<Integer> DUPLICATE_COUNT = field("duplicate_count", Integer.class);
    private static final Field<Integer> BREAKTHROUGH = field("breakthrough", Integer.class);
    private static final Field<Integer> FAVOR = field("favor", Integer.class);
    private static final Field<Integer> ROLE_SKIN_ID = field("role_skin_id", Integer.class);
    private static final Field<String> LEGACY_ZON = field("legacy_zon", String.class);
    private static final Field<OffsetDateTime> SOURCE_AT = field("source_updated_at", OffsetDateTime.class);
    private static final Field<Integer> WEAPON_UID = field("weapon_uid", Integer.class);
    private static final Field<Integer> FUNCTION_VALUE = field("function_value", Integer.class);
    private static final Field<Integer> LEVEL = field("level", Integer.class);
    private static final Field<Long> EXPERIENCE = field("experience", Long.class);
    private static final Field<Integer> BREACH = field("breach", Integer.class);
    private static final Field<Integer> RESONANCE_LEVEL = field("resonance_level", Integer.class);

    private static final Field<Integer> GACHA_ID = field("gacha_id", Integer.class);
    private static final Field<Integer> SELECTED_POOL_ID = field("selected_pool_id", Integer.class);
    private static final Field<Integer> DAILY_PULLS = field("daily_pulls", Integer.class);
    private static final Field<Long> TOTAL_PULLS = field("total_pulls", Long.class);
    private static final Field<Integer> BUCKET_ID = field("bucket_id", Integer.class);
    private static final Field<Integer> PITY_FIVE = field("pity_five", Integer.class);
    private static final Field<Integer> PITY_FOUR = field("pity_four", Integer.class);
    private static final Field<Boolean> GUARANTEE_FIVE = field("guarantee_five", Boolean.class);
    private static final Field<Boolean> GUARANTEE_FOUR = field("guarantee_four", Boolean.class);

    private static final Field<UUID> REQUEST_ID = field("request_id", UUID.class);
    private static final Field<Integer> POOL_ID = field("pool_id", Integer.class);
    private static final Field<Short> PULL_COUNT = field("pull_count", Short.class);
    private static final Field<Integer> COST_ITEM_ID = field("cost_item_id", Integer.class);
    private static final Field<Integer> COST_AMOUNT = field("cost_amount", Integer.class);
    private static final Field<JSONB> RESPONSE_JSON = field("response_json", JSONB.class);
    private static final Field<Short> PULL_INDEX = field("pull_index", Short.class);
    private static final Field<String> REWARD_KIND = field("reward_kind", String.class);
    private static final Field<Integer> REWARD_ID = field("reward_id", Integer.class);
    private static final Field<Integer> REWARD_UID = field("reward_uid", Integer.class);
    private static final Field<Short> RARITY = field("rarity", Short.class);
    private static final Field<Boolean> FEATURED = field("featured", Boolean.class);

    private final DSLContext database;
    private final GachaStaticData staticData;
    private final ObjectMapper objectMapper;
    private final SecureRandom random = new SecureRandom();

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public GachaTransactionService(
            DSLContext database,
            GachaStaticData staticData,
            ObjectMapper objectMapper) {
        this.database = database;
        this.staticData = staticData;
        this.objectMapper = objectMapper;
    }

    public GachaResult pull(long uid, UUID requestId, int gachaId, int times) {
        if (requestId == null || gachaId <= 0 || (times != 1 && times != 10)) {
            throw badRequest("INVALID_GACHA_REQUEST", "抽卡请求必须包含请求 ID、有效卡池以及 1 抽或 10 抽");
        }
        return database.transactionResult(configuration -> execute(
                configuration.dsl(), uid, requestId, gachaId, times));
    }

    private GachaResult execute(DSLContext transaction, long uid, UUID requestId, int gachaId, int times) {
        JSONB saved = transaction.select(RESPONSE_JSON)
                .from(REQUESTS)
                .where(PLAYER_UID.eq(uid).and(REQUEST_ID.eq(requestId)))
                .fetchOne(RESPONSE_JSON);
        if (saved != null) {
            try {
                return objectMapper.readValue(saved.data(), GachaResult.class);
            } catch (JacksonException exception) {
                throw new IllegalStateException("Invalid saved gacha response", exception);
            }
        }

        if (transaction.select(ASSET_REVISION)
                .from(ASSET_STATE)
                .where(PLAYER_UID.eq(uid))
                .forUpdate()
                .fetchOne() == null) {
            throw conflict("ASSETS_NOT_IMPORTED", "玩家资产尚未导入");
        }

        Record banner = transaction.select(SELECTED_POOL_ID, DAILY_PULLS, TOTAL_PULLS)
                .from(BANNERS)
                .where(PLAYER_UID.eq(uid).and(GACHA_ID.eq(gachaId)))
                .forUpdate()
                .fetchOne();
        int poolId = banner == null ? staticData.firstPool(gachaId) : banner.get(SELECTED_POOL_ID);
        if (poolId == 0) {
            poolId = staticData.firstPool(gachaId);
        }
        View view = staticData.view(poolId);
        if (view == null) {
            throw badRequest("GACHA_POOL_NOT_FOUND", "卡池静态配置不存在");
        }
        if (view.type() == 1 && times != 10) {
            throw badRequest("NOVICE_TEN_PULL_ONLY", "新手池仅支持十连");
        }

        int bucketId = staticData.ruleGroup(gachaId);
        Record bucket = transaction.select(PITY_FIVE, PITY_FOUR, GUARANTEE_FIVE, GUARANTEE_FOUR)
                .from(STATES)
                .where(PLAYER_UID.eq(uid).and(BUCKET_ID.eq(bucketId)))
                .forUpdate()
                .fetchOne();
        MutablePity pity = bucket == null
                ? new MutablePity()
                : new MutablePity(
                        bucket.get(PITY_FIVE), bucket.get(PITY_FOUR),
                        bucket.get(GUARANTEE_FIVE), bucket.get(GUARANTEE_FOUR));

        int costItemId = staticData.costItemId(gachaId, view.type());
        int cost = view.type() == 1 ? 8 : view.type() == 6 && gachaId == 5 ? 1 : times;
        Long quantity = transaction.select(QUANTITY)
                .from(ITEMS)
                .where(PLAYER_UID.eq(uid).and(ITEM_ID.eq(costItemId)))
                .forUpdate()
                .fetchOne(QUANTITY);
        if (quantity == null || quantity < cost) {
            throw conflict("INSUFFICIENT_GACHA_ITEM", "唤取券数量不足");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<PullReward> rewards = new ArrayList<>();
        for (int pull = 0; pull < times; pull++) {
            int rarity = determineRarity(pity, view.type());
            ChosenReward chosen = chooseReward(view, rarity, pity);
            Integer rewardUid = grantReward(transaction, uid, chosen.definition(), now);
            rewards.add(new PullReward(
                    pull,
                    chosen.definition().kind().name(),
                    chosen.definition().itemId(),
                    rewardUid,
                    rarity,
                    chosen.featured()));
            updatePity(pity, rarity);
        }

        long remaining = quantity - cost;
        transaction.update(ITEMS)
                .set(QUANTITY, remaining)
                .set(UPDATED_AT, now)
                .where(PLAYER_UID.eq(uid).and(ITEM_ID.eq(costItemId)))
                .execute();

        int dailyPulls = (banner == null ? 0 : banner.get(DAILY_PULLS)) + times;
        long totalPulls = (banner == null ? 0L : banner.get(TOTAL_PULLS)) + times;
        transaction.insertInto(BANNERS)
                .columns(PLAYER_UID, GACHA_ID, SELECTED_POOL_ID, DAILY_PULLS, TOTAL_PULLS)
                .values(uid, gachaId, poolId, dailyPulls, totalPulls)
                .onConflict(PLAYER_UID, GACHA_ID)
                .doUpdate()
                .set(SELECTED_POOL_ID, poolId)
                .set(DAILY_PULLS, dailyPulls)
                .set(TOTAL_PULLS, totalPulls)
                .set(UPDATED_AT, now)
                .execute();
        transaction.insertInto(STATES)
                .columns(
                        PLAYER_UID, BUCKET_ID, PITY_FIVE, PITY_FOUR,
                        GUARANTEE_FIVE, GUARANTEE_FOUR)
                .values(
                        uid, bucketId, pity.five, pity.four,
                        pity.guaranteeFive, pity.guaranteeFour)
                .onConflict(PLAYER_UID, BUCKET_ID)
                .doUpdate()
                .set(PITY_FIVE, pity.five)
                .set(PITY_FOUR, pity.four)
                .set(GUARANTEE_FIVE, pity.guaranteeFive)
                .set(GUARANTEE_FOUR, pity.guaranteeFour)
                .set(UPDATED_AT, now)
                .execute();

        GachaResult result = new GachaResult(
                requestId, gachaId, poolId, times, costItemId, cost, remaining,
                pity.five, pity.four, pity.guaranteeFive, pity.guaranteeFour, rewards);
        JSONB response;
        try {
            response = JSONB.valueOf(objectMapper.writeValueAsString(result));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize gacha result", exception);
        }
        transaction.insertInto(REQUESTS)
                .columns(
                        PLAYER_UID, REQUEST_ID, GACHA_ID, POOL_ID, PULL_COUNT,
                        COST_ITEM_ID, COST_AMOUNT, RESPONSE_JSON)
                .values(uid, requestId, gachaId, poolId, (short) times, costItemId, cost, response)
                .execute();
        for (PullReward reward : rewards) {
            transaction.insertInto(HISTORY)
                    .columns(
                            PLAYER_UID, REQUEST_ID, PULL_INDEX, GACHA_ID, POOL_ID,
                            REWARD_KIND, REWARD_ID, REWARD_UID, RARITY, FEATURED)
                    .values(
                            uid, requestId, (short) reward.index(), gachaId, poolId,
                            reward.kind(), reward.itemId(), reward.instanceUid(),
                            (short) reward.rarity(), reward.featured())
                    .execute();
        }

        return result;
    }

    private Integer grantReward(
            DSLContext transaction,
            long uid,
            RewardDefinition reward,
            OffsetDateTime now) {
        if (reward.kind() == RewardKind.ROLE) {
            Record role = transaction.select(DUPLICATE_COUNT, LEGACY_ZON)
                    .from(ROLES)
                    .where(PLAYER_UID.eq(uid).and(ROLE_ID.eq(reward.itemId())))
                    .forUpdate()
                    .fetchOne();
            if (role == null) {
                String template = transaction.select(LEGACY_ZON)
                        .from(ROLES)
                        .where(ROLE_ID.eq(reward.itemId()))
                        .orderBy(PLAYER_UID)
                        .limit(1)
                        .fetchOne(LEGACY_ZON);
                String raw = template == null ? ZonProgressionCodec.renderRole() : template;
                raw = ZonAssetCodec.replaceInteger(raw, "weapon", 0);
                raw = ZonAssetCodec.replaceInteger(raw, "star", 0);
                var parsed = ZonAssetCodec.parseRole(reward.itemId(), raw);
                transaction.insertInto(ROLES)
                        .columns(
                                PLAYER_UID, ROLE_ID, LEVEL, EXPERIENCE, BREAKTHROUGH,
                                FAVOR, ROLE_SKIN_ID, DUPLICATE_COUNT, LEGACY_ZON, SOURCE_AT)
                        .values(
                                uid, reward.itemId(), parsed.level(), parsed.experience(), parsed.breakthrough(),
                                parsed.favor(), parsed.roleSkinId(), 0, raw, now)
                        .execute();
                return null;
            }
            int duplicates = role.get(DUPLICATE_COUNT) + 1;
            int currentStar = ZonAssetCodec.integer(role.get(LEGACY_ZON), "star", 0);
            String patched = ZonAssetCodec.replaceInteger(role.get(LEGACY_ZON), "star", Math.min(6, currentStar + 1));
            transaction.update(ROLES)
                    .set(DUPLICATE_COUNT, duplicates)
                    .set(LEGACY_ZON, patched)
                    .set(SOURCE_AT, now)
                    .set(UPDATED_AT, now)
                    .where(PLAYER_UID.eq(uid).and(ROLE_ID.eq(reward.itemId())))
                    .execute();
            return null;
        }

        Integer currentMax = transaction.select(WEAPON_UID)
                .from(WEAPONS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(WEAPON_UID.desc())
                .limit(1)
                .fetchOne(WEAPON_UID);
        int weaponUid = Math.addExact(currentMax == null ? 0 : currentMax, 1);
        String raw = ZonProgressionCodec.renderWeapon(reward.itemId());
        transaction.insertInto(WEAPONS)
                .columns(
                        PLAYER_UID, WEAPON_UID, ITEM_ID, FUNCTION_VALUE, LEVEL, EXPERIENCE,
                        BREACH, RESONANCE_LEVEL, LEGACY_ZON, SOURCE_AT)
                .values(uid, weaponUid, reward.itemId(), 0, 1, 0L, 0, 1, raw, now)
                .execute();
        return weaponUid;
    }

    private int determineRarity(MutablePity pity, int viewType) {
        int pullNumber = pity.five + 1;
        int hardPity = viewType == 1 ? 50 : 80;
        if (pullNumber >= hardPity) {
            return 5;
        }
        if (pity.four + 1 >= 10) {
            return 4;
        }
        int fiveRate = fiveStarRate(viewType, pullNumber);
        int value = random.nextInt(RATE_DENOMINATOR);
        if (value < fiveRate) {
            return 5;
        }
        return value < fiveRate + FOUR_STAR_BASE_RATE ? 4 : 3;
    }

    private static int fiveStarRate(int viewType, int pullNumber) {
        if (viewType == 1) {
            return pullNumber < 41
                    ? FIVE_STAR_BASE_RATE
                    : Math.min(RATE_DENOMINATOR, FIVE_STAR_BASE_RATE + 600 * (pullNumber - 40));
        }
        if (pullNumber >= 79) {
            return RATE_DENOMINATOR;
        }
        if (pullNumber < 66) {
            return FIVE_STAR_BASE_RATE;
        }
        if (pullNumber <= 70) {
            return FIVE_STAR_BASE_RATE + 400 * (pullNumber - 65);
        }
        int phaseOne = FIVE_STAR_BASE_RATE + 400 * 5;
        if (pullNumber <= 75) {
            return phaseOne + 800 * (pullNumber - 70);
        }
        return phaseOne + 800 * 5 + 1000 * (pullNumber - 75);
    }

    private ChosenReward chooseReward(View view, int rarity, MutablePity pity) {
        boolean featured = false;
        List<Integer> candidates;
        if (staticData.featuredView(view.type()) && rarity >= 4) {
            boolean guaranteed = rarity == 5 ? pity.guaranteeFive : pity.guaranteeFour;
            boolean win = guaranteed || random.nextBoolean();
            candidates = staticData.candidates(view, rarity, win);
            if (candidates.isEmpty()) {
                candidates = staticData.candidates(view, rarity, !win);
                win = !win;
            }
            featured = win;
            if (rarity == 5) {
                pity.guaranteeFive = !win;
            } else {
                pity.guaranteeFour = !win;
            }
        } else {
            candidates = staticData.candidates(view, rarity, false);
        }
        if (candidates.isEmpty()) {
            throw conflict("GACHA_REWARD_NOT_FOUND", "卡池没有可用的奖励候选");
        }
        int itemId = candidates.get(random.nextInt(candidates.size()));
        RewardDefinition definition = staticData.reward(itemId);
        if (definition == null) {
            throw conflict("GACHA_REWARD_NOT_FOUND", "抽卡奖励静态定义不存在");
        }
        return new ChosenReward(definition, featured);
    }

    private static void updatePity(MutablePity pity, int rarity) {
        if (rarity == 5) {
            pity.five = 0;
            pity.four = 0;
        } else {
            pity.five++;
            pity.four = rarity == 4 ? 0 : pity.four + 1;
        }
    }

    private static AssetException badRequest(String code, String message) {
        return new AssetException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static AssetException conflict(String code, String message) {
        return new AssetException(HttpStatus.CONFLICT, code, message);
    }

    private static final class MutablePity {
        private int five;
        private int four;
        private boolean guaranteeFive;
        private boolean guaranteeFour;

        private MutablePity() {
        }

        private MutablePity(int five, int four, boolean guaranteeFive, boolean guaranteeFour) {
            this.five = five;
            this.four = four;
            this.guaranteeFive = guaranteeFive;
            this.guaranteeFour = guaranteeFour;
        }
    }

    private record ChosenReward(RewardDefinition definition, boolean featured) {
    }

    public record GachaResult(
            UUID requestId,
            int gachaId,
            int poolId,
            int pullCount,
            int costItemId,
            int costAmount,
            long remaining,
            int pityFive,
            int pityFour,
            boolean guaranteeFive,
            boolean guaranteeFour,
            List<PullReward> rewards) {
    }

    public record PullReward(
            int index,
            String kind,
            int itemId,
            Integer instanceUid,
            int rarity,
            boolean featured) {
    }
}
