package com.imzako.wuwa.gateway;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.imzako.wuwa.config.WuwaProperties;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Static game data needed by the native gateway during the initial client sync. */
@Component
final class NativeGameStaticData {

    private final List<Integer> functionIds;
    private final List<Integer> fogIds;
    private final List<Integer> multiMapIds;
    private final List<Integer> mapBlockIds;
    private final List<Integer> exploreProgressRewardIds;
    private final List<Integer> infraV2TreeIds;
    private final List<Integer> forgeFormulaIds;
    private final Map<Integer, Integer> countryExploreLevels;
    private final Map<Integer, List<Integer>> roleSkillIds;
    private final int maxCalabashCost;
    private final Map<Integer, Integer> mainRoleGenders;
    private final Map<Integer, CountryExploreScore> countryExploreScores;
    private final Map<Integer, TeleportTarget> teleportTargets;
    private final List<Integer> teleporterIds;

    @Autowired
    NativeGameStaticData(ObjectMapper objectMapper, WuwaProperties properties) throws IOException {
        this(objectMapper, properties.dataRoot().toAbsolutePath().normalize().resolve("BinData"));
    }

    NativeGameStaticData(ObjectMapper objectMapper, Path binData) throws IOException {
        functionIds = integerColumn(objectMapper, binData.resolve("FunctionCondition.json"), "FunctionId");
        fogIds = integerColumn(objectMapper, binData.resolve("MapFog.json"), "Fog");
        multiMapIds = integerColumn(objectMapper, binData.resolve("MultiMap.json"), "Id");
        mapBlockIds = integerColumn(objectMapper, binData.resolve("MapBlockInfo.json"), "BlockId");
        exploreProgressRewardIds = integerColumn(
                objectMapper,
                binData.resolve("ExploreProgressReward.json"),
                "Id");
        infraV2TreeIds = integerColumn(objectMapper, binData.resolve("InfrV2TreeBuild.json"), "Id");
        forgeFormulaIds = java.util.stream.StreamSupport.stream(
                        array(objectMapper, binData.resolve("ForgeFormula.json")).spliterator(), false)
                .filter(node -> node.path("Unlock").asBoolean(false))
                .map(node -> node.path("Id").asInt())
                .filter(id -> id > 0)
                .distinct()
                .sorted()
                .toList();

        Map<Integer, Integer> levels = new LinkedHashMap<>();
        for (JsonNode node : array(objectMapper, binData.resolve("ExploreReward.json"))) {
            int country = node.path("Country").asInt();
            int level = node.path("ExploreLevel").asInt();
            if (country > 0) {
                levels.merge(country, level, Math::max);
            }
        }
        countryExploreLevels = Map.copyOf(levels);

        Map<Integer, List<Integer>> skills = new LinkedHashMap<>();
        for (JsonNode node : array(objectMapper, binData.resolve("Skill.json"))) {
            int roleId = node.path("SkillGroupId").asInt();
            int skillId = node.path("Id").asInt();
            if (roleId > 0 && skillId > 0) {
                skills.computeIfAbsent(roleId, ignored -> new ArrayList<>()).add(skillId);
            }
        }
        Map<Integer, List<Integer>> immutableSkills = new LinkedHashMap<>();
        skills.forEach((roleId, ids) -> immutableSkills.put(roleId, List.copyOf(ids)));
        roleSkillIds = Map.copyOf(immutableSkills);

        int highestCalabashLevel = Integer.MIN_VALUE;
        int calabashCost = 0;
        for (JsonNode node : array(objectMapper, binData.resolve("CalabashLevel.json"))) {
            int level = node.path("Level").asInt();
            if (level > highestCalabashLevel) {
                highestCalabashLevel = level;
                calabashCost = node.path("Cost").asInt();
            }
        }
        maxCalabashCost = calabashCost;

        Map<Integer, Integer> roleGenders = new LinkedHashMap<>();
        for (JsonNode node : array(objectMapper, binData.resolve("MainRoleConfig.json"))) {
            roleGenders.put(node.path("Id").asInt(), node.path("Gender").asInt());
        }
        mainRoleGenders = Collections.unmodifiableMap(roleGenders);

        Map<Integer, Integer> areaCountries = new LinkedHashMap<>();
        for (JsonNode node : array(objectMapper, binData.resolve("Area.json"))) {
            areaCountries.put(node.path("AreaId").asInt(), node.path("CountryId").asInt());
        }
        Map<Integer, Integer> scoresByCountry = new LinkedHashMap<>();
        Map<Integer, Map<Integer, List<Integer>>> thresholdsByCountry = new LinkedHashMap<>();
        for (JsonNode node : array(objectMapper, binData.resolve("ExploreScore.json"))) {
            int areaId = node.path("Area").asInt();
            int countryId = areaCountries.getOrDefault(areaId, 0);
            if (countryId <= 0) {
                continue;
            }
            List<Integer> thresholds = new ArrayList<>();
            node.path("Score").properties().forEach(entry -> {
                try {
                    thresholds.add(Integer.parseInt(entry.getKey()));
                    scoresByCountry.merge(countryId, entry.getValue().asInt(), Integer::sum);
                } catch (NumberFormatException ignored) {
                    // Ignore malformed static-data keys.
                }
            });
            thresholdsByCountry
                    .computeIfAbsent(countryId, ignored -> new LinkedHashMap<>())
                    .put(areaId, List.copyOf(thresholds));
        }
        Map<Integer, CountryExploreScore> countryScores = new LinkedHashMap<>();
        thresholdsByCountry.forEach((countryId, areas) -> countryScores.put(
                countryId,
                new CountryExploreScore(scoresByCountry.getOrDefault(countryId, 0), Map.copyOf(areas))));
        countryExploreScores = Map.copyOf(countryScores);
        teleporterIds = integerColumn(objectMapper, binData.resolve("Teleporter.json"), "Id").stream()
                .filter(id -> id > 0)
                .distinct()
                .sorted()
                .toList();
        teleportTargets = loadTeleportTargets(objectMapper, binData);

        if (functionIds.isEmpty() || fogIds.isEmpty() || multiMapIds.isEmpty() || mapBlockIds.isEmpty()) {
            throw new IOException("Native gateway BinData is incomplete: " + binData);
        }
    }

