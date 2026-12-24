package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;

import java.util.Set;

public record Attunement(double offenseDoublings, double survivalDoublings, Settings settings) {
    private static final double STEPS_PER_DOUBLING = 4;
    private static final double GENTLE_GROWTH = 0.05;
    private static final double MAX_GENTLE_FACTOR = 1.5;
    private static final String ADD_VALUE = "add_value";
    private static final Set<String> FLAT_OFFENSE = Set.of("ars_nouveau:ars_nouveau.perk.spell_damage", "lodestone:magic_damage",
            "apothic_attributes:fire_damage", "apothic_attributes:cold_damage");
    private static final Set<String> PERCENT_OFFENSE = Set.of("celestialskilltree:light_weapon_damage", "celestialskilltree:heavy_weapon_damage",
            "celestialskilltree:projectile_damage", "celestialskilltree:crossbow_damage", "celestialskilltree:charged_shot_damage",
            "celestialskilltree:long_range_damage", "celestialskilltree:low_health_damage", "celestialskilltree:crit_damage",
            "irons_spellbooks:spell_power", "irons_spellbooks:summon_damage", "l2damagetracker:bow_strength",
            "puffish_attributes:magic_damage", "puffish_attributes:melee_damage", "puffish_attributes:ranged_damage",
            "puffish_attributes:tamed_damage");
    private static final String SCHOOL_SPELL_POWER_PREFIX = "irons_spellbooks:";
    private static final String SCHOOL_SPELL_POWER_SUFFIX = "_spell_power";
    private static final Set<String> PERCENT_SURVIVAL = Set.of("minecraft:generic.armor", "minecraft:generic.armor_toughness");
    private static final Set<String> GENTLE = Set.of("celestialskilltree:crit_chance", "celestialskilltree:dodge_chance",
            "celestialskilltree:lifesteal", "celestialskilltree:damage_reduction", "celestialskilltree:magic_resistance",
            "celestialskilltree:healing_received", "minecraft:generic.movement_speed");
    private static final Set<String> GENTLE_WHEN_HIDDEN = Set.of("celestialskilltree:potion_duration", "minecraft:generic.luck",
            "minecraft:generic.knockback_resistance", "neoforge:swim_speed", "curseofpandora:spell_tolerance");
    private static final double MAX_HIDDEN_CHANCE_FACTOR = 2.5;
    private static final Set<String> MOB_EFFECT_ACTIONS = Set.of("self_effect", "target_effect", "area_effect", "ally_effect", "ignite_target");
    private static final String STRENGTH = "minecraft:strength";
    private static final String ABSORPTION = "minecraft:absorption";
    private static final String SATURATION = "minecraft:saturation";
    private static final int MAX_EFFECT_LEVEL = 10;
    private static final int UNLIMITED_HEAL_COOLDOWN_TICKS = 80;
    private static final int UNLIMITED_MEAL_COOLDOWN_TICKS = 200;
    private static final double DOUBLINGS_PER_MEAL_LEVEL = 2;
    private static final Set<String> OFFENSE_ACTIONS = Set.of("burst", "smite_target", "chaos_target");
    private static final Set<String> SURVIVAL_ACTIONS = Set.of("heal", "cheat_death");

    public record Settings(double percentGrowth, double flatExponent, double maxPercentFactor, double maxFlatFactor) {
    }

    public static Attunement of(double offenseDoublings, double survivalDoublings, Settings settings) {
        return new Attunement(stepped(offenseDoublings), stepped(survivalDoublings), settings);
    }

    private static double stepped(double doublings) {
        return Math.max(0, Math.floor(doublings * STEPS_PER_DOUBLING) / STEPS_PER_DOUBLING);
    }

    public double percentOffense() {
        return percent(offenseDoublings);
    }

    public double flatOffense() {
        return flat(offenseDoublings);
    }

    public double percentSurvival() {
        return percent(survivalDoublings);
    }

    public double flatSurvival() {
        return flat(survivalDoublings);
    }

    private double percent(double doublings) {
        return Math.min(settings.maxPercentFactor(), 1 + settings.percentGrowth() * doublings);
    }

    private double flat(double doublings) {
        return Math.min(settings.maxFlatFactor(), Math.pow(2, doublings * settings.flatExponent()));
    }

    private double gentle() {
        return Math.min(MAX_GENTLE_FACTOR, 1 + GENTLE_GROWTH * Math.max(offenseDoublings, survivalDoublings));
    }

    private double hiddenChance() {
        return Math.min(MAX_HIDDEN_CHANCE_FACTOR, percent(Math.max(offenseDoublings, survivalDoublings)));
    }

    public SkillEffect attune(SkillEffect effect, boolean hidden) {
        return switch (effect) {
            case SkillEffect.Attribute attribute when attribute.amount() > 0 ->
                    CompiledBuild.scaled(attribute, attributeFactor(attribute.attribute(), attribute.operation(), hidden));
            case SkillEffect.ConditionalAttribute conditional when conditional.amount() > 0 ->
                    CompiledBuild.scaled(conditional, attributeFactor(conditional.attribute(), conditional.operation(), hidden));
            case SkillEffect.DamageModifier damage when damage.dealt() && damage.amount() > 0 ->
                    CompiledBuild.scaled(damage, percentOffense());
            case SkillEffect.Trigger trigger -> attuned(trigger, hidden);
            default -> effect;
        };
    }

