package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.SkillTexts;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.effects.BorrowedNodes;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class GuardianShortQa {
    private static final String SEED = System.getProperty("celestialskilltree.seed", "");
    private static final Minecraft CLIENT = Minecraft.getInstance();
    private static final int POINTS = 300;
    private static final String START = "celestialskilltree:berserker/hub";
    private static final String END = "celestialskilltree:mage/hub";
    private static final int COMBAT_TICKS = 100;
    private static volatile Zombie attacker;
    private static volatile String guardian;
    private static volatile String outcome;
    private static volatile boolean passed;
    private static boolean block;
    private static int firstTick;
    private static long startNanos;
    private static ShortRecorder recorder;
    private static List<String> route;
    private static TreeScreenQa.View view;
    private static boolean confirmed;

    private GuardianShortQa() {
    }

    static QaScript plan() {
        QaScript qa = new QaScript("Short", ShortQa.REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.FLAT, WorldOptions.parseSeed(SEED).orElseThrow());
        qa.then("prepare arena", GuardianShortQa::prepare);
        qa.pause("settle terrain", 50);
        qa.then("landscape", () -> ShortQa.resizeFrame(1920, 1080));
        qa.step("equip Guardian", () -> equip(qa), () -> attacker != null && qa.ticks() >= 60, 300);
        qa.step("record hit", () -> begin("guardian"), () -> combat(qa.ticks()), 250);
        qa.then("save encounter", () -> {
            CLIENT.options.keyUse.setDown(false);
            finish(qa);
            InWorldQa.onServerPlayer(player -> {
                guardian = null;
                EffectEngine.refresh(player);
                attacker.discard();
            });
            InWorldQa.command("tick rate 20");
            InWorldQa.command("gamemode creative");
            InWorldQa.command("celestialskilltree player @s points add " + POINTS);
            CLIENT.options.hideGui = true;
        });
        qa.waitFor("bank route points", () -> state().availablePoints() >= POINTS, 180);
        qa.step("choose Berserker", () -> {
            var screen = new SkillTreeScreen();
            CLIENT.setScreen(screen);
            VisualQa.hideTutorial();
            TreeScreenQa.hoverNothing(screen);
            TreeScreenQa.setup(screen, List.of(START), false, false);
            TreeScreenQa.confirm(screen);
        }, () -> state().isAllocated(START) && !ClientSkillState.requestInFlight(), 160);
        qa.then("measure routes", () -> openRoute(qa));
        qa.pause("settle chart", 110);
        qa.step("record route", () -> begin("route"), () -> elapsed() >= 2.5 + route.size() * 0.16, 600);
        qa.then("check route", () -> {
            finish(qa);
            qa.expect("route learned", route.stream().allMatch(state()::isAllocated));
            qa.note("points spent " + (POINTS - state().availablePoints()));
            qa.expect("Guardian effect " + outcome, passed);
        });
        qa.whenFinished(() -> CLIENT.options.keyUse.setDown(false));
        qa.whenFinished(CLIENT::stop);
        return qa;
    }

    private static PlayerSkillState state() {
        return ClientSkillState.state().orElseThrow();
    }

    private static void prepare() {
        MediaQa.setUpCamera();
        CLIENT.options.hideGui = false;
        CLIENT.options.fov().set(73);
        CLIENT.options.bobView().set(false);
        InWorldQa.command("time set 12900");
        InWorldQa.command("gamerule doMobLoot false");
        InWorldQa.command("gamerule announceAdvancements false");
        InWorldQa.command("gamerule naturalRegeneration false");
        InWorldQa.command("tp @s 0.5 73 -1.5 0 0");
        InWorldQa.onServerPlayer(player -> {
            LegendarySet arena = new LegendarySet(player.serverLevel(), new BlockPos(0, 70, 0));
            arena.clear();
            arena.ruins();
        });
    }

    private static void equip(QaScript qa) {
        var graph = ClientSkillState.graph().orElseThrow();
        SkillNodeDefinition skill = graph.nodes().values().stream()
                .filter(n -> n.type() == NodeType.LEGENDARY && n.sector().equals("celestialskilltree:guardian"))
                .findFirst().orElseThrow();
        block = skill.effects().stream().anyMatch(e -> e instanceof SkillEffect.Special s
                && s.kind().equals("block_absorption"));
        qa.note(SEED + " " + SkillTexts.name(skill).getString() + " " + skill.effects());
        InWorldQa.command("gamemode survival");
        InWorldQa.command("tick rate 8");
        InWorldQa.onServerPlayer(player -> {
            player.connection.teleport(0.5, 70, -1.5, 0, 5);
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            guardian = skill.id();
            BorrowedNodes.registerLender(who -> who == player && guardian != null ? List.of(guardian) : List.of());
            EffectEngine.refresh(player);
            attacker = spawn(player);
        });
    }

    private static Zombie spawn(ServerPlayer player) {
        Zombie zombie = new Zombie(player.serverLevel());
        zombie.moveTo(0.5, 70, 2.8, 180, 0);
        zombie.setYHeadRot(180);
        zombie.setNoAi(true);
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        zombie.setHealth(6);
        player.serverLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static boolean combat(int tick) {
        if (tick == 8) {
            InWorldQa.onServerPlayer(player -> {
                attacker.setNoAi(false);
                attacker.setTarget(player);
            });
        }
        if (block && tick >= 17 && tick < 74) {
            CLIENT.options.keyUse.setDown(true);
        }
        if (tick == 74) {
            CLIENT.options.keyUse.setDown(false);
            InWorldQa.onServerPlayer(player -> {
                outcome = "health " + player.getHealth() + ", absorption " + player.getAbsorptionAmount()
                        + ", enemy " + attacker.getHealth() + ", active " + EffectEngine.build(player).specials();
                passed = block ? player.getAbsorptionAmount() > 0 && player.getHealth() == 20
                        : !attacker.isAlive() && player.getHealth() < 20 && player.isAlive();
            });
        }
        return tick >= COMBAT_TICKS && outcome != null;
    }

    private static void openRoute(QaScript qa) {
        var graph = ClientSkillState.graph().orElseThrow();
        var path = PathFinder.route(graph, state(), List.of(), END).filter(PathFinder.Route::valid).orElseThrow();
        route = new ArrayList<>();
        route.add(START);
        route.addAll(path.newNodes());
        qa.note(SEED + " " + route.size() + " nodes, path cost " + path.cost());
        var screen = (SkillTreeScreen) CLIENT.screen;
        TreeScreenQa.setup(screen, path.newNodes(), false, false);
        view = TreeScreenQa.framing(screen, route, 210);
        TreeScreenQa.show(screen, follow(0));
    }

    private static TreeScreenQa.View follow(double seconds) {
        double end = route.size() - 1;
        double step = (seconds - 0.85) / 0.16;
        double x = 0;
        double y = 0;
        var nodes = ClientSkillState.graph().orElseThrow().nodes();
        for (int offset = -3; offset <= 3; offset++) {
            double at = Math.clamp(step + offset, 0, end);
            int index = Math.min((int) at, route.size() - 2);
            var a = nodes.get(route.get(index)).position();
            var b = nodes.get(route.get(index + 1)).position();
            x += a.x() + (b.x() - a.x()) * (at - index);
            y += a.y() + (b.y() - a.y()) * (at - index);
        }
        var near = new TreeScreenQa.View(0.89, x / 7, y / 7);
        return near.towards(view, CubicBezier.GEO_ALL_DAY.ease(Math.clamp((step - end + 3) / 10, 0, 1)));
    }

    private static void begin(String shot) {
        CLIENT.gui.getChat().clearMessages(false);
        firstTick = CLIENT.player.tickCount;
        String name = SEED.replaceAll("[^A-Za-z0-9_-]", "-");
        recorder = new ShortRecorder(ChartRecording.folder().resolve(name + "-" + shot), 1920, 1080);
        startNanos = System.nanoTime();
    }

    private static void finish(QaScript qa) {
        var take = recorder;
        recorder = null;
        qa.note("saved " + take.finish());
    }

    private static double elapsed() {
        if (view != null) {
            return (System.nanoTime() - startNanos) / 1e9;
        }
        return (CLIENT.player.tickCount - firstTick + CLIENT.getTimer().getGameTimeDeltaPartialTick(false)) / 20.0;
    }

    @SubscribeEvent
    public static void stopAfterBlock(ServerTickEvent.Post event) {
        if (block && attacker != null && !attacker.isNoAi() && attacker.getTarget() instanceof ServerPlayer player
                && player.getAbsorptionAmount() > 0) {
            attacker.setNoAi(true);
        }
    }

    @SubscribeEvent
    public static void before(RenderFrameEvent.Pre event) {
        if (recorder == null) {
            return;
        }
        CLIENT.getToasts().clear();
        if (view != null && CLIENT.screen instanceof SkillTreeScreen screen) {
            if (!confirmed && elapsed() >= 0.8) {
                confirmed = true;
                TreeScreenQa.confirm(screen);
            }
            TreeScreenQa.show(screen, follow(elapsed()));
        }
    }

    @SubscribeEvent
    public static void after(RenderFrameEvent.Post event) {
        if (recorder != null) {
            recorder.capture(elapsed());
        }
    }

    @SubscribeEvent
    public static void sound(PlaySoundEvent event) {
        if (recorder != null && event.getSound() != null) {
            recorder.hear(elapsed(), event.getSound(), CLIENT.gameRenderer.getMainCamera().getPosition());
        }
    }
}
