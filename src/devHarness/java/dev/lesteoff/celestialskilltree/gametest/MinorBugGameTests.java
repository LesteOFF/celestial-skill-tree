package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.graph.CommunityTier;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.CommunityTree;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import dev.lesteoff.celestialskilltree.server.FallenStars;
import dev.lesteoff.celestialskilltree.server.SkillRequests;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

@PrefixGameTestTemplate(false)
public final class MinorBugGameTests {
    private static final String TREE_BATCH = "minor_bugs_tree";
    private static final String SERVER_BATCH = "minor_bugs_server";
    private static final String GUARDIAN_HUB = "guardian/hub";
    private static final String CLASS_PATH = "classes/new_class.json";
    private static final int OWNER_LEVEL = 4;
    private static final int KEPT_BACKUPS = 10;
    private static final long PLENTY_OF_XP = 1_000_000_000L;

    private MinorBugGameTests() {
    }

    private static <T extends Event> void listening(Class<T> type, EventPriority priority, Consumer<T> listener, Runnable body) {
        NeoForge.EVENT_BUS.addListener(priority, false, type, listener);
        try {
            body.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    static int run(MinecraftServer server, String command) {
        AtomicInteger answer = new AtomicInteger();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withCallback((success, result) -> answer.set(result)),
                "celestialskilltree " + command);
        return answer.get();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anExecutedMobDiesOnlyOnce(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            MediumBugGameTests.equip(scenario, player, RealTree.catalog(scenario.server(), RealTree.EVERY_MOD).legendaries()
                    .get(Scenario.id("berserker/executioner")).skill().effects());
            Zombie boss = scenario.mob(EntityType.ZOMBIE);
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            boss.setHealth(20);
            AtomicInteger deaths = new AtomicInteger();
            listening(LivingDamageEvent.Pre.class, EventPriority.LOWEST, event -> {
                if (event.getEntity() == boss) {
                    event.setNewDamage(1);
                }
            }, () -> listening(LivingDeathEvent.class, EventPriority.NORMAL, event -> {
                if (event.getEntity() == boss) {
                    deaths.incrementAndGet();
                }
            }, () -> Scenario.strike(boss, player.damageSources().playerAttack(player), 5f)));
            scenario.check(boss.isDeadOrDying(), "the capped mob is executed");
            scenario.same(1, deaths.get(), "death events");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aConditionalBonusStopsAtTheLimit(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            double before = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double base = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
            String speed = "'attribute':'minecraft:generic.movement_speed','operation':'add_multiplied_base'";
            player.setShiftKeyDown(true);
            MediumBugGameTests.equip(scenario, player, MediumBugGameTests.effects("{'type':'attribute'," + speed + ",'amount':0.1},"
                    + "{'type':'conditional_attribute'," + speed + ",'amount':5.0,'condition':{'type':'sneaking'}}"));
            EffectEngine.updateConditionals(player);
            double limit = ServerConfig.CAP_MOVEMENT_SPEED.get() * ServerConfig.CAP_MULTIPLIER.get();
            scenario.near(before + base * limit, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed at the limit");
            player.setShiftKeyDown(false);
            EffectEngine.updateConditionals(player);
            scenario.check(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < before + base * limit, "the bonus ends with its condition");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = "minor_bugs_clock")
    public static void requestsKeepWorkingWhileTheWorldClockIsStopped(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            ServerLevelData clock = (ServerLevelData) scenario.level().getLevelData();
            long frozenAt = clock.getGameTime();
            for (int click = 0; click < ServerConfig.MAX_REQUESTS_PER_SECOND.get(); click++) {
                scenario.check(SkillRequests.withinRateLimit(player), "click " + click);
            }
            scenario.check(!SkillRequests.withinRateLimit(player), "too many clicks at once");
            scenario.after(SharedConstants.TICKS_PER_SECOND + 1, () -> {
                long now = clock.getGameTime();
                clock.setGameTime(frozenAt);
                boolean allowed = SkillRequests.withinRateLimit(player);
                clock.setGameTime(now);
                scenario.check(allowed, "allowed again a second later");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = SERVER_BATCH)
    public static void aDeathThatAnotherModCancelsDropsNoStar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(player, GUARDIAN_HUB, "guardian/gatekeeper");
            int learned = state.allocations().size();
            MediumBugGameTests.equip(scenario, player, List.of());
            player.setHealth(0);
            FallenStars.Mode before = ServerConfig.DROP_STAR_ON_DEATH.get();
            ServerConfig.DROP_STAR_ON_DEATH.set(FallenStars.Mode.ALWAYS);
            try {
                listening(LivingDeathEvent.class, EventPriority.LOW, event -> event.setCanceled(event.getEntity() == player),
                        () -> NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic())));
                scenario.same(learned, state.allocations().size(), "skills after a cancelled death");
                LivingDeathEvent real = NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
                scenario.check(!real.isCanceled(), "nobody cancels the second death");
                scenario.same(learned - 1, state.allocations().size(), "skills after a real death");
            } finally {
                ServerConfig.DROP_STAR_ON_DEATH.set(before);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = SERVER_BATCH)
    public static void setMaxNeverTakesPointsAway(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = ModAttachments.state(player);
            int limit = ServerConfig.POINT_LIMIT.get();
            Runnable setMax = () -> scenario.server().getCommands().performPrefixedCommand(
                    player.createCommandSourceStack().withPermission(OWNER_LEVEL), "celestialskilltree player @s points set max");
            setMax.run();
            scenario.same(limit, state.availablePoints(), "points of a new player");
            LedgerService.grant(state, 50, limit, true);
            setMax.run();
            scenario.same(limit + 50, state.availablePoints(), "points above the limit");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = SERVER_BATCH)
    public static void lightingEveryStarRespectsRivals(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.communityProgress(Map.of());
            List<CommunityTier> stars = CommunityTree.stars();
            int changed = run(scenario.server(), "world community set all " + PLENTY_OF_XP);
            Map<String, Long> progress = CommunityTree.progress(scenario.server());
            List<CommunityTier> lit = stars.stream().filter(star -> CommunityProgress.isLit(star, progress)).toList();
            scenario.check(lit.stream().noneMatch(star -> lit.stream().anyMatch(star::rivals)), "no two rivals are lit");
            scenario.same(lit.size(), changed, "stars the command counts");
            scenario.check(changed > 0 && changed < stars.size(), "only the rivals are left out: " + changed + " of " + stars.size());
            CommunityTier left = stars.stream().filter(star -> !lit.contains(star)).findFirst().orElseThrow();
            scenario.same(0, run(scenario.server(), "world community set " + left.id() + " " + PLENTY_OF_XP), "a single rival star");
        });
    }

    private static void editing(Scenario scenario, Consumer<ServerPlayer> body) {
        WorldBugGameTests.withHandTree(scenario, HandTreeConversion.fromScratch(), server -> {
            WorldBugGameTests.loadHandTree(server);
            ServerPlayer player = scenario.player();
            server.getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), OWNER_LEVEL, false));
            try {
                scenario.check(EditorSessions.toggle(player) && EditorSessions.holds(player), "the editor opens");
                body.accept(player);
            } finally {
                EditorSessions.release(player);
                server.getPlayerList().getOps().remove(player.getGameProfile());
                TreeFolderGameTests.deleteRecursively(TreeFolder.backups());
            }
        });
    }

    private static EditorDocument renamed(MinecraftServer server, String name) {
        EditorDocument document = TreeFolder.currentDocument(server).orElseThrow();
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/0/name", new JsonPrimitive(name)));
        return document;
    }

    private static Payloads.EditorResult applyName(ServerPlayer player, int revision, String name) {
        String file = renamed(player.server, name).toText().get(CLASS_PATH);
        return EditorSessions.apply(player, new Payloads.EditorApply(UUID.randomUUID(), revision, EditorCodec.pack(Map.of(CLASS_PATH, file))));
    }

    private static void editByHand(MinecraftServer server) {
        try {
            Files.writeString(TreeFolder.folder().resolve(CLASS_PATH), renamed(server, "By hand").toText().get(CLASS_PATH));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = TREE_BATCH)
    public static void aFileEditedByHandIsNotOverwritten(GameTestHelper helper) {
        Scenario.run(helper, scenario -> editing(scenario, player -> {
            scenario.check(applyName(player, SkillTreeManager.revision(), "First").ok(), "a normal apply works");
            scenario.check(applyName(player, SkillTreeManager.revision(), "Second").ok(), "and so does the next one");
            editByHand(player.server);
            Payloads.EditorResult refused = applyName(player, SkillTreeManager.revision(), "Third");
            scenario.same(List.of(EditorSessions.STALE), refused.errors(), "the reason");
            scenario.check(TreeFolder.currentDocument(player.server).orElseThrow().toText().get(CLASS_PATH).contains("By hand"), "the file is kept");
            scenario.check(applyName(player, Payloads.EditorApply.ANY_REVISION, "Third").ok(), "applying over it still works");
        }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = TREE_BATCH)
    public static void aReloadStoppedByADatapackIsReported(GameTestHelper helper) {
        Scenario.run(helper, scenario -> editing(scenario, player -> {
            try {
                Field pending = GeneratedTree.class.getDeclaredField("pending");
                pending.setAccessible(true);
                Object healthy = pending.get(null);
                try {
                    pending.set(null, withBrokenMigration(healthy));
                    Payloads.EditorResult result = applyName(player, SkillTreeManager.revision(), "Unloaded");
                    scenario.same(List.of(EditorSessions.NOT_LOADED), result.errors(), "the reason");
                    GeneratedTree.generateFor(player.server);
                    scenario.same(0, run(player.server, "validate"), "validate fails on a file that can't be read");
                    Path report = player.server.getWorldPath(LevelResource.ROOT).resolve(CelestialSkillTree.MODID).resolve("validate.txt");
                    scenario.check(Files.readString(report).contains("unreadable JSON"), "the full list is in the file");
                } finally {
                    pending.set(null, healthy);
                }
                scenario.check(applyName(player, SkillTreeManager.revision(), "Loaded").ok(), "works once the datapack is fixed");
                scenario.same(1, run(player.server, "validate"), "validate passes again");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(failure);
            }
        }));
    }

    private static Object withBrokenMigration(Object pending) throws ReflectiveOperationException {
        Object[] values = Stream.of(pending.getClass().getRecordComponents()).map(component -> {
            try {
                component.getAccessor().setAccessible(true);
                return component.getName().equals("readErrors") ? List.of("skill_migrations/a:b: unreadable JSON")
                        : component.getAccessor().invoke(pending);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(failure);
            }
        }).toArray();
        Constructor<?> constructor = pending.getClass().getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        return constructor.newInstance(values);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = TREE_BATCH)
    public static void resettingTheTreeKeepsACopy(GameTestHelper helper) {
        Scenario.run(helper, scenario -> editing(scenario, player -> {
            scenario.check(applyName(player, SkillTreeManager.revision(), "Made by hand").ok(), "the tree is saved");
            TreeFolderGameTests.deleteRecursively(TreeFolder.backups());
            run(player.server, "tree reset confirm");
            scenario.check(!Files.exists(TreeFolder.folder()), "the tree is gone");
            try (Stream<Path> copies = Files.list(TreeFolder.backups())) {
                Path copy = copies.findFirst().orElseThrow();
                scenario.check(Files.readString(copy.resolve(CLASS_PATH)).contains("Made by hand"), "the copy has the tree that was removed");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = TREE_BATCH)
    public static void aLockedOldBackupDoesNotStopTheSave(GameTestHelper helper) {
        Scenario.run(helper, scenario -> editing(scenario, player -> {
            try {
                for (int year = 0; year <= KEPT_BACKUPS; year++) {
                    Path old = TreeFolder.backups().resolve(String.valueOf(2000 + year));
                    Files.createDirectories(old);
                    Files.writeString(old.resolve(HandTreeJson.TREE_FILE), "{}");
                }
                Path oldest = TreeFolder.backups().resolve("2000");
                try (RandomAccessFile held = new RandomAccessFile(oldest.resolve(HandTreeJson.TREE_FILE).toFile(), "rw")) {
                    scenario.check(applyName(player, SkillTreeManager.revision(), "Saved").ok(), "the tree is saved");
                    scenario.check(!Files.exists(TreeFolder.backups().resolve("2001")), "the other old backup is still cleaned");
                }
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }));
    }
}
