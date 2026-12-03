package com.imzako.wuwa.assets;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ZonAssetCodecTests {

    @Test
    void parsesInventoryRoleWeaponAndCurrencies() {
        assertThat(ZonAssetCodec.parseItems("""
                .{ .normal_items = .{
                    .{ .id = 50001, .count = 777 },
                    .{ .id = 64, .count = 12 },
                } }
                """))
                .containsExactly(
                        new ZonAssetCodec.ItemAsset(50001, 777),
                        new ZonAssetCodec.ItemAsset(64, 12));

        var role = ZonAssetCodec.parseRole(1102, """
                .{ .level = 90, .exp = 5, .breakthrough = 6, .weapon = 1617,
                   .favor = 5, .role_skin_id = 81001102 }
                """);
        assertThat(role.roleId()).isEqualTo(1102);
        assertThat(role.equippedWeaponUid()).isEqualTo(1617);

        var weapon = ZonAssetCodec.parseWeapon(1617, """
                .{ .id = 21010074, .func_value = 1, .level = 80, .exp = 3,
                   .breach = 5, .reson_level = 2, .role_id = 1102 }
                """);
        assertThat(weapon.itemId()).isEqualTo(21010074);
        assertThat(weapon.equippedRoleId()).isEqualTo(1102);

        var currencies = ZonAssetCodec.parseCurrencies("""
                .{ .attributes = .{ .coin = 123, .rare_coin = 456, .cash_coin = 789 } }
                """);
        assertThat(currencies.get("COIN").amount()).isEqualTo(123);
        assertThat(currencies.get("RARE_COIN").amount()).isEqualTo(456);
        assertThat(currencies.get("CASH_COIN").amount()).isEqualTo(789);
    }

    @Test
    void roundTripsFormationSlotsAndNames() {
        var set = new ZonAssetCodec.FormationSet(0, List.of(
                new ZonAssetCodec.FormationAsset(0, "主力队", 1211, true, List.of(
                        new ZonAssetCodec.FormationSlotAsset(0, 1211, 5, false),
                        new ZonAssetCodec.FormationSlotAsset(2, 1506, 7, true)))));

        String rendered = ZonAssetCodec.renderFormations(set);
        var parsed = ZonAssetCodec.parseFormations(rendered);

        assertThat(parsed.currentFormation()).isZero();
        assertThat(parsed.formations()).hasSize(20);
        assertThat(parsed.formations().getFirst().name()).isEqualTo("主力队");
        assertThat(parsed.formations().getFirst().slots()).extracting(ZonAssetCodec.FormationSlotAsset::roleId)
                .containsExactly(1211, 1506);
    }

    @Test
    void patchesFieldsWithoutDroppingUnknownZonData() {
        String raw = ".{ .id = 1, .role_id = null, .unknown = .{ 7, 8 } }";
        String equipped = ZonAssetCodec.replaceNullableInteger(raw, "role_id", 1102);
        assertThat(equipped).contains(".role_id = 1102").contains(".unknown = .{ 7, 8 }");
        assertThat(ZonAssetCodec.replaceInteger(equipped, "id", 9)).contains(".id = 9");
    }
}
