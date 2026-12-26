package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    public static final TagKey<Item> BOWS = item("bows");
    public static final TagKey<Item> BONUS_HARVEST = item("bonus_harvest");
    public static final TagKey<DamageType> MAGIC = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "magic"));
    public static final TagKey<DamageType> COUNTS_AS_PROJECTILE = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "counts_as_projectile"));
    public static final TagKey<DamageType> SPELL_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "spell_damage"));

    public static final TagKey<DamageType> MACHINE_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "machine_damage"));
    public static final TagKey<Block> COUNTS_AS_SPAWNER = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "counts_as_spawner"));
    public static final TagKey<Block> QUICKENING_TARGETS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "quickening_targets"));

    public static final TagKey<EntityType<?>> NEVER_CONSTELLATED = entityType("never_constellated");
    public static final TagKey<EntityType<?>> ALWAYS_DROPS_FRAGMENT = entityType("always_drops_fragment");
    public static final TagKey<EntityType<?>> FIRST_KILL_FRAGMENT = entityType("first_kill_fragment");
    public static final TagKey<EntityType<?>> RITUAL_CONSTELLATED = entityType("ritual_constellated");
    public static final TagKey<EntityType<?>> INHERITS_TREE = entityType("inherits_tree");
    public static final TagKey<EntityType<?>> CANNOT_BE_SUMMONED = entityType("cannot_be_summoned");
    public static final TagKey<EntityType<?>> ARISE_CINEMATIC = entityType("arise_cinematic");
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    public static final TagKey<EntityType<?>> EXECUTE_IMMUNE = entityType("execute_immune");

    private ModTags() {
    }

    private static TagKey<EntityType<?>> entityType(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, name));
    }

    public static TagKey<EntityType<?>> entityTypeTag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(id));
    }

    public static TagKey<DamageType> damageTag(String id) {
        return TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(id));
    }

    public static TagKey<Biome> biomeTag(String id) {
        return TagKey.create(Registries.BIOME, ResourceLocation.parse(id));
    }

    private static TagKey<Item> item(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, name));
    }

    public static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(id));
    }
}