    private double attributeFactor(String attribute, String operation, boolean hidden) {
        boolean flat = operation.equals(ADD_VALUE);
        if (attribute.equals("minecraft:generic.attack_damage")) {
            return flat ? flatOffense() : percentOffense();
        }
        if (attribute.equals("minecraft:generic.max_health")) {
            return flat ? flatSurvival() : percentSurvival();
        }
        if (FLAT_OFFENSE.contains(attribute)) {
            return flatOffense();
        }
        if (PERCENT_OFFENSE.contains(attribute) || isSchoolSpellPower(attribute)) {
            return percentOffense();
        }
        if (PERCENT_SURVIVAL.contains(attribute)) {
            return percentSurvival();
        }
        if (GENTLE.contains(attribute)) {
            return hidden ? hiddenChance() : gentle();
        }
        return hidden && GENTLE_WHEN_HIDDEN.contains(attribute) ? gentle() : 1;
    }

    private static boolean isSchoolSpellPower(String attribute) {
        return attribute.startsWith(SCHOOL_SPELL_POWER_PREFIX) && attribute.endsWith(SCHOOL_SPELL_POWER_SUFFIX);
    }

    private SkillEffect attuned(SkillEffect.Trigger trigger, boolean hidden) {
        SkillEffect.Action action = trigger.action();
        if (trigger.cooldownTicks() == 0) {
            return restrained(trigger);
        }
        return hidden && MOB_EFFECT_ACTIONS.contains(action.type()) ? with(trigger, prolonged(action), trigger.cooldownTicks())
                : with(trigger, resized(action, actionFactor(action.type())), trigger.cooldownTicks());
    }

    private SkillEffect restrained(SkillEffect.Trigger trigger) {
        SkillEffect.Action action = trigger.action();
        int cooldownTicks = cooldownTicks(trigger);
        if (isHeal(action)) {
            return with(trigger, resized(action, percentSurvival()), cooldownTicks);
        }
        if (isMeal(action)) {
            int amplifier = (int) Math.min(action.amplifier(), survivalDoublings / DOUBLINGS_PER_MEAL_LEVEL);
            return with(trigger, with(action, action.durationTicks(), amplifier), cooldownTicks);
        }
        return with(trigger, resized(action, actionFactor(action.type())), cooldownTicks);
    }

    public static int cooldownTicks(SkillEffect.Trigger trigger) {
        if (trigger.cooldownTicks() > 0) {
            return trigger.cooldownTicks();
        }
        return isHeal(trigger.action()) ? UNLIMITED_HEAL_COOLDOWN_TICKS : isMeal(trigger.action()) ? UNLIMITED_MEAL_COOLDOWN_TICKS : 0;
    }

    private static boolean isHeal(SkillEffect.Action action) {
        return action.type().equals("heal");
    }

    private static boolean isMeal(SkillEffect.Action action) {
        return action.type().equals("self_effect") && action.effect().equals(SATURATION);
    }

    private SkillEffect.Action prolonged(SkillEffect.Action action) {
        int duration = (int) Math.round(action.durationTicks() * gentle());
        double levelFactor = STRENGTH.equals(action.effect()) ? percentOffense() : ABSORPTION.equals(action.effect()) ? percentSurvival() : 1;
        int level = action.amplifier() + 1;
        int grown = (int) Math.min(Math.max(level, MAX_EFFECT_LEVEL), Math.round(level * levelFactor));
        return with(action, duration, grown - 1);
    }

    public CookedFood.Seasoning season(CookedFood.Seasoning seasoning) {
        SkillEffect.Action grown = prolonged(new SkillEffect.Action("self_effect", 0, seasoning.effect(), seasoning.durationTicks(),
                seasoning.amplifier()));
        return new CookedFood.Seasoning(seasoning.id(), seasoning.effect(), grown.durationTicks(), grown.amplifier());
    }

    private static SkillEffect.Action resized(SkillEffect.Action action, double factor) {
        return new SkillEffect.Action(action.type(), action.amount() * factor, action.effect(), action.durationTicks(), action.amplifier());
    }

    private static SkillEffect.Action with(SkillEffect.Action action, int durationTicks, int amplifier) {
        return new SkillEffect.Action(action.type(), action.amount(), action.effect(), durationTicks, amplifier);
    }

    private static SkillEffect.Trigger with(SkillEffect.Trigger trigger, SkillEffect.Action action, int cooldownTicks) {
        return new SkillEffect.Trigger(trigger.trigger(), action, cooldownTicks, trigger.condition());
    }

    private double actionFactor(String action) {
        if (OFFENSE_ACTIONS.contains(action)) {
            return flatOffense();
        }
        return SURVIVAL_ACTIONS.contains(action) ? flatSurvival() : 1;
    }
}
