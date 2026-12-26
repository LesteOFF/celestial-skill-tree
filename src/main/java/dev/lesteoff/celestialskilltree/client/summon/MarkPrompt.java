package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.summon.AllyOrders;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;

import java.util.Optional;

public final class MarkPrompt {
    private static Optional<Mob> target = Optional.empty();
    private static long lookedAt = Long.MIN_VALUE;

    private MarkPrompt() {
    }

    public static Optional<Mob> target() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (lookedAt != ClientSouls.gameTime()) {
            lookedAt = ClientSouls.gameTime();
            target = AllyOrders.aimedAt(player, living -> ClientSouls.allyColor(living.getId()).isEmpty()).filter(Mob.class::isInstance)
                    .map(Mob.class::cast).filter(mob -> canBeMarked(player, mob));
        }
        return target.filter(LivingEntity::isAlive);
    }

    private static boolean canBeMarked(LocalPlayer player, Mob mob) {
        String species = SoulSpecies.key(mob.getType());
        double range = ServerConfig.markRules().rangeOf(SoulSpecies.isBoss(mob.getType()));
        boolean owned = mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null;
        boolean known = ClientSouls.book().flatMap(book -> book.soul(species)).isPresent();
        return !known && !owned && !mob.isInvisibleTo(player) && ClientSouls.bestiary().contains(species)
                && mob.distanceToSqr(player) <= range * range;
    }
}
