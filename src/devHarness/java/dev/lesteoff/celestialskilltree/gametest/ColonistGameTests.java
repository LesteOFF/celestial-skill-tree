package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodTag;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
public final class ColonistGameTests {
    private static final String HUB = "colonist/hub";
    private static final BlockPos RIPE_CROP = Scenario.CENTER;
    private static final BlockPos YOUNG_CROP = Scenario.CENTER.east(2);
    private static final BlockPos STONE = Scenario.CENTER.west();
    private static final String STARDEW_FISHING = "stardew_fishing";
    private static final String QUALITY_FOOD = "quality_food";
    private static final double AREA = 4.0;

    private ColonistGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void harvestingARipeCropFiresOnHarvestAndGrantsExperience(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer farmer = farmerWith(scenario, helper, "colonist/field_wisdom");
            long before = Scenario.experience(farmer);
            breakCrop(helper, farmer, RIPE_CROP, 0);
            scenario.same(before, Scenario.experience(farmer), "experience after breaking a young crop");
            breakCrop(helper, farmer, RIPE_CROP, CropBlock.MAX_AGE);
            scenario.same(before + 1, Scenario.experience(farmer), "experience after harvesting a ripe crop");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void quickeningGrowsTheCropsAroundAHarvest(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer farmer = farmerWith(scenario, helper, "colonist/quickening");
            plant(helper, YOUNG_CROP, 0);
            helper.setBlock(STONE, Blocks.STONE);
            breakCrop(helper, farmer, RIPE_CROP, CropBlock.MAX_AGE);
            scenario.check(age(helper, YOUNG_CROP) > 0, "the young crop next to the harvest grew");
            scenario.check(helper.getBlockState(STONE).is(Blocks.STONE), "stone stays stone");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void catchingAFishFiresOnFish(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            boolean stardew = ModList.get().isLoaded(STARDEW_FISHING);
            ServerPlayer angler = farmerWith(scenario, helper, stardew ? "colonist/minigame_master" : "colonist/patient_wait");
            long before = Scenario.experience(angler);
            FishingHook hook = scenario.track(new FishingHook(angler, helper.getLevel(), 0, 0));
            MinecraftForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook));
            scenario.same(before + (stardew ? 4 : 2), Scenario.experience(angler), "experience after a catch");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void breedingFiresOnBreedAndFullOffspringBonusMakesTwins(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer breeder = farmerWith(scenario, helper, "colonist/breeders_reward");
            Scenario.set(breeder, ModAttributes.OFFSPRING_BONUS, 1.0);
            long before = Scenario.experience(breeder);
            Cow mother = scenario.mob(EntityType.COW);
            Cow father = scenario.mob(EntityType.COW);
            mother.setInLove(breeder);
            mother.spawnChildFromBreeding(helper.getLevel(), father);
            List<Cow> calves = helper.getLevel().getEntitiesOfClass(Cow.class, area(helper), Cow::isBaby);
            calves.forEach(scenario::track);
            scenario.same(2L, (long) calves.size(), "calves born with a certain offspring bonus");
            scenario.same(before + 3, Scenario.experience(breeder), "experience from On Breed");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cookedFoodWithFullQualityGetsAMarkWithTheCooksSeasoning(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/spicy");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            CookedFood cooked = CookedFoodTag.read(cook(helper, cook, new ItemStack(Items.BREAD))).orElse(null);
            scenario.check(cooked != null, "bread cooked by a seasoned cook has a mark");
            if (ModList.get().isLoaded(QUALITY_FOOD)) {
                scenario.same(0L, (long) cooked.quality(), "stars from this mod while Quality Food rates the food");
            } else {
                scenario.check(cooked.quality() >= 1, "bread cooked with full quality has at least one star");
            }
            scenario.check(cooked.seasonings().stream().map(CookedFood.Seasoning::id).anyMatch("spicy"::equals), "spicy bread, got " + cooked.seasonings());
        });
    }

    private static ItemStack cook(GameTestHelper helper, Player cook, ItemStack food) {
        food.onCraftedBy(helper.getLevel(), cook, food.getCount());
        return food;
    }

    private static ServerPlayer farmerWith(Scenario scenario, GameTestHelper helper, String notable) {
        ServerPlayer farmer = scenario.blankPlayer();
        scenario.learn(farmer, HUB, notable);
        Vec3 standing = helper.absoluteVec(Vec3.atBottomCenterOf(Scenario.CENTER.above()));
        farmer.moveTo(standing.x, standing.y, standing.z);
        return farmer;
    }

    private static void plant(GameTestHelper helper, BlockPos crop, int age) {
        helper.setBlock(crop.below(), Blocks.FARMLAND);
        helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age));
    }

    private static void breakCrop(GameTestHelper helper, ServerPlayer farmer, BlockPos crop, int age) {
        plant(helper, crop, age);
        farmer.gameMode.destroyBlock(helper.absolutePos(crop));
    }

    private static int age(GameTestHelper helper, BlockPos crop) {
        return helper.getBlockState(crop).getValue(CropBlock.AGE);
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(helper.absolutePos(Scenario.CENTER)).inflate(AREA);
    }
}
