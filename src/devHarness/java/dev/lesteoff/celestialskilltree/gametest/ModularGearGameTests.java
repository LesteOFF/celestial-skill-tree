package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.MiningEvents;
import dev.lesteoff.celestialskilltree.effects.WeaponClasses;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Predicate;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class ModularGearGameTests {
    private static final String TINKERS = "tconstruct";
    private static final String SILENT_GEAR = "silentgear";
    private static final String TINKERS_BUILDER = "slimeknights.tconstruct.library.tools.helper.ToolBuildHandler";
    private static final String SILENT_GEAR_BUILDER = "net.silentchaos512.gear.util.GearGenerator";
    private static final int SILENT_GEAR_TIER = 2;
    private static final double DOUBLED = 1.0;
    private static final Predicate<ItemStack> BOW = stack -> stack.is(ModTags.BOWS);
    private static final Predicate<ItemStack> CROSSBOW = stack -> stack.is(ModTags.itemTag("celestialskilltree:crossbows"));

    private ModularGearGameTests() {
    }

    @GameTest(template = Scenario.EMPTY)
    public static void tinkersToolsAreRecognized(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            expect(scenario, TINKERS, MiningEvents::isMiningTool, "pickaxe", "sledge_hammer", "vein_hammer", "mattock", "pickadze",
                    "excavator", "hand_axe", "broad_axe", "kama", "scythe", "melting_pan", "war_pick");
            expect(scenario, TINKERS, WeaponClasses::isLight, "dagger", "sword", "swasher");
            expect(scenario, TINKERS, WeaponClasses::isHeavy, "hand_axe", "broad_axe", "sledge_hammer", "scythe", "javelin");
            expect(scenario, TINKERS, BOW, "longbow");
            expect(scenario, TINKERS, CROSSBOW, "crossbow", "war_pick");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void silentGearToolsAreRecognized(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            expect(scenario, SILENT_GEAR, MiningEvents::isMiningTool, "pickaxe", "hammer", "prospector_hammer", "paxel", "shovel",
                    "excavator", "mattock", "axe", "saw", "hoe", "sickle", "shears");
            expect(scenario, SILENT_GEAR, WeaponClasses::isLight, "sword", "katana", "machete", "dagger", "knife");
            expect(scenario, SILENT_GEAR, WeaponClasses::isHeavy, "axe", "spear", "trident");
            expect(scenario, SILENT_GEAR, BOW, "bow");
            expect(scenario, SILENT_GEAR, CROSSBOW, "crossbow");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void miningSpeedReachesModularPickaxesOnlyOnStone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (ModList.get().isLoaded(TINKERS)) {
                expectPickaxeGain(scenario, (ItemStack) Reflection.callStatic(TINKERS_BUILDER, "buildItemRandomMaterials",
                        item(TINKERS, "pickaxe").getItem(), scenario.level().getRandom()));
            }
            if (ModList.get().isLoaded(SILENT_GEAR)) {
                expectPickaxeGain(scenario, (ItemStack) Reflection.callStatic(SILENT_GEAR_BUILDER, "create",
                        item(SILENT_GEAR, "pickaxe").getItem(), SILENT_GEAR_TIER));
            }
            expectPickaxeGain(scenario, new ItemStack(Items.IRON_PICKAXE));
        });
    }

    private static void expectPickaxeGain(Scenario scenario, ItemStack pickaxe) {
        ServerPlayer miner = scenario.blankPlayer();
        miner.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        scenario.near(2, speedGain(miner, Blocks.STONE.defaultBlockState()), pickaxe + " gain on stone");
        scenario.near(1, speedGain(miner, Blocks.DIRT.defaultBlockState()), pickaxe + " gain on dirt");
    }

    static float speedGain(ServerPlayer miner, BlockState state) {
        Scenario.set(miner, ModAttributes.MINING_SPEED, 0);
        float plain = miner.getDigSpeed(state, null);
        Scenario.set(miner, ModAttributes.MINING_SPEED, DOUBLED);
        return miner.getDigSpeed(state, null) / plain;
    }

    private static ItemStack item(String mod, String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(mod, name)));
    }

    private static void expect(Scenario scenario, String mod, Predicate<ItemStack> recognized, String... names) {
        if (ModList.get().isLoaded(mod)) {
            List<String> missed = List.of(names).stream().filter(name -> !recognized.test(item(mod, name))).toList();
            scenario.check(missed.isEmpty(), mod + " items not recognized: " + missed);
        }
    }
}
