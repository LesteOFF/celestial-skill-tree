package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.tetra.TetraCompat;
import dev.lesteoff.celestialskilltree.effects.WeaponClasses;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class TetraGameTests {
    private TetraGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded(TetraCompat.MOD_ID)) {
            GameTestSelection.register(event, TetraGameTests.class);
        }
    }

    private static ItemStack item(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(TetraCompat.MOD_ID, name)));
    }

    private static void install(ItemStack stack, String slot, String module, String variant) {
        stack.getOrCreateTag().putString(slot, module);
        stack.getOrCreateTag().putString(module + "_material", variant);
    }

    private static ItemStack doubleHeaded(String left, String right) {
        ItemStack stack = item("modular_double");
        install(stack, "double/head_left", "double/" + left + "_left", left + "/iron");
        install(stack, "double/head_right", "double/" + right + "_right", right + "/iron");
        install(stack, "double/handle", "double/basic_handle", "basic_handle/stick");
        return stack;
    }

    private static ItemStack sword(String blade) {
        ItemStack stack = item("modular_sword");
        install(stack, "sword/blade", "sword/" + blade, blade + "/iron");
        install(stack, "sword/hilt", "sword/basic_hilt", "basic_hilt/stick");
        return stack;
    }

    private static ItemStack singleHeaded(String head) {
        ItemStack stack = item("modular_single");
        install(stack, "single/head", "single/" + head, head + "/iron");
        install(stack, "single/handle", "single/basic_handle", "basic_handle/stick");
        return stack;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void miningSpeedFollowsTheInstalledHeads(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer miner = scenario.blankPlayer();
            miner.setItemInHand(InteractionHand.MAIN_HAND, doubleHeaded("basic_pickaxe", "butt"));
            scenario.near(2, ModularGearGameTests.speedGain(miner, Blocks.STONE.defaultBlockState()), "pickaxe gain on stone");
            scenario.near(1, ModularGearGameTests.speedGain(miner, Blocks.DIRT.defaultBlockState()), "pickaxe gain on dirt");
            scenario.near(1, ModularGearGameTests.speedGain(miner, Blocks.OAK_LOG.defaultBlockState()), "pickaxe gain on a log");
            miner.setItemInHand(InteractionHand.MAIN_HAND, doubleHeaded("basic_axe", "butt"));
            scenario.near(2, ModularGearGameTests.speedGain(miner, Blocks.OAK_LOG.defaultBlockState()), "axe gain on a log");
            miner.setItemInHand(InteractionHand.MAIN_HAND, singleHeaded("basic_shovel"));
            scenario.near(2, ModularGearGameTests.speedGain(miner, Blocks.DIRT.defaultBlockState()), "shovel gain on dirt");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void weaponClassFollowsTheInstalledHeads(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            for (String blade : new String[]{"basic_blade", "short_blade", "machete", "throwing_knife"}) {
                expectClass(scenario, sword(blade), true, false, blade);
            }
            expectClass(scenario, sword("heavy_blade"), false, true, "heavy_blade");
            expectClass(scenario, singleHeaded("spearhead"), false, true, "spearhead");
            expectClass(scenario, singleHeaded("trident"), false, true, "trident");
            expectClass(scenario, singleHeaded("basic_shovel"), false, false, "basic_shovel");
            expectClass(scenario, doubleHeaded("basic_axe", "butt"), false, true, "axe");
            expectClass(scenario, doubleHeaded("basic_pickaxe", "basic_hammer"), false, true, "pickaxe with a hammer head");
            expectClass(scenario, doubleHeaded("basic_pickaxe", "butt"), false, false, "pickaxe");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void bowsAndCrossbowsAreTagged(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.check(item("modular_bow").is(ModTags.BOWS), "the Tetra bow is a bow");
            scenario.check(item("modular_crossbow").is(ModTags.itemTag("celestialskilltree:crossbows")), "the Tetra crossbow is a crossbow");
        });
    }

    private static void expectClass(Scenario scenario, ItemStack stack, boolean light, boolean heavy, String name) {
        scenario.same(light, WeaponClasses.isLight(stack), name + " is light");
        scenario.same(heavy, WeaponClasses.isHeavy(stack), name + " is heavy");
    }
}
