package com.imzako.wuwa.assets;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class EchoTransactionService {

    private static final Table<?> ROLES = table("player_roles");
    private static final Table<?> ECHOES = table("player_echoes");
    private static final Table<?> PRESETS = table("echo_presets");
    private static final Table<?> PRESET_SLOTS = table("echo_preset_slots");

    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> ROLE_ID = field("role_id", Integer.class);
    private static final Field<Integer> ECHO_UID = field("echo_uid", Integer.class);
    private static final Field<Integer> EQUIPPED_ROLE_ID = field("equipped_role_id", Integer.class);
    private static final Field<Short> EQUIPPED_SLOT = field("equipped_slot", Short.class);
    private static final Field<OffsetDateTime> UPDATED_AT = field("updated_at", OffsetDateTime.class);
    private static final Field<Integer> PRESET_UID = field("preset_uid", Integer.class);
    private static final Field<String> NAME = field("name", String.class);
    private static final Field<Short> SLOT_INDEX = field("slot_index", Short.class);

    private final DSLContext database;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public EchoTransactionService(DSLContext database) {
        this.database = database;
    }

    public void equip(long uid, int roleId, int slot, int echoUid) {
        if (roleId <= 0 || echoUid <= 0 || slot < 0 || slot > 4) {
            throw badRequest("INVALID_ECHO_EQUIP", "角色、声骸和槽位参数无效");
        }
        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            if (!transaction.fetchExists(transaction.selectOne().from(ROLES)
                    .where(PLAYER_UID.eq(uid).and(ROLE_ID.eq(roleId))))) {
                throw badRequest("ROLE_NOT_FOUND", "角色不存在");
            }
            if (!transaction.fetchExists(transaction.selectOne().from(ECHOES)
                    .where(PLAYER_UID.eq(uid).and(ECHO_UID.eq(echoUid))))) {
                throw badRequest("ECHO_NOT_FOUND", "声骸不存在");
            }

            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            transaction.update(ECHOES)
                    .set(EQUIPPED_ROLE_ID, (Integer) null)
                    .set(EQUIPPED_SLOT, (short) -1)
                    .set(UPDATED_AT, now)
                    .where(PLAYER_UID.eq(uid)
                            .and(EQUIPPED_ROLE_ID.eq(roleId))
                            .and(EQUIPPED_SLOT.eq((short) slot))
                            .and(ECHO_UID.ne(echoUid)))
                    .execute();
            transaction.update(ECHOES)
                    .set(EQUIPPED_ROLE_ID, roleId)
                    .set(EQUIPPED_SLOT, (short) slot)
                    .set(UPDATED_AT, now)
                    .where(PLAYER_UID.eq(uid).and(ECHO_UID.eq(echoUid)))
                    .execute();
        });
    }

    public void unequip(long uid, int echoUid) {
        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            if (!transaction.fetchExists(transaction.selectOne().from(ECHOES)
                    .where(PLAYER_UID.eq(uid).and(ECHO_UID.eq(echoUid))))) {
                throw badRequest("ECHO_NOT_FOUND", "声骸不存在");
            }
            transaction.update(ECHOES)
                    .set(EQUIPPED_ROLE_ID, (Integer) null)
                    .set(EQUIPPED_SLOT, (short) -1)
                    .set(UPDATED_AT, OffsetDateTime.now(ZoneOffset.UTC))
                    .where(PLAYER_UID.eq(uid).and(ECHO_UID.eq(echoUid)))
                    .execute();
        });
    }

    public void savePreset(long uid, int presetUid, String name, List<Integer> echoUids) {
        if (presetUid <= 0 || echoUids == null || echoUids.size() > 5) {
            throw badRequest("INVALID_ECHO_PRESET", "预设编号必须为正数，且最多包含 5 个声骸");
        }
        List<Integer> normalized = new ArrayList<>(echoUids);
        while (normalized.size() < 5) {
            normalized.add(0);
        }
        Set<Integer> unique = new LinkedHashSet<>();
        normalized.stream().filter(value -> value != null && value > 0).forEach(unique::add);
        long positiveCount = normalized.stream().filter(value -> value != null && value > 0).count();
        if (unique.size() != positiveCount) {
            throw badRequest("DUPLICATE_ECHO_PRESET", "同一声骸不能在预设中重复出现");
        }

        database.transaction(configuration -> {
            DSLContext transaction = configuration.dsl();
            int owned = unique.isEmpty() ? 0 : transaction.fetchCount(transaction.selectOne()
                    .from(ECHOES).where(PLAYER_UID.eq(uid).and(ECHO_UID.in(unique))));
            if (owned != unique.size()) {
                throw badRequest("ECHO_NOT_FOUND", "预设包含未拥有的声骸");
            }
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            String safeName = name == null ? "" : name.substring(0, Math.min(name.length(), 64));
            transaction.insertInto(PRESETS)
                    .columns(PLAYER_UID, PRESET_UID, NAME)
                    .values(uid, presetUid, safeName)
                    .onConflict(PLAYER_UID, PRESET_UID)
                    .doUpdate().set(NAME, safeName).set(UPDATED_AT, now)
                    .execute();
            transaction.deleteFrom(PRESET_SLOTS)
                    .where(PLAYER_UID.eq(uid).and(PRESET_UID.eq(presetUid)))
                    .execute();
            for (int slot = 0; slot < normalized.size(); slot++) {
                int echoUid = normalized.get(slot);
                if (echoUid > 0) {
                    transaction.insertInto(PRESET_SLOTS)
                            .columns(PLAYER_UID, PRESET_UID, SLOT_INDEX, ECHO_UID)
                            .values(uid, presetUid, (short) slot, echoUid)
                            .execute();
                }
            }
        });
    }

    private static AssetException badRequest(String code, String message) {
        return new AssetException(HttpStatus.BAD_REQUEST, code, message);
    }
}
