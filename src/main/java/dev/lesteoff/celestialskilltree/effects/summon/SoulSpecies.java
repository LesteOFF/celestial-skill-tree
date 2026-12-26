package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SoulSpecies {
    private static final Field TARGET_SELECTOR = ObfuscationReflectionHelper.findField(Mob.class, "targetSelector");
    private static final Field GOAL_SELECTOR = ObfuscationReflectionHelper.findField(Mob.class, "goalSelector");
    private static final Map<EntityType<?>, Boolean> ELIGIBLE = new ConcurrentHashMap<>();

    private SoulSpecies() {
    }

    public static String key(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    public static Optional<EntityType<?>> type(String species) {
        return Optional.ofNullable(ResourceLocation.tryParse(species)).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
    }

    public static boolean eligible(ServerLevel level, EntityType<?> type) {
        if (type.is(ModTags.CANNOT_BE_SUMMONED) || type == EntityType.PLAYER) {
            return false;
        }
        return ELIGIBLE.computeIfAbsent(type, unseen -> followsGoals(level, unseen));
    }

    public static boolean isBoss(EntityType<?> type) {
        return type.is(ModTags.BOSSES) || ServerConfig.BOSS_SOULS.get().contains(key(type));
    }

    static boolean brainDriven(Mob mob) {
        return !mob.getBrain().getActiveActivities().isEmpty();
    }

    static GoalSelector targetSelector(Mob mob) {
        return selector(TARGET_SELECTOR, mob);
    }

    static GoalSelector goalSelector(Mob mob) {
        return selector(GOAL_SELECTOR, mob);
    }

    private static boolean followsGoals(ServerLevel level, EntityType<?> type) {
        try {
            return sampleFollowsGoals(level, type);
        } catch (RuntimeException broken) {
            CelestialSkillTree.LOGGER.warn("{} cannot become a soul: creating a sample of it failed", key(type), broken);
            return false;
        }
    }

    private static boolean sampleFollowsGoals(ServerLevel level, EntityType<?> type) {
        Entity sample = type.create(level);
        try {
            return sample instanceof PathfinderMob mob && (brainDriven(mob)
                    ? mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)
                    : !targetSelector(mob).getAvailableGoals().isEmpty());
        } finally {
            if (sample != null) {
                sample.discard();
            }
        }
    }

    private static GoalSelector selector(Field field, Mob mob) {
        try {
            return (GoalSelector) field.get(mob);
        } catch (IllegalAccessException unreachable) {
            throw new IllegalStateException(unreachable);
        }
    }
}
