package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.stream.Stream;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class SoulCatalog {
    private static final int TYPES_PER_TICK = 4;
    private static final Queue<EntityType<?>> UNCHECKED = new ArrayDeque<>();
    private static boolean ready;

    private SoulCatalog() {
    }

    public static List<String> species(ServerLevel level) {
        return livingTypes().filter(type -> SoulSpecies.eligible(level, type)).map(SoulSpecies::key).sorted().toList();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        reset();
        livingTypes().forEach(UNCHECKED::add);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (UNCHECKED.isEmpty()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        for (int checked = 0; checked < TYPES_PER_TICK && !UNCHECKED.isEmpty(); checked++) {
            SoulSpecies.eligible(level, UNCHECKED.remove());
        }
        if (UNCHECKED.isEmpty()) {
            ready = true;
            send(level, event.getServer().getPlayerList().getPlayers().stream());
        }
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (ready) {
            send(event.getPlayerList().getServer().overworld(), event.getRelevantPlayers());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        reset();
    }

    private static Stream<EntityType<?>> livingTypes() {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(DefaultAttributes::hasSupplier);
    }

    private static void send(ServerLevel level, Stream<ServerPlayer> players) {
        SoulPayloads.Bestiary bestiary = new SoulPayloads.Bestiary(species(level));
        players.filter(player -> player.connection != null && player.connection.hasChannel(bestiary))
                .forEach(player -> PacketDistributor.sendToPlayer(player, bestiary));
    }

    private static void reset() {
        UNCHECKED.clear();
        ready = false;
    }
}
