package com.imzako.wuwa.assets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ZonAssetCodec {

    private static final Pattern ITEM = Pattern.compile(
            "\\.\\{\\s*\\.id\\s*=\\s*(-?\\d+)\\s*,\\s*\\.count\\s*=\\s*(-?\\d+)\\s*\\}");

    private ZonAssetCodec() {
    }

    static RoleAsset parseRole(int roleId, String raw) {
        return new RoleAsset(
                roleId,
                integer(raw, "level", 1),
                longInteger(raw, "exp", 0),
                integer(raw, "breakthrough", 0),
                integer(raw, "weapon", 0),
                integer(raw, "favor", 0),
                integer(raw, "role_skin_id", 0),
                raw);
    }

    static WeaponAsset parseWeapon(int weaponUid, String raw) {
        return new WeaponAsset(
                weaponUid,
                integer(raw, "id", 0),
                integer(raw, "func_value", 0),
                integer(raw, "level", 1),
                longInteger(raw, "exp", 0),
                integer(raw, "breach", 0),
                integer(raw, "reson_level", 1),
                optionalInteger(raw, "role_id"),
                raw);
    }

    static List<ItemAsset> parseItems(String raw) {
        List<ItemAsset> items = new ArrayList<>();
        if (raw == null) {
            return items;
        }
        Matcher matcher = ITEM.matcher(raw);
        while (matcher.find()) {
            int itemId = Integer.parseInt(matcher.group(1));
            long quantity = Long.parseLong(matcher.group(2));
            if (itemId > 0 && quantity >= 0) {
                items.add(new ItemAsset(itemId, quantity));
            }
        }
        return items;
    }

    static Map<String, CurrencyAsset> parseCurrencies(String basicInfo) {
        Map<String, CurrencyAsset> currencies = new LinkedHashMap<>();
        currencies.put("COIN", new CurrencyAsset("COIN", 2, longInteger(basicInfo, "coin", 0)));
        currencies.put("RARE_COIN", new CurrencyAsset("RARE_COIN", 3, longInteger(basicInfo, "rare_coin", 0)));
        currencies.put("CASH_COIN", new CurrencyAsset("CASH_COIN", 1, longInteger(basicInfo, "cash_coin", 0)));
        return currencies;
    }

    static FormationSet parseFormations(String raw) {
        int current = integer(raw, "cur_formation", 0);
        List<String> formationValues = arrayElements(raw, "formations");
        List<FormationAsset> formations = new ArrayList<>();
        for (int index = 0; index < formationValues.size(); index++) {
            String value = formationValues.get(index);
            if (value == null) {
                continue;
            }
            List<String> roleValues = arrayElements(value, "roles");
            List<FormationSlotAsset> slots = new ArrayList<>();
            for (int slot = 0; slot < roleValues.size(); slot++) {
                String role = roleValues.get(slot);
                if (role == null) {
                    continue;
                }
                slots.add(new FormationSlotAsset(
                        slot,
                        integer(role, "role_id", 0),
                        longInteger(role, "entity_id", -1),
                        bool(role, "on_stage_without_control", false)));
            }
            formations.add(new FormationAsset(
                    index,
                    nullableString(value, "name"),
                    integer(value, "cur_role", 0),
                    index == current,
                    slots));
        }
        return new FormationSet(current, formations);
    }

    static String renderInventory(List<ItemAsset> items) {
        StringBuilder zon = new StringBuilder(".{ .normal_items = .{\n");
        items.stream()
                .filter(item -> item.itemId() > 0 && item.quantity() > 0)
                .sorted(Comparator.comparingInt(ItemAsset::itemId))
                .forEach(item -> zon.append("    .{ .id = ")
                        .append(item.itemId())
                        .append(", .count = ")
                        .append(item.quantity())
                        .append(" },\n"));
        return zon.append("} }\n").toString();
    }

    static String renderFormations(FormationSet set) {
        Map<Integer, FormationAsset> byIndex = new LinkedHashMap<>();
        set.formations().forEach(formation -> byIndex.put(formation.index(), formation));

        StringBuilder zon = new StringBuilder(".{ .cur_formation = ")
                .append(set.currentFormation())
                .append(", .formations = .{\n");
        for (int index = 0; index < 20; index++) {
            FormationAsset formation = byIndex.getOrDefault(
                    index, new FormationAsset(index, null, 0, index == set.currentFormation(), List.of()));
            Map<Integer, FormationSlotAsset> slots = new LinkedHashMap<>();
            formation.slots().forEach(slot -> slots.put(slot.slotIndex(), slot));

            zon.append("    .{\n")
                    .append("        .cur_role = ").append(formation.currentRoleId()).append(",\n")
                    .append("        .name = ");
            if (formation.name() == null) {
                zon.append("null,\n");
            } else {
                zon.append('"').append(escape(formation.name())).append("\",\n");
            }
            zon.append("        .roles = .{\n");
            for (int slotIndex = 0; slotIndex < 3; slotIndex++) {
                FormationSlotAsset slot = slots.get(slotIndex);
                if (slot == null) {
                    zon.append("            null,\n");
                } else {
                    zon.append("            .{\n")
                            .append("                .role_id = ").append(slot.roleId()).append(",\n")
                            .append("                .entity_id = ").append(slot.entityId()).append(",\n")
                            .append("                .on_stage_without_control = ")
                            .append(slot.onStageWithoutControl()).append(",\n")
                            .append("            },\n");
                }
            }
            zon.append("        },\n    },\n");
        }
        return zon.append("} }\n").toString();
    }

    static String replaceInteger(String raw, String field, long value) {
        Pattern pattern = Pattern.compile("(\\." + Pattern.quote(field) + "\\s*=\\s*)(?:null|-?\\d+)");
        Matcher matcher = pattern.matcher(raw);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing ZON field: " + field);
        }
        return matcher.replaceFirst(Matcher.quoteReplacement(matcher.group(1) + value));
    }

    static String replaceNullableInteger(String raw, String field, Integer value) {
        Pattern pattern = Pattern.compile("(\\." + Pattern.quote(field) + "\\s*=\\s*)(?:null|-?\\d+)");
        Matcher matcher = pattern.matcher(raw);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing ZON field: " + field);
        }
        return matcher.replaceFirst(Matcher.quoteReplacement(matcher.group(1) + (value == null ? "null" : value)));
    }

    static int integer(String raw, String field, int fallback) {
        long value = longInteger(raw, field, fallback);
        return Math.toIntExact(value);
    }

    static long longInteger(String raw, String field, long fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*(-?\\d+)").matcher(raw);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : fallback;
    }

    static Integer optionalInteger(String raw, String field) {
        if (raw == null) {
            return null;
        }
        Matcher matcher = Pattern.compile(
                "\\." + Pattern.quote(field) + "\\s*=\\s*(null|-?\\d+)").matcher(raw);
        if (!matcher.find() || "null".equals(matcher.group(1))) {
            return null;
        }
        return Integer.valueOf(matcher.group(1));
    }

    static boolean bool(String raw, String field, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile(
                "\\." + Pattern.quote(field) + "\\s*=\\s*(true|false)").matcher(raw);
        return matcher.find() ? Boolean.parseBoolean(matcher.group(1)) : fallback;
    }

    static String nullableString(String raw, String field) {
        Matcher matcher = Pattern.compile(
                "\\." + Pattern.quote(field) + "\\s*=\\s*(null|\"(?:\\\\.|[^\"])*\")").matcher(raw);
        if (!matcher.find() || "null".equals(matcher.group(1))) {
            return null;
        }
        String quoted = matcher.group(1);
        return quoted.substring(1, quoted.length() - 1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }

    static List<String> arrayElements(String raw, String field) {
        List<String> values = new ArrayList<>();
        if (raw == null) {
            return values;
        }
        int marker = raw.indexOf("." + field);
        if (marker < 0) {
            return values;
        }
        int array = raw.indexOf(".{", marker);
        if (array < 0) {
            return values;
        }
        int position = array + 2;
        while (position < raw.length()) {
            position = skipSeparators(raw, position);
            if (position >= raw.length() || raw.charAt(position) == '}') {
                break;
            }
            if (raw.startsWith("null", position)) {
                values.add(null);
                position += 4;
                continue;
            }
            if (!raw.startsWith(".{", position)) {
                break;
            }
            int end = matchingStructEnd(raw, position);
            values.add(raw.substring(position, end));
            position = end;
        }
        return values;
    }

    private static int skipSeparators(String raw, int position) {
        while (position < raw.length()) {
            char character = raw.charAt(position);
            if (!Character.isWhitespace(character) && character != ',') {
                break;
            }
            position++;
        }
        return position;
    }

    private static int matchingStructEnd(String raw, int start) {
        int depth = 0;
        boolean quoted = false;
        boolean escaped = false;
        for (int index = start; index < raw.length(); index++) {
            char character = raw.charAt(index);
            if (quoted) {
                if (escaped) {
                    escaped = false;
                } else if (character == '\\') {
                    escaped = true;
                } else if (character == '"') {
                    quoted = false;
                }
                continue;
            }
            if (character == '"') {
                quoted = true;
            } else if (character == '{') {
                depth++;
            } else if (character == '}' && --depth == 0) {
                return index + 1;
            }
        }
        throw new IllegalArgumentException("Unclosed ZON struct");
    }

    static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    record RoleAsset(
            int roleId,
            int level,
            long experience,
            int breakthrough,
            int equippedWeaponUid,
            int favor,
            int roleSkinId,
            String raw) {
    }

    record WeaponAsset(
            int weaponUid,
            int itemId,
            int functionValue,
            int level,
            long experience,
            int breach,
            int resonanceLevel,
            Integer equippedRoleId,
            String raw) {
    }

    record ItemAsset(int itemId, long quantity) {
    }

    record CurrencyAsset(String code, Integer itemId, long amount) {
    }

    record FormationSet(int currentFormation, List<FormationAsset> formations) {
    }

    record FormationAsset(
            int index,
            String name,
            int currentRoleId,
            boolean current,
            List<FormationSlotAsset> slots) {
    }

    record FormationSlotAsset(
            int slotIndex,
            int roleId,
            long entityId,
            boolean onStageWithoutControl) {
    }
}
