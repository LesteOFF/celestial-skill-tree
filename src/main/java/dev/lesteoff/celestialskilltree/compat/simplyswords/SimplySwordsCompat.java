package dev.lesteoff.celestialskilltree.compat.simplyswords;

import dev.lesteoff.celestialskilltree.effects.WeaponClasses;
import dev.lesteoff.celestialskilltree.effects.WeaponClasses.WeaponClass;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.Set;

public final class SimplySwordsCompat {
    public static final String MOD_ID = "simplyswords";
    private static final Set<String> HEAVY_TYPES = Set.of("claymore", "glaive", "greataxe", "greathammer", "halberd", "scythe");
    private static final Set<String> LIGHT_TYPES = Set.of("chakram", "cutlass", "katana", "longsword", "rapier", "sai", "spear",
            "twinblade", "warglaive");

    private SimplySwordsCompat() {
    }

    public static void register() {
        WeaponClasses.registerPriorityClassifier(stack -> classOf(BuiltInRegistries.ITEM.getKey(stack.getItem())));
    }

    static Optional<WeaponClass> classOf(ResourceLocation item) {
        if (!item.getNamespace().equals(MOD_ID)) {
            return Optional.empty();
        }
        String type = item.getPath().substring(item.getPath().lastIndexOf('_') + 1);
        if (HEAVY_TYPES.contains(type)) {
            return Optional.of(WeaponClass.HEAVY);
        }
        return LIGHT_TYPES.contains(type) ? Optional.of(WeaponClass.LIGHT) : Optional.empty();
    }
}
