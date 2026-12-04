package com.imzako.wuwa.assets;

import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.Table;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * PostgreSQL-backed asset transactions.
 *
 * <p>Everything is stored relationally; the service no longer projects state
 * into zigrika's ZON save tree.</p>
 */
@Service
public class AssetTransactionService {

    private static final Table<?> PLAYERS = table("players");
    private static final Table<?> ROLES = table("player_roles");
    private static final Table<?> WEAPONS = table("player_weapons");
    private static final Table<?> ITEMS = table("player_items");
    private static final Table<?> CURRENCIES = table("player_currencies");
    private static final Table<?> FORMATIONS = table("formations");
    private static final Table<?> FORMATION_SLOTS = table("formation_slots");
    private static final Table<?> QUEST_PROGRESS = table("quest_progress");
    private static final Table<?> QUEST_REWARD_GRANTS = table("quest_reward_grants");

    private static final Field<Long> UID = field("uid", Long.class);
    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> ITEM_ID = field("item_id", Integer.class);
    private static final Field<Long> QUANTITY = field("quantity", Long.class);
    private static final Field<String> CURRENCY_CODE = field("currency_code", String.class);
    private static final Field<Long> AMOUNT = field("amount", Long.class);
    private static final Field<Integer> ROLE_ID = field("role_id", Integer.class);
    private static final Field<Integer> WEAPON_UID = field("weapon_uid", Integer.class);
    private static final Field<Integer> EQUIPPED_WEAPON_UID = field("equipped_weapon_uid", Integer.class);
    private static final Field<Integer> EQUIPPED_ROLE_ID = field("equipped_role_id", Integer.class);
    private static final Field<OffsetDateTime> UPDATED_AT = field("updated_at", OffsetDateTime.class);
    private static final Field<Long> QUEST_ID = field("quest_id", Long.class);
    private static final Field<Integer> REWARD_ID = field("reward_id", Integer.class);
    private static final Field<JSONB> REWARD_SUMMARY = field("reward_summary", JSONB.class);
    private static final Field<OffsetDateTime> GRANTED_AT = field("granted_at", OffsetDateTime.class);
    private static final Field<OffsetDateTime> REWARD_CLAIMED_AT = field("reward_claimed_at", OffsetDateTime.class);

    private static final Field<Short> FORMATION_INDEX = field("formation_index", Short.class);
    private static final Field<String> FORMATION_NAME = field("name", String.class);
    private static final Field<Integer> CURRENT_ROLE_ID = field("current_role_id", Integer.class);
    private static final Field<Boolean> IS_CURRENT = field("is_current", Boolean.class);
    private static final Field<Short> SLOT_INDEX = field("slot_index", Short.class);
    private static final Field<Long> ENTITY_ID = field("entity_id", Long.class);
    private static final Field<Boolean> ON_STAGE_WITHOUT_CONTROL =
            field("on_stage_without_control", Boolean.class);

    private static final Set<String> CURRENCY_CODES = Set.of("COIN", "RARE_COIN", "CASH_COIN");

    private final DSLContext database;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public AssetTransactionService(DSLContext database) {
        this.database = database;
    }

    public long adjustItem(long uid, int itemId, long delta) {
        if (itemId <= 0 || delta == 0) {
            throw badRequest("INVALID_ITEM_ADJUSTMENT", "物品 ID 必须为正数，变更量不能为 0");
        }
        return database.transactionResult(configuration -> {
            DSLContext transaction = configuration.dsl();
            ensurePlayer(transaction, uid);
            Long current = transaction.select(QUANTITY)
                    .from(ITEMS)
                    .where(PLAYER_UID.eq(uid).and(ITEM_ID.eq(itemId)))
                    .forUpdate()
                    .fetchOne(QUANTITY);
            long next;
            try {
                next = Math.addExact(current == null ? 0 : current, delta);
            } catch (ArithmeticException exception) {
                throw badRequest("ITEM_OVERFLOW", "物品数量超出范围");
            }
            if (next < 0) {
                throw conflict("INSUFFICIENT_ITEM", "物品数量不足");
            }
            if (next == 0) {
                transaction.deleteFrom(ITEMS)
                        .where(PLAYER_UID.eq(uid).and(ITEM_ID.eq(itemId)))
                        .execute();
            } else {
                transaction.insertInto(ITEMS)
                        .columns(PLAYER_UID, ITEM_ID, QUANTITY)
                        .values(uid, itemId, next)
                        .onConflict(PLAYER_UID, ITEM_ID)
                        .doUpdate()
                        .set(QUANTITY, next)
                        .set(UPDATED_AT, currentOffsetDateTime())
                        .execute();
            }
            return next;
        });
    }

