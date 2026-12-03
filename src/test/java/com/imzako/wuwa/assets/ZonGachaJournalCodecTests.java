package com.imzako.wuwa.assets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ZonGachaJournalCodecTests {

    @Test
    void parsesRoleAndWeaponRewards() {
        String raw = ".{ .gacha_id = 2, .pool_id = 2001, .pull_count = 2, "
                + ".cost_item_id = 50002, .cost_amount = 2, .remaining = 775, "
                + ".created_at_ms = 1794456000000, .rewards = .{ "
                + ".{ .item_id = 1203, .rarity = 5, .weapon_uid = 0, .role_duplicate = true }, "
                + ".{ .item_id = 21010016, .rarity = 4, .weapon_uid = 282, .role_duplicate = false } } }";

        var journal = ZonGachaJournalCodec.parse(raw);

        assertThat(journal.gachaId()).isEqualTo(2);
        assertThat(journal.poolId()).isEqualTo(2001);
        assertThat(journal.remaining()).isEqualTo(775);
        assertThat(journal.rewards()).hasSize(2);
        assertThat(journal.rewards().getFirst().weaponUid()).isZero();
        assertThat(journal.rewards().getFirst().roleDuplicate()).isTrue();
        assertThat(journal.rewards().getLast().weaponUid()).isEqualTo(282);
    }
}