    List<Integer> functionIds() {
        return functionIds;
    }

    List<Integer> fogIds() {
        return fogIds;
    }

    List<Integer> multiMapIds() {
        return multiMapIds;
    }

    List<Integer> mapBlockIds() {
        return mapBlockIds;
    }

    List<Integer> exploreProgressRewardIds() {
        return exploreProgressRewardIds;
    }

    List<Integer> infraV2TreeIds() {
        return infraV2TreeIds;
    }

    List<Integer> forgeFormulaIds() {
        return forgeFormulaIds;
    }

    Map<Integer, Integer> countryExploreLevels() {
        return countryExploreLevels;
    }

    List<Integer> roleSkillIds(int roleId) {
        return roleSkillIds.getOrDefault(roleId, List.of());
    }

    int maxCalabashCost() {
        return maxCalabashCost;
    }

    boolean isMainRole(int roleId) {
        return mainRoleGenders.containsKey(roleId);
    }

    List<Integer> mainRolesForGender(int gender) {
        return mainRoleGenders.entrySet().stream()
                .filter(entry -> entry.getValue() == gender)
                .map(Map.Entry::getKey)
                .toList();
    }

    int selectedMainRole(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        int selected = snapshot.selectedMainRoleId();
        if (mainRoleGenders.getOrDefault(selected, -1) == snapshot.gender()
                && snapshot.roles().stream().anyMatch(role -> role.roleId() == selected)) {
            return selected;
        }
        return mainRolesForGender(snapshot.gender()).stream()
                .filter(roleId -> snapshot.roles().stream().anyMatch(role -> role.roleId() == roleId))
                .findFirst()
                .orElse(0);
    }

    CountryExploreScore countryExploreScore(int countryId) {
        return countryExploreScores.getOrDefault(countryId, new CountryExploreScore(0, Map.of()));
    }

    TeleportTarget teleportTarget(int teleporterId) {
        return teleportTargets.get(teleporterId);
    }

    List<Integer> teleporterIds() {
        return teleporterIds;
    }

