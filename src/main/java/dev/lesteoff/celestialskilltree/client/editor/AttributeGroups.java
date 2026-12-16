package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

final class AttributeGroups {
    private static final List<String> ORDER = List.of("defense", "attack", "work", "movement", "mod", "other");
    private static final List<String> DEFENSE = List.of("health", "armor", "toughness", "knockback_resistance", "fall", "burning", "oxygen",
            "explosion", "absorption");
    private static final List<String> ATTACK = List.of("attack", "damage", "crit", "sweep", "entity_interaction");
    private static final List<String> WORK = List.of("block", "mining", "break", "luck", "submerged");
    private static final List<String> MOVEMENT = List.of("speed", "movement", "jump", "step", "swim", "flight", "flying", "gravity", "sneak");

    private AttributeGroups() {
    }

    static String group(String id) {
        return EditorGui.text("attr_group." + key(id)).getString();
    }

    static List<String> sorted(List<String> ids, Function<String, String> label) {
        return ids.stream().sorted(Comparator.comparingInt((String id) -> ORDER.indexOf(key(id)))
                .thenComparing(label, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static String key(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return "other";
        }
        if (location.getNamespace().equals(CelestialSkillTree.MODID)) {
            return "mod";
        }
        String path = location.getPath();
        if (matches(path, DEFENSE)) {
            return "defense";
        }
        if (matches(path, ATTACK)) {
            return "attack";
        }
        if (matches(path, WORK)) {
            return "work";
        }
        return matches(path, MOVEMENT) ? "movement" : "other";
    }

    private static boolean matches(String path, List<String> words) {
        return words.stream().anyMatch(path::contains);
    }
}
