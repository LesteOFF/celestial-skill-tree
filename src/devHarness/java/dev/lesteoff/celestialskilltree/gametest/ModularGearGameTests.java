package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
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
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class ModularGearGameTests {
    private static final String TINKERS = "tconstruct";
    private static final String SILENT_GEAR = "silentgear";
    private static final String TINKERS_BUILDER = "slimeknights.tconstruct.library.tools.helper.ToolBuildHandler";
    private static final String SILENT_GEAR_BUILDER = "net.silentchaos512.gear.util.GearGenerator";
    private static final int SILENT_GEAR_TIER = 2;
    private static final double DOUBLED = 1.0;

    private ModularGearGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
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
}