    private static Map<Integer, TeleportTarget> loadTeleportTargets(
            ObjectMapper mapper,
            Path binData) throws IOException {
        List<TeleporterConfig> teleporters = new ArrayList<>();
        Set<String> wanted = new HashSet<>();
        for (JsonNode node : array(mapper, binData.resolve("Teleporter.json"))) {
            int id = node.path("Id").asInt();
            int mapId = node.path("MapId").asInt();
            long entityConfigId = node.path("TeleportEntityConfigId").asLong();
            if (id <= 0 || mapId <= 0 || entityConfigId == 0) {
                continue;
            }
            teleporters.add(new TeleporterConfig(id, mapId, entityConfigId));
            wanted.add(mapId + ":" + entityConfigId);
        }

        Map<String, double[]> transforms = new HashMap<>();
        for (String fileName : new String[]{"LevelEntityConfig_1.json", "LevelEntityConfig_2.json"}) {
            Path path = binData.resolve(fileName);
            if (Files.isRegularFile(path)) {
                readLevelEntityTransforms(mapper, path, wanted, transforms);
            }
        }

        Map<Integer, TeleportTarget> targets = new LinkedHashMap<>();
        for (TeleporterConfig teleporter : teleporters) {
            double[] transform = transforms.get(teleporter.mapId() + ":" + teleporter.entityConfigId());
            if (transform != null) {
                targets.put(teleporter.id(), new TeleportTarget(
                        teleporter.mapId(), transform[0], transform[1], transform[2]));
            }
        }
        return Map.copyOf(targets);
    }

    private static void readLevelEntityTransforms(
            ObjectMapper mapper,
            Path path,
            Set<String> wanted,
            Map<String, double[]> transforms) throws IOException {
        try (JsonParser parser = mapper.createParser(path.toFile())) {
            if (parser.nextToken() != JsonToken.START_ARRAY) {
                return;
            }
            while (parser.nextToken() == JsonToken.START_OBJECT) {
                int mapId = 0;
                long entityId = 0;
                double[] transform = new double[6];
                while (parser.nextToken() != JsonToken.END_OBJECT) {
                    String name = parser.currentName();
                    parser.nextToken();
                    switch (name) {
                        case "MapId" -> mapId = parser.getIntValue();
                        case "EntityId" -> entityId = parser.getLongValue();
                        case "Transform" -> readTransform(parser, transform);
                        default -> parser.skipChildren();
                    }
                }
                String key = mapId + ":" + entityId;
                if (wanted.contains(key)) {
                    transforms.put(key, new double[]{
                            divide(transform[0], transform[3]),
                            divide(transform[1], transform[4]),
                            divide(transform[2], transform[5])});
                }
            }
        }
    }

    private static void readTransform(JsonParser parser, double[] transform) {
        int index = 0;
        while (parser.nextToken() == JsonToken.START_OBJECT) {
            double x = 0;
            double y = 0;
            double z = 0;
            while (parser.nextToken() != JsonToken.END_OBJECT) {
                String name = parser.currentName();
                parser.nextToken();
                switch (name) {
                    case "X" -> x = parser.getDoubleValue();
                    case "Y" -> y = parser.getDoubleValue();
                    case "Z" -> z = parser.getDoubleValue();
                    default -> parser.skipChildren();
                }
            }
            if (index == 0) {
                transform[0] = x;
                transform[1] = y;
                transform[2] = z;
            } else if (index == 2) {
                transform[3] = x;
                transform[4] = y;
                transform[5] = z;
            }
            index++;
        }
    }

    private static double divide(double value, double scale) {
        return scale == 0 ? value : value / scale;
    }

    private static List<Integer> integerColumn(ObjectMapper mapper, Path path, String field) throws IOException {
        List<Integer> values = new ArrayList<>();
        for (JsonNode node : array(mapper, path)) {
            int value = node.path(field).asInt();
            if (value > 0) {
                values.add(value);
            }
        }
        return List.copyOf(values);
    }

    private static JsonNode array(ObjectMapper mapper, Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("Missing BinData: " + path);
        }
        return mapper.readTree(path.toFile());
    }

    record CountryExploreScore(int score, Map<Integer, List<Integer>> receivedThresholds) {
    }

    record TeleportTarget(int mapId, double x, double y, double z) {
    }

    private record TeleporterConfig(int id, int mapId, long entityConfigId) {
    }
}
