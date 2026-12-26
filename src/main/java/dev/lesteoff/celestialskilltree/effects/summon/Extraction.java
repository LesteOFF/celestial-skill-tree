package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class Extraction {
    public static final int CORPSE_TICKS = 40;
    private static final int CORPSE_FADE_TICKS = 20;
    private static final List<Awaiting> AWAITING = new ArrayList<>();

    record Death(ServerLevel level, String species, Vec3 position, float yaw) {
    }

    private record Awaiting(UUID owner, Death death, boolean staged, long startsAt) {
        private boolean abandonedBy(ServerPlayer player) {
            return player == null || !player.isAlive() || player.level() != death.level;
        }

        private boolean due() {
            return death.level.getGameTime() >= startsAt;
        }
    }

    private Extraction() {
    }

    public static boolean busy(ServerPlayer player) {
        return AriseCinematics.playing(player)
                || AWAITING.stream().anyMatch(awaiting -> awaiting.staged && awaiting.owner.equals(player.getUUID()));
    }

    static void claim(ServerPlayer player, LivingEntity victim) {
        String species = SoulSpecies.key(victim.getType());
        if (!SkillEvents.allows(new SkillEvents.SoulExtracting(player, species))) {
            return;
        }
        boolean staged = AriseCinematics.stages(player, species);
        learn(player, species, victim.getMaxHealth());
        layOut(player, victim, species, staged);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (Awaiting awaiting : List.copyOf(AWAITING)) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(awaiting.owner);
            if (awaiting.abandonedBy(player)) {
                AWAITING.remove(awaiting);
            } else if (awaiting.due()) {
                AWAITING.remove(awaiting);
                collect(player, awaiting);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        AWAITING.clear();
    }

    private static void collect(ServerPlayer player, Awaiting awaiting) {
        if (awaiting.staged) {
            AriseCinematics.start(player, awaiting.death);
        } else {
            SoulRituals.attempted(player);
            SoulRituals.converted(player, awaiting.death, false);
        }
    }

    private static void layOut(ServerPlayer player, LivingEntity victim, String species, boolean staged) {
        Vec3 position = AriseCinematics.grounded(victim);
        Death death = new Death(player.serverLevel(), species, position, AriseCinematics.yawToward(position, player.position()));
        long now = death.level.getGameTime();
        AWAITING.add(new Awaiting(player.getUUID(), death, staged, now + CORPSE_TICKS));
        AriseCinematics.showCorpse(death.level, new SoulPayloads.BossCorpse(species, position, death.yaw, now, CORPSE_TICKS + CORPSE_FADE_TICKS));
    }

    private static void learn(ServerPlayer player, String species, double maxHealth) {
        boolean newSoul = ModAttachments.souls(player).learn(species);
        if (!newSoul) {
            SoulProgress.grantXp(player, species, maxHealth);
        }
        ClassRequests.rewardExtraction(player, species);
        Triggers.fire(player, Triggers.ON_EXTRACT, null);
        SkillEvents.post(new SkillEvents.SoulExtracted(player, species, newSoul));
        SoulSyncs.send(player);
    }
}
