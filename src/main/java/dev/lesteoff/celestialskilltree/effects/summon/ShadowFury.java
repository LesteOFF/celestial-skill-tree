package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.SharedConstants;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

public final class ShadowFury {
    static final String NAME = "ability.celestialskilltree.shadow_fury";
    private static final String ICON = "minecraft:soul_lantern";
    private static final int FURY_TICKS = 6 * SharedConstants.TICKS_PER_SECOND;
    private static final int COOLDOWN_TICKS = 30 * SharedConstants.TICKS_PER_SECOND;
    private static final double DAMAGE = 1.5;
    private static final int SPEED_AMPLIFIER = 1;
    private static final int BURST = 24;
    private static final int SPARK = 4;
    private static final Map<UUID, Long> READY_AT = new HashMap<>();
    private static final Map<Mob, Long> FURIOUS_UNTIL = new WeakHashMap<>();

    private ShadowFury() {
    }

    static void command(ServerPlayer owner, List<Mob> troops, LivingEntity target) {
        long now = owner.serverLevel().getGameTime();
        if (now < READY_AT.getOrDefault(owner.getUUID(), 0L)) {
            AllyAbilities.tell(owner, "cooldown");
            return;
        }
        READY_AT.put(owner.getUUID(), now + COOLDOWN_TICKS);
        AllyOrders.focus(owner, target, troops.stream().map(Mob::getUUID).collect(Collectors.toSet()));
        troops.forEach(ally -> {
            FURIOUS_UNTIL.put(ally, now + FURY_TICKS);
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, FURY_TICKS, SPEED_AMPLIFIER, false, false));
            sparks(ally, BURST);
        });
    }

    static SoulPayloads.AbilityState state(ServerPlayer owner) {
        return new SoulPayloads.AbilityState("", NAME, ICON, READY_AT.getOrDefault(owner.getUUID(), 0L), COOLDOWN_TICKS, false);
    }

    public static boolean furious(Mob ally) {
        return ally.level().getGameTime() < FURIOUS_UNTIL.getOrDefault(ally, Long.MIN_VALUE);
    }

    static double damage(Mob ally) {
        if (!furious(ally)) {
            return 1;
        }
        sparks(ally, SPARK);
        return DAMAGE;
    }

    private static void sparks(Mob ally, int count) {
        if (ally.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, ally.getX(), ally.getY() + ally.getBbHeight() / 2, ally.getZ(), count,
                    ally.getBbWidth() / 2, ally.getBbHeight() / 3, ally.getBbWidth() / 2, 0.02);
        }
    }
}
