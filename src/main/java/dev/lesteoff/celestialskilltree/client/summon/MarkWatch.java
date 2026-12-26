package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.network.SoulPayloads.MarkState;
import dev.lesteoff.celestialskilltree.progression.MarkPhase;
import net.minecraft.Util;
import net.minecraft.util.Mth;

import java.util.Optional;

public final class MarkWatch {
    private static final double SYNC_MILLIS = 200;
    private static final long ENDING_MILLIS = 2500;
    private static final double MILLIS = 1000;
    private static MarkState mark = MarkState.NONE;
    private static double from;
    private static double smokeSeconds;
    private static long syncedAt;
    private static long phasedAt;
    private static long bornAt;
    private static long seenAt;

    public record View(int entityId, MarkPhase phase, double progress, double phaseSeconds, double bornSeconds, double smokeSeconds) {
    }

    private MarkWatch() {
    }

    public static Optional<View> view() {
        long now = Util.getMillis();
        if (mark.phase() != MarkPhase.STUCK) {
            smokeSeconds += (now - seenAt) / MILLIS;
        }
        seenAt = now;
        accept(ClientSouls.mark(), now);
        boolean over = mark.entityId() < 0 || !mark.phase().active() && now - phasedAt > ENDING_MILLIS;
        return over ? Optional.empty() : Optional.of(new View(mark.entityId(), mark.phase(), shown(now), (now - phasedAt) / MILLIS,
                (now - bornAt) / MILLIS, ClientConfig.REDUCED_MOTION.get() ? 0 : smokeSeconds));
    }

    private static void accept(MarkState received, long now) {
        if (received == mark) {
            return;
        }
        boolean sameMark = received.entityId() == mark.entityId() && mark.phase().active();
        from = sameMark ? shown(now) : received.progress();
        if (!sameMark) {
            bornAt = now;
        }
        if (!sameMark || received.phase() != mark.phase()) {
            phasedAt = now;
        }
        syncedAt = now;
        mark = received;
    }

    private static double shown(long now) {
        return Mth.clampedLerp(from, mark.progress(), (now - syncedAt) / SYNC_MILLIS);
    }
}
