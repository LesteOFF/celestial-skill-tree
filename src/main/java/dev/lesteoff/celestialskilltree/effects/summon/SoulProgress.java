package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulNodes;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public final class SoulProgress {
    private static final long SEED_MIX = 31L;

    private SoulProgress() {
    }

    public static void grantXp(ServerPlayer owner, String species, double victimMaxHealth) {
        SoulBook book = ModAttachments.souls(owner);
        if (book.soul(species).isEmpty()) {
            return;
        }
        boolean boss = SoulSpecies.type(species).map(SoulSpecies::isBoss).orElse(false);
        double xp = victimMaxHealth * (1 + owner.getAttributeValue(ModAttributes.SOUL_XP_GAIN));
        book.addXp(species, xp, boss, ServerConfig.soulRules()).gradesEntered().forEach(grade -> drawNode(owner, species, grade));
        SoulSyncs.send(owner);
    }

    public static void drawNode(ServerPlayer owner, String species, int grade) {
        SoulBook book = ModAttachments.souls(owner);
        Set<String> owned = Set.copyOf(book.soul(species).map(Soul::nodes).orElse(List.of()));
        long seed = species.hashCode() * SEED_MIX + owner.getUUID().hashCode() + grade;
        SkillTreeManager.graph().flatMap(graph -> SoulNodes.draw(attributeNodes(graph.nodes().values()), seed, owned))
                .ifPresent(nodeId -> book.addNode(species, nodeId));
    }

    private static List<String> attributeNodes(Collection<SkillNodeDefinition> nodes) {
        return nodes.stream().filter(node -> node.effects().stream().anyMatch(effect -> effect instanceof SkillEffect.Attribute))
                .map(SkillNodeDefinition::id).sorted().toList();
    }
}
