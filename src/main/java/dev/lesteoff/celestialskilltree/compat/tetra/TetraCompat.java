package dev.lesteoff.celestialskilltree.compat.tetra;

import dev.lesteoff.celestialskilltree.effects.WeaponClasses;
import dev.lesteoff.celestialskilltree.effects.WeaponClasses.WeaponClass;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class TetraCompat {
    public static final String MOD_ID = "tetra";
    private static final List<String> HEAD_SLOTS = List.of("sword/blade", "single/head", "double/head_left", "double/head_right");
    private static final Map<String, WeaponClass> CLASS_BY_MODULE = Map.ofEntries(
            Map.entry("sword/basic_blade", WeaponClass.LIGHT),
            Map.entry("sword/short_blade", WeaponClass.LIGHT),
            Map.entry("sword/machete", WeaponClass.LIGHT),
            Map.entry("sword/throwing_knife", WeaponClass.LIGHT),
            Map.entry("sword/stonecutter", WeaponClass.LIGHT),
            Map.entry("sword/unbound_stonecutter", WeaponClass.LIGHT),
            Map.entry("sword/heavy_blade", WeaponClass.HEAVY),
            Map.entry("single/spearhead", WeaponClass.HEAVY),
            Map.entry("single/trident", WeaponClass.HEAVY),
            Map.entry("double/basic_axe_left", WeaponClass.HEAVY),
            Map.entry("double/basic_axe_right", WeaponClass.HEAVY),
            Map.entry("double/adze_left", WeaponClass.HEAVY),
            Map.entry("double/adze_right", WeaponClass.HEAVY),
            Map.entry("double/basic_hammer_left", WeaponClass.HEAVY),
            Map.entry("double/basic_hammer_right", WeaponClass.HEAVY));

    private TetraCompat() {
    }

    public static void register() {
        WeaponClasses.registerPriorityClassifier(TetraCompat::classOf);
    }

    private static Optional<WeaponClass> classOf(ItemStack stack) {
        CompoundTag modules = stack.getTag();
        if (modules == null) {
            return Optional.empty();
        }
        return HEAD_SLOTS.stream().map(slot -> CLASS_BY_MODULE.get(modules.getString(slot))).filter(Objects::nonNull).findFirst();
    }
}
