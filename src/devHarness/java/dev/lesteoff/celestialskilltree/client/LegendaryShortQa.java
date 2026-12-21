package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class LegendaryShortQa {
    private enum Shot {
        RAGE("berserker/rage_burst", 13800, 8),
        BOW("marksman/ricochet", 11400, 4),
        FARM("colonist/gaias_step", 3900, 223);

        final String id;
        final int daylight;
        final int expected;

        Shot(String path, int daylight, int expected) {
            id = "celestialskilltree:" + path;
            this.daylight = daylight;
            this.expected = expected;
        }
    }

    private static final Minecraft CLIENT = Minecraft.getInstance();
    private static final List<Zombie> targets = new ArrayList<>();
    private static ShortCamera camera;
    private static ArmorStand lens;
    private static ShortRecorder recorder;
    private static volatile Vec3 center;
    private static volatile int count;
    private static int start;
    private static boolean triggered;

    private LegendaryShortQa() {
    }

    static QaScript plan() {
        QaScript qa = new QaScript("Short", ShortQa.REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.NORMAL, MediaQa.MEDIA_SEED);
        qa.then("prepare camera", () -> {
            MediaQa.setUpCamera();
            CLIENT.options.bobView().set(false);
            CLIENT.options.fov().set(76);
            CLIENT.options.fovEffectScale().set(0.0);
            InWorldQa.command("gamerule doMobLoot false");
            InWorldQa.command("gamerule randomTickSpeed 0");
            InWorldQa.command("gamerule naturalRegeneration false");
        });
        qa.step("find plains", () -> MediaQa.teleportToBiome(Biomes.PLAINS, 2, 0f, 0f),
                () -> qa.ticks() >= 160, 450);
        qa.then("vertical", () -> ShortQa.resizeFrame(1080, 1920));
        qa.pause("load shaders", 60);
        for (Shot shot : Shot.values()) {
            qa.step("build " + shot, () -> prepare(shot), () -> center != null && qa.ticks() >= 50, 400);
            qa.then("frame " + shot, () -> frame(shot));
            qa.pause("settle lighting", 35);
            qa.step("film " + shot, () -> begin(shot), () -> film(shot), 400);
            qa.then("save " + shot, () -> finish(qa, shot));
        }
        qa.whenFinished(CLIENT::stop);
        return qa;
    }

    private static void prepare(Shot shot) {
        center = null;
        count = -1;
        InWorldQa.command("time set " + shot.daylight);
        InWorldQa.command("gamemode survival");
        InWorldQa.onServerPlayer(player -> {
            var level = player.serverLevel();
            level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(36)).forEach(Mob::discard);
            BlockPos floor = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition());
            if (level.getBlockState(floor.below()).is(Blocks.FARMLAND)) {
                floor = player.blockPosition();
            }
            LegendarySet set = new LegendarySet(level, floor);
            set.clear();
            switch (shot) {
                case RAGE -> set.ruins();
                case BOW -> set.grove();
                case FARM -> set.farm();
            }
            Vec3 spot = Vec3.atBottomCenterOf(floor);
            player.connection.teleport(spot.x, spot.y, spot.z, shot == Shot.BOW ? 22 : 0, shot == Shot.FARM ? 48 : 0);
            equip(player, shot);
            targets.clear();
            if (shot == Shot.RAGE) {
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    target(player, spot.add(5.2 * Math.sin(angle), 0, 5.2 * Math.cos(angle)), 8);
                }
            } else if (shot == Shot.BOW) {
                for (int i = 0; i < 4; i++) {
                    target(player, spot.add(i % 2 == 0 ? -2 : 2, 0, 5 + 4*i), 3);
                }
                player.startUsingItem(InteractionHand.MAIN_HAND);
            }
            center = spot;
        });
    }

    private static void equip(ServerPlayer player, Shot shot) {
        var definition = SeedTrees.catalog(player.server, mod -> true).legendaries().get(shot.id);
        EffectEngine.apply(player, CompiledBuild.compile(SkillTreeManager.graph().orElseThrow(),
                new PlayerSkillState(), Map.of(TreeAssembler.legendaryNodeId(shot.id), definition.skill().effects())));
        player.removeAllEffects();
        player.setHealth(shot == Shot.RAGE ? 7 : 20);
        player.setItemSlot(EquipmentSlot.CHEST, switch (shot) {
            case RAGE -> new ItemStack(Items.IRON_CHESTPLATE);
            case BOW -> new ItemStack(Items.LEATHER_CHESTPLATE);
            case FARM -> ItemStack.EMPTY;
        });
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(switch (shot) {
            case RAGE -> Items.DIAMOND_AXE;
            case BOW -> Items.BOW;
            case FARM -> Items.IRON_HOE;
        }));
    }

    private static void target(ServerPlayer player, Vec3 pos, int health) {
        Zombie mob = new Zombie(player.serverLevel());
        mob.setNoAi(true);
        mob.setHealth(health);
        float yaw = (float) Math.toDegrees(Math.atan2(pos.x - player.getX(), player.getZ() - pos.z));
        mob.moveTo(pos.x, pos.y, pos.z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        player.serverLevel().addFreshEntity(mob);
        targets.add(mob);
    }

    private static void frame(Shot shot) {
        camera = new ShortCamera();
        Vec3 focus = center.add(0, 1, 0);
        switch (shot) {
            case RAGE -> {
                camera.key(0, 152, 3.7, 1.3, focus);
                camera.key(2, 194, 5.5, 6, focus);
                camera.key(5, 218, 7, 8, focus);
            }
            case BOW -> {
                camera.key(0, -23, 2.4, 1, focus.add(0, 0, 1));
                camera.key(2, 0, 7, 10, focus.add(0, 0, 7));
                camera.key(3.3, 0, 7, 10, focus.add(0, 0, 12));
                camera.key(5, 9, 6, 7, focus.add(0, 0, 13));
            }
            case FARM -> {
                camera.key(0, 36, 3.4, 1, focus);
                camera.key(2, 10, 9, 9, focus);
                camera.key(5, -6, 15, 19, focus);
            }
        }
        lens = new ArmorStand(CLIENT.level, center.x, center.y, center.z);
        camera.place(lens, 0);
        CLIENT.setCameraEntity(lens);
        InWorldQa.command("tick rate 5");
    }

    private static void begin(Shot shot) {
        start = CLIENT.player.tickCount;
        if (shot == Shot.BOW) {
            CLIENT.player.startUsingItem(InteractionHand.MAIN_HAND);
        }
        triggered = false;
        recorder = new ShortRecorder(CLIENT.gameDirectory.toPath().resolve(FrameRecorder.MEDIA_DIRECTORY)
                .resolve("short").resolve(shot.id.split("/")[1]), CLIENT.getWindow().getWidth(), CLIENT.getWindow().getHeight());
    }

    private static double time() {
        return (CLIENT.player.tickCount - start + CLIENT.getTimer().getGameTimeDeltaPartialTick(false)) / 20.0;
    }

    private static boolean film(Shot shot) {
        if (!triggered && time() >= (shot == Shot.RAGE ? 0.85 : 2)) {
            triggered = true;
            if (shot == Shot.BOW) {
                CLIENT.player.stopUsingItem();
            }
            InWorldQa.onServerPlayer(player -> activate(player, shot));
        }
        if (time() >= 4 && count < 0) {
            InWorldQa.onServerPlayer(player -> count = shot == Shot.FARM ? ripe(player)
                    : (int) targets.stream().filter(mob -> !mob.isAlive()).count());
        }
        return time() >= 5 && count >= 0;
    }

    private static void activate(ServerPlayer player, Shot shot) {
        switch (shot) {
            case RAGE -> targets.forEach(mob -> {
                mob.setNoAi(false);
                mob.setTarget(player);
            });
            case BOW -> {
                player.stopUsingItem();
                Arrow arrow = new Arrow(player.serverLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem());
                Vec3 direction = targets.getFirst().getEyePosition().subtract(arrow.position());
                arrow.shoot(direction.x, direction.y, direction.z, 3, 0);
                player.serverLevel().addFreshEntity(arrow);
                player.serverLevel().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.ARROW_SHOOT,
                        net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
            }
            case FARM -> {
                player.swing(InteractionHand.MAIN_HAND, true);
                player.gameMode.destroyBlock(BlockPos.containing(center).south());
            }
        }
    }

    private static int ripe(ServerPlayer player) {
        BlockPos p = BlockPos.containing(center);
        return (int) BlockPos.betweenClosedStream(p.offset(-7, 0, -7), p.offset(7, 0, 7))
                .map(player.serverLevel()::getBlockState)
                .filter(state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 7).count();
    }

    private static void finish(QaScript qa, Shot shot) {
        var take = recorder;
        recorder = null;
        CLIENT.setCameraEntity(CLIENT.player);
        lens = null;
        InWorldQa.command("tick rate 20");
        qa.note("video: " + take.finish());
        qa.expect(shot + " result", shot.expected, count);
        InWorldQa.onServerPlayer(player -> targets.forEach(Zombie::discard));
    }

    @SubscribeEvent
    public static void before(RenderFrameEvent.Pre event) {
        if (lens != null) {
            CLIENT.getToasts().clear();
            camera.place(lens, recorder == null ? 0 : time());
        }
    }

    @SubscribeEvent
    public static void after(RenderFrameEvent.Post event) {
        if (recorder != null) {
            recorder.capture(Math.min(time(), 5));
        }
    }

    @SubscribeEvent
    public static void sound(PlaySoundEvent event) {
        if (recorder != null && event.getSound() != null) {
            recorder.hear(time(), event.getSound(), CLIENT.gameRenderer.getMainCamera().getPosition());
        }
    }
}