    public long adjustCurrency(long uid, String code, long delta) {
        String normalized = code == null ? "" : code.trim().toUpperCase();
        if (!CURRENCY_CODES.contains(normalized) || delta == 0) {
            throw badRequest("INVALID_CURRENCY_ADJUSTMENT", "不支持的货币或变更量为 0");
        }

        return database.transactionResult(configuration -> {
            DSLContext transaction = configuration.dsl();
            ensurePlayer(transaction, uid);
            Long current = transaction.select(AMOUNT)
                    .from(CURRENCIES)
                    .where(PLAYER_UID.eq(uid).and(CURRENCY_CODE.eq(normalized)))
                    .forUpdate()
                    .fetchOne(AMOUNT);
            long next;
            try {
                next = Math.addExact(current == null ? 0 : current, delta);
            } catch (ArithmeticException exception) {
                throw badRequest("CURRENCY_OVERFLOW", "货币数量超出范围");
            }
            if (next < 0) {
                throw conflict("INSUFFICIENT_CURRENCY", "货币余额不足");
            }

            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            transaction.insertInto(CURRENCIES)
                    .columns(PLAYER_UID, CURRENCY_CODE, ITEM_ID, AMOUNT, UPDATED_AT)
                    .values(uid, normalized, currencyItemId(normalized), next, now)
                    .onConflict(PLAYER_UID, CURRENCY_CODE)
                    .doUpdate()
                    .set(AMOUNT, next)
                    .set(UPDATED_AT, now)
                    .execute();
            return next;
        });
    }

    public boolean grantQuestRewardOnce(
            long uid,
            long questId,
            int rewardId,
            Map<Integer, Long> rewards) {
        if (questId <= 0 || rewardId <= 0 || rewards == null || rewards.isEmpty()) {
            throw badRequest("INVALID_QUEST_REWARD", "任务奖励配置无效");
        }

        return database.transactionResult(configuration -> {
            DSLContext transaction = configuration.dsl();
            ensurePlayer(transaction, uid);
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            Record inserted = transaction.insertInto(QUEST_REWARD_GRANTS)
                    .columns(PLAYER_UID, QUEST_ID, REWARD_ID, REWARD_SUMMARY, GRANTED_AT)
                    .values(uid, questId, rewardId, JSONB.valueOf(rewardSummary(rewards)), now)
                    .onConflict(PLAYER_UID, QUEST_ID)
                    .doNothing()
                    .returning(QUEST_ID)
                    .fetchOne();
            if (inserted == null) {
                return false;
            }

            for (Map.Entry<Integer, Long> reward : rewards.entrySet()) {
                int itemId = reward.getKey();
                long amount = reward.getValue();
                String currencyCode = currencyCode(itemId);
                if (currencyCode != null) {
                    Long current = transaction.select(AMOUNT)
                            .from(CURRENCIES)
                            .where(PLAYER_UID.eq(uid).and(CURRENCY_CODE.eq(currencyCode)))
                            .forUpdate()
                            .fetchOne(AMOUNT);
                    long next = Math.addExact(current == null ? 0L : current, amount);
                    transaction.insertInto(CURRENCIES)
                            .columns(PLAYER_UID, CURRENCY_CODE, ITEM_ID, AMOUNT, UPDATED_AT)
                            .values(uid, currencyCode, itemId, next, now)
                            .onConflict(PLAYER_UID, CURRENCY_CODE)
                            .doUpdate()
                            .set(AMOUNT, next)
                            .set(UPDATED_AT, now)
                            .execute();
                } else {
                    Long current = transaction.select(QUANTITY)
                            .from(ITEMS)
                            .where(PLAYER_UID.eq(uid).and(ITEM_ID.eq(itemId)))
                            .forUpdate()
                            .fetchOne(QUANTITY);
                    long next = Math.addExact(current == null ? 0L : current, amount);
                    transaction.insertInto(ITEMS)
                            .columns(PLAYER_UID, ITEM_ID, QUANTITY, UPDATED_AT)
                            .values(uid, itemId, next, now)
                            .onConflict(PLAYER_UID, ITEM_ID)
                            .doUpdate()
                            .set(QUANTITY, next)
                            .set(UPDATED_AT, now)
                            .execute();
                }
            }

            transaction.update(QUEST_PROGRESS)
                    .set(REWARD_CLAIMED_AT, now)
                    .set(UPDATED_AT, now)
                    .where(PLAYER_UID.eq(uid).and(QUEST_ID.eq(questId)))
                    .execute();
            return true;
        });
    }

