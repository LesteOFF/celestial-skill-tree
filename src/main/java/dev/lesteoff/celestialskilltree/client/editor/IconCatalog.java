package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

final class IconCatalog {
    enum Family {
        HEALING("potion", "antidote", "healing", "heart", "health", "lifesteal", "crystal", "hourglass", "soul", "leaf", "root"),
        MAGIC("magic", "mana", "wand", "staff", "book", "insight", "rune", "ring", "charm", "echo", "ghost", "ward", "caster"),
        COMBAT("melee", "sword", "weapon", "damage", "critical", "fist", "sweep", "lunge", "parry", "first_blow", "scythe", "grip",
                "attack", "knockback", "cornered", "last_stand", "risk", "thousand", "charge", "reach_entity"),
        RANGED("bow", "crossbow", "arrow", "projectile", "range", "shot", "point_blank"),
        DEFENSE("armor", "shield", "defense", "plate", "pillar", "fire_guard", "fall_guard", "dodge", "reflex", "starlit", "bash"),
        MOVEMENT("boot", "jump", "mobility", "swim", "diver", "depth", "footprint", "feather", "stairs", "exploration",
                "mountain", "wave", "mining", "tools", "cracked", "reach_block", "extinguish", "fire", "burning", "bomb"),
        SKY("star", "halo", "lodestar", "sun", "eclipse", "zenith", "aureal", "portal", "black_hole", "crowned"),
        SCHOOLS,
        KEYSTONES,
        CLASSES,
        COLONIST,
        OTHER;

        private final List<String> words;

        Family(String... words) {
            this.words = List.of(words);
        }

        Component label() {
            return EditorGui.text("icon_family." + name().toLowerCase(Locale.ROOT));
        }
    }

    enum Tab { SKILL, ITEMS, CLASS }

    record Entry(String id, String label, Family family, String haystack) {
    }

    private static final List<String> PREFIXES = List.of("colonist_", "keystone_", "school_", "hub_");
    private static List<Entry> skillIcons;
    private static List<Entry> items;

    private IconCatalog() {
    }

    static List<Entry> entries(Tab tab, EditorDocument document, Optional<String> classId) {
        return switch (tab) {
            case SKILL -> skillIcons();
            case ITEMS -> items();
            case CLASS -> usedInClass(document, classId);
        };
    }

    static Optional<Entry> find(String id) {
        return skillIcons().stream().filter(entry -> entry.id().equals(id)).findFirst()
                .or(() -> items().stream().filter(entry -> entry.id().equals(id)).findFirst());
    }

    static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    static void forget() {
        skillIcons = null;
        items = null;
    }

    private static List<Entry> skillIcons() {
        if (skillIcons == null) {
            skillIcons = Choices.of(iconField(), null).stream().filter(id -> id.endsWith(".png")).map(IconCatalog::skillIcon)
                    .sorted(Comparator.comparing(Entry::family).thenComparing(Entry::label, String.CASE_INSENSITIVE_ORDER)).toList();
        }
        return skillIcons;
    }

    private static List<Entry> items() {
        if (items == null) {
            items = Choices.of(iconField(), null).stream().filter(id -> !id.endsWith(".png")).map(IconCatalog::item)
                    .sorted(Comparator.comparing(Entry::label, String.CASE_INSENSITIVE_ORDER)).toList();
        }
        return items;
    }

    private static List<Entry> usedInClass(EditorDocument document, Optional<String> classId) {
        if (document == null) {
            return List.of();
        }
        List<String> used = HandTreeOperations.tree(document).map(tree -> tree.nodes().stream()
                .filter(node -> node.classId().equals(classId))
                .map(HandTree.HandNode::icon)
                .filter(icon -> icon != null && !icon.isEmpty())
                .distinct().toList()).orElse(List.of());
        return used.stream().map(id -> find(id).orElseGet(() -> item(id))).toList();
    }

    private static EffectSchema.Field iconField() {
        return new EffectSchema.Field("icon", EffectSchema.Kind.ICON, 0, 0, false, List.of(), false);
    }

    private static Entry skillIcon(String id) {
        String name = stem(id);
        List<String> words = words(name);
        String label = capitalize(words.stream().map(word -> Component.translatableWithFallback(
                "gui.celestialskilltree.editor.icon_word." + word, word).getString()).collect(Collectors.joining(" ")));
        Family family = familyOf(name);
        String english = String.join(" ", words);
        return new Entry(id, label, family, fold(label + " " + english + " " + name + " " + family.label().getString()));
    }

    private static Entry item(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        String label = location == null || !BuiltInRegistries.ITEM.containsKey(location) ? id
                : BuiltInRegistries.ITEM.get(location).getDescription().getString();
        return new Entry(id, label, Family.OTHER, fold(label + " " + id));
    }

    private static String stem(String id) {
        String path = id.substring(id.lastIndexOf('/') + 1);
        return path.endsWith(".png") ? path.substring(0, path.length() - 4) : path;
    }

    private static List<String> words(String name) {
        String bare = PREFIXES.stream().filter(name::startsWith).findFirst().map(prefix -> name.substring(prefix.length())).orElse(name);
        return Arrays.asList(bare.split("_"));
    }

    private static Family familyOf(String name) {
        if (name.startsWith("hub_")) {
            return Family.CLASSES;
        }
        if (name.startsWith("keystone_")) {
            return Family.KEYSTONES;
        }
        if (name.startsWith("school_")) {
            return Family.SCHOOLS;
        }
        if (name.startsWith("colonist_")) {
            return Family.COLONIST;
        }
        return Arrays.stream(Family.values()).filter(family -> family.words.stream().anyMatch(name::contains)).findFirst().orElse(Family.OTHER);
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
