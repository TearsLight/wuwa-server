package com.imzako.wuwa.assets;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.imzako.wuwa.assets.ZonProgressionCodec.GachaBannerAsset;
import com.imzako.wuwa.assets.ZonProgressionCodec.GachaBucketAsset;
import com.imzako.wuwa.assets.ZonProgressionCodec.PresetAsset;

class ZonProgressionCodecTests {

    @Test
    void parsesEchoPropertiesAndEquipment() {
        String raw = ".{ .id = 60001073, .func_value = 2, .level = 25, .exp = 7, "
                + ".main_prop = .{ .{ .id = 3017, .value = 240 }, .{ .id = 30002, .value = 152 } }, "
                + ".sub_prop = .{ .{ .id = 12, .value = 80 } }, .fetter_group_id = 17, .skin_id = 0, "
                + ".role_id = 1203, .equipped_pos = 2, .unack_sub_prop = .{}, .lock_prop_index = .{} }";

        var echo = ZonProgressionCodec.parseEcho(1000, raw);

        assertThat(echo.echoUid()).isEqualTo(1000);
        assertThat(echo.itemId()).isEqualTo(60001073);
        assertThat(echo.level()).isEqualTo(25);
        assertThat(echo.equippedRoleId()).isEqualTo(1203);
        assertThat(echo.equippedSlot()).isEqualTo(2);
        assertThat(echo.mainProperties()).extracting(ZonProgressionCodec.EchoProperty::propertyId)
                .containsExactly(3017, 30002);
        assertThat(echo.subProperties()).hasSize(1);
    }

    @Test
    void roundTripsPresets() {
        String rendered = ZonProgressionCodec.renderPresets(List.of(
                new PresetAsset(9, "探索队", List.of(1000, 1001, 0, 0, 0))));

        var parsed = ZonProgressionCodec.parsePresets(rendered);

        assertThat(parsed.presets()).hasSize(1);
        assertThat(parsed.presets().getFirst().presetUid()).isEqualTo(9);
        assertThat(parsed.presets().getFirst().name()).isEqualTo("探索队");
        assertThat(parsed.presets().getFirst().echoUids()).containsExactly(1000, 1001, 0, 0, 0);
    }

    @Test
    void roundTripsGachaPityAndGuarantees() {
        String rendered = ZonProgressionCodec.renderGacha(
                List.of(new GachaBannerAsset(2, 2, 3, 13)),
                List.of(new GachaBucketAsset(3, 79, 9, true, false)));

        var parsed = ZonProgressionCodec.parseGacha(rendered);

        assertThat(parsed.banners().getFirst().totalPulls()).isEqualTo(13);
        assertThat(parsed.buckets().getFirst().pityFive()).isEqualTo(79);
        assertThat(parsed.buckets().getFirst().pityFour()).isEqualTo(9);
        assertThat(parsed.buckets().getFirst().guaranteeFive()).isTrue();
        assertThat(parsed.buckets().getFirst().guaranteeFour()).isFalse();
    }
}
