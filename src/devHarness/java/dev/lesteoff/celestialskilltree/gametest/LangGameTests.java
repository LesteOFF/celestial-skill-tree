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
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@PrefixGameTestTemplate(false)
public final class LangGameTests {
    private static final String EN_US_PATH = "/assets/celestialskilltree/lang/en_us.json";
    private static final Pattern CLASS_WORD = Pattern.compile("(?i)(?<![a-z])class(es)?(?![a-z])");
    private static final Set<String> ALLOWED_KEYS = Set.of();

    private LangGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noClassInPlayerTexts(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject entries = loadEnUs();
            List<String> offending = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                if (ALLOWED_KEYS.contains(entry.getKey())) {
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

    private static JsonObject loadEnUs() {
        try (InputStream stream = LangGameTests.class.getResourceAsStream(EN_US_PATH)) {
            if (stream == null) {
                throw new IllegalStateException("missing lang resource " + EN_US_PATH);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException failure) {
            throw new IllegalStateException("failed reading " + EN_US_PATH, failure);
        }
    }
}
