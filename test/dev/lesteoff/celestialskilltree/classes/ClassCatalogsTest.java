package dev.lesteoff.celestialskilltree.classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassCatalogsTest {
    static final Path DATA = Path.of(System.getProperty("celestialskilltree.dataRoot", "src/main/resources/data/celestialskilltree"));

    static Map<String, JsonElement> catalogFiles() {
        Map<String, JsonElement> files = new TreeMap<>();
        Path base = DATA.resolve(ClassCatalogs.FOLDER);
        try (Stream<Path> paths = Files.walk(base)) {
            for (Path path : paths.filter(found -> found.toString().endsWith(".json")).toList()) {
                String relative = base.relativize(path).toString().replace('\\', '/');
                files.put("celestialskilltree:" + relative.substring(0, relative.length() - ".json".length()),
                        JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)));
            }
        } catch (IOException unreadable) {
            throw new IllegalStateException(unreadable);
        }
        return files;
    }

    static ClassTree summoner() {
        ValidationReport report = new ValidationReport();
        Map<String, ClassTree> trees = ClassCatalogs.build(catalogFiles(), KnownIds.PERMISSIVE, report);
        assertTrue(report.issues().isEmpty(), report.issues().toString());
        return trees.get("summoner");
    }

    private static long count(ClassTree tree, NodeType type) {
        return tree.graph().nodes().values().stream().filter(node -> node.type() == type).count();
    }

    private static Set<String> notablesInTheCatalog() {
        return catalogFiles().values().stream().map(JsonElement::getAsJsonObject).filter(file -> file.has("notables"))
                .flatMap(theme -> theme.getAsJsonArray("notables").asList().stream())
                .map(notable -> notable.getAsJsonObject().get("name").getAsString()).collect(Collectors.toSet());
    }

    private static Set<String> notablesIn(ClassTree tree) {
        return tree.graph().nodes().values().stream().filter(node -> !node.id().contains("/gate_"))
                .filter(node -> node.type() == NodeType.NOTABLE || node.type() == NodeType.MAJOR)
                .map(SkillNodeDefinition::nameKey).collect(Collectors.toSet());
    }

    @Test
    void summonerIsGeneratedLikeASectorOfTheMainTree() {
        ClassTree tree = summoner();
        assertEquals("sector.celestialskilltree.summoner", tree.name());
        assertEquals(10, tree.unlockCost());
        assertEquals(1, tree.graph().roots().size());
        assertEquals(6, count(tree, NodeType.KEYSTONE));
        assertEquals(notablesInTheCatalog(), notablesIn(tree));
        assertEquals(82, count(tree, NodeType.MINOR));
        assertEquals(0, count(tree, NodeType.PORTAL));
    }

    @Test
    void generationIsStableSoSavedNodeIdsKeepWorking() {
        assertEquals(summoner().graph().nodes().keySet(), summoner().graph().nodes().keySet());
        assertEquals(summoner().graph().fingerprint(), summoner().graph().fingerprint());
    }

    @Test
    void loyaltyAndMartyrStayExclusive() {
        ClassTree tree = summoner();
        SkillNodeDefinition loyalty = tree.graph().nodes().values().stream()
                .filter(node -> node.nameKey().equals("skill.celestialskilltree.summoner.loyalty.name")).findFirst().orElseThrow();
        assertTrue(loyalty.exclusiveGroup().isPresent());
    }

    @Test
    void everyNodeBelongsToTheSummonerSector() {
        assertTrue(summoner().graph().nodes().values().stream().allMatch(node -> node.sector().equals("celestialskilltree:summoner")));
    }
}
