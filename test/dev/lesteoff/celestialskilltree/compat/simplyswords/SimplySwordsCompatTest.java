package dev.lesteoff.celestialskilltree.compat.simplyswords;

import dev.lesteoff.celestialskilltree.effects.WeaponClasses.WeaponClass;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimplySwordsCompatTest {
    private static final Path HEAVY_TAG = Path.of("src/main/resources/data/celestialskilltree/tags/items/heavy_weapons.json");

    private static Optional<WeaponClass> classOf(String id) {
        return SimplySwordsCompat.classOf(new ResourceLocation(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"iron_claymore", "gold_glaive", "iron_greataxe", "diamond_greathammer", "netherite_halberd", "runic_scythe",
            "gobber_compat/gobber/gobber_greataxe", "mythicmetals_compat/star_platinum/star_platinum_greathammer"})
    void bigWeaponsAreHeavy(String path) {
        assertEquals(Optional.of(WeaponClass.HEAVY), classOf("simplyswords:" + path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"iron_chakram", "gold_cutlass", "iron_katana", "diamond_longsword", "iron_rapier", "runic_sai", "iron_spear",
            "netherite_twinblade", "mythicmetals_compat/adamantite/adamantite_warglaive"})
    void otherWeaponsAreLight(String path) {
        assertEquals(Optional.of(WeaponClass.LIGHT), classOf("simplyswords:" + path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"iron", "gold", "diamond", "netherite", "runic", "gobber_compat/gobber/gobber",
            "gobber_compat/gobber_nether/gobber_nether", "gobber_compat/gobber_end/gobber_end"})
    void bigWeaponsStayHeavyWhenAnotherModTagsThemAsSwords(String material) throws IOException {
        String heavyTag = Files.readString(HEAVY_TAG);
        for (String type : List.of("claymore", "glaive", "greataxe", "greathammer", "halberd", "scythe")) {
            String id = "simplyswords:" + material + "_" + type;
            assertTrue(heavyTag.contains('"' + id + '"'), id + " is missing from the heavy weapon tag");
        }
    }

    @Test
    void otherItemsHaveNoClass() {
        assertEquals(Optional.empty(), classOf("simplyswords:runefused_gem"));
        assertEquals(Optional.empty(), classOf("othermod:iron_greataxe"));
    }
}
