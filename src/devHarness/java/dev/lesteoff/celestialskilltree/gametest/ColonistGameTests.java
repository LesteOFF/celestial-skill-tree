package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodTag;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.world.entity.npc.ClientSideMerchant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class ColonistGameTests {
    private static final String HUB = "colonist/hub";
    private static final BlockPos RIPE_CROP = Scenario.CENTER;
    private static final BlockPos YOUNG_CROP = Scenario.CENTER.east(2);
    private static final BlockPos CAKE = Scenario.CENTER.east(2);
    private static final long CAKE_SLICE_FOOD = 2;
    private static final BlockPos STONE = Scenario.CENTER.west();
    private static final BlockPos LAWN = Scenario.CENTER.west();
    private static final BlockPos NURSERY = Scenario.CENTER.north(2);
    private static final int SMOKER_RESULT = 2;
    private static final String FARMERS_DELIGHT = "farmersdelight";
    private static final String STARCATCHER = "starcatcher";
    private static final String STARDEW_FISHING = "stardew_fishing";
    private static final String QUALITY_FOOD = "quality_food";
    private static final double AREA = 4.0;
    private static final float HURT = 10.0F;
    private static final int HUNGRY = 4;
    private static final int BREAD_FOOD = 5;

    private ColonistGameTests() {
    }

    @GameTest(template = Scenario.EMPTY)
    public static void colonistAttributesExistWithTheirDefaults(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer colonist = scenario.blankPlayer();
            scenario.near(0.0, colonist.getAttributeValue(ModAttributes.COOKING_QUALITY.get()), "cooking quality");
            scenario.near(0.0, colonist.getAttributeValue(ModAttributes.OFFSPRING_BONUS.get()), "offspring bonus");
            scenario.near(2.0, colonist.getAttributeValue(ModAttributes.SEASONING_SLOTS.get()), "seasoning slots");
        });
    }

    @GameTest(template = Scenario.EMPTY)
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

    @GameTest(template = Scenario.EMPTY)
    public static void aRightClickHarvestThatReplantsCountsAsAHarvest(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer farmer = farmerWith(scenario, helper, "colonist/field_wisdom");
            Scenario.set(farmer, ModAttributes.HARVEST_BONUS, 1.0);
            long before = Scenario.experience(farmer);
            rightClick(helper, farmer, RIPE_CROP, RIPE_CROP, Picker.MOD_REPLANTS);
            scenario.nextTick(() -> {
                scenario.same(before + 1, Scenario.experience(farmer), "experience after a right-click harvest");
                scenario.same(1, scenario.collect(Items.WHEAT), "bonus wheat from a right-click harvest");
            });
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aRightClickHarvestThatBreaksThenReplantsCountsOnce(GameTestHelper helper) {
        expectHarvests(helper, RIPE_CROP, RIPE_CROP, Picker.MOD_BREAKS_AND_REPLANTS, 1);
    }

    @GameTest(template = Scenario.EMPTY)
    public static void rightClickingTheFarmlandUnderARipeCropCountsAsAHarvest(GameTestHelper helper) {
        expectHarvests(helper, RIPE_CROP, RIPE_CROP.below(), Picker.MOD_REPLANTS, 1);
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aCropThatPicksItselfOnRightClickCountsAsAHarvest(GameTestHelper helper) {
        expectHarvests(helper, RIPE_CROP, RIPE_CROP, Picker.CROP_ITSELF, 1);
    }

    @GameTest(template = Scenario.EMPTY)
    public static void rightClickingAYoungCropIsNoHarvest(GameTestHelper helper) {
        expectHarvests(helper, YOUNG_CROP, YOUNG_CROP, Picker.MOD_REPLANTS, 0);
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aSliceOfCakeEatenFromTheBlockCountsAsAMeal(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer eater = farmerWith(scenario, helper, "colonist/trail_snack");
            eater.getFoodData().setFoodLevel(HUNGRY);
            helper.setBlock(CAKE, Blocks.CAKE);
            BlockPos cake = helper.absolutePos(CAKE);
            eater.gameMode.useItemOn(eater, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(cake), Direction.UP, cake, false));
            scenario.nextTick(() -> {
                scenario.same(HUNGRY + CAKE_SLICE_FOOD, (long) eater.getFoodData().getFoodLevel(), "hunger after a slice of cake");
                scenario.check(eater.hasEffect(MobEffects.MOVEMENT_SPEED), "a slice of cake eaten from the block counts as a meal");
            });
        });
    }

    @GameTest(template = Scenario.EMPTY)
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

    @GameTest(template = Scenario.EMPTY)
    public static void quickeningRespectsProtectedLand(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer farmer = farmerWith(scenario, helper, "colonist/quickening");
            plant(helper, YOUNG_CROP, 0);
            Consumer<BlockEvent.EntityPlaceEvent> protection = event -> event.setCanceled(true);
            MinecraftForge.EVENT_BUS.addListener(protection);
            try {
                breakCrop(helper, farmer, RIPE_CROP, CropBlock.MAX_AGE);
            } finally {
                MinecraftForge.EVENT_BUS.unregister(protection);
            }
            scenario.same(0L, (long) age(helper, YOUNG_CROP), "age of a crop on protected land");
        });
    }

    @GameTest(template = Scenario.EMPTY)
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

    @GameTest(template = Scenario.EMPTY)
    public static void colonistNodesFollowTheInstalledMods(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            boolean farmersDelight = ModList.get().isLoaded(FARMERS_DELIGHT);
            boolean qualityFood = ModList.get().isLoaded(QUALITY_FOOD);
            boolean fishingMod = ModList.get().isLoaded(STARCATCHER) || ModList.get().isLoaded(STARDEW_FISHING);
            scenario.same(farmersDelight && !qualityFood, scenario.graph().contains(Scenario.id("colonist/pot_master")), "Pot Master offered");
            scenario.same(!farmersDelight && !qualityFood, scenario.graph().contains(Scenario.id("colonist/steady_hand")), "Steady Hand offered");
            scenario.same(qualityFood, scenario.graph().contains(Scenario.id("colonist/lucky_cook")), "Lucky Cook offered");
            scenario.same(!fishingMod, scenario.graph().contains(Scenario.id("colonist/patient_wait")), "Patient Wait offered");
            scenario.same(ModList.get().isLoaded(STARCATCHER), scenario.graph().contains(Scenario.id("colonist/steady_line")),
                    "Steady Line offered");
        });
    }

    @GameTest(template = Scenario.EMPTY)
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

    @GameTest(template = Scenario.EMPTY)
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
            scenario.same(List.of("spicy"), cooked.seasonings().stream().map(CookedFood.Seasoning::id).toList(), "seasonings in the bread");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void theSecondRankOfASeasoningCooksItsStrongerVersion(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(cook, HUB, "colonist/spicy");
            scenario.confirm(state, List.of("celestialskilltree:colonist/spicy"), "the second rank of Spicy");
            EffectEngine.refresh(cook);
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            CookedFood cooked = CookedFoodTag.read(cook(helper, cook, new ItemStack(Items.BREAD))).orElse(null);
            scenario.same(List.of(new CookedFood.Seasoning("spicy", "minecraft:strength", 400, 1)),
                    cooked.seasonings().stream().filter(seasoning -> seasoning.id().equals("spicy")).toList(),
                    "spicy in bread from a cook with Spicy at rank 2");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void seasoningDurationMakesTheCooksSeasoningsLastLonger(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/spicy");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            Scenario.set(cook, ModAttributes.SEASONING_DURATION, 0.5);
            CookedFood cooked = CookedFoodTag.read(cook(helper, cook, new ItemStack(Items.BREAD))).orElse(null);
            scenario.same(900, cooked.seasonings().stream().filter(seasoning -> seasoning.id().equals("spicy")).findFirst()
                    .orElseThrow().durationTicks(), "ticks of Spicy cooked with half again the seasoning duration");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aSeasoningForOneKindOfFoodSkipsEveryOtherFood(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/refreshing");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            CookedFood fish = CookedFoodTag.read(cook(helper, cook, new ItemStack(Items.COOKED_COD))).orElse(null);
            scenario.check(fish.seasonings().stream().anyMatch(seasoning -> seasoning.id().equals("refreshing")), "cooked cod gets the fish seasoning");
            CookedFood bread = CookedFoodTag.read(cook(helper, cook, new ItemStack(Items.BREAD))).orElse(null);
            scenario.check(bread == null || bread.seasonings().stream().noneMatch(seasoning -> seasoning.id().equals("refreshing")),
                    "bread gets no fish seasoning");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aSecondCraftCallKeepsTheFirstMark(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/spicy");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            ItemStack bread = cook(helper, cook, new ItemStack(Items.BREAD));
            CookedFood first = CookedFoodTag.read(bread).orElse(null);
            scenario.same(first, CookedFoodTag.read(cook(helper, cook, bread)).orElse(null), "mark after a second craft call");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void somethingThatIsNotFoodNeverGetsAMark(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/spicy");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            scenario.check(!CookedFoodTag.read(cook(helper, cook, new ItemStack(Items.IRON_PICKAXE))).isPresent(), "a pickaxe has no mark");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void foodTakenByAMachineStaysPlain(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            FakePlayer machine = FakePlayerFactory.getMinecraft(helper.getLevel());
            Scenario.set(machine, ModAttributes.COOKING_QUALITY, 1.0);
            try {
                scenario.check(!CookedFoodTag.read(cook(helper, machine, new ItemStack(Items.BREAD))).isPresent(), "machine bread has no mark");
            } finally {
                Scenario.set(machine, ModAttributes.COOKING_QUALITY, 0.0);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void withoutCookingQualityFoodStaysPlainAndStacks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = scenario.blankPlayer();
            ItemStack bread = cook(helper, cook, new ItemStack(Items.BREAD));
            scenario.check(!CookedFoodTag.read(bread).isPresent(), "bread without cooking quality has no mark");
            scenario.check(ItemStack.isSameItemSameTags(bread, new ItemStack(Items.BREAD)), "plain bread stacks with ordinary bread");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void cookedFoodTagRoundTrips(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            CookedFood cooked = CookedFood.of(2, List.of(new CookedFood.Seasoning("spicy", "minecraft:strength", 600, 1),
                    new CookedFood.Seasoning("refreshing", "minecraft:speed", 300, 0)));
            ItemStack bread = new ItemStack(Items.BREAD);
            CookedFoodTag.write(bread, cooked);
            ItemStack loaded = ItemStack.of(bread.save(new CompoundTag()));
            scenario.same(cooked, CookedFoodTag.read(loaded).orElseThrow(), "mark after saving and loading");
            scenario.check(ItemStack.isSameItemSameTags(bread, loaded), "equal marks stack");
            scenario.check(!ItemStack.isSameItemSameTags(bread, new ItemStack(Items.BREAD)), "marked bread does not stack with plain bread");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void cookingFiresOnCook(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/kitchen_lore");
            long before = Scenario.experience(cook);
            cook(helper, cook, new ItemStack(Items.BREAD));
            scenario.same(before + 1, Scenario.experience(cook), "experience after cooking");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void eatingTwoStarFoodHealsFeedsAndSeasonsEvenWithoutColonistSkills(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer guest = hungryAndHurt(scenario);
            ItemStack bread = new ItemStack(Items.BREAD);
            CookedFoodTag.write(bread, CookedFood.of(2, List.of(new CookedFood.Seasoning("spicy", "minecraft:strength", 600, 0))));
            eat(helper, guest, bread);
            MobEffectInstance strength = guest.getEffect(MobEffects.DAMAGE_BOOST);
            if (ModList.get().isLoaded(QUALITY_FOOD)) {
                scenario.near(HURT, guest.getHealth(), "health after two-star bread while Quality Food rates food");
                scenario.same(HUNGRY + BREAD_FOOD, guest.getFoodData().getFoodLevel(), "hunger after two-star bread while Quality Food rates food");
                scenario.check(strength != null && strength.getDuration() >= 599 && strength.getDuration() < 899,
                        "spicy keeps its plain duration while Quality Food rates food");
                return;
            }
            scenario.atLeast(HURT + 2, guest.getHealth(), "health after two-star bread");
            scenario.same(HUNGRY + BREAD_FOOD + 1, guest.getFoodData().getFoodLevel(), "hunger after two-star bread");
            scenario.check(strength != null && strength.getDuration() >= 899, "spicy lasts one and a half times as long on two stars");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void eatingPlainFoodGivesNothingExtra(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer guest = hungryAndHurt(scenario);
            eat(helper, guest, new ItemStack(Items.BREAD));
            scenario.near(HURT, guest.getHealth(), "health after plain bread");
            scenario.same(HUNGRY + BREAD_FOOD, guest.getFoodData().getFoodLevel(), "hunger after plain bread");
            scenario.check(guest.getEffect(MobEffects.DAMAGE_BOOST) == null, "plain bread gives no strength");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void shiftClickingASmokerOutputMarksTheFoodThatLandsInTheInventory(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = farmerWith(scenario, helper, "colonist/spicy");
            Scenario.set(cook, ModAttributes.COOKING_QUALITY, 1.0);
            SmokerMenu smoker = new SmokerMenu(1, cook.getInventory());
            smoker.getSlot(SMOKER_RESULT).set(new ItemStack(Items.COOKED_BEEF, 4));
            smoker.clicked(SMOKER_RESULT, 0, ClickType.QUICK_MOVE, cook);
            ItemStack landed = cook.getInventory().items.stream().filter(stack -> stack.is(Items.COOKED_BEEF)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("the beef never reached the inventory"));
            scenario.check(CookedFoodTag.read(landed).isPresent(), "beef shift-clicked out of a smoker has its mark");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void foodBoughtFromAVillagerStaysPlain(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer buyer = farmerWith(scenario, helper, "colonist/spicy");
            Scenario.set(buyer, ModAttributes.COOKING_QUALITY, 1.0);
            ClientSideMerchant merchant = new ClientSideMerchant(buyer);
            MerchantResultSlot counter = new MerchantResultSlot(buyer, merchant, new MerchantContainer(merchant), 2, 0, 0);
            ItemStack bread = new ItemStack(Items.BREAD);
            counter.onTake(buyer, bread);
            scenario.check(!CookedFoodTag.read(bread).isPresent(), "bread bought from a villager has no mark");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void quickeningLeavesGrassAndSaplingsAlone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer farmer = farmerWith(scenario, helper, "colonist/quickening");
            helper.setBlock(LAWN, Blocks.GRASS_BLOCK);
            helper.setBlock(LAWN.above(), Blocks.AIR);
            helper.setBlock(NURSERY.below(), Blocks.DIRT);
            helper.setBlock(NURSERY, Blocks.OAK_SAPLING);
            breakCrop(helper, farmer, RIPE_CROP, CropBlock.MAX_AGE);
            scenario.check(helper.getBlockState(LAWN.above()).isAir(), "no grass or flowers sprout on the lawn");
            scenario.same(0L, (long) helper.getBlockState(NURSERY).getValue(SaplingBlock.STAGE), "sapling stage");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aBirthAnotherModCancelsGetsNoTwin(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer breeder = farmerWith(scenario, helper, "colonist/breeders_reward");
            Scenario.set(breeder, ModAttributes.OFFSPRING_BONUS, 1.0);
            Cow mother = scenario.mob(EntityType.COW);
            Cow father = scenario.mob(EntityType.COW);
            mother.setInLove(breeder);
            Consumer<BabyEntitySpawnEvent> breedingCap = event -> event.setCanceled(true);
            MinecraftForge.EVENT_BUS.addListener(breedingCap);
            try {
                mother.spawnChildFromBreeding(helper.getLevel(), father);
            } finally {
                MinecraftForge.EVENT_BUS.unregister(breedingCap);
            }
            List<Cow> calves = helper.getLevel().getEntitiesOfClass(Cow.class, area(helper), Cow::isBaby);
            calves.forEach(scenario::track);
            scenario.same(0L, (long) calves.size(), "calves after another mod cancels the birth");
        });
    }

    private static ServerPlayer hungryAndHurt(Scenario scenario) {
        ServerPlayer guest = scenario.blankPlayer();
        guest.setHealth(HURT);
        guest.getFoodData().setFoodLevel(HUNGRY);
        return guest;
    }

    private static void eat(GameTestHelper helper, ServerPlayer eater, ItemStack food) {
        ItemStack before = food.copy();
        MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Start(eater, food, food.getUseDuration()));
        ItemStack left = food.finishUsingItem(helper.getLevel(), eater);
        MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(eater, before, 0, left));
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

    private enum Picker {
        MOD_REPLANTS, MOD_BREAKS_AND_REPLANTS, CROP_ITSELF
    }

    private static void expectHarvests(GameTestHelper helper, BlockPos crop, BlockPos clicked, Picker picker, long harvests) {
        Scenario.run(helper, scenario -> {
            ServerPlayer farmer = farmerWith(scenario, helper, "colonist/field_wisdom");
            long before = Scenario.experience(farmer);
            rightClick(helper, farmer, crop, clicked, picker);
            scenario.nextTick(() -> scenario.same(before + harvests, Scenario.experience(farmer), "experience after a right-click by " + picker));
        });
    }

    private static void rightClick(GameTestHelper helper, ServerPlayer farmer, BlockPos crop, BlockPos clicked, Picker picker) {
        plant(helper, crop, crop.equals(YOUNG_CROP) ? 0 : CropBlock.MAX_AGE);
        BlockPos pos = helper.absolutePos(clicked);
        BlockPos cropPos = helper.absolutePos(crop);
        Runnable pick = () -> {
            BlockState ripe = helper.getLevel().getBlockState(cropPos);
            if (ripe.getBlock() instanceof CropBlock wheat && wheat.isMaxAge(ripe)) {
                if (picker == Picker.MOD_BREAKS_AND_REPLANTS) {
                    helper.getLevel().destroyBlock(cropPos, true, farmer);
                }
                helper.getLevel().setBlockAndUpdate(cropPos, wheat.getStateForAge(0));
            }
        };
        Consumer<PlayerInteractEvent.RightClickBlock> replantMod = event -> {
            pick.run();
            event.setCanceled(true);
        };
        if (picker != Picker.CROP_ITSELF) {
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, false, PlayerInteractEvent.RightClickBlock.class, replantMod);
        }
        try {
            MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(farmer, InteractionHand.MAIN_HAND, pos,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        } finally {
            MinecraftForge.EVENT_BUS.unregister(replantMod);
        }
        if (picker == Picker.CROP_ITSELF) {
            pick.run();
        }
    }

    private static int age(GameTestHelper helper, BlockPos crop) {
        return helper.getBlockState(crop).getValue(CropBlock.AGE);
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(helper.absolutePos(Scenario.CENTER)).inflate(AREA);
    }
}
