package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@PrefixGameTestTemplate(false)
public final class LangGameTests {
    private static final String EN_US_PATH = "/assets/celestialskilltree/lang/en_us.json";
    private static final String PT_BR_PATH = "/assets/celestialskilltree/lang/pt_br.json";
    private static final Pattern CLASS_WORD = Pattern.compile("(?i)(?<![a-z])class(es)?(?![a-z])");
    private static final List<String> CLASS_SYSTEM_KEYS = List.of("gui.celestialskilltree.class", "gui.celestialskilltree.ascension",
            "class.celestialskilltree.", "ascension.celestialskilltree.");

    private LangGameTests() {
    }

    private static boolean isAboutClassTrees(String key) {
        return CLASS_SYSTEM_KEYS.stream().anyMatch(key::startsWith);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noClassInPlayerTexts(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject entries = load(EN_US_PATH);
            List<String> offending = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                if (isAboutClassTrees(entry.getKey())) {
                    continue;
                }
                String value = entry.getValue().getAsString();
                if (CLASS_WORD.matcher(value).find()) {
                    offending.add(entry.getKey() + "=" + value);
                }
            }
            scenario.check(offending.isEmpty(),
                    "found " + offending.size() + " player texts still saying class/classes: " + offending);
        });
    }

    private static JsonObject load(String path) {
        try (InputStream stream = LangGameTests.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IllegalStateException("missing lang resource " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException failure) {
            throw new IllegalStateException("failed reading " + path, failure);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void portugueseTextsSaySector(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            List<String> offending = load(PT_BR_PATH).entrySet().stream()
                    .filter(entry -> !isAboutClassTrees(entry.getKey())).map(entry -> entry.getKey() + "=" + entry.getValue().getAsString())
                    .filter(text -> text.substring(text.indexOf('=')).toLowerCase(Locale.ROOT).contains("classe")).toList();
            scenario.check(offending.isEmpty(), "Portuguese texts still saying classe: " + offending);
        });
    }
}
