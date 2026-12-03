package dev.lesteoff.celestialskilltree.classes;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SummonerTreeDataTest {
    private static final Set<String> SUMMON_ATTRIBUTES = Set.of("celestialskilltree:summon_cap", "celestialskilltree:extraction_chance",
            "celestialskilltree:extraction_attempts", "celestialskilltree:soul_recovery", "celestialskilltree:monarch_domain",
            "celestialskilltree:soul_xp_gain");

    @Test
    void generalTreeHasNoSummonEffects() throws IOException {
        for (String folder : List.of("skill_classes", "skill_themes", "skill_keystones")) {
            try (Stream<Path> files = Files.walk(ClassCatalogsTest.DATA.resolve(folder))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    SUMMON_ATTRIBUTES.forEach(attribute -> assertTrue(!text.contains(attribute), file + " uses " + attribute));
                    assertTrue(!text.contains("celestialskilltree:summoner"), file + " belongs to the summoner");
                }
            }
        }
    }

    @Test
    void theSummonerClassKeepsEveryThemeAndKeystone() throws IOException {
        try (Stream<Path> themes = Files.list(ClassCatalogsTest.DATA.resolve("class_catalog/summoner/themes"));
             Stream<Path> keystones = Files.list(ClassCatalogsTest.DATA.resolve("class_catalog/summoner/keystones"))) {
            assertTrue(themes.count() == 14 && keystones.count() == 5);
        }
    }
}
