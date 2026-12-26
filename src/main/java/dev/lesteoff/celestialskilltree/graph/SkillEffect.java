package dev.lesteoff.celestialskilltree.graph;

import java.util.Optional;
import java.util.Set;

public sealed interface SkillEffect {
    Set<String> OPERATIONS = Set.of("add_value", "add_multiplied_base", "add_multiplied_total");
    Set<String> TRIGGERS = Set.of("on_crit", "on_dodge", "on_block", "on_kill", "on_projectile_kill", "on_hurt",
            "on_low_health", "on_potion", "on_full_charge_hit", "on_block_break", "on_eat", "on_first_hit", "on_perfect_block");
    Set<String> DAMAGE_SCOPES = Set.of("melee", "projectile", "magic", "fire", "all");
    String TAG_PREFIX = "#";

    String type();

    static boolean isTagScope(String scope) {
        return scope.startsWith(TAG_PREFIX);
    }

    static String tagOf(String scope) {
        return scope.substring(TAG_PREFIX.length());
    }

    static boolean isKnownScope(String scope) {
        return isTagScope(scope) ? Ids.isValid(tagOf(scope)) : DAMAGE_SCOPES.contains(scope);
    }

    static boolean isKnownTrigger(String trigger) {
        return TRIGGERS.contains(trigger) || Ids.isValid(trigger);
    }

    record Attribute(String attribute, String operation, double amount) implements SkillEffect {
        public String type() {
            return "attribute";
        }
    }

    record ConditionalAttribute(String attribute, String operation, double amount, Condition condition)
            implements SkillEffect {
        public String type() {
            return "conditional_attribute";
        }
    }

    record DamageModifier(boolean dealt, String scope, double amount, Optional<Condition> condition)
            implements SkillEffect {
        public String type() {
            return "damage_modifier";
        }
    }

    record Trigger(String trigger, Action action, int cooldownTicks, Optional<Condition> condition) implements SkillEffect {
        public Trigger(String trigger, Action action, int cooldownTicks) {
            this(trigger, action, cooldownTicks, Optional.empty());
        }

        public String type() {
            return "trigger";
        }
    }

    record Seasoning(String id, String effect, int durationTicks, int amplifier, Optional<String> itemTag) implements SkillEffect {
        private static final Set<String> WITHOUT_LEVELS = Set.of("minecraft:fire_resistance", "minecraft:water_breathing",
                "minecraft:night_vision", "minecraft:slow_falling", "minecraft:invisibility", "farmersdelight:nourishment",
                "farmersdelight:comfort");
        private static final int STRONGER_DURATION_SHARE = 3;

        public String type() {
            return "seasoning";
        }

        public Seasoning atRank(int rank) {
            if (rank < 2) {
                return this;
            }
            return WITHOUT_LEVELS.contains(effect) ? new Seasoning(id, effect, durationTicks * 2, amplifier, itemTag)
                    : new Seasoning(id, effect, durationTicks * 2 / STRONGER_DURATION_SHARE, amplifier + 1, itemTag);
        }
    }

    record ConditionalEffect(String effect, int amplifier, Condition condition) implements SkillEffect {
        public String type() {
            return "conditional_effect";
        }
    }

    record Special(String kind, double amount, double cap, int durationTicks) implements SkillEffect {
        public static final Set<String> KINDS = Set.of(
                "store_damage", "missing_health_attack_speed", "execute",
                "reflect_damage", "block_absorption", "taunt",
                "first_hit_crit", "dodge_stacks", "target_streak",
                "piercing_arrows", "ricochet", "mark_target",
                "refund_mana", "recast_spell", "mana_shield", "leyline",
                "perpetual_potion", "potion_amplify", "cleanse",
                "no_durability_loss", "break_streak", "repair_held",
                "pet_inheritance_full", "twin_birth", "double_cook");

        public String type() {
            return "special";
        }
    }

    record Action(String type, double amount, String effect, int durationTicks, int amplifier) {
        public static final Set<String> TYPES = Set.of("heal", "heal_percent", "restore_mana", "blood_for_mana", "self_effect", "target_effect",
                "ignite_target", "gust", "pull", "raise_ally", "cheat_death", "sunstrike",
                "stacking_self_effect", "blink_behind_target", "burst", "area_effect", "web_target", "launch_target", "smite_target", "lunge", "chaos_target",
                "consume_allies", "shadow_exchange", "sacrifice_ally", "grow_area", "grant_experience", "ally_effect");
    }
}
