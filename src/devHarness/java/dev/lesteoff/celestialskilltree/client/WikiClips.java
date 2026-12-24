package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class WikiClips {
    static final String SCENE = "wiki";
    private static final String REPORT_FILE = "celestialskilltree_wiki_clips.txt";
    private static final VisualQa.Resolution FRAME = new VisualQa.Resolution(1280, 720, 3);
    private static final int FIELD_OF_VIEW = 60;
    private static final int BUILD_TICKS = 30;
    private static final int SETTLE_TICKS = 20;
    private static final int TIMEOUT_TICKS = 1200;
    private static final int FILMING_TICK_RATE = 14;
    private static final double CREW_RADIUS = 60;
    private static final String SKIN_FILE = "skin.png";
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "wiki_clip_skin");
    private static final Minecraft CLIENT = Minecraft.getInstance();

    private static BlockPos surface;
    private static volatile ClipStage stage;
    private static volatile boolean rolling;
    private static ShortRecorder recorder;
    private static int start;

    private WikiClips() {
    }

    static QaScript plan() {
        QaScript qa = new QaScript("Clips", REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.NORMAL, MediaQa.MEDIA_SEED);
        qa.then("prepare camera", WikiClips::setUp);
        qa.step("find plains", () -> MediaQa.teleportToBiome(Biomes.PLAINS, 2, 0f, 0f), () -> qa.ticks() >= 160, 450);
        qa.then("wear the skin", WikiClips::wearSkin);
        qa.then("widescreen", () -> VisualQa.resize(FRAME));
        qa.pause("load shaders", 60);
        for (String path : WikiClipScenes.requested()) {
            qa.step("build " + path, () -> prepare(path), () -> stage != null && qa.ticks() >= BUILD_TICKS, TIMEOUT_TICKS);
            qa.pause("settle " + path, SETTLE_TICKS);
            qa.step("film " + path, () -> begin(path), () -> time() * 20 >= stage.length(), TIMEOUT_TICKS);
            qa.step("save " + path, () -> finish(qa), () -> stage == null, TIMEOUT_TICKS);
        }
        qa.whenFinished(CLIENT::stop);
        return qa;
    }

    private static void setUp() {
        MediaQa.setUpCamera();
        ObfuscationReflectionHelper.setPrivateValue(GameRenderer.class, CLIENT.gameRenderer, new ClipCamera(), "mainCamera");
        CLIENT.options.hideGui = false;
        CLIENT.options.bobView().set(false);
        CLIENT.options.fov().set(FIELD_OF_VIEW);
        CLIENT.options.fovEffectScale().set(0.0);
        CLIENT.options.damageTiltStrength().set(0.0);
        CLIENT.options.attackIndicator().set(AttackIndicatorStatus.OFF);
        for (String rule : List.of("doMobLoot false", "doTileDrops false", "naturalRegeneration false", "randomTickSpeed 0",
                "announceAdvancements false", "showDeathMessages false")) {
            InWorldQa.command("gamerule " + rule);
        }
        InWorldQa.command("gamemode survival");
    }

    private static void wearSkin() {
        Path file = CLIENT.gameDirectory.toPath().resolve(FrameRecorder.MEDIA_DIRECTORY).resolve(SKIN_FILE);
        if (!Files.exists(file)) {
            return;
        }
        try (InputStream image = Files.newInputStream(file)) {
            CLIENT.getTextureManager().register(SKIN, new DynamicTexture(NativeImage.read(image)));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        PlayerSkin skin = new PlayerSkin(SKIN, null, null, null, PlayerSkin.Model.WIDE, true);
        Supplier<PlayerSkin> lookup = () -> skin;
        ObfuscationReflectionHelper.setPrivateValue(PlayerInfo.class, CLIENT.getConnection().getPlayerInfo(CLIENT.player.getUUID()),
                lookup, "skinLookup");
        for (PlayerModelPart part : PlayerModelPart.values()) {
            CLIENT.options.toggleModelPart(part, true);
        }
    }

    private static void prepare(String path) {
        VisualQa.hideTutorial();
        InWorldQa.onServerPlayer(player -> {
            ServerConfig.ATTUNEMENT_ENABLED.set(false);
            if (surface == null) {
                surface = player.blockPosition();
            }
            player.serverLevel().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(CREW_RADIUS),
                    entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
            BlockPos floor = WikiClipScenes.floor(path, surface);
            LegendarySet set = new LegendarySet(player.serverLevel(), floor);
            WikiClipScenes.build(path, set);
            ClipStage next = new ClipStage(player, Vec3.atBottomCenterOf(floor), path);
            WikiClipScenes.script(path, next);
            stage = next;
            CLIENT.execute(() -> CLIENT.options.setCameraType(next.isFirstPerson() ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK));
        });
        InWorldQa.command("time set " + WikiClipScenes.daylight(path));
    }

    private static void begin(String path) {
        InWorldQa.command("tick rate " + FILMING_TICK_RATE);
        CLIENT.gui.getChat().clearMessages(true);
        start = CLIENT.player.tickCount;
        recorder = new ShortRecorder(CLIENT.gameDirectory.toPath().resolve(FrameRecorder.MEDIA_DIRECTORY).resolve("clips")
                .resolve(path.replace('/', '-')), CLIENT.getWindow().getWidth(), CLIENT.getWindow().getHeight());
        rolling = true;
    }

    private static double time() {
        return (CLIENT.player.tickCount - start + CLIENT.getTimer().getGameTimeDeltaPartialTick(false)) / 20.0;
    }

    private static void finish(QaScript qa) {
        ShortRecorder take = recorder;
        recorder = null;
        rolling = false;
        qa.note("video: " + take.finish());
        CLIENT.setScreen(null);
        KeyMapping.releaseAll();
        InWorldQa.command("tick rate 20");
        InWorldQa.onServerPlayer(player -> {
            stage.close();
            stage = null;
        });
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (rolling && stage != null) {
            stage.tick();
        }
    }

    @SubscribeEvent
    public static void damaged(LivingDamageEvent.Post event) {
        if (!rolling || event.getNewDamage() <= 0 || !stage.owns(event.getEntity())) {
            return;
        }
        boolean player = event.getEntity() instanceof ServerPlayer;
        stage.popup(event.getEntity(), player ? ClipStage.popupText("-" + hearts(event.getNewDamage()) + " ❤", "red")
                : ClipStage.popupText(number(event.getNewDamage()), "yellow"));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void healed(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        float healed = Math.min(event.getAmount(), entity.getMaxHealth() - entity.getHealth());
        if (rolling && entity instanceof ServerPlayer && healed > 0) {
            stage.popup(entity, ClipStage.popupText("+" + hearts(healed) + " ❤", "green"));
        }
    }

    private static String hearts(float health) {
        return number(health / 2);
    }

    private static String number(float value) {
        return value == Math.rint(value) ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    private static final class ClipCamera extends Camera {
        @Override
        public void setup(BlockGetter world, Entity entity, boolean detached, boolean mirrored, float partialTick) {
            super.setup(world, entity, detached, mirrored, partialTick);
            ClipStage current = stage;
            if (current == null || current.isFirstPerson()) {
                return;
            }
            ClipStage.View view = current.viewAt(rolling ? time() : 0);
            Vec3 origin = current.followsPlayer() ? CLIENT.player.getPosition(partialTick) : current.center;
            Vec3 target = origin.add(-view.side(), 1, view.ahead());
            double angle = Math.toRadians(view.angle());
            Vec3 eye = target.add(-Math.sin(angle) * view.distance(), view.height(), -Math.cos(angle) * view.distance());
            Vec3 look = target.subtract(eye);
            setRotation((float) Math.toDegrees(Math.atan2(-look.x, look.z)),
                    (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z))));
            setPosition(eye);
        }
    }

    @SubscribeEvent
    public static void hideManaBars(RenderGuiLayerEvent.Pre event) {
        if (stage != null && stage.hidesLayer(event.getName().getNamespace())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void capture(RenderFrameEvent.Post event) {
        CLIENT.getToasts().clear();
        if (recorder != null) {
            recorder.capture(Math.min(time(), stage.length() / 20.0));
        }
    }
}
