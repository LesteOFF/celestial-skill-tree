package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class Gestures {
    private static final String LEARN_KEYSTONE = "learn_keystone";
    private static final String USE_ORB = "use_orb";
    private static final String POINT_AT_SKY = "point_at_sky";
    private static final String SUMMON = "summon";
    private static final String RAISE = "raise";

    private Gestures() {
    }

    public static void keystonesLearned(ServerPlayer player, SkillGraphSnapshot graph, List<String> learned) {
        if (graph.anyKeystone(learned)) {
            show(player, LEARN_KEYSTONE);
        }
    }

    public static void orbUsed(ServerPlayer player) {
        show(player, USE_ORB);
    }

    public static void starAppeared(ServerPlayer player) {
        show(player, POINT_AT_SKY);
    }

    public static void summoned(ServerPlayer player) {
        show(player, SUMMON);
    }

    public static void raised(ServerPlayer player) {
        show(player, RAISE);
    }

    private static void show(ServerPlayer player, String animation) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Payloads.Gesture(player.getUUID(), animation));
    }
}