    public void equipWeapon(long uid, int roleId, int weaponUid) {
        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            ensurePlayer(transaction, uid);
            Record role = transaction.select(EQUIPPED_WEAPON_UID)
                    .from(ROLES)
                    .where(PLAYER_UID.eq(uid).and(ROLE_ID.eq(roleId)))
                    .forUpdate()
                    .fetchOne();
            Record weapon = transaction.select(EQUIPPED_ROLE_ID)
                    .from(WEAPONS)
                    .where(PLAYER_UID.eq(uid).and(WEAPON_UID.eq(weaponUid)))
                    .forUpdate()
                    .fetchOne();
            if (role == null) {
                throw badRequest("ROLE_NOT_FOUND", "角色不存在");
            }
            if (weapon == null) {
                throw badRequest("WEAPON_NOT_FOUND", "武器不存在");
            }

            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            Integer previousWeapon = role.get(EQUIPPED_WEAPON_UID);
            Integer previousRole = weapon.get(EQUIPPED_ROLE_ID);
            if (previousWeapon != null && previousWeapon > 0 && previousWeapon != weaponUid) {
                transaction.update(WEAPONS)
                        .set(EQUIPPED_ROLE_ID, (Integer) null)
                        .set(UPDATED_AT, now)
                        .where(PLAYER_UID.eq(uid).and(WEAPON_UID.eq(previousWeapon)))
                        .execute();
            }
            if (previousRole != null && previousRole > 0 && previousRole != roleId) {
                transaction.update(ROLES)
                        .set(EQUIPPED_WEAPON_UID, (Integer) null)
                        .set(UPDATED_AT, now)
                        .where(PLAYER_UID.eq(uid).and(ROLE_ID.eq(previousRole)))
                        .execute();
            }
            transaction.update(ROLES)
                    .set(EQUIPPED_WEAPON_UID, weaponUid)
                    .set(UPDATED_AT, now)
                    .where(PLAYER_UID.eq(uid).and(ROLE_ID.eq(roleId)))
                    .execute();
            transaction.update(WEAPONS)
                    .set(EQUIPPED_ROLE_ID, roleId)
                    .set(UPDATED_AT, now)
                    .where(PLAYER_UID.eq(uid).and(WEAPON_UID.eq(weaponUid)))
                    .execute();
        });
    }

    public void updateFormation(long uid, int index, String name, int currentRoleId, List<Integer> roleIds) {
        if (index < 0 || index > 19 || roleIds == null || roleIds.size() > 3) {
            throw badRequest("INVALID_FORMATION", "编队编号应为 0-19，且最多包含 3 个角色");
        }
        Set<Integer> unique = new LinkedHashSet<>(roleIds);
        if (unique.size() != roleIds.size() || roleIds.stream().anyMatch(roleId -> roleId == null || roleId <= 0)) {
            throw badRequest("INVALID_FORMATION_ROLES", "编队角色必须有效且不能重复");
        }
        if (!roleIds.isEmpty() && !roleIds.contains(currentRoleId)) {
            throw badRequest("INVALID_CURRENT_ROLE", "当前角色必须位于编队中");
        }

        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            ensurePlayer(transaction, uid);
            int owned = roleIds.isEmpty()
                    ? 0
                    : transaction.fetchCount(
                            transaction.selectOne()
                                    .from(ROLES)
                                    .where(PLAYER_UID.eq(uid).and(ROLE_ID.in(roleIds))));
            if (owned != roleIds.size()) {
                throw badRequest("FORMATION_ROLE_NOT_FOUND", "编队包含未拥有的角色");
            }
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            transaction.insertInto(FORMATIONS)
                    .columns(PLAYER_UID, FORMATION_INDEX, FORMATION_NAME, CURRENT_ROLE_ID, IS_CURRENT)
                    .values(uid, (short) index, blankToNull(name), currentRoleId, false)
                    .onConflict(PLAYER_UID, FORMATION_INDEX)
                    .doUpdate()
                    .set(FORMATION_NAME, blankToNull(name))
                    .set(CURRENT_ROLE_ID, currentRoleId)
                    .set(UPDATED_AT, now)
                    .execute();
            transaction.deleteFrom(FORMATION_SLOTS)
                    .where(PLAYER_UID.eq(uid).and(FORMATION_INDEX.eq((short) index)))
                    .execute();
            for (int slot = 0; slot < roleIds.size(); slot++) {
                transaction.insertInto(FORMATION_SLOTS)
                        .columns(
                                PLAYER_UID, FORMATION_INDEX, SLOT_INDEX, ROLE_ID,
                                ENTITY_ID, ON_STAGE_WITHOUT_CONTROL)
                        .values(uid, (short) index, (short) slot, roleIds.get(slot), -1L, false)
                        .execute();
            }
        });
    }

    /**
     * Applies the native client's complete formation update. Protocol formation
     * ids are converted to zero-based database indexes by the gateway before
     * reaching this method.
     */
    public void updateNativeFormations(long uid, List<FormationChange> changes) {
        if (changes == null || changes.isEmpty()) {
            throw badRequest("INVALID_FORMATION", "编队更新不能为空");
        }
        if (changes.stream().filter(FormationChange::current).count() > 1) {
            throw badRequest("INVALID_CURRENT_FORMATION", "只能有一个当前编队");
        }
        for (FormationChange change : changes) {
            if (change.index() < 0 || change.index() > 19
                    || change.roleIds() == null || change.roleIds().size() > 3) {
                throw badRequest("INVALID_FORMATION", "编队编号应为 0-19，且最多包含 3 个角色");
            }
            Set<Integer> unique = new LinkedHashSet<>(change.roleIds());
            if (unique.size() != change.roleIds().size()
                    || change.roleIds().stream().anyMatch(roleId -> roleId == null || roleId <= 0)) {
                throw badRequest("INVALID_FORMATION_ROLES", "编队角色必须有效且不能重复");
            }
            if (!change.roleIds().isEmpty() && !change.roleIds().contains(change.currentRoleId())) {
                throw badRequest("INVALID_CURRENT_ROLE", "当前角色必须位于编队中");
            }
            if (change.current() && change.roleIds().isEmpty()) {
                throw badRequest("INVALID_CURRENT_FORMATION", "当前编队不能为空");
            }
        }

        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            ensurePlayer(transaction, uid);

            Set<Integer> requestedRoles = new LinkedHashSet<>();
            changes.forEach(change -> requestedRoles.addAll(change.roleIds()));
            int owned = requestedRoles.isEmpty()
                    ? 0
                    : transaction.fetchCount(transaction.selectOne()
                            .from(ROLES)
                            .where(PLAYER_UID.eq(uid).and(ROLE_ID.in(requestedRoles))));
            if (owned != requestedRoles.size()) {
                throw badRequest("FORMATION_ROLE_NOT_FOUND", "编队包含未拥有的角色");
            }

            Map<Integer, Long> knownEntityIds = new LinkedHashMap<>();
            transaction.select(ROLE_ID, ENTITY_ID)
                    .from(FORMATION_SLOTS)
                    .where(PLAYER_UID.eq(uid).and(ENTITY_ID.gt(4L)))
                    .fetch()
                    .forEach(record -> knownEntityIds.merge(
                            record.get(ROLE_ID), record.get(ENTITY_ID), Math::max));
            Long largest = transaction.select(ENTITY_ID)
                    .from(FORMATION_SLOTS)
                    .where(PLAYER_UID.eq(uid).and(ENTITY_ID.gt(4L)))
                    .orderBy(ENTITY_ID.desc())
                    .limit(1)
                    .fetchOne(ENTITY_ID);
            long nextEntityId = Math.max(5L, largest == null ? 5L : largest + 1L);

            boolean changesCurrent = changes.stream().anyMatch(FormationChange::current);
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            if (changesCurrent) {
                transaction.update(FORMATIONS)
                        .set(IS_CURRENT, false)
                        .set(UPDATED_AT, now)
                        .where(PLAYER_UID.eq(uid))
                        .execute();
            }

            for (FormationChange change : changes) {
                transaction.insertInto(FORMATIONS)
                        .columns(PLAYER_UID, FORMATION_INDEX, FORMATION_NAME, CURRENT_ROLE_ID, IS_CURRENT)
                        .values(
                                uid,
                                (short) change.index(),
                                blankToNull(change.name()),
                                change.currentRoleId(),
                                change.current())
                        .onConflict(PLAYER_UID, FORMATION_INDEX)
                        .doUpdate()
                        .set(FORMATION_NAME, blankToNull(change.name()))
                        .set(CURRENT_ROLE_ID, change.currentRoleId())
                        .set(IS_CURRENT, change.current())
                        .set(UPDATED_AT, now)
                        .execute();
                transaction.deleteFrom(FORMATION_SLOTS)
                        .where(PLAYER_UID.eq(uid).and(FORMATION_INDEX.eq((short) change.index())))
                        .execute();
                for (int slot = 0; slot < change.roleIds().size(); slot++) {
                    int roleId = change.roleIds().get(slot);
                    long entityId = -1L;
                    if (change.current()) {
                        Long known = knownEntityIds.get(roleId);
                        if (known == null) {
                            known = nextEntityId++;
                            knownEntityIds.put(roleId, known);
                        }
                        entityId = known;
                    }
                    transaction.insertInto(FORMATION_SLOTS)
                            .columns(
                                    PLAYER_UID, FORMATION_INDEX, SLOT_INDEX, ROLE_ID,
                                    ENTITY_ID, ON_STAGE_WITHOUT_CONTROL)
                            .values(uid, (short) change.index(), (short) slot, roleId, entityId, false)
                            .execute();
                }
            }
        });
    }

    public void switchCurrentRole(long uid, int formationIndex, int roleId) {
        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            boolean inFormation = transaction.fetchExists(transaction.selectOne()
                    .from(FORMATION_SLOTS)
                    .where(PLAYER_UID.eq(uid)
                            .and(FORMATION_INDEX.eq((short) formationIndex))
                            .and(ROLE_ID.eq(roleId))));
            if (!inFormation) {
                throw badRequest("ROLE_NOT_IN_FORMATION", "Current role must belong to the active formation");
            }
            transaction.update(FORMATIONS)
                    .set(CURRENT_ROLE_ID, roleId)
                    .set(UPDATED_AT, OffsetDateTime.now(ZoneOffset.UTC))
                    .where(PLAYER_UID.eq(uid).and(FORMATION_INDEX.eq((short) formationIndex)))
                    .execute();
        });
    }

    private static void ensurePlayer(DSLContext transaction, long uid) {
        if (!transaction.fetchExists(transaction.selectOne().from(PLAYERS).where(UID.eq(uid)))) {
            throw badRequest("PLAYER_NOT_FOUND", "玩家不存在");
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.length() > 64 ? value.substring(0, 64) : value;
    }

    private static String currencyCode(int itemId) {
        return switch (itemId) {
            case 1 -> "CASH_COIN";
            case 2 -> "COIN";
            case 3 -> "RARE_COIN";
            default -> null;
        };
    }

    private static int currencyItemId(String code) {
        return switch (code) {
            case "CASH_COIN" -> 1;
            case "COIN" -> 2;
            case "RARE_COIN" -> 3;
            default -> throw new IllegalArgumentException("Unsupported currency: " + code);
        };
    }

    private static String rewardSummary(Map<Integer, Long> rewards) {
        StringBuilder json = new StringBuilder("{");
        rewards.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            if (json.length() > 1) {
                json.append(',');
            }
            json.append('"').append(entry.getKey()).append("\":").append(entry.getValue());
        });
        return json.append('}').toString();
    }

    private static AssetException badRequest(String code, String message) {
        return new AssetException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static AssetException conflict(String code, String message) {
        return new AssetException(HttpStatus.CONFLICT, code, message);
    }

    public record FormationChange(
            int index,
            String name,
            int currentRoleId,
            boolean current,
            List<Integer> roleIds) {
    }
}
