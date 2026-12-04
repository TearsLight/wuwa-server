package com.imzako.wuwa.assets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.imzako.wuwa.config.WuwaProperties;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class GachaStaticData {

    private final Map<Integer, Integer> ruleGroups = new HashMap<>();
    private final Map<Integer, Integer> gachaSorts = new HashMap<>();
    private final Map<Integer, List<Integer>> poolsByGacha = new HashMap<>();
    private final Map<Integer, View> views = new HashMap<>();
    private final Map<Integer, RewardDefinition> rewards = new LinkedHashMap<>();
    private final Set<Integer> texturedRewards = new HashSet<>();

    public GachaStaticData(ObjectMapper objectMapper, WuwaProperties properties) throws IOException {
        Path binData = properties.dataRoot().toAbsolutePath().normalize().resolve("BinData");
        loadRewards(objectMapper, binData.resolve("RoleInfo.json"), RewardKind.ROLE, "Id");
        loadRewards(objectMapper, binData.resolve("WeaponConf.json"), RewardKind.WEAPON, "ItemId");
        for (JsonNode node : array(objectMapper, binData.resolve("GachaTextureInfo.json"))) {
            texturedRewards.add(node.path("Id").asInt());
        }
        for (JsonNode node : array(objectMapper, binData.resolve("Gacha.json"))) {
            int id = node.path("Id").asInt();
            ruleGroups.put(id, node.path("RuleGroupId").asInt());
            gachaSorts.put(id, node.path("Sort").asInt(Integer.MAX_VALUE));
        }

        Map<Integer, List<PoolOrder>> orderedPools = new HashMap<>();
        for (JsonNode node : array(objectMapper, binData.resolve("GachaPool.json"))) {
            orderedPools.computeIfAbsent(node.path("GachaId").asInt(), ignored -> new ArrayList<>())
                    .add(new PoolOrder(node.path("Id").asInt(), node.path("Sort").asInt()));
        }
        orderedPools.forEach((gachaId, values) -> poolsByGacha.put(
                gachaId,
                values.stream().sorted(Comparator.comparingInt(PoolOrder::sort).thenComparingInt(PoolOrder::id))
                        .map(PoolOrder::id).toList()));

        for (JsonNode node : array(objectMapper, binData.resolve("GachaViewInfo.json"))) {
            int id = node.path("Id").asInt();
            views.put(id, new View(
                    id,
                    node.path("Type").asInt(),
                    node.path("SummaryTitle").asText(),
                    node.path("SummaryDescribe").asText(),
                    node.path("ThemeColor").asText(),
                    integers(node.path("UpList")),
                    integers(node.path("ShowIdList")),
                    integers(node.path("PreviewIdList"))));
        }
        if (views.isEmpty() || rewards.isEmpty()) {
            throw new IOException("Gacha BinData is empty: " + binData);
        }
    }

    public int ruleGroup(int gachaId) {
        return ruleGroups.getOrDefault(gachaId, gachaId);
    }

    public int firstPool(int gachaId) {
        List<Integer> pools = poolsByGacha.getOrDefault(gachaId, List.of());
        return pools.isEmpty() ? 0 : pools.getFirst();
    }

    public View view(int poolId) {
        return views.get(poolId);
    }

    public List<Integer> gachaIds() {
        return ruleGroups.keySet().stream()
                .sorted(Comparator.comparingInt((Integer id) -> familyRank(viewType(id)))
                        .thenComparingInt(id -> subRank(viewType(id)))
                        .thenComparingInt(id -> gachaSorts.getOrDefault(id, Integer.MAX_VALUE))
                        .thenComparingInt(Integer::intValue))
                .toList();
    }

    public List<Integer> pools(int gachaId) {
        return poolsByGacha.getOrDefault(gachaId, List.of());
    }

    public boolean poolBelongsToGacha(int gachaId, int poolId) {
        return pools(gachaId).contains(poolId);
    }

    public List<RewardDefinition> detailRewards(View view, RewardKind kind, int rarity) {
        Set<Integer> configured = new java.util.LinkedHashSet<>();
        configured.addAll(view.upIds());
        configured.addAll(view.showIds());
        configured.addAll(view.previewIds());
        rewards.values().stream()
                .filter(reward -> reward.kind() == kind && reward.rarity() == rarity)
                .map(RewardDefinition::itemId)
                .forEach(configured::add);
        return configured.stream()
                .map(rewards::get)
                .filter(java.util.Objects::nonNull)
                .filter(reward -> reward.kind() == kind && reward.rarity() == rarity)
                .filter(reward -> rarity != 3 || reward.kind() == RewardKind.WEAPON)
                .toList();
    }

    public boolean isUp(View view, int itemId) {
        return view.upIds().contains(itemId) || view.showIds().contains(itemId);
    }

    public RewardDefinition reward(int itemId) {
        return rewards.get(itemId);
    }

    public List<Integer> candidates(View view, int rarity, boolean featuredOnly) {
        List<Integer> source;
        if (featuredOnly) {
            source = new ArrayList<>(view.showIds());
            source.addAll(view.upIds());
        } else if (rarity == 5) {
            source = standardFiveStarCandidates(view.type());
        } else {
            source = new ArrayList<>(view.previewIds());
            rewards.keySet().forEach(source::add);
        }

        Set<Integer> featured = new HashSet<>(view.showIds());
        featured.addAll(view.upIds());
        return source.stream()
                .distinct()
                .filter(texturedRewards::contains)
                .filter(id -> {
                    RewardDefinition reward = rewards.get(id);
                    if (reward == null || reward.rarity() != rarity) {
                        return false;
                    }
                    if (featuredOnly) {
                        return featured.contains(id);
                    }
                    if (rarity >= 4 && isFeatured(view.type())) {
                        return !featured.contains(id);
                    }
                    if (rarity == 3) {
                        return reward.kind() == RewardKind.WEAPON;
                    }
                    return matchesViewKind(reward.kind(), view.type(), rarity);
                })
                .toList();
    }

    public int costItemId(int gachaId, int viewType) {
        return switch (viewType) {
            case 1, 4, 5 -> 50001;
            case 2, 7, 9 -> 50002;
            case 3, 8, 10 -> 50005;
            case 11 -> 50007;
            case 12 -> 50008;
            case 6 -> gachaId == 5 ? 50006 : 50001;
            default -> 50001;
        };
    }

    public boolean featuredView(int viewType) {
        return isFeatured(viewType);
    }

    private int viewType(int gachaId) {
        View view = view(firstPool(gachaId));
        return view == null ? 0 : view.type();
    }

    private static int familyRank(int type) {
        return switch (type) {
            case 2, 7, 9, 11 -> 10;
            case 3, 8, 10, 12 -> 20;
            case 1 -> 30;
            case 6 -> 40;
            case 4 -> 50;
            case 5 -> 60;
            default -> 100;
        };
    }

    private static int subRank(int type) {
        return type == 11 || type == 12 ? 1 : 0;
    }

    private List<Integer> standardFiveStarCandidates(int viewType) {
        RewardKind wanted = isWeaponView(viewType) ? RewardKind.WEAPON : RewardKind.ROLE;
        for (View candidate : views.values()) {
            if ((candidate.type() == 4 && wanted == RewardKind.ROLE)
                    || (candidate.type() == 5 && wanted == RewardKind.WEAPON)) {
                List<Integer> ids = candidate.previewIds().stream()
                        .filter(id -> {
                            RewardDefinition reward = rewards.get(id);
                            return reward != null && reward.kind() == wanted && reward.rarity() == 5;
                        }).toList();
                if (!ids.isEmpty()) {
                    return ids;
                }
            }
        }
        return rewards.values().stream()
                .filter(reward -> reward.kind() == wanted && reward.rarity() == 5)
                .map(RewardDefinition::itemId)
                .toList();
    }

    private void loadRewards(ObjectMapper mapper, Path path, RewardKind kind, String idField) throws IOException {
        for (JsonNode node : array(mapper, path)) {
            int itemId = node.path(idField).asInt();
            int rarity = node.path("QualityId").asInt();
            if (itemId > 0 && rarity >= 3 && rarity <= 5
                    && (kind != RewardKind.ROLE || !node.path("IsTrial").asBoolean(false))) {
                rewards.put(itemId, new RewardDefinition(itemId, kind, rarity));
            }
        }
    }

    private static JsonNode array(ObjectMapper mapper, Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("Missing BinData: " + path);
        }
        return mapper.readTree(path.toFile());
    }

    private static List<Integer> integers(JsonNode array) {
        List<Integer> values = new ArrayList<>();
        array.forEach(value -> values.add(value.asInt()));
        return values;
    }

    private static boolean matchesViewKind(RewardKind kind, int type, int rarity) {
        if (rarity < 5) {
            return true;
        }
        return isWeaponView(type) ? kind == RewardKind.WEAPON : kind == RewardKind.ROLE;
    }

    private static boolean isWeaponView(int type) {
        return type == 3 || type == 5 || type == 8 || type == 10 || type == 12;
    }

    private static boolean isFeatured(int type) {
        return type == 2 || type == 3 || type == 7 || type == 8
                || type == 9 || type == 10 || type == 11 || type == 12;
    }

    public enum RewardKind {
        ROLE,
        WEAPON
    }

    public record RewardDefinition(int itemId, RewardKind kind, int rarity) {
    }

    public record View(
            int id,
            int type,
            String summaryTitle,
            String summaryDescription,
            String themeColor,
            List<Integer> upIds,
            List<Integer> showIds,
            List<Integer> previewIds) {
    }

    private record PoolOrder(int id, int sort) {
    }
}
