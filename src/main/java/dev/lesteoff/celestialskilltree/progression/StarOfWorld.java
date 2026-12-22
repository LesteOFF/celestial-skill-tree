package dev.lesteoff.celestialskilltree.progression;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.AttributeBenefit;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.generation.StarDraw;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class StarOfWorld {
    public static final int REQUIRED_SECTORS = 2;
    private static final String BASE_OPERATION = "add_multiplied_base";

    private StarOfWorld() {
    }

    public static int requiredSectors(SkillGraphSnapshot graph) {
        int available = (int) graph.nodes().values().stream()
                .filter(node -> node.type() == NodeType.LEGENDARY)
                .map(SkillNodeDefinition::sector)
                .distinct()
                .count();
        return Math.min(REQUIRED_SECTORS, available);
    }

    public static int ownedLegendarySectors(SkillGraphSnapshot graph, Collection<String> allocatedIds) {
        return (int) allocatedIds.stream()
                .map(graph.nodes()::get)
                .filter(node -> node != null && node.type() == NodeType.LEGENDARY)
                .map(SkillNodeDefinition::sector)
                .distinct()
                .count();
    }

    public static boolean unlocked(SkillGraphSnapshot graph, PlayerSkillState state) {
        return unlocked(graph, state.allocations().keySet());
    }

    public static boolean unlocked(SkillGraphSnapshot graph, Collection<String> allocatedIds) {
        return ownedLegendarySectors(graph, allocatedIds) >= requiredSectors(graph);
    }

    public static List<SkillEffect> effects(SkillGraphSnapshot graph, PlayerSkillState state, StarDraw star, double share) {
        List<SkillEffect> result = new ArrayList<>();
        if (star != null) {
            for (StarDraw.StarBonus bonus : star.bonuses()) {
                result.add(new SkillEffect.Attribute(bonus.attribute(), BASE_OPERATION, bonus.percent()));
            }
        }
        if (share <= 0) {
            return List.copyOf(result);
        }
        Set<String> qualifiedSectors = state.allocations().keySet().stream()
                .filter(id -> !state.isDisabled(id))
                .map(graph.nodes()::get)
                .filter(node -> node != null && node.type() == NodeType.KEYSTONE)
                .map(SkillNodeDefinition::sector)
                .collect(Collectors.toCollection(TreeSet::new));
        if (qualifiedSectors.isEmpty()) {
            return List.copyOf(result);
        }
        Map<CompiledBuild.AttributeKey, Double> copied = new TreeMap<>();
        for (String sector : qualifiedSectors) {
            Set<String> silenced = outsideSector(graph, state, sector);
            CompiledBuild sectorBuild = CompiledBuild.compile(graph, state, Map.of(), silenced);
            sectorBuild.attributeSums().forEach((key, sum) -> {
                double portion = sum * share;
                if (portion != 0) {
                    copied.merge(key, portion, Double::sum);
                }
            });
        }
        copied.entrySet().removeIf(entry -> AttributeBenefit.benefit(entry.getKey().attribute(), entry.getValue()) <= 0);
        copied.forEach((key, amount) -> result.add(new SkillEffect.Attribute(key.attribute(), key.operation(), amount)));
        return List.copyOf(result);
    }

    public static Component name(MinecraftServer server) {
        boolean dedicated = server != null && server.isDedicatedServer();
        String configured = ServerConfig.SPEC.isLoaded() ? ServerConfig.STAR_SERVER_NAME.get() : "";
        return name(dedicated, configured);
    }

    public static Component name(boolean dedicated, String serverName) {
        String trimmed = serverName == null ? "" : serverName.trim();
        if (dedicated && !trimmed.isEmpty()) {
            return Component.translatable("skill.celestialskilltree.star_of_world.named", trimmed);
        }
        return Component.translatable("skill.celestialskilltree.star_of_world.name");
    }

    private static Set<String> outsideSector(SkillGraphSnapshot graph, PlayerSkillState state, String sector) {
        Set<String> silenced = new HashSet<>();
        for (String id : state.allocations().keySet()) {
            SkillNodeDefinition node = graph.nodes().get(id);
            if (node == null || node.type() == NodeType.STAR || !sector.equals(node.sector())) {
                silenced.add(id);
            }
        }
        return silenced;
    }
}
