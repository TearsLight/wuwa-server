package com.imzako.wuwa.assets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ZonProgressionCodec {

    private static final Pattern PROPERTY = Pattern.compile(
            "\\.\\{\\s*\\.id\\s*=\\s*(-?\\d+)\\s*,\\s*\\.value\\s*=\\s*(-?\\d+)\\s*\\}");
    private static final Pattern INTEGER = Pattern.compile("-?\\d+");

    private ZonProgressionCodec() {
    }

    static EchoAsset parseEcho(int echoUid, String raw) {
        return new EchoAsset(
                echoUid,
                ZonAssetCodec.integer(raw, "id", 0),
                ZonAssetCodec.integer(raw, "func_value", 0),
                ZonAssetCodec.integer(raw, "level", 0),
                ZonAssetCodec.longInteger(raw, "exp", 0),
                parseProperties(raw, "main_prop"),
                parseProperties(raw, "sub_prop"),
                ZonAssetCodec.integer(raw, "fetter_group_id", 0),
                ZonAssetCodec.integer(raw, "skin_id", 0),
                ZonAssetCodec.optionalInteger(raw, "role_id"),
                ZonAssetCodec.integer(raw, "equipped_pos", -1),
                parseProperties(raw, "unack_sub_prop"),
                raw);
    }

    static PresetSet parsePresets(String raw) {
        List<PresetAsset> presets = new ArrayList<>();
        for (String group : ZonAssetCodec.arrayElements(raw, "groups")) {
            if (group == null) {
                continue;
            }
            presets.add(new PresetAsset(
                    ZonAssetCodec.integer(group, "incr_id", 0),
                    string(group, "name", ""),
                    integerArray(group, "slots", 5)));
        }
        return new PresetSet(presets, raw);
    }

    static GachaAsset parseGacha(String raw) {
        List<GachaBannerAsset> banners = new ArrayList<>();
        for (String value : ZonAssetCodec.arrayElements(raw, "banners")) {
            if (value != null) {
                banners.add(new GachaBannerAsset(
                        ZonAssetCodec.integer(value, "id", 0),
                        ZonAssetCodec.integer(value, "selected_pool_id", 0),
                        ZonAssetCodec.integer(value, "daily_pulls", 0),
                        ZonAssetCodec.longInteger(value, "total_pulls", 0)));
            }
        }
        List<GachaBucketAsset> buckets = new ArrayList<>();
        for (String value : ZonAssetCodec.arrayElements(raw, "buckets")) {
            if (value != null) {
                buckets.add(new GachaBucketAsset(
                        ZonAssetCodec.integer(value, "id", 0),
                        ZonAssetCodec.integer(value, "pull_count", 0),
                        ZonAssetCodec.integer(value, "pity_four", 0),
                        ZonAssetCodec.bool(value, "guarantee_five", false),
                        ZonAssetCodec.bool(value, "guarantee_four", false)));
            }
        }
        return new GachaAsset(banners, buckets, raw);
    }

    static String renderPresets(List<PresetAsset> presets) {
        StringBuilder zon = new StringBuilder(".{ .groups = .{\n");
        presets.stream().sorted(Comparator.comparingInt(PresetAsset::presetUid)).forEach(preset -> {
            zon.append("    .{ .incr_id = ").append(preset.presetUid())
                    .append(", .name = \"").append(ZonAssetCodec.escape(preset.name())).append("\", .slots = .{ ");
            for (int index = 0; index < 5; index++) {
                if (index > 0) {
                    zon.append(", ");
                }
                zon.append(index < preset.echoUids().size() ? preset.echoUids().get(index) : 0);
            }
            zon.append(" } },\n");
        });
        return zon.append("} }\n").toString();
    }

    static String renderGacha(List<GachaBannerAsset> banners, List<GachaBucketAsset> buckets) {
        StringBuilder zon = new StringBuilder(".{ .banners = .{\n");
        banners.stream().sorted(Comparator.comparingInt(GachaBannerAsset::gachaId)).forEach(banner -> zon
                .append("    .{ .id = ").append(banner.gachaId())
                .append(", .selected_pool_id = ").append(banner.selectedPoolId())
                .append(", .daily_pulls = ").append(banner.dailyPulls())
                .append(", .total_pulls = ").append(banner.totalPulls()).append(" },\n"));
        zon.append("}, .buckets = .{\n");
        buckets.stream().sorted(Comparator.comparingInt(GachaBucketAsset::bucketId)).forEach(bucket -> zon
                .append("    .{ .id = ").append(bucket.bucketId())
                .append(", .pull_count = ").append(bucket.pityFive())
                .append(", .pity_four = ").append(bucket.pityFour())
                .append(", .guarantee_five = ").append(bucket.guaranteeFive())
                .append(", .guarantee_four = ").append(bucket.guaranteeFour()).append(" },\n"));
        return zon.append("} }\n").toString();
    }

    static String renderWeapon(int itemId) {
        return ".{\n"
                + "    .id = " + itemId + ",\n"
                + "    .func_value = 0,\n"
                + "    .level = 1,\n"
                + "    .exp = 0,\n"
                + "    .breach = 0,\n"
                + "    .reson_level = 1,\n"
                + "    .role_id = null,\n"
                + "}\n";
    }

    static String renderRole() {
        return ".{\n"
                + "    .level = 1,\n"
                + "    .exp = 0,\n"
                + "    .breakthrough = 0,\n"
                + "    .skills = .{},\n"
                + "    .skill_branch = 0,\n"
                + "    .phantom = .{},\n"
                + "    .weapon = 0,\n"
                + "    .star = 0,\n"
                + "    .favor = 5,\n"
                + "    .reson = .{},\n"
                + "    .cur_model = 0,\n"
                + "    .models = .{},\n"
                + "    .base_prop = .{},\n"
                + "    .add_prop = .{},\n"
                + "    .create_time = 0,\n"
                + "    .skill_node_state = .{},\n"
                + "    .resonant_chain_group_index = 0,\n"
                + "    .role_skin_id = 0,\n"
                + "}\n";
    }

    private static List<EchoProperty> parseProperties(String raw, String field) {
        List<EchoProperty> properties = new ArrayList<>();
        List<String> values = ZonAssetCodec.arrayElements(raw, field);
        for (int index = 0; index < values.size(); index++) {
            String value = values.get(index);
            if (value == null) {
                continue;
            }
            Matcher matcher = PROPERTY.matcher(value);
            if (matcher.find()) {
                properties.add(new EchoProperty(index, Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
            }
        }
        return properties;
    }

    private static List<Integer> integerArray(String raw, String field, int limit) {
        String body = arrayBody(raw, field);
        List<Integer> values = new ArrayList<>();
        Matcher matcher = INTEGER.matcher(body);
        while (matcher.find() && values.size() < limit) {
            values.add(Integer.valueOf(matcher.group()));
        }
        while (values.size() < limit) {
            values.add(0);
        }
        return values;
    }

    private static String arrayBody(String raw, String field) {
        if (raw == null) {
            return "";
        }
        int marker = raw.indexOf("." + field);
        int start = marker < 0 ? -1 : raw.indexOf(".{", marker);
        if (start < 0) {
            return "";
        }
        int depth = 0;
        for (int index = start + 1; index < raw.length(); index++) {
            char character = raw.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}' && --depth == 0) {
                return raw.substring(start + 2, index);
            }
        }
        return "";
    }

    private static String string(String raw, String field, String fallback) {
        Matcher matcher = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*\"((?:\\\\.|[^\"])*)\"")
                .matcher(raw);
        return matcher.find()
                ? matcher.group(1).replace("\\\"", "\"").replace("\\\\", "\\")
                : fallback;
    }

    record EchoProperty(int slotIndex, int propertyId, int value) {
    }

    record EchoAsset(
            int echoUid,
            int itemId,
            int functionValue,
            int level,
            long experience,
            List<EchoProperty> mainProperties,
            List<EchoProperty> subProperties,
            int fetterGroupId,
            int skinId,
            Integer equippedRoleId,
            int equippedSlot,
            List<EchoProperty> unackProperties,
            String raw) {
    }

    record PresetAsset(int presetUid, String name, List<Integer> echoUids) {
    }

    record PresetSet(List<PresetAsset> presets, String raw) {
    }

    record GachaBannerAsset(int gachaId, int selectedPoolId, int dailyPulls, long totalPulls) {
    }

    record GachaBucketAsset(
            int bucketId,
            int pityFive,
            int pityFour,
            boolean guaranteeFive,
            boolean guaranteeFour) {
    }

    record GachaAsset(List<GachaBannerAsset> banners, List<GachaBucketAsset> buckets, String raw) {
    }
}
