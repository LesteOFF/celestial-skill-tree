package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.network.SoulPayloads.Roster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class AllyRoster {
    private static final Map<UUID, Roster> SENT = new HashMap<>();

    private AllyRoster() {
    }

    public static Roster of(ServerPlayer owner) {
        return new Roster(Allies.of(owner).stream().map(AllyRoster::member).toList());
    }

    public static void sync(ServerPlayer owner) {
        Roster current = of(owner);
        boolean changed = !current.equals(SENT.getOrDefault(owner.getUUID(), Roster.NONE));
        if (changed && owner.connection != null && owner.connection.hasChannel(current)) {
            SENT.put(owner.getUUID(), current);
            PacketDistributor.sendToPlayer(owner, current);
        }
    }

    static void forget(UUID owner) {
        SENT.remove(owner);
    }

    static void forgetEveryone() {
        SENT.clear();
    }

    private static Roster.Member member(Mob ally) {
        return new Roster.Member(ally.getId(), Allies.markOf(ally).species(), Mth.ceil(ally.getHealth()), Mth.ceil(ally.getMaxHealth()));
    }
}
