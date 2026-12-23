package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import dev.lesteoff.celestialskilltree.server.LifecycleEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class SevereBugGameTests {
    private static final String RELOAD_BATCH = "editor_reload";
    private static final String HUB_FILE = "classes/new_class.json";
    private static final String HAND_MADE_FILE = "classes/extra.json";
    private static final int OWNER_LEVEL = 4;

    private SevereBugGameTests() {
    }

    private static void equip(Scenario scenario, ServerPlayer player, List<SkillEffect> effects) {
        EffectEngine.apply(player, CompiledBuild.compile(scenario.graph(), new PlayerSkillState(), Map.of("celestialskilltree:test/bonus", effects)));
    }

    private static void equipLegendary(Scenario scenario, ServerPlayer player, String id) {
        equip(scenario, player, RealTree.catalog(scenario.server(), RealTree.EVERY_MOD).legendaries().get(id).skill().effects());
    }

    private static List<SkillEffect> effects(String json) {
        JsonObject owner = JsonParser.parseString("{'effects':[" + json + "]}").getAsJsonObject();
        return new EffectParser(KnownIds.PERMISSIVE).parseAll(new JsonFields(owner, "test", "", new ValidationReport()));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void healthAboveTheVanillaMaximumSurvivesALogin(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            CompoundTag saved = player.saveWithoutId(new CompoundTag());
            saved.putFloat("Health", 30f);
            player.load(saved);
            scenario.near(20.0, player.getHealth(), "vanilla cuts the saved health");
            Scenario.set(player, Attributes.MAX_HEALTH, 40.0);
            LifecycleEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
            scenario.near(30.0, player.getHealth(), "the saved health is back");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void conditionalRegenerationKeepsCountingDown(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:guardian/fortress");
            player.setShiftKeyDown(true);
            EffectEngine.updateConditionals(player);
            MobEffectInstance regeneration = player.getEffect(MobEffects.REGENERATION);
            scenario.check(regeneration != null, "Regeneration while sneaking");
            int given = regeneration.getDuration();
            for (int tick = 0; tick < 20; tick++) {
                regeneration.tick(player, () -> { });
            }
            EffectEngine.updateConditionals(player);
            scenario.same(given - 20, player.getEffect(MobEffects.REGENERATION).getDuration(), "the countdown is not restarted every second");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void piercingLightLetsTheTridentBePickedUp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:marksman/piercing_light");
            ThrownTrident trident = scenario.track(new ThrownTrident(scenario.level(), player, new ItemStack(Items.TRIDENT)));
            trident.pickup = AbstractArrow.Pickup.ALLOWED;
            scenario.level().addFreshEntity(trident);
            scenario.same(AbstractArrow.Pickup.ALLOWED, trident.pickup, "the trident can be picked up");
            Arrow arrow = scenario.track(new Arrow(scenario.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)));
            arrow.pickup = AbstractArrow.Pickup.ALLOWED;
            scenario.level().addFreshEntity(arrow);
            scenario.same(AbstractArrow.Pickup.CREATIVE_ONLY, arrow.pickup, "the free arrow cannot");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void lightningAddsToTheHitThatCalledIt(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, effects("{'type':'trigger','trigger':'on_full_charge_hit','cooldown_ticks':20,'action':{'type':'smite_target','amount':3}}"));
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
            Arrow arrow = scenario.track(new Arrow(scenario.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)));
            arrow.setCritArrow(true);
            float dealt = Scenario.strike(target, player.damageSources().arrow(arrow, player), 3f);
            scenario.near(6.0, dealt, "the hit and the lightning both count");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theCraftingGridNeverMultipliesFood(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = scenario.blankPlayer();
            equipLegendary(scenario, cook, "celestialskilltree:colonist/master_chef");
            for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE)) {
                cook.getInventory().clearContent();
                cook.inventoryMenu.setCarried(ItemStack.EMPTY);
                cook.inventoryMenu.getSlot(InventoryMenu.CRAFT_SLOT_START).set(new ItemStack(Items.DRIED_KELP_BLOCK));
                cook.inventoryMenu.clicked(InventoryMenu.RESULT_SLOT, 0, click, cook);
                int kelp = cook.getInventory().countItem(Items.DRIED_KELP) + cook.inventoryMenu.getCarried().getCount();
                scenario.same(9, kelp, "dried kelp from one block with " + click);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aMachineCannotUseAStarFragment(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            FakePlayer machine = FakePlayerFactory.getMinecraft(scenario.level());
            machine.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAR_FRAGMENT.get()));
            ModItems.STAR_FRAGMENT.get().use(scenario.level(), machine, InteractionHand.MAIN_HAND);
            scenario.same(1, machine.getMainHandItem().getCount(), "the fragment is kept");
            machine.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 2400)
    public static void applyingKeepsHandMadeClassFiles(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            TreeFolderGameTests.deleteRecursively(pack);
            ServerPlayer player = scenario.player();
            scenario.server().getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), OWNER_LEVEL, false));
            try {
                TreeFolderGameTests.writeRawFiles(pack, HandTreeConversion.fromScratch());
                Files.writeString(pack.resolve(HAND_MADE_FILE), """
                        {"nodes": [{"id": "celestialskilltree:boss", "kind": "minor", "class": "celestialskilltree:new_class", "position": [40, 0],
                          "name": "Boss", "icon": "minecraft:nether_star", "cost": 1, "effects": []}],
                         "links": [{"a": "celestialskilltree:new_class/hub", "b": "celestialskilltree:boss"}]}
                        """);
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            scenario.check(EditorSessions.claim(player).isEmpty(), "holds the editor");
            EditorDocument document = TreeFolder.currentDocument(scenario.server()).orElseThrow();
            document.apply(new EditorOperation.SetField(HUB_FILE, "/nodes/0/name", new JsonPrimitive("Renamed")));
            int revision = SkillTreeManager.revision();
            Payloads.EditorResult result = EditorSessions.apply(player, new Payloads.EditorApply(UUID.randomUUID(), revision,
                    EditorCodec.pack(EditorDocument.toText(document.changedFiles()))));
            boolean kept = Files.isRegularFile(pack.resolve(HAND_MADE_FILE));
            whenReloaded(scenario, result.ok() ? revision : -1, () -> {
                EditorSessions.release(player);
                scenario.server().getPlayerList().getOps().remove(player.getGameProfile());
                TreeFolderGameTests.deleteRecursively(pack);
                TreeFolderGameTests.deleteRecursively(TreeFolder.backups());
                WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
                TreeFolderGameTests.whenDone(scenario, TreeFolderGameTests.reload(scenario.server()), () -> {
                    scenario.check(result.ok(), "applied: " + result.errors());
                    scenario.check(kept, "the hand-made file is still there");
                });
            });
        });
    }

    private static void whenReloaded(Scenario scenario, int oldRevision, Runnable next) {
        if (SkillTreeManager.revision() != oldRevision) {
            next.run();
        } else {
            scenario.nextTick(() -> whenReloaded(scenario, oldRevision, next));
        }
    }
}
