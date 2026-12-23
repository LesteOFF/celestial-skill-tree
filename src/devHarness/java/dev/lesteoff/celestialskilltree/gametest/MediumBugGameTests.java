package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.block.XpBasinBlockEntity;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.OwnQuality;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModBlocks;
import dev.lesteoff.celestialskilltree.registry.ModDataComponents;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import dev.lesteoff.celestialskilltree.server.FallenStars;
import dev.lesteoff.celestialskilltree.server.SkillRequests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class MediumBugGameTests {
    private static final String RELOAD_BATCH = "editor_broken_file";
    private static final String GUARDIAN_HUB = "guardian/hub";
    private static final String GATEKEEPER = "guardian/gatekeeper";
    private static final String LAST_BASTION = "celestialskilltree:guardian/last_bastion";
    private static final String FINAL_FLOURISH = "celestialskilltree:duelist/final_flourish";
    private static final int BLOWS_PAST_ANY_CHANCE_CAP = 60;
    private static final int OWNER_LEVEL = 4;
    private static final int FURNACE_RESULT = 2;

    private MediumBugGameTests() {
    }

    private static void equip(Scenario scenario, ServerPlayer player, List<SkillEffect> effects) {
        EffectEngine.apply(player, CompiledBuild.compile(scenario.graph(), new PlayerSkillState(), Map.of("celestialskilltree:test/bonus", effects)));
    }

    private static List<SkillEffect> effects(String json) {
        JsonObject owner = JsonParser.parseString("{'effects':[" + json + "]}").getAsJsonObject();
        return new EffectParser(KnownIds.PERMISSIVE).parseAll(new JsonFields(owner, "test", "", new ValidationReport()));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aMagicBonusCountsForMagicDamage(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, effects("{'type':'damage_modifier','direction':'dealt','scope':'magic','amount':0.5}"));
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            scenario.near(6.0, Scenario.strike(target, player.damageSources().indirectMagic(player, player), 4f), "magic damage with +50%");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aBonusToEveryWeaponLeavesMagicAlone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, effects("{'type':'damage_modifier','direction':'dealt','scope':'all','amount':0.5}"));
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            scenario.near(4.0, Scenario.strike(target, player.damageSources().indirectMagic(player, player), 4f), "magic damage");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void turtleMasterNeverMakesThePlayerImmortal(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            List<SkillEffect> both = new ArrayList<>(catalog.legendaries().get("celestialskilltree:arcanist/perpetual_brew").skill().effects());
            both.addAll(catalog.legendaries().get("celestialskilltree:arcanist/double_dose").skill().effects());
            equip(scenario, player, both);
            ItemStack turtleMaster = PotionContents.createItemStack(Items.POTION, Potions.STRONG_TURTLE_MASTER);
            PotionContents contents = turtleMaster.get(DataComponents.POTION_CONTENTS);
            contents.forEachEffect(effect -> player.addEffect(new MobEffectInstance(effect)));
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, turtleMaster, 0, new ItemStack(Items.GLASS_BOTTLE)));
            MobEffectInstance resistance = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
            scenario.check(resistance != null, "Resistance from the potion");
            scenario.same(3, resistance.getAmplifier(), "Resistance stops at level IV");
            scenario.check(!resistance.isInfiniteDuration(), "Resistance runs out");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aBurstSparesPeacefulAnimals(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.setPos(scenario.center());
            equip(scenario, player, effects("{'type':'trigger','trigger':'on_crit','cooldown_ticks':20,'action':{'type':'burst','amount':4}}"));
            Cow bystander = scenario.mob(EntityType.COW);
            Cow provoked = scenario.mob(EntityType.COW);
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            provoked.setLastHurtByMob(player);
            Triggers.fire(player, "on_crit", scenario.mob(EntityType.ZOMBIE));
            scenario.near(bystander.getMaxHealth(), bystander.getHealth(), "health of a cow nobody touched");
            scenario.check(isHurt(provoked), "an animal the player is fighting is hurt");
            scenario.check(isHurt(enemy), "a zombie is hurt");
        });
    }

    private static boolean isHurt(LivingEntity entity) {
        return entity.getHealth() < entity.getMaxHealth();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aFullInventoryNeverDrawsStars(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = scenario.blankPlayer();
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            fillInventory(cook, new ItemStack(Items.STONE, 64));
            FurnaceMenu furnace = furnaceWith(cook, 8);
            furnace.clicked(FURNACE_RESULT, 0, ClickType.QUICK_MOVE, cook);
            ItemStack left = furnace.getSlot(FURNACE_RESULT).getItem();
            scenario.same(8, left.getCount(), "steak that did not fit");
            scenario.check(!left.has(ModDataComponents.COOKED), "no star is drawn while nothing can be taken");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void foodLeftBehindIsNotDrawnTwice(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (OwnQuality.deferredToQualityFood()) {
                return;
            }
            ServerPlayer cook = scenario.blankPlayer();
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 0.0);
            fillInventory(cook, new ItemStack(Items.STONE, 64));
            cook.getInventory().setItem(0, new ItemStack(Items.COOKED_BEEF, 63));
            FurnaceMenu furnace = furnaceWith(cook, 8);
            furnace.clicked(FURNACE_RESULT, 0, ClickType.QUICK_MOVE, cook);
            ItemStack left = furnace.getSlot(FURNACE_RESULT).getItem();
            scenario.same(7, left.getCount(), "steak that did not fit");
            scenario.same(new CookedFood(0, List.of()), left.get(ModDataComponents.COOKED), "the rest already had its draw");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            cook.getInventory().setItem(0, ItemStack.EMPTY);
            furnace.clicked(FURNACE_RESULT, 0, ClickType.QUICK_MOVE, cook);
            scenario.same(0, cook.getInventory().items.stream().filter(stack -> stack.is(Items.COOKED_BEEF))
                    .mapToInt(stack -> stack.get(ModDataComponents.COOKED).quality()).sum(), "stars after the second click");
        });
    }

    private static void fillInventory(ServerPlayer player, ItemStack stack) {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().setItem(slot, stack.copy());
        }
    }

    private static FurnaceMenu furnaceWith(ServerPlayer cook, int steaks) {
        SimpleContainer content = new SimpleContainer(3);
        content.setItem(FURNACE_RESULT, new ItemStack(Items.COOKED_BEEF, steaks));
        return new FurnaceMenu(1, cook.getInventory(), content, new SimpleContainerData(4));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theDeadCannotBuyPoints(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.setExperienceLevels(60);
            player.setHealth(0f);
            buyOnePoint(player);
            scenario.same(0, ModAttachments.state(player).purchasedPoints(), "points bought while dead");
            scenario.same(60, player.experienceLevel, "levels kept");
            player.setHealth(player.getMaxHealth());
            buyOnePoint(player);
            scenario.same(1, ModAttachments.state(player).purchasedPoints(), "points bought while alive");
        });
    }

    private static void buyOnePoint(ServerPlayer player) {
        IPayloadContext context = (IPayloadContext) Proxy.newProxyInstance(MediumBugGameTests.class.getClassLoader(),
                new Class<?>[]{IPayloadContext.class}, (proxy, method, arguments) -> method.getName().equals("player") ? player : null);
        SkillRequests.onBuyPoint(new Payloads.BuyPoint(UUID.randomUUID(), ModAttachments.state(player).stateRevision(), 1), context);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aStarLostInTheVoidComesBackAfterRespawning(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = scenario.blankPlayer();
            scenario.learn(owner, GUARDIAN_HUB, GATEKEEPER);
            owner.setPos(scenario.center().x, scenario.level().getMinBuildHeight() - 70, scenario.center().z);
            scenario.check(FallenStars.drop(owner).isEmpty(), "nothing is dropped into the void");
            ServerPlayer respawned = scenario.respawn(owner);
            scenario.same(1, respawned.getInventory().countItem(ModItems.FALLEN_STAR.get()), "fallen stars after respawning");
            ServerPlayer again = scenario.respawn(respawned);
            scenario.same(0, again.getInventory().countItem(ModItems.FALLEN_STAR.get()), "the star is handed over only once");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = RELOAD_BATCH)
    public static void aBrokenTreeFileIsNeverReplaced(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            TreeFolderGameTests.deleteRecursively(pack);
            ServerPlayer player = scenario.player();
            scenario.server().getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), OWNER_LEVEL, false));
            String broken = "{ \"schema_version\": 1,, }";
            try {
                Files.createDirectories(pack);
                Files.writeString(pack.resolve(HandTreeJson.TREE_FILE), broken);
                scenario.check(EditorSessions.claim(player).isEmpty(), "holds the editor");
                boolean reloaded = EditorSessions.reload(player);
                boolean stillHeld = EditorSessions.holds(player);
                Payloads.EditorResult result = EditorSessions.apply(player, new Payloads.EditorApply(UUID.randomUUID(), SkillTreeManager.revision(),
                        EditorCodec.pack(Map.of(HandTreeJson.TREE_FILE, "{}"))));
                String onDisk = Files.readString(pack.resolve(HandTreeJson.TREE_FILE));
                scenario.check(!reloaded, "the reload is refused");
                scenario.check(stillHeld, "the editor stays open");
                scenario.same(List.of(EditorSessions.BROKEN_FILES), result.errors(), "why Apply is refused");
                scenario.same(broken, onDisk, "the file on disk");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            } finally {
                EditorSessions.release(player);
                scenario.server().getPlayerList().getOps().remove(player.getGameProfile());
                TreeFolderGameTests.deleteRecursively(pack);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void onlyOneSkillIsSpentToSurvive(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            EffectEngine.apply(player, CompiledBuild.compile(scenario.graph(), new PlayerSkillState(), Map.of(
                    LAST_BASTION, catalog.legendaries().get(LAST_BASTION).skill().effects(),
                    "celestialskilltree:test/second_life", effects("{'type':'trigger','trigger':'celestialskilltree:on_fatal_blow',"
                            + "'cooldown_ticks':6000,'action':{'type':'cheat_death','amount':6}}"))));
            for (int blow = 1; blow <= 2; blow++) {
                player.setHealth(0f);
                Triggers.fire(player, Triggers.ON_FATAL_BLOW, null);
                scenario.check(player.getHealth() > 0, "fatal blow " + blow + " is survived");
            }
            player.setHealth(0f);
            Triggers.fire(player, Triggers.ON_FATAL_BLOW, null);
            scenario.same(0f, player.getHealth(), "both skills are spent on the third blow");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theBlinkOnlyLandsNearbyOnSafeGround(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, effects("{'type':'trigger','trigger':'on_hurt','cooldown_ticks':0,'action':{'type':'blink_behind_target'}}"));
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            BlockPos floor = target.blockPosition().below();
            Vec3 start = target.position().add(0, 0, 3);
            Map<BlockPos, BlockState> before = new HashMap<>();
            BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(3, 3, 3))
                    .forEach(pos -> before.put(pos.immutable(), scenario.level().getBlockState(pos)));
            try {
                scenario.check(!blinks(player, target, target.position().add(0, 0, 40)), "no blink to a target 40 blocks away");
                fill(scenario, before, floor, Blocks.AIR.defaultBlockState());
                scenario.check(!blinks(player, target, start), "no blink into the air");
                fill(scenario, before, floor, Blocks.LAVA.defaultBlockState());
                scenario.check(!blinks(player, target, start), "no blink over lava");
                fill(scenario, before, floor, Blocks.STONE.defaultBlockState());
                scenario.check(blinks(player, target, start), "blinks onto solid ground");
            } finally {
                before.forEach((pos, state) -> scenario.level().setBlock(pos, state, Block.UPDATE_CLIENTS));
            }
        });
    }

    private static void fill(Scenario scenario, Map<BlockPos, BlockState> area, BlockPos floor, BlockState ground) {
        area.keySet().forEach(pos -> scenario.level().setBlock(pos, pos.getY() == floor.getY() ? ground : Blocks.AIR.defaultBlockState(),
                Block.UPDATE_CLIENTS));
    }

    private static boolean blinks(ServerPlayer player, LivingEntity target, Vec3 from) {
        player.setPos(from);
        Triggers.fire(player, "on_hurt", target);
        return player.position().distanceTo(from) > 0.1;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aBrokenCondenserKeepsItsExperience(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            BlockPos pos = BlockPos.containing(scenario.center());
            BlockState condenser = ModBlocks.STELLAR_CONDENSER.get().defaultBlockState();
            BlockState before = scenario.level().getBlockState(pos);
            try {
                scenario.level().setBlockAndUpdate(pos, condenser);
                XpBasinBlockEntity basin = (XpBasinBlockEntity) scenario.level().getBlockEntity(pos);
                scenario.check(!drop(scenario, player, pos).has(DataComponents.BLOCK_ENTITY_DATA), "an empty condenser drops a plain item");
                basin.tank().setFluid(new FluidStack(Fluids.WATER, 3000));
                ItemStack dropped = drop(scenario, player, pos);
                scenario.level().removeBlock(pos, false);
                scenario.level().setBlockAndUpdate(pos, condenser);
                BlockItem.updateCustomBlockEntityTag(scenario.level(), null, pos, dropped);
                XpBasinBlockEntity placed = (XpBasinBlockEntity) scenario.level().getBlockEntity(pos);
                scenario.same(3000L, placed.absorbedMb() + placed.tank().getFluidAmount(), "liquid experience after moving the condenser");
            } finally {
                scenario.level().setBlockAndUpdate(pos, before);
            }
        });
    }

    private static ItemStack drop(Scenario scenario, ServerPlayer player, BlockPos pos) {
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        List<ItemStack> drops = Block.getDrops(scenario.level().getBlockState(pos), scenario.level(), pos,
                scenario.level().getBlockEntity(pos), player, pickaxe);
        scenario.same(1, drops.size(), "one item drops");
        return drops.getFirst();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void bloodForManaGivesTheManaItCharges(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (!ModList.get().isLoaded("irons_spellbooks")) {
                return;
            }
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, effects("{'type':'trigger','trigger':'celestialskilltree:on_mana_empty','cooldown_ticks':20,"
                    + "'action':{'type':'blood_for_mana','amount':60}}"));
            Object magicData = Reflection.callStatic("io.redspace.ironsspellbooks.api.magic.MagicData", "getPlayerMagicData", player);
            Reflection.call(magicData, "setMana", 20f);
            Reflection.call(magicData, "setMana", 0f);
            scenario.check(isHurt(player), "the mana costs health");
            scenario.after(5, () -> scenario.check((float) Reflection.call(magicData, "getMana") >= 60f,
                    "the mana arrives: " + Reflection.call(magicData, "getMana")));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void finalFlourishNeedsBetterCombat(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.check(!RealTree.catalog(scenario.server(), mod -> false).legendaries().containsKey(FINAL_FLOURISH), "not offered without the mod");
            scenario.check(RealTree.catalog(scenario.server(), "bettercombat"::equals).legendaries().containsKey(FINAL_FLOURISH), "offered with it");
            if (!ModList.get().isLoaded("bettercombat")) {
                return;
            }
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, RealTree.catalog(scenario.server(), RealTree.EVERY_MOD).legendaries().get(FINAL_FLOURISH).skill().effects());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            target.setHealth(500);
            int finishers = 0;
            for (int combo = 0; combo < 12; combo++) {
                target.removeAllEffects();
                ModAttachments.cooldowns(player).clear();
                Reflection.call(player, "setComboCount", combo);
                Scenario.strike(target, player.damageSources().playerAttack(player), 4f);
                finishers += target.hasEffect(MobEffects.WEAKNESS) ? 1 : 0;
            }
            scenario.check(finishers > 0 && finishers < 12, "only the last hit of a combo is a finisher: " + finishers + " of 12");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void treasureSensePaysOncePerPause(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, RealTree.catalog(scenario.server(), RealTree.EVERY_MOD).legendaries()
                    .get("celestialskilltree:artificer/treasure_sense").skill().effects());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            for (int block = 0; block < 25; block++) {
                breakStone(scenario, player);
            }
            int paid = player.totalExperience;
            scenario.same(4, paid, "experience from 25 blocks broken at once");
            scenario.after(45, () -> {
                breakStone(scenario, player);
                scenario.same(8, player.totalExperience, "experience after the pause");
            });
        });
    }

    private static void breakStone(Scenario scenario, ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(scenario.level(), player.blockPosition(), Blocks.STONE.defaultBlockState(), player));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void dodgesAndCriticalsStillActivateSkills(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, effects("{'type':'attribute','attribute':'celestialskilltree:dodge_chance','operation':'add_value','amount':1},"
                    + "{'type':'attribute','attribute':'celestialskilltree:crit_chance','operation':'add_value','amount':1},"
                    + "{'type':'trigger','trigger':'on_dodge','cooldown_ticks':0,'action':{'type':'self_effect','effect':'minecraft:speed','duration_ticks':100,'amplifier':0}},"
                    + "{'type':'trigger','trigger':'on_crit','cooldown_ticks':0,'action':{'type':'self_effect','effect':'minecraft:luck','duration_ticks':100,'amplifier':0}}"));
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            scenario.afterSpawnProtection(() -> {
                for (int blow = 0; blow < BLOWS_PAST_ANY_CHANCE_CAP; blow++) {
                    Scenario.strike(player, enemy.damageSources().mobAttack(enemy), 0.1f);
                    Scenario.strike(enemy, player.damageSources().playerAttack(player), 0.1f);
                }
                scenario.check(player.hasEffect(MobEffects.MOVEMENT_SPEED), "a dodge activates the skill");
                scenario.check(player.hasEffect(MobEffects.LUCK), "a critical hit activates the skill");
            });
        });
    }
}
