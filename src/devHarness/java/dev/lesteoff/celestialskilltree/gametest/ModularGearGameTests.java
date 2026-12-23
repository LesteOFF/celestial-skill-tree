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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class ModularGearGameTests {
    private static final String HEPHAESTUS = "hephaestus_tools";
    private static final String SILENT_GEAR = "silentgear";
    private static final String HEPHAESTUS_BUILDER = "com.titammods.hephaestus_tools.tools.nbt.ToolStack";
    private static final String HEPHAESTUS_MATERIAL = "com.titammods.hephaestus_tools.materials.MaterialId";
    private static final String SILENT_GEAR_PARTS = "net.silentchaos512.gear.setup.gear.PartTypes";
    private static final String SILENT_GEAR_RESOURCE = "net.silentchaos512.gear.api.util.DataResource";
    private static final double DOUBLED = 1.0;

    private ModularGearGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void miningSpeedReachesModularPickaxesOnlyOnStone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (ModList.get().isLoaded(HEPHAESTUS)) {
                Object iron = Reflection.callStatic(HEPHAESTUS_MATERIAL, "of", HEPHAESTUS, "iron");
                expectPickaxeGain(scenario, (ItemStack) Reflection.callStatic(HEPHAESTUS_BUILDER, "createTool",
                        item(HEPHAESTUS, "pickaxe"), List.of(iron, iron, iron)));
            }
            if (ModList.get().isLoaded(SILENT_GEAR)) {
                expectPickaxeGain(scenario, ironSilentGearPickaxe());
            }
            expectPickaxeGain(scenario, new ItemStack(Items.IRON_PICKAXE));
        });
    }

    private static ItemStack ironSilentGearPickaxe() {
        Item pickaxe = item(SILENT_GEAR, "pickaxe").getItem();
        Object mainPart = Reflection.call(Reflection.staticField(SILENT_GEAR_PARTS, "MAIN"), "get");
        Object iron = Reflection.callStatic(SILENT_GEAR_RESOURCE, "material", SILENT_GEAR + ":iron");
        Optional<?> head = (Optional<?>) Reflection.call(mainPart, "makeCompoundPart", Reflection.call(pickaxe, "getGearType"), iron);
        return (ItemStack) Reflection.call(pickaxe, "construct", List.of(head.orElseThrow()));
    }

    private static void expectPickaxeGain(Scenario scenario, ItemStack pickaxe) {
        ServerPlayer miner = scenario.blankPlayer();
        miner.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        scenario.near(2, speedGain(miner, Blocks.STONE.defaultBlockState()), pickaxe + " gain on stone");
        scenario.near(1, speedGain(miner, Blocks.DIRT.defaultBlockState()), pickaxe + " gain on dirt");
    }

    private static float speedGain(ServerPlayer miner, BlockState state) {
        Scenario.set(miner, ModAttributes.MINING_SPEED, 0);
        float plain = miner.getDigSpeed(state, null);
        Scenario.set(miner, ModAttributes.MINING_SPEED, DOUBLED);
        return miner.getDigSpeed(state, null) / plain;
    }

    private static ItemStack item(String mod, String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(mod, name)));
    }
}
