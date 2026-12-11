package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttunementTest {
    private static final double TOLERANCE = 1e-9;
    private static final Attunement.Settings DEFAULTS = new Attunement.Settings(0.48, 0.6, 10, 1_000);
    private static final Attunement VANILLA = Attunement.of(0, 0, DEFAULTS);
    private static final Attunement OFFENSE = Attunement.of(10, 0, DEFAULTS);
    private static final Attunement SURVIVAL = Attunement.of(0, 10, DEFAULTS);
    private static final double PERCENT = 1 + 0.48 * 10;
    private static final double FLAT = 64;
    private static final int COOLDOWN = 100;
    private static final String SATURATION = "minecraft:saturation";

    private static double hiddenAttribute(Attunement attunement, String id, double amount) {
        return ((SkillEffect.Attribute) attunement.attune(new SkillEffect.Attribute(id, "add_value", amount), true)).amount();
    }

    private static SkillEffect.Trigger hidden(Attunement attunement, SkillEffect.Action action, int cooldown) {
        return (SkillEffect.Trigger) attunement.attune(new SkillEffect.Trigger("on_eat", action, cooldown), true);
    }

    private static double attribute(Attunement attunement, String id, String operation, double amount) {
        return ((SkillEffect.Attribute) attunement.attune(new SkillEffect.Attribute(id, operation, amount), false)).amount();
    }

    private static double dealt(Attunement attunement, boolean dealt, double amount) {
        return ((SkillEffect.DamageModifier) attunement.attune(
                new SkillEffect.DamageModifier(dealt, "melee", amount, Optional.empty()), false)).amount();
    }

    private static double action(Attunement attunement, String type, double amount) {
        SkillEffect.Action action = new SkillEffect.Action(type, amount, "", 0, 0);
        return ((SkillEffect.Trigger) attunement.attune(new SkillEffect.Trigger("on_crit", action, COOLDOWN), false)).action().amount();
    }

    @Test
    void aVanillaWorldChangesNothing() {
        assertEquals(0.5, attribute(VANILLA, "minecraft:generic.attack_damage", "add_value", 0.5), TOLERANCE);
        assertEquals(0.005, attribute(VANILLA, "celestialskilltree:projectile_damage", "add_value", 0.005), TOLERANCE);
        assertEquals(8, action(VANILLA, "burst", 8), TOLERANCE);
    }

    @Test
    void halfAPercentIsWorthAboutFourAgainstHalfAMillionHealth() {
        Attunement endgame = Attunement.of(Math.log(500_000 / 20.0) / Math.log(2), 0, DEFAULTS);
        assertEquals(0.04, attribute(endgame, "celestialskilltree:projectile_damage", "add_value", 0.005), 0.001);
        assertEquals(434, endgame.flatOffense(), 40);
    }

    @Test
    void offenseAndSurvivalGrowApart() {
        assertEquals(FLAT, attribute(OFFENSE, "minecraft:generic.attack_damage", "add_value", 1), TOLERANCE);
        assertEquals(PERCENT, attribute(OFFENSE, "minecraft:generic.attack_damage", "add_multiplied_total", 1), TOLERANCE);
        assertEquals(PERCENT, attribute(OFFENSE, "irons_spellbooks:fire_spell_power", "add_multiplied_base", 1), TOLERANCE);
        assertEquals(1, attribute(OFFENSE, "minecraft:generic.max_health", "add_value", 1), TOLERANCE);
        assertEquals(FLAT, attribute(SURVIVAL, "minecraft:generic.max_health", "add_value", 1), TOLERANCE);
        assertEquals(PERCENT, attribute(SURVIVAL, "minecraft:generic.armor", "add_value", 1), TOLERANCE);
        assertEquals(1, attribute(SURVIVAL, "minecraft:generic.attack_damage", "add_value", 1), TOLERANCE);
    }

    @Test
    void chancesGrowGently() {
        assertEquals(0.15, attribute(OFFENSE, "celestialskilltree:crit_chance", "add_value", 0.1), TOLERANCE);
    }

    @Test
    void drawbacksAndUtilityStay() {
        assertEquals(-4, attribute(SURVIVAL, "minecraft:generic.max_health", "add_value", -4), TOLERANCE);
        assertEquals(-0.1, dealt(OFFENSE, true, -0.1), TOLERANCE);
        assertEquals(0.2, dealt(OFFENSE, false, 0.2), TOLERANCE);
        assertEquals(-0.6, dealt(SURVIVAL, false, -0.6), TOLERANCE);
        assertEquals(2, attribute(OFFENSE, "minecraft:player.entity_interaction_range", "add_value", 2), TOLERANCE);
        assertEquals(0.1, attribute(OFFENSE, "minecraft:generic.attack_speed", "add_multiplied_base", 0.1), TOLERANCE);
    }

    @Test
    void damagingAndHealingPowersGrowButRangesDoNot() {
        assertEquals(0.3 * PERCENT, dealt(OFFENSE, true, 0.3), TOLERANCE);
        assertEquals(8 * FLAT, action(OFFENSE, "burst", 8), TOLERANCE);
        assertEquals(2 * FLAT, action(SURVIVAL, "heal", 2), TOLERANCE);
        assertEquals(32, action(OFFENSE, "sunstrike", 32), TOLERANCE);
        assertEquals(6, action(OFFENSE, "area_effect", 6), TOLERANCE);
    }

    @Test
    void hiddenChancesGrowMoreThanOrdinaryOnes() {
        assertEquals(0.10, hiddenAttribute(OFFENSE, "celestialskilltree:lifesteal", 0.04), TOLERANCE);
        assertEquals(0.04, hiddenAttribute(VANILLA, "celestialskilltree:lifesteal", 0.04), TOLERANCE);
        assertEquals(3, hiddenAttribute(OFFENSE, "minecraft:generic.luck", 2), TOLERANCE);
        assertEquals(2, attribute(OFFENSE, "minecraft:generic.luck", "add_value", 2), TOLERANCE);
    }

    @Test
    void anUnlimitedHealWaitsAndGrowsLess() {
        SkillEffect.Trigger flesh = hidden(SURVIVAL, new SkillEffect.Action("heal", 6, "", 0, 0), 0);
        assertEquals(80, flesh.cooldownTicks());
        assertEquals(6 * PERCENT, flesh.action().amount(), TOLERANCE);
    }

    @Test
    void anUnlimitedMealStartsSmallAndEndsAtItsFullSize() {
        SkillEffect.Action feast = new SkillEffect.Action("self_effect", 0, SATURATION, 4, 4);
        assertEquals(0, hidden(VANILLA, feast, 0).action().amplifier());
        assertEquals(4, hidden(SURVIVAL, feast, 0).action().amplifier());
        assertEquals(4, hidden(SURVIVAL, feast, 0).action().durationTicks());
        assertEquals(200, hidden(VANILLA, feast, 0).cooldownTicks());
    }

    @Test
    void hiddenPowersLastLongerUnlessTheyNeverWait() {
        SkillEffect.Action slow = new SkillEffect.Action("target_effect", 0, "minecraft:slowness", 40, 4);
        assertEquals(60, hidden(OFFENSE, slow, COOLDOWN).action().durationTicks());
        assertEquals(4, hidden(OFFENSE, slow, COOLDOWN).action().amplifier());
        assertEquals(slow, hidden(OFFENSE, slow, 0).action());
        assertEquals(slow, hidden(VANILLA, slow, COOLDOWN).action());
    }

    @Test
    void hiddenStrengthAndAbsorptionGainLevels() {
        SkillEffect.Action strength = new SkillEffect.Action("self_effect", 0, "minecraft:strength", 200, 1);
        assertEquals(9, hidden(OFFENSE, strength, COOLDOWN).action().amplifier());
        SkillEffect.Action absorption = new SkillEffect.Action("self_effect", 0, "minecraft:absorption", 200, 0);
        assertEquals(5, hidden(SURVIVAL, absorption, COOLDOWN).action().amplifier());
    }

    @Test
    void factorsStopAtTheirCaps() {
        Attunement absurd = Attunement.of(100, 100, DEFAULTS);
        assertEquals(10, absurd.percentOffense(), TOLERANCE);
        assertEquals(1_000, absurd.flatSurvival(), TOLERANCE);
        assertEquals(1.5, attribute(absurd, "celestialskilltree:dodge_chance", "add_value", 1), TOLERANCE);
    }

    @Test
    void smallChangesShareAStep() {
        assertEquals(Attunement.of(3.26, 0, DEFAULTS), Attunement.of(3.49, 0, DEFAULTS));
    }

    @Test
    void seasoningsLastLongerAndStrengthGainsLevelsLikeHiddenPowers() {
        CookedFood.Seasoning spicy = new CookedFood.Seasoning("spicy", "minecraft:strength", 600, 0);
        assertEquals(spicy, VANILLA.season(spicy));
        assertEquals(new CookedFood.Seasoning("spicy", "minecraft:strength", 900, 5), OFFENSE.season(spicy));
        CookedFood.Seasoning comforting = new CookedFood.Seasoning("comforting", "minecraft:regeneration", 200, 0);
        assertEquals(new CookedFood.Seasoning("comforting", "minecraft:regeneration", 300, 0), SURVIVAL.season(comforting));
    }
}
