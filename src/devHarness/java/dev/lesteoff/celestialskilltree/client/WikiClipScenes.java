package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.effects.PetInheritance;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class WikiClipScenes {
    private static final int MINE_DEPTH = -20;
    private static final Map<String, Consumer<ClipStage>> SCENES = new LinkedHashMap<>();

    static {
        SCENES.put("berserker/undying_rage", WikiClipScenes::undyingRage);
        SCENES.put("berserker/bloodlust", WikiClipScenes::bloodlust);
        SCENES.put("berserker/rage_burst", WikiClipScenes::rageBurst);
        SCENES.put("berserker/boiling_blood", WikiClipScenes::boilingBlood);
        SCENES.put("berserker/pain_feeds", WikiClipScenes::painFeeds);
        SCENES.put("berserker/executioner", WikiClipScenes::executioner);
        SCENES.put("guardian/last_bastion", WikiClipScenes::lastBastion);
        SCENES.put("guardian/iron_will", WikiClipScenes::ironWill);
        SCENES.put("guardian/fortress", WikiClipScenes::fortress);
        SCENES.put("guardian/star_thorns", WikiClipScenes::starThorns);
        SCENES.put("guardian/shield_wall", WikiClipScenes::shieldWall);
        SCENES.put("guardian/taunting_presence", WikiClipScenes::tauntingPresence);
        SCENES.put("duelist/riposte", WikiClipScenes::riposte);
        SCENES.put("duelist/final_flourish", WikiClipScenes::finalFlourish);
        SCENES.put("duelist/blade_dancer", WikiClipScenes::bladeDancer);
        SCENES.put("duelist/first_blood", WikiClipScenes::firstBlood);
        SCENES.put("duelist/dance_of_blades", WikiClipScenes::danceOfBlades);
        SCENES.put("duelist/momentum", WikiClipScenes::momentum);
        SCENES.put("marksman/eagle_eye", WikiClipScenes::eagleEye);
        SCENES.put("marksman/hunters_rush", WikiClipScenes::huntersRush);
        SCENES.put("marksman/frost_arrow", WikiClipScenes::frostArrow);
        SCENES.put("marksman/piercing_light", WikiClipScenes::piercingLight);
        SCENES.put("marksman/ricochet", WikiClipScenes::ricochet);
        SCENES.put("marksman/deadeye_mark", WikiClipScenes::deadeyeMark);
        SCENES.put("arcanist/philosophers_draught", WikiClipScenes::philosophersDraught);
        SCENES.put("arcanist/potion_master", WikiClipScenes::potionMaster);
        SCENES.put("arcanist/alchemists_ward", WikiClipScenes::alchemistsWard);
        SCENES.put("arcanist/perpetual_brew", WikiClipScenes::perpetualBrew);
        SCENES.put("arcanist/double_dose", WikiClipScenes::doubleDose);
        SCENES.put("arcanist/cleansing_draught", WikiClipScenes::cleansingDraught);
        SCENES.put("artificer/miners_fortune", WikiClipScenes::minersFortune);
        SCENES.put("artificer/deep_delver", WikiClipScenes::deepDelver);
        SCENES.put("artificer/treasure_sense", WikiClipScenes::treasureSense);
        SCENES.put("artificer/unbreakable", WikiClipScenes::unbreakable);
        SCENES.put("artificer/overdrive", WikiClipScenes::overdrive);
        SCENES.put("artificer/repair_spark", WikiClipScenes::repairSpark);
        SCENES.put("colonist/gaias_step", WikiClipScenes::gaiasStep);
        SCENES.put("colonist/fisher_king", WikiClipScenes::fisherKing);
        SCENES.put("colonist/hearty_meals", WikiClipScenes::heartyMeals);
        SCENES.put("colonist/bound_pack", WikiClipScenes::boundPack);
        SCENES.put("colonist/twin_births", WikiClipScenes::twinBirths);
        SCENES.put("colonist/master_chef", WikiClipScenes::masterChef);
        SCENES.put("mage/arcane_surge", WikiClipScenes::arcaneSurge);
        SCENES.put("mage/spell_siphon", WikiClipScenes::spellSiphon);
        SCENES.put("mage/endless_well", WikiClipScenes::endlessWell);
        SCENES.put("mage/twin_cast", WikiClipScenes::twinCast);
        SCENES.put("mage/mana_shield", WikiClipScenes::manaShield);
        SCENES.put("mage/leyline", WikiClipScenes::leyline);
    }

    private WikiClipScenes() {
    }

    static List<String> requested() {
        List<String> only = Arrays.stream(System.getProperty("celestialskilltree.legendary", "").split(","))
                .map(String::trim).filter(path -> !path.isEmpty()).toList();
        return SCENES.keySet().stream().filter(path -> only.isEmpty() || only.stream().anyMatch(path::startsWith)).toList();
    }

    static void script(String path, ClipStage stage) {
        SCENES.get(path).accept(stage);
    }

    static BlockPos floor(String path, BlockPos surface) {
        return path.startsWith("artificer/") ? surface.atY(MINE_DEPTH) : surface;
    }

    static int daylight(String path) {
        return switch (path.split("/")[0]) {
            case "colonist" -> 4500;
            case "arcanist" -> 7600;
            default -> 10600;
        };
    }

    static void build(String path, LegendarySet set) {
        if (path.startsWith("artificer/")) {
            set.mine(!path.endsWith("deep_delver"));
            return;
        }
        set.clear();
        switch (path.split("/")[0]) {
            case "marksman" -> set.archeryRange();
            case "arcanist" -> set.grove();
            case "colonist" -> set.meadow();
            default -> {
                set.ruins();
                set.openCameraSide();
            }
        }
        if (path.equals("duelist/blade_dancer")) {
            set.clear();
            set.meadow();
        }
    }

    private static void undyingRage(ClipStage stage) {
        stage.hold(Items.IRON_AXE);
        stage.player.setHealth(4);
        stage.attack(30, stage.husk(0, 2.4, 6));
        stage.lasts(80);
    }

    private static void bloodlust(ClipStage stage) {
        stage.hold(Items.IRON_AXE);
        stage.attack(22, stage.husk(-1.2, 2.3, 6));
        stage.attack(42, stage.husk(0.2, 2.8, 6));
        stage.attack(62, stage.husk(1.5, 2.2, 6));
        stage.lasts(100);
    }

    private static void rageBurst(ClipStage stage) {
        stage.hold(Items.IRON_AXE);
        stage.view(0, 60, 8, 4, 0, 0);
        stage.player.setHealth(9);
        List<Husk> ring = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            double angle = i * 2 * Math.PI / 7;
            ring.add(stage.husk(2.6 * Math.sin(angle), 2.6 * Math.cos(angle), 12));
        }
        stage.strike(32, ring.getFirst(), 5);
        stage.lasts(90);
    }

    private static void boilingBlood(ClipStage stage) {
        stage.hold(Items.IRON_AXE);
        Husk husk = stage.husk(0, 2.4, 500);
        stage.attack(14, husk);
        stage.strike(34, husk, 5);
        stage.strike(50, husk, 5);
        stage.attack(74, husk);
        stage.lasts(110);
    }

    private static void painFeeds(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.base(Attributes.ATTACK_SPEED, 4);
        Husk husk = stage.husk(0, 2.4, 900);
        stage.eachTick(() -> {
            if (stage.player.getAttackStrengthScale(0) >= 1) {
                stage.attackNow(husk);
            }
        });
        stage.strike(60, husk, 18);
        stage.lasts(130);
    }

    private static void executioner(ClipStage stage) {
        stage.hold(Items.WOODEN_SWORD);
        Husk husk = stage.husk(0, 2.4, 100);
        husk.setHealth(24);
        stage.showHealth(husk);
        stage.attack(24, husk);
        stage.attack(44, husk);
        stage.attack(64, husk);
        stage.attack(84, husk);
        stage.lasts(110);
    }

    private static void lastBastion(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.shield();
        stage.player.setHealth(6);
        stage.strike(32, stage.husk(0, 2.2, 500), 100);
        stage.lasts(90);
    }

    private static void ironWill(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.shield();
        stage.player.setHealth(8);
        Husk husk = stage.husk(0, 2.2, 500);
        stage.use(4, 100);
        stage.strike(28, husk, 5);
        stage.strike(52, husk, 5);
        stage.strike(76, husk, 5);
        stage.lasts(105);
    }

    private static void fortress(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        Husk husk = stage.husk(0, 2.2, 500);
        stage.strike(18, husk, 10);
        stage.press(36, 98, minecraft -> minecraft.options.keyShift);
        stage.strike(56, husk, 10);
        stage.lasts(100);
    }

    private static void starThorns(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        Husk husk = stage.husk(0, 2.2, 18);
        stage.showHealth(husk);
        stage.strike(22, husk, 6);
        stage.strike(44, husk, 6);
        stage.strike(66, husk, 6);
        stage.lasts(95);
    }

    private static void shieldWall(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.shield();
        Husk husk = stage.husk(0, 2.2, 500);
        stage.use(4, 88);
        stage.strike(30, husk, 6);
        stage.strike(56, husk, 20);
        stage.lasts(90);
    }

    private static void tauntingPresence(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.shield();
        stage.view(0, 66, 7, 2.6, 0, 2.4);
        stage.equipOnly();
        Villager villager = stage.mob(EntityType.VILLAGER, 0, 5.4, 200);
        for (double side : new double[]{-2.4, -0.8, 0.8, 2.4}) {
            Husk husk = stage.husk(side, 1.8, 200);
            husk.setNoAi(false);
            husk.targetSelector.removeAllGoals(goal -> true);
            husk.setTarget(villager);
        }
        stage.use(6, 118);
        stage.at(42, () -> stage.equipLegendary());
        stage.lasts(120);
    }

    private static void riposte(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.base(ModAttributes.DODGE_CHANCE, 1);
        Husk husk = stage.husk(0, 2.3, 900);
        stage.attack(14, husk);
        stage.strike(36, husk, 8);
        stage.attack(50, husk);
        stage.strike(72, husk, 8);
        stage.attack(86, husk);
        stage.lasts(110);
    }

    private static void finalFlourish(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.player.setHealth(8);
        Husk husk = stage.husk(0, 2.3, 500);
        stage.attack(18, husk);
        stage.attack(30, husk);
        stage.attack(42, husk);
        stage.at(42, () -> Triggers.fire(stage.player, Triggers.ON_COMBO_FINISHER, husk));
        stage.lasts(95);
    }

    private static void bladeDancer(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.base(ModAttributes.CRIT_CHANCE, 1);
        stage.view(0, 62, 5.4, 1.7, 0, 1.6);
        stage.followPlayer();
        Vec3 behind = stage.spot(0, -9);
        stage.player.connection.teleport(behind.x, behind.y, behind.z, 0, 0);
        List<Husk> line = List.of(stage.husk(-1.3, -3.5, 500), stage.husk(-1.3, 2.5, 500), stage.husk(-1.3, 9, 500));
        stage.at(4, () -> stage.lookAt(stage.spot(0, 60).add(0, 1.6, 0)));
        stage.press(6, 52, minecraft -> minecraft.options.keyUp);
        stage.press(6, 52, minecraft -> minecraft.options.keySprint);
        line.forEach(husk -> {
            boolean[] hit = new boolean[1];
            stage.eachTick(() -> {
                if (!hit[0] && stage.player.getZ() > husk.getZ() - 1.8) {
                    hit[0] = true;
                    husk.invulnerableTime = 0;
                    stage.player.setSprinting(true);
                    husk.hurt(stage.player.damageSources().playerAttack(stage.player), 6);
                    stage.player.swing(InteractionHand.MAIN_HAND, true);
                }
            });
        });
        stage.lasts(54);
    }

    private static void firstBlood(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        Husk left = stage.husk(-1.3, 2.2, 500);
        Husk right = stage.husk(1.3, 2.6, 500);
        stage.attack(18, left);
        stage.attack(34, left);
        stage.attack(58, right);
        stage.attack(74, right);
        stage.lasts(100);
    }

    private static void danceOfBlades(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        stage.base(ModAttributes.CRIT_CHANCE, 1);
        Husk husk = stage.husk(0, 2.3, 900);
        stage.attack(12, husk);
        stage.at(20, () -> stage.base(ModAttributes.DODGE_CHANCE, 1));
        for (int dodge = 0; dodge < 5; dodge++) {
            stage.strike(28 + dodge * 8, husk, 4);
        }
        stage.at(62, () -> stage.base(ModAttributes.DODGE_CHANCE, 0));
        stage.attack(76, husk);
        stage.strike(94, husk, 4);
        stage.attack(112, husk);
        stage.lasts(134);
    }

    private static void momentum(ClipStage stage) {
        stage.hold(Items.IRON_SWORD);
        Husk husk = stage.husk(0, 2.3, 900);
        for (int hit = 0; hit < 11; hit++) {
            stage.attack(12 + hit * 12, husk);
        }
        stage.lasts(156);
    }

    private static void bow(ClipStage stage) {
        stage.hold(Items.BOW);
        stage.player.getInventory().setItem(1, new ItemStack(Items.ARROW, 16));
    }

    private static void eagleEye(ClipStage stage) {
        bow(stage);
        Vec3 far = stage.spot(0, -11);
        stage.player.connection.teleport(far.x, far.y, far.z, 0, 0);
        stage.player.setHealth(10);
        Husk husk = stage.husk(2, 20, 500);
        stage.view(0, 30, 4.4, 1.2, 0, -9.5);
        stage.view(1.75, 48, 6, 1.5, 1.6, 19);
        stage.shoot(32, husk, 1.2, true);
        stage.lasts(100);
    }

    private static void huntersRush(ClipStage stage) {
        bow(stage);
        stage.player.setHealth(8);
        stage.view(0, 48, 7, 2, 0, 3);
        stage.shoot(34, stage.husk(0, 8, 5), 1.2, false);
        stage.lasts(90);
    }

    private static void frostArrow(ClipStage stage) {
        bow(stage);
        stage.view(0, 40, 8, 3.2, 0, 5);
        List<Husk> pack = List.of(stage.husk(0, 13, 200), stage.husk(-1.5, 13.6, 200), stage.husk(1.5, 13.6, 200), stage.husk(0.4, 15, 200));
        pack.forEach(husk -> {
            husk.setNoAi(false);
            husk.setTarget(stage.player);
        });
        stage.shoot(44, pack.getFirst(), 1.2, true);
        stage.lasts(115);
    }

    private static void piercingLight(ClipStage stage) {
        bow(stage);
        stage.player.getInventory().setItem(1, new ItemStack(Items.ARROW, 5));
        stage.view(0, 52, 9, 3, 0, 5);
        for (int i = 0; i < 5; i++) {
            stage.husk(0, 4.5 + i * 1.5, 200);
        }
        stage.at(6, () -> stage.lookAt(stage.spot(0, 9).add(0, 1.35, 0)));
        stage.use(8, 32);
        stage.use(50, 74);
        stage.lasts(105);
    }

    private static void ricochet(ClipStage stage) {
        bow(stage);
        stage.view(0, 42, 9, 3.6, 0, 5);
        List<Husk> chain = List.of(stage.husk(-1.6, 5, 3), stage.husk(1.6, 7.5, 3), stage.husk(-1.6, 10, 3), stage.husk(1.6, 12.5, 3));
        stage.shoot(36, chain.getFirst(), 1.2, false);
        stage.lasts(95);
    }

    private static void deadeyeMark(ClipStage stage) {
        bow(stage);
        stage.view(0, 50, 6.5, 1.8, 0, 3);
        Husk husk = stage.husk(0, 6.5, 500);
        stage.shoot(28, husk, 1.0, false);
        stage.shoot(58, husk, 1.74, false);
        stage.shoot(88, husk, 1.0, false);
        stage.lasts(115);
    }

    private static void potion(ClipStage stage, Holder<Potion> potion) {
        stage.player.setItemInHand(InteractionHand.MAIN_HAND, PotionContents.createItemStack(Items.POTION, potion));
        stage.firstPerson();
        stage.drink(10);
    }

    private static void openInventory(ClipStage stage, int tick) {
        stage.onClient(tick, () -> {
            MediaQa.parkCursor();
            Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player));
        });
    }

    private static void philosophersDraught(ClipStage stage) {
        potion(stage, Potions.SWIFTNESS);
        stage.player.setHealth(3);
        stage.lasts(90);
    }

    private static void potionMaster(ClipStage stage) {
        potion(stage, Potions.STRENGTH);
        openInventory(stage, 62);
        stage.lasts(115);
    }

    private static void alchemistsWard(ClipStage stage) {
        stage.player.setHealth(12);
        stage.hold(Items.IRON_SWORD);
        stage.strike(30, stage.husk(0, 2.2, 500), 8);
        stage.lasts(100);
    }

    private static void perpetualBrew(ClipStage stage) {
        potion(stage, Potions.SWIFTNESS);
        openInventory(stage, 62);
        stage.lasts(115);
    }

    private static void doubleDose(ClipStage stage) {
        potion(stage, Potions.STRENGTH);
        openInventory(stage, 62);
        stage.lasts(115);
    }

    private static void cleansingDraught(ClipStage stage) {
        potion(stage, Potions.SWIFTNESS);
        stage.give(MobEffects.MOVEMENT_SLOWDOWN, 1);
        stage.give(MobEffects.WEAKNESS, 0);
        stage.give(MobEffects.DIG_SLOWDOWN, 0);
        stage.lasts(95);
    }

    private static List<BlockPos> wall(ClipStage stage, int ahead) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int up = 2; up >= 0; up--) {
            for (int side = -2; side <= 2; side++) {
                blocks.add(stage.block(side, up, ahead));
            }
        }
        return blocks;
    }

    private static void minersView(ClipStage stage) {
        stage.view(0, 50, 5, 1.7, 0, 1);
    }

    private static void minersFortune(ClipStage stage) {
        stage.hold(Items.DIAMOND_PICKAXE);
        minersView(stage);
        stage.watchGain("green", " XP", () -> stage.player.totalExperience);
        stage.dig(10, wall(stage, 2));
        stage.lasts(100);
    }

    private static void deepDelver(ClipStage stage) {
        stage.hold(Items.IRON_PICKAXE);
        minersView(stage);
        List<BlockPos> blocks = wall(stage, 2);
        blocks.addAll(wall(stage, 3));
        stage.dig(1, blocks);
        stage.lasts(120);
    }

    private static void treasureSense(ClipStage stage) {
        stage.hold(Items.IRON_PICKAXE);
        minersView(stage);
        stage.watchGain("green", " XP", () -> stage.player.totalExperience);
        stage.dig(10, wall(stage, 2));
        stage.lasts(100);
    }

    private static void unbreakable(ClipStage stage) {
        ItemStack pickaxe = stage.hold(Items.DIAMOND_PICKAXE);
        pickaxe.setDamageValue(pickaxe.getMaxDamage() - 8);
        minersView(stage);
        stage.dig(8, wall(stage, 2));
        stage.at(2, () -> showUsesLeft(stage));
        stage.at(88, () -> showUsesLeft(stage));
        stage.lasts(110);
    }

    private static void showUsesLeft(ClipStage stage) {
        ItemStack tool = stage.player.getMainHandItem();
        stage.popup(stage.player, ClipStage.popupText(tool.getMaxDamage() - tool.getDamageValue() + " uses left", "aqua"));
    }

    private static void overdrive(ClipStage stage) {
        stage.hold(Items.DIAMOND_PICKAXE);
        minersView(stage);
        stage.at(1, () -> {
            for (int broken = 0; broken < 12; broken++) {
                NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(stage.level, stage.block(0, -1, 0),
                        Blocks.STONE.defaultBlockState(), stage.player));
            }
        });
        List<BlockPos> blocks = wall(stage, 2);
        blocks.addAll(wall(stage, 3));
        stage.dig(4, blocks);
        stage.lasts(130);
    }

    private static void repairSpark(ClipStage stage) {
        ItemStack sword = stage.hold(Items.DIAMOND_SWORD);
        sword.setDamageValue(sword.getMaxDamage() * 4 / 5);
        stage.watchGain("aqua", " uses", () -> sword.getMaxDamage() - stage.player.getMainHandItem().getDamageValue());
        stage.view(0, 60, 5.5, 1.6, 0, 1);
        for (int depth = 2; depth <= 5; depth++) {
            wall(stage, depth).forEach(pos -> stage.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        }
        for (int i = 0; i < 4; i++) {
            stage.attack(20 + i * 20, stage.husk(i * 1.1 - 1.65, 2, 5));
        }
        stage.lasts(115);
    }

    private static void gaiasStep(ClipStage stage) {
        stage.hold(Items.IRON_HOE);
        stage.view(0, 38, 8, 4.2, 0, 1);
        LegendarySet.field(stage.level, BlockPos.containing(stage.center));
        BlockPos.betweenClosed(stage.block(7, 0, -7), stage.block(-7, 0, 7)).forEach(pos -> {
            if (stage.level.getBlockState(pos).getOptionalValue(CropBlock.AGE).orElse(CropBlock.MAX_AGE) < CropBlock.MAX_AGE) {
                stage.level.setBlockAndUpdate(pos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 5));
            }
        });
        stage.at(4, () -> stage.lookAt(stage.block(0, 0, 1).getCenter()));
        stage.at(34, () -> harvest(stage));
        stage.lasts(90);
    }

    private static void harvest(ClipStage stage) {
        BlockPos ripe = BlockPos.betweenClosedStream(stage.block(1, 0, 0), stage.block(-1, 0, 2)).map(BlockPos::immutable)
                .filter(pos -> stage.level.getBlockState(pos).getOptionalValue(CropBlock.AGE).orElse(0) == CropBlock.MAX_AGE)
                .findFirst().orElseThrow();
        stage.lookAt(ripe.getCenter());
        stage.player.swing(InteractionHand.MAIN_HAND, true);
        stage.breakNow(ripe, stage.level.getBlockState(ripe));
    }

    private static void fisherKing(ClipStage stage) {
        stage.hold(Items.FISHING_ROD);
        stage.player.setHealth(8);
        stage.view(0, 58, 7, 2.4, 0, 2.6);
        for (int side = -3; side <= 3; side++) {
            for (int ahead = 2; ahead <= 7; ahead++) {
                stage.level.setBlockAndUpdate(stage.block(side, 0, ahead), Blocks.AIR.defaultBlockState());
                stage.level.setBlockAndUpdate(stage.block(side, -1, ahead), Blocks.WATER.defaultBlockState());
                stage.level.setBlockAndUpdate(stage.block(side, -2, ahead), Blocks.WATER.defaultBlockState());
            }
        }
        stage.at(4, () -> stage.lookAt(stage.spot(0, 5)));
        stage.at(12, () -> castRod(stage));
        stage.at(56, () -> {
            FishingHook hook = stage.player.fishing;
            hook.setDeltaMovement(hook.getDeltaMovement().add(0, -0.35, 0));
            ObfuscationReflectionHelper.setPrivateValue(FishingHook.class, hook, 30, "nibble");
        });
        stage.at(64, () -> castRod(stage));
        stage.lasts(110);
    }

    private static void castRod(ClipStage stage) {
        stage.player.getMainHandItem().use(stage.level, stage.player, InteractionHand.MAIN_HAND);
        stage.player.swing(InteractionHand.MAIN_HAND, true);
    }

    private static void heartyMeals(ClipStage stage) {
        stage.hold(Items.COOKED_BEEF);
        stage.player.getFoodData().setFoodLevel(8);
        stage.firstPerson();
        stage.drink(10);
        stage.lasts(95);
    }

    private static void boundPack(ClipStage stage) {
        stage.view(0, 66, 5.5, 1.6, 0, 2);
        stage.equipOnly();
        Husk husk = stage.husk(0, 4.2, 900);
        Wolf wolf = stage.mob(EntityType.WOLF, 0.9, 2.2, 40);
        wolf.tame(stage.player);
        wolf.setNoAi(false);
        wolf.targetSelector.removeAllGoals(goal -> true);
        stage.eachTick(() -> wolf.setTarget(husk));
        stage.at(60, () -> {
            stage.equipLegendary(new SkillEffect.Attribute("minecraft:generic.attack_damage", "add_value", 10.0));
            PetInheritance.inherit(wolf, stage.player);
        });
        stage.lasts(130);
    }

    private static void twinBirths(ClipStage stage) {
        stage.equipOnly(new SkillEffect.Special("twin_birth", 1.0, 0.0, 0));
        stage.hold(Items.WHEAT);
        stage.view(0, 60, 6, 2, 0, 2.4);
        Cow mother = stage.mob(EntityType.COW, -1.2, 3.4, 10);
        Cow father = stage.mob(EntityType.COW, 1.2, 3.4, 10);
        stage.at(12, () -> feed(stage, mother));
        stage.at(26, () -> feed(stage, father));
        stage.at(28, () -> {
            mother.setNoAi(false);
            father.setNoAi(false);
        });
        stage.eachTick(() -> presentCalves(stage));
        stage.lasts(150);
    }

    private static void presentCalves(ClipStage stage) {
        List<Cow> calves = stage.level.getEntitiesOfClass(Cow.class, AABB.ofSize(stage.center, 24, 8, 24), Cow::isBaby);
        for (int i = 0; i < calves.size(); i++) {
            Cow calf = calves.get(i);
            if (!calf.isNoAi()) {
                Vec3 spot = stage.spot(2.4, 2 + i * 1.5);
                calf.setNoAi(true);
                calf.moveTo(spot.x, spot.y, spot.z, 120, 0);
                calf.setYHeadRot(120);
                calf.setYBodyRot(120);
            }
        }
    }

    private static void feed(ClipStage stage, Cow cow) {
        stage.lookAt(cow.getEyePosition());
        stage.player.swing(InteractionHand.MAIN_HAND, true);
        cow.setInLove(stage.player);
    }

    private static void masterChef(ClipStage stage) {
        BlockPos pos = stage.block(0, 0, 2);
        stage.level.setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState());
        FurnaceBlockEntity furnace = (FurnaceBlockEntity) stage.level.getBlockEntity(pos);
        furnace.setItem(2, new ItemStack(Items.COOKED_BEEF, 4));
        stage.view(0, 60, 5, 1.6, 0, 1);
        stage.at(6, () -> stage.lookAt(pos.getCenter()));
        stage.onClient(18, MediaQa::parkCursor);
        stage.at(18, () -> stage.player.openMenu(furnace));
        stage.at(52, () -> {
            stage.player.containerMenu.clicked(2, 0, ClickType.QUICK_MOVE, stage.player);
            stage.player.containerMenu.broadcastChanges();
        });
        stage.lasts(105);
    }

    private static Item magicItem(String name) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", name));
    }

    private static void mage(ClipStage stage, float mana) {
        stage.hold(magicItem("graybeard_staff"));
        stage.stopManaRegeneration();
        stage.setMana(mana);
        stage.watchLoss("aqua", " mana", stage::manaLeft);
        stage.view(0, 58, 6, 1.5, 0, 2.6);
    }

    private static void arcaneSurge(ClipStage stage) {
        mage(stage, 30);
        Husk husk = stage.husk(0, 6, 900);
        stage.cast(16, "magic_missile", husk);
        stage.cast(34, "magic_missile", husk);
        stage.cast(52, "magic_missile", husk);
        stage.lasts(105);
    }

    private static void spellSiphon(ClipStage stage) {
        mage(stage, 100);
        stage.player.setHealth(6);
        Husk husk = stage.husk(0, 6, 900);
        stage.cast(16, "magic_missile", husk);
        stage.cast(40, "magic_missile", husk);
        stage.cast(64, "magic_missile", husk);
        stage.lasts(105);
    }

    private static void endlessWell(ClipStage stage) {
        mage(stage, 100);
        Husk husk = stage.husk(0, 6, 900);
        for (int cast = 0; cast < 8; cast++) {
            castShowingFreeOnes(stage, 12 + cast * 13, husk);
        }
        stage.lasts(130);
    }

    private static void castShowingFreeOnes(ClipStage stage, int tick, Husk husk) {
        int[] before = new int[1];
        stage.at(tick, () -> before[0] = stage.manaLeft());
        stage.cast(tick, "magic_missile", husk);
        stage.at(tick + 4, () -> {
            if (stage.manaLeft() == before[0]) {
                stage.popup(stage.player, ClipStage.popupText("0 mana", "green"));
            }
        });
    }

    private static void twinCast(ClipStage stage) {
        mage(stage, 100);
        stage.equipOnly(new SkillEffect.Special("recast_spell", 1.0, 0.0, 0));
        Husk husk = stage.husk(0, 6, 900);
        stage.cast(18, "magic_missile", husk);
        stage.cast(54, "magic_missile", husk);
        stage.lasts(95);
    }

    private static void manaShield(ClipStage stage) {
        mage(stage, 100);
        stage.view(0, 72, 5.8, 0.7, 0, 1.2);
        Husk husk = stage.husk(0, 2.2, 900);
        stage.equipOnly();
        stage.at(3, () -> stage.popup(stage.player, ClipStage.popupText("Without the skill", "white")));
        stage.strike(26, husk, 8);
        stage.at(54, () -> {
            stage.equipLegendary();
            stage.popup(stage.player, ClipStage.popupText("With Mana Shield", "white"));
        });
        stage.strike(77, husk, 8);
        stage.lasts(108);
    }

    private static void leyline(ClipStage stage) {
        mage(stage, 100);
        Husk husk = stage.husk(0, 6, 900);
        stage.equipOnly();
        stage.cast(12, "magic_missile", husk);
        stage.at(24, () -> stage.equipLegendary());
        stage.cast(88, "magic_missile", husk);
        stage.lasts(125);
    }
}
