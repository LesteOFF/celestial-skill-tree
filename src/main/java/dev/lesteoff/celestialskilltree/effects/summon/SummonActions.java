package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.effects.BoonActions;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class SummonActions {
    private static final double EXCHANGE_RANGE = 64;

    private SummonActions() {
    }

    public static void consumeAllies(ServerPlayer player, SkillEffect.Action action) {
        List<Mob> allies = Allies.of(player);
        if (allies.isEmpty()) {
            return;
        }
        allies.forEach(Allies::dismiss);
        int amplifier = Math.min(allies.size() - 1, action.amplifier());
        Optional.ofNullable(ResourceLocation.tryParse(action.effect())).flatMap(BuiltInRegistries.MOB_EFFECT::getHolder)
                .ifPresent(effect -> player.addEffect(new MobEffectInstance(effect, action.durationTicks(), amplifier), player));
    }

    public static void shadowExchange(ServerPlayer player, SkillEffect.Action action) {
        Allies.of(player).stream().filter(ally -> ally.level() == player.level())
                .filter(ally -> ally.distanceToSqr(player) <= EXCHANGE_RANGE * EXCHANGE_RANGE)
                .max(Comparator.comparingDouble(ally -> ally.distanceToSqr(player)))
                .ifPresent(farthest -> {
                    Vec3 ownerSpot = player.position();
                    Vec3 allySpot = farthest.position();
                    player.teleportTo(allySpot.x, allySpot.y, allySpot.z);
                    farthest.teleportTo(ownerSpot.x, ownerSpot.y, ownerSpot.z);
                });
    }

    public static void sacrificeAlly(ServerPlayer player, SkillEffect.Action action) {
        Allies.of(player).stream().filter(ally -> ally.level() == player.level())
                .min(Comparator.comparingDouble(ally -> ally.distanceToSqr(player)))
                .ifPresent(nearest -> {
                    nearest.kill();
                    BoonActions.cheatDeath(player, action.amount());
                });
    }
}
