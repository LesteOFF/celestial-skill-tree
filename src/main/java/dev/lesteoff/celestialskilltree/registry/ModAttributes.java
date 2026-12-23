package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.core.registries.Registries;
import dev.lesteoff.celestialskilltree.graph.Ids;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, CelestialSkillTree.MODID);
    public static final Map<String, RegistryObject<Attribute>> ALL = new LinkedHashMap<>();
    private static final Set<String> BACKPORTED = new HashSet<>();
    private static final List<RegistryObject<Attribute>> FOR_ALL_LIVING = new ArrayList<>();

    public static final RegistryObject<Attribute> CRIT_CHANCE = reg("crit_chance", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> CRIT_DAMAGE = reg("crit_damage", 0.5, 0.0, 5.0);
    public static final RegistryObject<Attribute> DODGE_CHANCE = reg("dodge_chance", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> LIGHT_WEAPON_DAMAGE = reg("light_weapon_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> HEAVY_WEAPON_DAMAGE = reg("heavy_weapon_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> PROJECTILE_DAMAGE = reg("projectile_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> LONG_RANGE_DAMAGE = reg("long_range_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> CROSSBOW_DAMAGE = reg("crossbow_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> CHARGED_SHOT_DAMAGE = reg("charged_shot_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> MINING_SPEED = reg("mining_speed", 0.0, -0.9, 10.0);
    public static final RegistryObject<Attribute> TOOL_PRESERVATION = reg("tool_preservation", 0.0, -1.0, 0.9);
    public static final RegistryObject<Attribute> POTION_DURATION = reg("potion_duration", 0.0, -0.9, 5.0);
    public static final RegistryObject<Attribute> MAGIC_RESISTANCE = reg("magic_resistance", 0.0, -1.0, 0.9);
    public static final RegistryObject<Attribute> HEALING_RECEIVED = reg("healing_received", 0.0, -0.9, 5.0);
    public static final RegistryObject<Attribute> LIFESTEAL = reg("lifesteal", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> DAMAGE_REDUCTION = reg("damage_reduction", 0.0, -1.0, 0.9);
    public static final RegistryObject<Attribute> LOW_HEALTH_DAMAGE = reg("low_health_damage", 0.0, -1.0, 10.0);
    public static final RegistryObject<Attribute> SPELL_ECHO_CHANCE = reg("spell_echo_chance", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> HARVEST_BONUS = reg("harvest_bonus", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> COOKING_QUALITY = reg("cooking_quality", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> OFFSPRING_BONUS = reg("offspring_bonus", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> SEASONING_SLOTS = reg("seasoning_slots", 2.0, 0.0, 3.0);
    public static final RegistryObject<Attribute> SEASONING_DURATION = reg("seasoning_duration", 0.0, 0.0, 5.0);
    public static final RegistryObject<Attribute> BORROWED_KEYSTONES = reg("borrowed_keystones", 0.0, 0.0, 16.0);

    public static final RegistryObject<Attribute> BURNING_TIME = backportForAllLiving("burning_time", 1.0, 0.0, 1024.0);
    public static final RegistryObject<Attribute> EXPLOSION_KNOCKBACK_RESISTANCE = backportForAllLiving("explosion_knockback_resistance", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> FALL_DAMAGE_MULTIPLIER = backportForAllLiving("fall_damage_multiplier", 1.0, 0.0, 100.0);
    public static final RegistryObject<Attribute> JUMP_STRENGTH = backportForAllLiving("jump_strength", 0.42, 0.0, 32.0);
    public static final RegistryObject<Attribute> MOVEMENT_EFFICIENCY = backportForAllLiving("movement_efficiency", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> OXYGEN_BONUS = backportForAllLiving("oxygen_bonus", 0.0, 0.0, 1024.0);
    public static final RegistryObject<Attribute> SAFE_FALL_DISTANCE = backportForAllLiving("safe_fall_distance", 3.0, -1024.0, 1024.0);
    public static final RegistryObject<Attribute> WATER_MOVEMENT_EFFICIENCY = backportForAllLiving("water_movement_efficiency", 0.0, 0.0, 1.0);
    public static final RegistryObject<Attribute> BLOCK_BREAK_SPEED = backport("block_break_speed", 1.0, 0.0, 1024.0);
    public static final RegistryObject<Attribute> SNEAKING_SPEED = backport("sneaking_speed", 0.3, 0.0, 1.0);
    public static final RegistryObject<Attribute> SUBMERGED_MINING_SPEED = backport("submerged_mining_speed", 0.2, 0.0, 20.0);
    public static final RegistryObject<Attribute> SWEEPING_DAMAGE_RATIO = backport("sweeping_damage_ratio", 0.0, 0.0, 1.0);

    private static final List<Attribute> SERVER_ONLY_STATS =
            List.of(Attributes.ATTACK_DAMAGE, Attributes.ATTACK_KNOCKBACK, Attributes.KNOCKBACK_RESISTANCE);

    private ModAttributes() {
    }

    private static RegistryObject<Attribute> reg(String name, double def, double min, double max) {
        RegistryObject<Attribute> attribute = ATTRIBUTES.register(name,
                () -> new RangedAttribute("attribute.name." + CelestialSkillTree.MODID + "." + name, def, min, max).setSyncable(true));
        ALL.put(name, attribute);
        return attribute;
    }

    private static RegistryObject<Attribute> backport(String name, double def, double min, double max) {
        BACKPORTED.add(name);
        return reg(name, def, min, max);
    }

    private static RegistryObject<Attribute> backportForAllLiving(String name, double def, double min, double max) {
        RegistryObject<Attribute> attribute = backport(name, def, min, max);
        FOR_ALL_LIVING.add(attribute);
        return attribute;
    }

    public static boolean isFraction(String attributeId) {
        return Ids.namespace(attributeId).equals(CelestialSkillTree.MODID) && !BACKPORTED.contains(Ids.path(attributeId));
    }

    public static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        modBus.addListener(ModAttributes::addToEntities);
        SERVER_ONLY_STATS.forEach(attribute -> attribute.setSyncable(true));
    }

    private static void addToEntities(EntityAttributeModificationEvent event) {
        ALL.values().forEach(attribute -> addIfMissing(event, EntityType.PLAYER, attribute.get()));
        for (EntityType<? extends LivingEntity> type : event.getTypes()) {
            FOR_ALL_LIVING.forEach(attribute -> addIfMissing(event, type, attribute.get()));
        }
    }

    private static void addIfMissing(EntityAttributeModificationEvent event, EntityType<? extends LivingEntity> type, Attribute attribute) {
        if (!event.has(type, attribute)) {
            event.add(type, attribute);
        }
    }
}
