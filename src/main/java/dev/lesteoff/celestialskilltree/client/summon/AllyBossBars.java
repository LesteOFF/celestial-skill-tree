package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.stream.StreamSupport;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class AllyBossBars {
    private static final int REFRESH_TICKS = 10;
    private static final String BOSS = "boss";
    private static final Set<UUID> HIDDEN = new HashSet<>();
    private static Set<String> allyNames = Set.of();
    private static Set<String> allyBossMods = Set.of();

    private AllyBossBars() {
    }

    @SubscribeEvent
    public static void refresh(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.getGameTime() % REFRESH_TICKS != 0) {
            return;
        }
        Set<String> names = new HashSet<>();
        Set<String> wildNames = new HashSet<>();
        Set<String> mods = new HashSet<>();
        Set<String> wildMods = new HashSet<>();
        StreamSupport.stream(level.entitiesForRendering().spliterator(), false).forEach(entity -> {
            boolean ally = ClientSouls.allyColor(entity.getId()).isPresent();
            (ally ? names : wildNames).addAll(namesOf(entity));
            if (SoulSpecies.isBoss(entity.getType())) {
                (ally ? mods : wildMods).add(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
            }
        });
        names.removeAll(wildNames);
        mods.removeAll(wildMods);
        allyNames = names;
        allyBossMods = mods;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hideVanillaBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (allyNames.contains(event.getBossEvent().getName().getString())) {
            event.setCanceled(true);
            event.setIncrement(0);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hideModBar(RenderGuiLayerEvent.Pre event) {
        String namespace = event.getName().getNamespace();
        if (allyBossMods.contains(namespace) && event.getName().getPath().toLowerCase(Locale.ROOT).contains(BOSS)) {
            event.setCanceled(true);
        }
    }

    public static boolean swallows(ClientboundBossEventPacket packet) {
        BarPacket bar = new BarPacket();
        packet.dispatch(bar);
        if (bar.name != null && allyNames.contains(bar.name)) {
            HIDDEN.add(bar.id);
        }
        boolean hidden = HIDDEN.contains(bar.id);
        if (bar.removed) {
            HIDDEN.remove(bar.id);
        }
        return hidden;
    }

    public static void forgetHidden(Map<UUID, LerpingBossEvent> events) {
        events.entrySet().removeIf(bar -> {
            boolean ally = allyNames.contains(bar.getValue().getName().getString());
            if (ally) {
                HIDDEN.add(bar.getKey());
            }
            return ally;
        });
    }

    private static final class BarPacket implements ClientboundBossEventPacket.Handler {
        private UUID id;
        private String name;
        private boolean removed;

        @Override
        public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay,
                        boolean darkenScreen, boolean playMusic, boolean createWorldFog) {
            this.id = id;
            this.name = name.getString();
        }

        @Override
        public void remove(UUID id) {
            this.id = id;
            removed = true;
        }

        @Override
        public void updateProgress(UUID id, float progress) {
            this.id = id;
        }

        @Override
        public void updateName(UUID id, Component name) {
            this.id = id;
        }

        @Override
        public void updateStyle(UUID id, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay) {
            this.id = id;
        }

        @Override
        public void updateProperties(UUID id, boolean darkenScreen, boolean playMusic, boolean createWorldFog) {
            this.id = id;
        }
    }

    private static List<String> namesOf(Entity entity) {
        return List.of(entity.getType().getDescription().getString(), entity.getDisplayName().getString());
    }
}
