package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.IntStream;

@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = CelestialSkillTree.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class UltimineGameTests {
    private static final String ULTIMINE = "ftbultimine";
    private static final String RIGHT_CLICK_BATCH = "ultimine_right_click";
    private static final String BREAK_BATCH = "ultimine_break";
    private static final BlockPos CLICKED = Scenario.CENTER;
    private static final BlockPos YOUNG_CROP = Scenario.CENTER.east(6);
    private static final int FIELD_REACH = 3;
    private static final int LEAST_BONEMEAL_GROWTH = 2;
    private static final int MOST_BONEMEAL_GROWTH = 5;
    private static final int TICKS_WATCHED = 5;
    private static final float LOOKING_DOWN = 90f;

    private UltimineGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded(ULTIMINE)) {
            GameTestSelection.register(event, UltimineGameTests.class);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = RIGHT_CLICK_BATCH)
    public static void oneRightClickWithUltimineGrowsTheFieldOnce(GameTestHelper helper) {
        harvestWithUltimine(helper, UltimineGameTests::rightClick, scenario -> field().forEach(crop ->
                scenario.check(grewOnce(helper, crop), "the crop at " + crop + " was replanted and grew once: " + helper.getBlockState(crop))));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BREAK_BATCH)
    public static void breakingOnceWithUltimineGrowsTheFieldOnce(GameTestHelper helper) {
        harvestWithUltimine(helper, farmer -> farmer.gameMode.destroyBlock(helper.absolutePos(CLICKED)), scenario -> field().forEach(crop ->
                scenario.check(helper.getBlockState(crop).isAir(), "the crop at " + crop + " was broken: " + helper.getBlockState(crop))));
    }

    private static void harvestWithUltimine(GameTestHelper helper, Consumer<ServerPlayer> harvest, Consumer<Scenario> checkField) {
        Scenario.run(helper, scenario -> {
            field().forEach(crop -> plant(helper, crop, CropBlock.MAX_AGE));
            plant(helper, YOUNG_CROP, 0);
            ServerPlayer farmer = scenario.blankPlayer();
            CombatBugGameTests.equipLegendary(scenario, farmer, "colonist/gaias_step");
            Vec3 above = helper.absoluteVec(Vec3.atBottomCenterOf(CLICKED.above()));
            farmer.moveTo(above.x, above.y, above.z, 0f, LOOKING_DOWN);
            holdUltimineKey(farmer);
            AtomicInteger growths = new AtomicInteger();
            Consumer<SkillEvents.TriggerFiring> counter = firing -> {
                if (firing.getPlayer() == farmer) {
                    growths.incrementAndGet();
                }
            };
            NeoForge.EVENT_BUS.addListener(SkillEvents.TriggerFiring.class, counter);
            harvest.accept(farmer);
            scenario.after(TICKS_WATCHED, () -> {
                NeoForge.EVENT_BUS.unregister(counter);
                scenario.same(1, growths.get(), "growths after one harvest of " + field().size() + " crops");
                scenario.check(grewOnce(helper, YOUNG_CROP), "the young crop grew once: " + helper.getBlockState(YOUNG_CROP));
                checkField.accept(scenario);
            });
        });
    }

    private static List<BlockPos> field() {
        return IntStream.rangeClosed(-FIELD_REACH, FIELD_REACH).boxed()
                .flatMap(x -> IntStream.rangeClosed(-FIELD_REACH, FIELD_REACH).mapToObj(z -> CLICKED.offset(x, 0, z))).toList();
    }

    private static void plant(GameTestHelper helper, BlockPos crop, int age) {
        helper.setBlock(crop.below(), Blocks.FARMLAND);
        helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age));
    }

    private static boolean grewOnce(GameTestHelper helper, BlockPos crop) {
        BlockState state = helper.getBlockState(crop);
        return state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) >= LEAST_BONEMEAL_GROWTH
                && state.getValue(CropBlock.AGE) <= MOST_BONEMEAL_GROWTH;
    }

    private static void rightClick(ServerPlayer farmer) {
        BlockPos crop = farmer.blockPosition().below();
        farmer.gameMode.useItemOn(farmer, farmer.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(crop), Direction.UP, crop, false));
    }

    private static void holdUltimineKey(ServerPlayer farmer) {
        try {
            Class<?> ultimine = Class.forName("dev.ftb.mods.ftbultimine.FTBUltimine");
            ultimine.getMethod("setKeyPressed", ServerPlayer.class, boolean.class)
                    .invoke(ultimine.getMethod("getInstance").invoke(null), farmer, true);
        } catch (ReflectiveOperationException changedApi) {
            throw new IllegalStateException("FTB Ultimine no longer has the key method this test uses", changedApi);
        }
    }
}
