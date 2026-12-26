package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.entity.SoulSigil;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import dev.lesteoff.celestialskilltree.server.Gestures;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SoulRituals {
    private static final double CONVERSION_AUDIENCE = 64;

    private SoulRituals() {
    }

    static void summoned(ServerPlayer owner, Mob ally) {
        int color = ModAttachments.souls(owner).color();
        SoulSigil.spawn(owner.serverLevel(), ally.position(), color);
        Gestures.summoned(owner);
        play(owner.serverLevel(), ally.position(), ModSounds.SUMMON);
    }

    static void attempted(ServerPlayer player) {
        Gestures.raised(player);
    }

    static void converted(ServerPlayer player, Extraction.Death death, boolean cinematic) {
        ServerLevel level = death.level();
        Vec3 position = death.position();
        int color = ModAttachments.souls(player).color();
        SoulSigil.spawn(level, position, color);
        PacketDistributor.sendToPlayersNear(level, null, position.x, position.y, position.z, CONVERSION_AUDIENCE,
                new SoulPayloads.SoulConversion(death.species(), position, death.yaw(), color,
                        new SoulPayloads.SoulConversion.Result(true, cinematic), player.getId()));
        play(level, position, ModSounds.CONVERT);
    }

    private static void play(ServerLevel level, Vec3 position, Holder<SoundEvent> sound) {
        level.playSound(null, position.x, position.y, position.z, sound, SoundSource.PLAYERS, 1, 1);
    }
}
