package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Integrations;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.effects.CombatEvents;
import dev.lesteoff.celestialskilltree.effects.ConsumptionEvents;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.EliteBossBars;
import dev.lesteoff.celestialskilltree.effects.MiningEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class LifecycleEvents {
    private LifecycleEvents() {
    }

    private static void reconcileAndSync(ServerPlayer player) {
        SkillService.reconcileAndRefresh(player);
        SkillService.sendState(player);
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new SkillTreeReloadListener());
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        GeneratedTree.generateFor(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        Integrations.logSummary();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SkillTreeManager.reset();
        EliteBossBars.clear();
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        ServerPlayer joining = event.getPlayer();
        List<ServerPlayer> players = joining == null ? event.getPlayerList().getPlayers() : List.of(joining);
        players.forEach(SkillService::resync);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcileAndSync(player);
            SavedHealth.restore(player);
            SkyEvents.greet(player);
            TreeViewers.announceTo(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SkillRequests.forget(player);
            EditorSessions.forget(player);
            TreeViewers.forget(player);
            EffectEngine.forget(player);
            CombatEvents.forget(player.getUUID());
            ConsumptionEvents.forget(player.getUUID());
            MiningEvents.forget(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) {
            SavedHealth.remember(event.getEntity().getUUID(), event.getOriginal().getHealth());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            boolean fullHealth = player.getHealth() >= player.getMaxHealth();
            reconcileAndSync(player);
            if (!SavedHealth.restore(player) && fullHealth) {
                player.setHealth(player.getMaxHealth());
            }
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EffectEngine.refresh(player);
            SkillService.sendState(player);
        }
    }
}
