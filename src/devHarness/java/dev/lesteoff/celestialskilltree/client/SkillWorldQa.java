package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.List;

final class SkillWorldQa {
    private static final List<String> NEW_SKILLS = List.of("marksman/camper", "marksman/snare_shot", "duelist/night_owl",
            "guardian/perfect_parry", "guardian/team_shield", "berserker/storm_mode", "arcanist/full_buff", "artificer/almost_broken",
            "colonist/foodie", "colonist/speed_farm", "colonist/afk_fishing", "colonist/meal_prep");
    private static final List<String> NEW_MAGE_SKILLS = List.of("mage/barrier", "mage/mana_steal", "mage/night_caster", "mage/kite",
            "mage/spell_vamp", "mage/turret");
    private static final int SETTLE_TICKS = 20;

    private SkillWorldQa() {
    }

    static void addSteps(QaScript qa) {
        act(qa, "get ready", () -> {
            Minecraft.getInstance().setScreen(null);
            VisualQa.hideTutorial();
            List.of("gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule doDaylightCycle false",
                    "difficulty normal", "weather clear", "tp @s ~ ~ ~ 180 5", "celestialskilltree points add @s 60").forEach(InWorldQa::command);
        });
        addSkillSteps(qa);
        addCommunitySteps(qa);
        addRootedSteps(qa);
        addForecastSteps(qa);
    }

    private static void addSkillSteps(QaScript qa) {
        boolean mageJoins = ModList.get().isLoaded("irons_spellbooks");
        for (String skill : mageJoins ? NEW_MAGE_SKILLS : NEW_SKILLS) {
            act(qa, "hover " + skill, () -> {
                String nodeId = id(skill);
                boolean drawn = ClientSkillState.graph().orElseThrow().nodes().containsKey(nodeId);
                qa.expect("the tree has " + skill, drawn);
                SkillTreeScreen tree = tree();
                if (drawn) {
                    TreeScreenQa.zoom(tree, 1.2, nodeId);
                    TreeScreenQa.hover(tree, nodeId);
                }
            });
            capture(qa, "skill_" + skill.replace('/', '_'));
        }
        act(qa, "read the birth sign", () -> TreeScreenQa.openSign(tree()));
        capture(qa, "birth_sign_level");
    }

    private static void addCommunitySteps(QaScript qa) {
        act(qa, "open the community tree", () -> Minecraft.getInstance().setScreen(new CommunityScreen(null)));
        capture(qa, "community_second_ring");
    }

    private static void addRootedSteps(QaScript qa) {
        act(qa, "get rooted", () -> InWorldQa.command("effect give @s " + id("rooted") + " 60"));
        act(qa, "open the inventory", () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        capture(qa, "rooted_inventory");
        act(qa, "close the inventory", () -> {
            Minecraft.getInstance().setScreen(null);
            InWorldQa.command("effect clear @s");
            InWorldQa.command("time set midnight");
            Minecraft.getInstance().gui.getChat().clearMessages(false);
        });
    }

    private static void addForecastSteps(QaScript qa) {
        act(qa, "look through the telescope", () -> InWorldQa.onServerPlayer(SkillWorldQa::lookThroughATelescope));
        capture(qa, "telescope_forecast");
    }

    private static void lookThroughATelescope(ServerPlayer player) {
        BlockPos telescope = player.blockPosition().west(3);
        ServerLevel level = player.serverLevel();
        level.setBlockAndUpdate(telescope, ModBlocks.TELESCOPE.get().defaultBlockState());
        level.getBlockState(telescope).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(telescope), Direction.UP, telescope, false));
    }

    private static void act(QaScript qa, String name, Runnable action) {
        qa.step(name, action, () -> qa.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
    }

    private static void capture(QaScript qa, String name) {
        qa.then("capture " + name, () -> qa.capture(name + ".png"));
        qa.pause("let the shot finish", 2);
    }

    private static SkillTreeScreen tree() {
        if (!(Minecraft.getInstance().screen instanceof SkillTreeScreen)) {
            Minecraft.getInstance().setScreen(new SkillTreeScreen());
        }
        return (SkillTreeScreen) Minecraft.getInstance().screen;
    }

    private static String id(String path) {
        return CelestialSkillTree.MODID + ":" + path;
    }
}
