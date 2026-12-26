package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.classes.ClassIds;
import dev.lesteoff.celestialskilltree.client.render.FallingStarRenderer;
import dev.lesteoff.celestialskilltree.client.render.SoulSigilModel;
import dev.lesteoff.celestialskilltree.client.render.SoulSigilRenderer;
import dev.lesteoff.celestialskilltree.client.editor.EditorScreen;
import dev.lesteoff.celestialskilltree.client.editor.EditorState;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.SummonHud;
import net.minecraft.resources.ResourceLocation;
import dev.lesteoff.celestialskilltree.client.summon.AriseHud;
import dev.lesteoff.celestialskilltree.client.summon.AriseScene;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import dev.lesteoff.celestialskilltree.client.summon.SummonReveal;
import dev.lesteoff.celestialskilltree.compat.supplementaries.CelestialGlobe;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClientSetup {
    public static final KeyMapping OPEN_KEY = new KeyMapping("key.celestialskilltree.open", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.celestialskilltree");

    public static final KeyMapping BOON_KEY = new KeyMapping("key.celestialskilltree.boon", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.celestialskilltree");

    public static final KeyMapping SOULS_KEY = summonerKey("souls", GLFW.GLFW_KEY_K);
    public static final KeyMapping SUMMON_KEY = summonerKey("summon",
            ModList.get().isLoaded("punchy_moves") ? GLFW.GLFW_KEY_N : GLFW.GLFW_KEY_V);
    public static final KeyMapping ORDER_KEY = summonerKey("order", GLFW.GLFW_KEY_B);
    public static final KeyMapping RAISE_KEY = summonerKey("raise", GLFW.GLFW_KEY_R);
    public static final KeyMapping ABILITY_KEY = summonerKey("ability", GLFW.GLFW_KEY_X);

    private ClientSetup() {
    }

    private static KeyMapping summonerKey(String name, int key) {
        return new KeyMapping("key.celestialskilltree." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, key,
                "key.categories.celestialskilltree");
    }

    public static boolean isSummoner(Player player) {
        return player != null && ClientClassState.progress().isActive(ClassIds.SUMMONER)
                && player.getAttributeValue(ModAttributes.SUMMON_CAP) > 0;
    }

    @EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
    public static final class ModEvents {
        private ModEvents() {
        }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN_KEY);
            e.register(BOON_KEY);
            List.of(SOULS_KEY, SUMMON_KEY, ORDER_KEY, RAISE_KEY, ABILITY_KEY).forEach(e::register);
            TreeKeys.ALL.forEach(e::register);
        }

        @SubscribeEvent
        public static void guiLayers(RegisterGuiLayersEvent e) {
            e.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "legendary_counters"), LegendaryHud::render);
            e.registerAbove(VanillaGuiLayers.HOTBAR,ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "summoner_hud"),
                    SummonHud::render);
            e.registerAboveAll(AriseHud.LAYER, AriseHud::render);
        }

        @SubscribeEvent
        public static void modelLayers(EntityRenderersEvent.RegisterLayerDefinitions e) {
            e.registerLayerDefinition(SoulSigilModel.LAYER_LOCATION, SoulSigilModel::createBodyLayer);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModEntities.FALLING_STAR.get(), FallingStarRenderer::new);
            e.registerEntityRenderer(ModEntities.SOUL_SIGIL.get(), SoulSigilRenderer::new);
        }
    }

    @EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
    public static final class GameEvents {
        private static final int INTEGRATION_CHECK_TICKS = 100;
        private static final Set<KeyMapping> HELD = new HashSet<>();
        private static boolean viewingTree;
        private static String viewedSectorKey = "";
        private static boolean viewingCommunity;

        private GameEvents() {
        }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post e) {
            Minecraft minecraft = Minecraft.getInstance();
            announceTreeView(minecraft.screen instanceof SkillTreeScreen, minecraft.screen instanceof SkillTreeScreen tree ? tree.viewedSectorKey() : "");
            announceCommunityView(minecraft.screen instanceof CommunityScreen);
            if (minecraft.level != null && minecraft.level.getGameTime() % INTEGRATION_CHECK_TICKS == 0) {
                CelestialGlobe.keepRegistered();
            }
            PointReminder.tick(minecraft);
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
            boolean summoner = minecraft.screen == null && isSummoner(minecraft.player);
            if (pressedOnce(SOULS_KEY) && summoner) {
                SoulWheel.cancel();
                ClientScreens.openSouls();
            }
            SoulWheel.tick(SUMMON_KEY, summoner);
            sendOnPress(ORDER_KEY, summoner, new SoulPayloads.Order());
            sendOnPress(RAISE_KEY, summoner, new SoulPayloads.Raise());
            sendOnPress(ABILITY_KEY, summoner, new SoulPayloads.UseAbility());
        }

        private static void sendOnPress(KeyMapping key, boolean allowed, CustomPacketPayload request) {
            if (pressedOnce(key) && allowed) {
                ClientRequests.send(request);
            }
        }

        private static boolean pressedOnce(KeyMapping key) {
            boolean clicked = false;
            while (key.consumeClick()) {
                clicked = true;
            }
            boolean fresh = clicked && !HELD.contains(key);
            if (key.isDown()) {
                HELD.add(key);
            } else {
                HELD.remove(key);
            }
            return fresh;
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
            ClientSouls.reset();
            SummonReveal.reset();
            AriseScene.reset();
            ClientClassState.reset();
            SkillTreeScreen.leaveWorld();
            PointReminder.forget();
            LegendaryHud.clear();
            EditorState.close();
        }
    }
}
