package com.imzako.wuwa.assets;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ZonGachaJournalCodec {

    private static final Pattern REWARD = Pattern.compile(
            "\\.\\{(?=[^{}]*\\.item_id\\s*=)([^{}]*)\\}", Pattern.DOTALL);

    private ZonGachaJournalCodec() {
    }

    static GachaJournal parse(String raw) {
        List<JournalReward> rewards = new ArrayList<>();
        Matcher matcher = REWARD.matcher(raw);
        while (matcher.find()) {
            String entry = matcher.group(1);
            rewards.add(new JournalReward(
                    integer(entry, "item_id", 0),
                    integer(entry, "rarity", 0),
                    integer(entry, "weapon_uid", 0),
                    bool(entry, "role_duplicate", false)));
        }
        return new GachaJournal(
                integer(raw, "gacha_id", 0),
                integer(raw, "pool_id", 0),
                integer(raw, "pull_count", 0),
                integer(raw, "cost_item_id", 0),
                integer(raw, "cost_amount", 0),
                integer(raw, "remaining", 0),
                longInteger(raw, "created_at_ms", 0),
                List.copyOf(rewards));
    }

    private static int integer(String raw, String field, int fallback) {
        long value = longInteger(raw, field, fallback);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("ZON integer out of range: " + field);
        }
        return (int) value;
    }

    private static long longInteger(String raw, String field, long fallback) {
        Matcher matcher = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*(-?\\d+)")
                .matcher(raw);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : fallback;
    }

    private static boolean bool(String raw, String field, boolean fallback) {
        Matcher matcher = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*(true|false)")
                .matcher(raw);
        return matcher.find() ? Boolean.parseBoolean(matcher.group(1)) : fallback;
    }

    record GachaJournal(
            int gachaId,
            int poolId,
            int pullCount,
            int costItemId,
            int costAmount,
            int remaining,
            long createdAtMs,
            List<JournalReward> rewards) {
    }

    record JournalReward(int itemId, int rarity, int weaponUid, boolean roleDuplicate) {
    }
}
