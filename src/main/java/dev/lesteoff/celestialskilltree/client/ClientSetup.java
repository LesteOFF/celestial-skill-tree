package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.EditorScreen;
import dev.lesteoff.celestialskilltree.client.editor.EditorState;
import dev.lesteoff.celestialskilltree.client.render.FallingStarRenderer;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.GuiSprites;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.compat.supplementaries.CelestialGlobe;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.registry.ModEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    public static final KeyMapping OPEN_KEY = new KeyMapping("key.celestialskilltree.open", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.celestialskilltree");

    public static final KeyMapping BOON_KEY = new KeyMapping("key.celestialskilltree.boon", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.celestialskilltree");

    private ClientSetup() {
    }

    @Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {
        }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN_KEY);
            e.register(BOON_KEY);
            TreeKeys.ALL.forEach(e::register);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModEntities.FALLING_STAR.get(), FallingStarRenderer::new);
        }

        @SubscribeEvent
        public static void reloadListeners(RegisterClientReloadListenersEvent e) {
            e.registerReloadListener((ResourceManagerReloadListener) manager -> GuiSprites.clearCache());
        }
    }

    @Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
    public static final class GameEvents {
        private static final int INTEGRATION_CHECK_TICKS = 100;
        private static boolean viewingTree;
        private static String viewedSectorKey = "";
        private static boolean viewingCommunity;

        private GameEvents() {
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            announceTreeView(minecraft.screen instanceof SkillTreeScreen, minecraft.screen instanceof SkillTreeScreen tree ? tree.viewedSectorKey() : "");
            announceCommunityView(minecraft.screen instanceof CommunityScreen);
            if (minecraft.level != null && minecraft.level.getGameTime() % INTEGRATION_CHECK_TICKS == 0) {
                CelestialGlobe.keepRegistered();
            }
            while (OPEN_KEY.consumeClick()) {
                if (minecraft.player != null && minecraft.screen == null) {
                    openTree(minecraft);
                }
            }
            while (BOON_KEY.consumeClick()) {
                if (minecraft.player != null && minecraft.screen == null) {
                    ClientRequests.send(new Payloads.UseBoon());
                }
            }
        }

        private static void openTree(Minecraft minecraft) {
            if (EditorState.editing()) {
                minecraft.setScreen(new EditorScreen());
            } else {
                ClientScreens.open(false);
            }
        }

        private static void announceTreeView(boolean open, String sectorKey) {
            if (open != viewingTree || !sectorKey.equals(viewedSectorKey)) {
                viewingTree = open;
                viewedSectorKey = sectorKey;
                ClientRequests.send(new Payloads.TreeViewing(open, sectorKey));
            }
        }

        private static void announceCommunityView(boolean open) {
            if (open != viewingCommunity) {
                viewingCommunity = open;
                ClientRequests.send(new Payloads.CommunityViewing(open));
            }
        }

        @SubscribeEvent
        public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut e) {
            viewingTree = false;
            viewedSectorKey = "";
            viewingCommunity = false;
            ClientViewers.clear();
            ClientSkillState.reset();
            EditorState.close();
        }
    }
}
