package com.imzako.wuwa.progress;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import com.imzako.wuwa.config.WuwaProperties;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class QuestStaticData {

    private final Map<Long, QuestDefinition> quests = new LinkedHashMap<>();
    private final Map<Integer, Map<Integer, Long>> rewardPackages = new LinkedHashMap<>();

    @Autowired
    public QuestStaticData(ObjectMapper objectMapper, WuwaProperties properties) throws IOException {
        this(objectMapper, properties.dataRoot().toAbsolutePath().normalize().resolve("BinData"));
    }

    QuestStaticData(ObjectMapper objectMapper, Path binData) throws IOException {
        for (JsonNode node : array(objectMapper, binData.resolve("QuestData.json"))) {
            JsonNode data = node.path("Data");
            long questId = node.path("QuestId").asLong();
            quests.put(questId, new QuestDefinition(
                    questId,
                    data.path("Key").asText("Quest " + questId),
                    data.path("RewardId").asInt()));
        }
        for (JsonNode node : array(objectMapper, binData.resolve("DropPackage.json"))) {
            int rewardId = node.path("Id").asInt();
            Map<Integer, Long> rewards = new LinkedHashMap<>();
            node.path("DropPreview").properties().forEach(entry -> {
                try {
                    int itemId = Integer.parseInt(entry.getKey());
                    long amount = entry.getValue().asLong();
                    if (itemId > 0 && amount > 0) {
                        rewards.put(itemId, amount);
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed static-data keys instead of making startup unsafe.
                }
            });
            rewardPackages.put(rewardId, Map.copyOf(rewards));
        }
        if (!quests.containsKey(139000025L) || rewardPackages.getOrDefault(20110, Map.of()).isEmpty()) {
            throw new IOException("Opening quest BinData is missing: " + binData);
        }
    }

    public QuestDefinition quest(long questId) {
        return quests.get(questId);
    }

    public Map<Integer, Long> rewardPackage(int rewardId) {
        return rewardPackages.getOrDefault(rewardId, Map.of());
    }

    private static JsonNode array(ObjectMapper mapper, Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("Missing BinData: " + path);
        }
        return mapper.readTree(path.toFile());
    }

    public record QuestDefinition(long questId, String name, int rewardId) {
    }
}
