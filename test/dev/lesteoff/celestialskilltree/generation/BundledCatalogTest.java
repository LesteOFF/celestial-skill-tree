package dev.lesteoff.celestialskilltree.generation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.ExclusiveGroup;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ModRequirement;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledCatalogTest {
    private static final String NS = "celestialskilltree";
    private static final String TREE = NS + ":main";
    private static final Path DATA = Path.of(System.getProperty("celestialskilltree.dataRoot", "src/main/resources/data/celestialskilltree"));
    private static final Path LANG = Path.of("src/main/resources/assets/celestialskilltree/lang");
    private static final int SEEDS = 25;
    private static final int PAIRED_KEYSTONES = 2;
    private static final int SINGLE_KEYSTONES = 3;
    private static final int FARMER_SINGLE_KEYSTONES = 7;
    private static final List<String> NEWER_NOTABLE_FIELDS = List.of("max_rank", "requires_mod", "neighbour_multiplier");
    private static final List<String> BASE_CLASSES = List.of("arcanist", "artificer", "berserker", "colonist", "duelist", "guardian", "marksman");
    private static final Set<String> OWN_ATTRIBUTES = Set.of("crit_chance", "crit_damage", "dodge_chance",
            "light_weapon_damage", "heavy_weapon_damage", "projectile_damage", "long_range_damage", "crossbow_damage",
            "charged_shot_damage", "mining_speed", "tool_preservation", "potion_duration", "magic_resistance",
            "healing_received", "lifesteal", "damage_reduction", "low_health_damage", "spell_echo_chance", "borrowed_keystones", "harvest_bonus",
            "summon_cap", "extraction_chance", "extraction_attempts", "soul_recovery", "monarch_domain", "martyr", "soul_xp_gain",
            "cooking_quality", "offspring_bonus", "seasoning_slots", "seasoning_duration");
    private static final KnownIds WITHOUT_MODS = new KnownIds() {
        @Override
        public boolean isAttribute(String id) {
            return id.startsWith("minecraft:generic.") || id.startsWith("minecraft:player.")
                    || (id.startsWith(NS + ":") && OWN_ATTRIBUTES.contains(Ids.path(id)));
        }

        @Override
        public boolean isMobEffect(String id) {
            return id.startsWith("minecraft:") || id.equals(NS + ":rooted");
        }
    };

    private static Map<String, JsonElement> files(String directory) {
        Map<String, JsonElement> files = new TreeMap<>();
        Path base = DATA.resolve(directory);
        try (Stream<Path> paths = Files.walk(base)) {
            for (Path path : paths.filter(found -> found.toString().endsWith(".json")).toList()) {
                String relative = base.relativize(path).toString().replace('\\', '/');
                files.put(NS + ":" + relative.substring(0, relative.length() - ".json".length()), read(path));
            }
        } catch (IOException unreadable) {
            throw new IllegalStateException(unreadable);
        }
        return files;
    }

    private static JsonElement read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
    }

    static Catalog catalogWith(Predicate<String> isModLoaded) {
        return catalog(KnownIds.PERMISSIVE, isModLoaded);
    }

    private static Catalog catalog(KnownIds known, Predicate<String> isModLoaded) {
        return catalog(known, isModLoaded, files("skill_themes"));
    }

    private static Catalog catalog(KnownIds known, Predicate<String> isModLoaded, Map<String, JsonElement> themes) {
        return catalog(known, isModLoaded, themes, files("skill_keystones"));
    }

    private static Catalog catalog(KnownIds known, Predicate<String> isModLoaded, Map<String, JsonElement> themes,
                                   Map<String, JsonElement> keystones) {
        CatalogSources sources = new CatalogSources(files("skill_classes"), themes, keystones, Optional.empty());
        CatalogParser.Outcome outcome = new CatalogParser(known).parse(sources.availableWith(isModLoaded));
        assertTrue(outcome.report().issues().isEmpty(), () -> outcome.report().issues().toString());
        return outcome.catalog().orElseThrow();
    }

    private static SkillGraphSnapshot tree(Catalog catalog, long seed) {
        TreeGenerator.Result result = TreeGenerator.generate(TREE, catalog, seed, TreeDraw.EMPTY);
        assertTrue(result.report().issues().isEmpty(), () -> "seed " + seed + ": " + result.report().issues());
        return result.graph().orElseThrow();
    }

    private static boolean isGeneratedGate(SkillNodeDefinition node) {
        return node.id().contains("/gate_");
    }

    private static long catalogNotables(Catalog catalog, String classId) {
        return catalog.themes().values().stream().filter(theme -> theme.classId().equals(classId))
                .mapToLong(theme -> theme.notables().size()).sum();
    }

    private static long placedNotables(SkillGraphSnapshot graph, String classId) {
        return graph.nodes().values().stream().filter(node -> node.sector().equals(classId) && !isGeneratedGate(node))
                .filter(node -> node.type() == NodeType.NOTABLE || node.type() == NodeType.MAJOR).count();
    }

    private static long skills(SkillGraphSnapshot graph, String classId) {
        return graph.nodes().values().stream().filter(node -> node.sector().equals(classId) && node.type() != NodeType.PORTAL).count();
    }

    private static long count(SkillGraphSnapshot graph, String classId, NodeType type) {
        return graph.nodes().values().stream().filter(node -> node.sector().equals(classId) && node.type() == type).count();
    }

    @Test
    void withoutOtherModsEveryWorldGetsTheBaseClassesComplete() {
        Catalog catalog = catalog(WITHOUT_MODS, mod -> false);
        assertEquals(BASE_CLASSES.stream().map(id -> NS + ":" + id).toList(), List.copyOf(catalog.classes().keySet()));
        for (long seed = 0; seed < SEEDS; seed++) {
            SkillGraphSnapshot graph = tree(catalog, seed);
            assertEquals(BASE_CLASSES.size(), graph.roots().size());
            for (String classId : catalog.classes().keySet()) {
                assertEquals(catalogNotables(catalog, classId), placedNotables(graph, classId), classId);
                int singles = classId.equals(NS + ":colonist") ? FARMER_SINGLE_KEYSTONES : SINGLE_KEYSTONES;
                assertEquals(singles + PAIRED_KEYSTONES, count(graph, classId, NodeType.KEYSTONE), classId);
                assertTrue(skills(graph, classId) <= TreeRules.MAX_NODES_PER_CLASS, classId);
            }
        }
    }

    @Test
    void withEveryIntegratedModTheMageJoinsAndTreesStayValid() {
        Catalog catalog = catalog(KnownIds.PERMISSIVE, mod -> true);
        assertTrue(catalog.classes().containsKey(NS + ":mage"));
        for (long seed = 0; seed < SEEDS; seed++) {
            SkillGraphSnapshot graph = tree(catalog, seed);
            assertEquals(BASE_CLASSES.size() + 1, graph.roots().size());
            List<SkillNodeDefinition> hidden = graph.nodes().values().stream()
                    .filter(node -> node.traits().hiddenUntil().isPresent()).toList();
            double treeBottom = graph.nodes().values().stream().filter(node -> !hidden.contains(node))
                    .mapToDouble(node -> node.position().y()).max().orElseThrow();
            assertFalse(hidden.isEmpty());
            hidden.forEach(node -> assertTrue(node.position().y() >= treeBottom + HiddenSection.DISTANCE_BELOW_TREE, node.id()));
            for (String classId : catalog.classes().keySet()) {
                assertEquals(catalogNotables(catalog, classId), placedNotables(graph, classId), classId);
                assertTrue(skills(graph, classId) <= TreeRules.MAX_NODES_PER_CLASS, classId);
            }
            assertEquals(8, graph.nodes().values().stream().filter(node -> node.type() == NodeType.PORTAL).count());
        }
    }

    @Test
    void ironsSpellbooksWithArsNouveauFitsEveryMageNotable() {
        Set<String> loaded = Set.of("irons_spellbooks", "ars_nouveau");
        Catalog catalog = catalog(KnownIds.PERMISSIVE, loaded::contains);
        for (long seed = 0; seed < SEEDS; seed++) {
            assertEquals(catalogNotables(catalog, NS + ":mage"), placedNotables(tree(catalog, seed), NS + ":mage"));
        }
    }

    @Test
    void eachMagicModAloneBringsAMageWithItsOwnKeystones() {
        for (String magic : List.of("irons_spellbooks", "ars_nouveau", "malum")) {
            Catalog catalog = catalog(KnownIds.PERMISSIVE, magic::equals);
            boolean mageJoins = ClassPool.select(catalog).stream().anyMatch(pool -> pool.definition().id().equals(NS + ":mage"));
            assertTrue(mageJoins, magic);
            assertTrue(catalog.keystonesOf(NS + ":mage").size() >= 2, magic);
        }
    }

    @Test
    void anArmorNotableOnlyJoinsWithItsArmorMod() {
        assertFalse(notableIds(catalog(WITHOUT_MODS, mod -> false)).contains("abyssal_diver"));
        assertFalse(notableIds(catalog(KnownIds.PERMISSIVE, mod -> !mod.equals("aquamirae"))).contains("abyssal_diver"));
        assertTrue(notableIds(catalog(KnownIds.PERMISSIVE, mod -> true)).containsAll(
                List.of("abyssal_diver", "terrible_wrath", "aredrite_bulwark", "infinite_weave")));
    }

    @Test
    void colonistBaseNotablesGiveWayToTheNotablesOfTheirMods() {
        List<String> plain = colonistNotables(catalog(WITHOUT_MODS, mod -> false));
        assertTrue(plain.containsAll(List.of("patient_wait", "steady_hand", "full_belly", "tide_reader")));
        assertFalse(plain.contains("steady_line"));
        List<String> fishing = colonistNotables(catalog(KnownIds.PERMISSIVE, Set.of("starcatcher", "stardew_fishing")::contains));
        assertFalse(fishing.contains("patient_wait"));
        assertTrue(fishing.containsAll(List.of("steady_line", "patient_angler", "minigame_master")));
        List<String> everything = colonistNotables(catalog(KnownIds.PERMISSIVE, mod -> true));
        assertFalse(everything.contains("steady_hand"));
        assertFalse(everything.contains("pot_master"));
        assertTrue(everything.containsAll(List.of("lucky_cook", "varied_palate", "aquaculturist", "essence_harvest")));
        List<String> cooking = colonistNotables(catalog(KnownIds.PERMISSIVE, "farmersdelight"::equals));
        assertTrue(cooking.containsAll(List.of("pot_master", "nourishing")));
        assertFalse(cooking.contains("steady_hand"));
    }

    @Test
    void withQualityFoodTheGrandChefGivesLuckInsteadOfCookingQuality() {
        List<String> plain = catalog(WITHOUT_MODS, mod -> false).keystonesOf(NS + ":colonist").stream().map(KeystoneDefinition::id).toList();
        assertTrue(plain.stream().anyMatch(id -> id.endsWith("grand_chef")), plain::toString);
        assertFalse(plain.stream().anyMatch(id -> id.endsWith("lucky_chef")), plain::toString);
        List<String> quality = catalog(KnownIds.PERMISSIVE, "quality_food"::equals).keystonesOf(NS + ":colonist").stream()
                .map(KeystoneDefinition::id).toList();
        assertTrue(quality.stream().anyMatch(id -> id.endsWith("lucky_chef")), quality::toString);
        assertFalse(quality.stream().anyMatch(id -> id.endsWith("grand_chef")), quality::toString);
    }

    @Test
    void theArtificerNoLongerCarriesTheFishingAndEssenceThemes() {
        Catalog catalog = catalog(KnownIds.PERMISSIVE, mod -> true);
        assertFalse(catalog.themes().containsKey(NS + ":artificer/angler"));
        assertFalse(catalog.themes().containsKey(NS + ":artificer/essence_tender"));
        assertTrue(catalog.themesOf(NS + ":colonist").size() >= 12);
    }

    private static List<String> colonistNotables(Catalog catalog) {
        return catalog.themesOf(NS + ":colonist").stream().flatMap(theme -> theme.notables().stream()).map(NotableDefinition::id).toList();
    }

    private static List<String> notableIds(Catalog catalog) {
        return catalog.themes().values().stream().flatMap(theme -> theme.notables().stream()).map(NotableDefinition::id).toList();
    }

    @Test
    void reopeningAWorldKeepsItsTree() {
        reopeningKeepsTheTreeOf(catalog(WITHOUT_MODS, mod -> false));
        reopeningKeepsTheTreeOf(catalog(KnownIds.PERMISSIVE, mod -> true));
    }

    @Test
    void addingSkillsKeepsEverySkillOfAnExistingWorld() {
        Map<String, JsonElement> olderThemes = new TreeMap<>();
        files("skill_themes").forEach((id, theme) -> olderThemes.put(id, id.startsWith(NS + ":colonist/") ? theme
                : withoutNewNotables(theme.getAsJsonObject())));
        Map<String, JsonElement> olderKeystones = new TreeMap<>(files("skill_keystones"));
        olderKeystones.values().removeIf(keystone -> keystone.getAsJsonObject().has("exclusive_with"));
        Catalog before = catalog(KnownIds.PERMISSIVE, mod -> true, olderThemes, olderKeystones);
        Catalog after = catalog(KnownIds.PERMISSIVE, mod -> true);
        for (long seed = 0; seed < SEEDS; seed++) {
            TreeGenerator.Result created = TreeGenerator.generate(TREE, before, seed, TreeDraw.EMPTY);
            TreeDraw saved = DrawJson.read(DrawJson.write(created.draw())).draw();
            Set<String> reopened = TreeGenerator.generate(TREE, after, seed, saved).graph().orElseThrow().ids();
            long seedNumber = seed;
            created.graph().orElseThrow().nodes().values().stream().filter(node -> node.type() != NodeType.MINOR)
                    .forEach(node -> assertTrue(reopened.contains(node.id()), "seed " + seedNumber + " lost " + node.id()));
        }
    }

    private static JsonObject withoutNewNotables(JsonObject theme) {
        JsonObject copy = theme.deepCopy();
        if (copy.has("notables")) {
            copy.getAsJsonArray("notables").asList().removeIf(notable -> NEWER_NOTABLE_FIELDS.stream()
                    .anyMatch(notable.getAsJsonObject()::has));
        }
        return copy;
    }

    private static void reopeningKeepsTheTreeOf(Catalog catalog) {
        for (long seed = 0; seed < SEEDS; seed++) {
            TreeGenerator.Result created = TreeGenerator.generate(TREE, catalog, seed, TreeDraw.EMPTY);
            TreeDraw saved = DrawJson.read(DrawJson.write(created.draw())).draw();
            TreeGenerator.Result reopened = TreeGenerator.generate(TREE, catalog, seed, saved);
            assertEquals(created.draw(), saved, "seed " + seed + ": the draw changes when it is saved");
            assertEquals(created.graph().orElseThrow().ids(), reopened.graph().orElseThrow().ids(), "seed " + seed + ": skills change");
            assertEquals(created.graph().orElseThrow().fingerprint(), reopened.graph().orElseThrow().fingerprint(), "seed " + seed);
        }
    }

    @Test
    void everyClassOffersOneExclusiveKeystonePairAndOneBlackHole() {
        Catalog catalog = catalog(KnownIds.PERMISSIVE, mod -> true);
        for (long seed = 0; seed < SEEDS; seed++) {
            SkillGraphSnapshot graph = tree(catalog, seed);
            for (String classId : Stream.concat(BASE_CLASSES.stream(), Stream.of("mage")).map(name -> NS + ":" + name).toList()) {
                List<ExclusiveGroup> pairs = graph.exclusiveGroups().values().stream()
                        .filter(group -> graph.nodes().get(group.members().get(0)).sector().equals(classId)).toList();
                assertEquals(1, pairs.size(), "seed " + seed + ": exclusive pairs of " + classId);
                assertTrue(pairs.get(0).members().stream().allMatch(member -> graph.nodes().get(member).type() == NodeType.KEYSTONE));
                long blackHoles = graph.nodes().values().stream()
                        .filter(node -> node.sector().equals(classId) && node.traits().amplifiesNeighbours() && !isGeneratedGate(node)).count();
                assertEquals(1, blackHoles, "seed " + seed + ": black holes of " + classId);
            }
        }
    }

    @Test
    void aSavedBlackHoleOutsideAGateMovesBackWhenTheWorldReopens() {
        Catalog catalog = catalog(WITHOUT_MODS, mod -> false);
        TreeGenerator.Result created = TreeGenerator.generate(TREE, catalog, 0, TreeDraw.EMPTY);
        TreeDraw misplaced = new TreeDraw(created.draw().classes().stream().map(BundledCatalogTest::blackHoleOnAnArc).toList());
        assertFalse(misplaced.equals(created.draw()), "a black hole was moved onto an arc");
        TreeGenerator.Result reopened = TreeGenerator.generate(TREE, catalog, 0, misplaced);
        assertTrue(reopened.graph().isPresent(), () -> reopened.report().issues().toString());
        assertEquals(created.graph().orElseThrow().ids(), reopened.graph().orElseThrow().ids());
    }

    private static TreeDraw.ClassDraw blackHoleOnAnArc(TreeDraw.ClassDraw drawn) {
        Map<String, TreeDraw.Placement> placements = new TreeMap<>(drawn.placements());
        Optional<String> gate = placements.entrySet().stream()
                .filter(entry -> entry.getValue().role() == TreeDraw.Role.GATE && !entry.getValue().isGenerated()).map(Map.Entry::getKey).findFirst();
        Optional<String> arc = placements.entrySet().stream()
                .filter(entry -> entry.getKey().contains("/arc_") && entry.getValue().role() == TreeDraw.Role.NOTABLE).map(Map.Entry::getKey).findFirst();
        if (gate.isEmpty() || arc.isEmpty()) {
            return drawn;
        }
        TreeDraw.Placement blackHole = placements.get(gate.get());
        placements.put(gate.get(), placements.get(arc.get()));
        placements.put(arc.get(), blackHole);
        return new TreeDraw.ClassDraw(drawn.classId(), placements, drawn.keystones());
    }

    @Test
    void everyIdFromAnotherModWaitsForThatMod() {
        Set<String> uncovered = new TreeSet<>();
        for (String directory : List.of("skill_classes", "skill_themes", "skill_keystones")) {
            files(directory).forEach((id, file) -> collectUncovered(directory + "/" + id, file, Set.of(), uncovered));
        }
        assertTrue(uncovered.isEmpty(), () -> "ids whose mod is not in requires_mod: " + uncovered);
    }

    private static void collectUncovered(String source, JsonElement element, Set<String> required, Set<String> uncovered) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(child -> collectUncovered(source, child, required, uncovered));
        }
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject object = element.getAsJsonObject();
        Set<String> inScope = new HashSet<>(required);
        if (object.has(ModRequirement.FIELD)) {
            JsonElement mods = object.get(ModRequirement.FIELD);
            (mods.isJsonArray() ? mods.getAsJsonArray().asList() : List.of(mods)).forEach(mod -> inScope.add(mod.getAsString()));
        }
        for (String key : List.of("attribute", "effect", "entity")) {
            JsonElement value = object.get(key);
            if (value != null && value.isJsonPrimitive() && Ids.isValid(value.getAsString())) {
                String namespace = Ids.namespace(value.getAsString());
                if (!Set.of("minecraft", "neoforge", NS).contains(namespace) && !inScope.contains(namespace)) {
                    uncovered.add(source + " -> " + value.getAsString());
                }
            }
        }
        object.entrySet().forEach(entry -> collectUncovered(source, entry.getValue(), inScope, uncovered));
    }

    @Test
    void everyNameAndTextIsTranslatedInBothLanguages() throws IOException {
        SkillGraphSnapshot graph = tree(catalog(KnownIds.PERMISSIVE, mod -> true), 3);
        for (String language : List.of("en_us", "pt_br")) {
            JsonObject translations = read(LANG.resolve(language + ".json")).getAsJsonObject();
            for (SkillNodeDefinition node : graph.nodes().values()) {
                assertTrue(translations.has(node.nameKey()), () -> language + " lacks " + node.nameKey());
                assertTrue(node.descriptionKey().isEmpty() || translations.has(node.descriptionKey()),
                        () -> language + " lacks " + node.descriptionKey());
            }
            graph.sectors().forEach(sector -> assertTrue(translations.has(sector.nameKey()), sector.nameKey()));
        }
    }
}
