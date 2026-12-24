package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SpecialEffects {
    private static final String ICON_PREFIX = "celestialskilltree:textures/skill_icons/legendary_";
    private static final Map<String, Special> SPECIALS = new LinkedHashMap<>();

    private record Special(String icon, String fields) {
    }

    static {
        SPECIALS.put("store_damage", new Special("berserker_boiling_blood", "\"cap\":1"));
        SPECIALS.put("execute", new Special("berserker_executioner", "\"amount\":0.15"));
        SPECIALS.put("missing_health_attack_speed", new Special("berserker_pain_feeds", "\"amount\":0.04"));
        SPECIALS.put("first_hit_crit", new Special("duelist_first_blood", "\"amount\":3"));
        SPECIALS.put("target_streak", new Special("duelist_momentum", "\"amount\":0.1,\"cap\":1,\"duration_ticks\":60"));
        SPECIALS.put("dodge_stacks", new Special("duelist_dance_of_blades", "\"amount\":0.15,\"cap\":5"));
        SPECIALS.put("piercing_arrows", new Special("marksman_piercing_light", ""));
        SPECIALS.put("ricochet", new Special("marksman_ricochet", "\"amount\":10,\"cap\":3"));
        SPECIALS.put("mark_target", new Special("marksman_deadeye_mark", "\"amount\":0.5,\"duration_ticks\":200"));
        SPECIALS.put("reflect_damage", new Special("guardian_star_thorns", "\"amount\":1,\"cap\":1"));
        SPECIALS.put("block_absorption", new Special("guardian_shield_wall", "\"amount\":1,\"cap\":0.5"));
        SPECIALS.put("taunt", new Special("guardian_taunting_presence", "\"amount\":10"));
        SPECIALS.put("refund_mana", new Special("mage_endless_well", "\"amount\":4"));
        SPECIALS.put("recast_spell", new Special("mage_twin_cast", "\"amount\":0.2"));
        SPECIALS.put("mana_shield", new Special("mage_mana_shield", "\"amount\":0.5,\"cap\":1"));
        SPECIALS.put("leyline", new Special("mage_leyline", "\"amount\":0.3,\"cap\":3.5,\"duration_ticks\":40"));
        SPECIALS.put("perpetual_potion", new Special("arcanist_perpetual_brew", ""));
        SPECIALS.put("potion_amplify", new Special("arcanist_double_dose", "\"amount\":1"));
        SPECIALS.put("cleanse", new Special("arcanist_cleansing_draught", "\"duration_ticks\":200"));
        SPECIALS.put("no_durability_loss", new Special("artificer_unbreakable", ""));
        SPECIALS.put("break_streak", new Special("artificer_overdrive", "\"amount\":20,\"cap\":40,\"duration_ticks\":300"));
        SPECIALS.put("repair_held", new Special("artificer_repair_spark", "\"amount\":0.05"));
        SPECIALS.put("pet_inheritance_full", new Special("colonist_bound_pack", "\"amount\":1"));
        SPECIALS.put("twin_birth", new Special("colonist_twin_births", "\"amount\":0.5"));
        SPECIALS.put("double_cook", new Special("colonist_master_chef", "\"amount\":2,\"cap\":2"));
    }

    private SpecialEffects() {
    }

    public static Iterable<String> kinds() {
        return SPECIALS.keySet();
    }

    public static boolean contains(String kind) {
        return SPECIALS.containsKey(kind);
    }

    static String icon(String kind) {
        return ICON_PREFIX + SPECIALS.get(kind).icon() + ".png";
    }

    static JsonObject effect(String kind) {
        JsonObject effect = EffectSchema.typeOnly(kind);
        JsonParser.parseString("{" + SPECIALS.get(kind).fields() + "}").getAsJsonObject().entrySet()
                .forEach(field -> effect.add(field.getKey(), field.getValue()));
        return effect;
    }
}
