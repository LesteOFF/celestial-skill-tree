package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.effects.summon.SummonActions;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Triggers {
    public static final String ON_SPELL_CAST = "celestialskilltree:on_spell_cast";
    public static final String ON_SPELL_CRIT = "celestialskilltree:on_spell_crit";
    public static final String ON_MANA_EMPTY = "celestialskilltree:on_mana_empty";
    public static final String ON_GLYPH_CAST = "celestialskilltree:on_glyph_cast";
    public static final String ON_SPELL_RESOLVE = "celestialskilltree:on_spell_resolve";
    public static final String ON_COMBO_FINISHER = "celestialskilltree:on_combo_finisher";
    public static final String ON_HEADSHOT = "celestialskilltree:on_headshot";
    public static final String ON_RELOAD = "celestialskilltree:on_reload";
    public static final String ON_WALL_JUMP = "celestialskilltree:on_wall_jump";
    public static final String ON_ROLL = "celestialskilltree:on_roll";
    public static final String ON_BOON_KEY = "celestialskilltree:on_boon_key";
    public static final String ON_FATAL_BLOW = "celestialskilltree:on_fatal_blow";
    public static final String ON_ALLY_KILL = "celestialskilltree:on_ally_kill";
    public static final String ON_ALLY_HURT = "celestialskilltree:on_ally_hurt";
    public static final String ON_EXTRACT = "celestialskilltree:on_extract";
    public static final String ON_SUMMON = "celestialskilltree:on_summon";
    public static final String ON_HARVEST = "celestialskilltree:on_harvest";
    public static final String ON_FISH = "celestialskilltree:on_fish";
    public static final String ON_BREED = "celestialskilltree:on_breed";
    public static final String ON_COOK = "celestialskilltree:on_cook";
    private static final double EMPTY_MANA_SHARE = 0.05;
    private static final String BLINK = "blink_behind_target";
    private static final String CHEAT_DEATH = "cheat_death";
    private static final String GROW_AREA = "grow_area";
    private static final int ONCE_PER_TICK = 1;
    private static final Set<String> NEEDING_A_LIVING_TARGET = Set.of("target_effect", "ignite_target", "blink_behind_target", "web_target",
            "launch_target", "smite_target", "chaos_target");

    private static final Map<String, ActionHandler> EXTRA_ACTIONS = new ConcurrentHashMap<>();

    @FunctionalInterface
    public interface ActionHandler {
        boolean run(ServerPlayer player, SkillEffect.Action action);
    }

    private Triggers() {
    }

    public static void registerAction(String type, ActionHandler handler) {
        EXTRA_ACTIONS.put(type, handler);
    }

    public static void fireIfManaRanOut(ServerPlayer player, double before, double after, double max) {
        double empty = max * EMPTY_MANA_SHARE;
        if (before > empty && after <= empty) {
            fire(player, ON_MANA_EMPTY, null);
        }
    }

    public static void fire(ServerPlayer player, String trigger, LivingEntity target) {
        fire(player, trigger, target, null);
    }

    public static void fire(ServerPlayer player, String trigger, LivingEntity target, EffectEngine.DamageContext context) {
        if (ON_HEADSHOT.equals(trigger) && target != null) {
            LegendaryEffects.applyHeadshotMark(player, target);
        }
        CompiledBuild build = EffectEngine.build(player);
        if (build.triggers().isEmpty()) {
            return;
        }
        long now = player.serverLevel().getGameTime();
        String rescuer = null;
        for (CompiledBuild.Keyed<SkillEffect.Trigger> keyed : build.triggers()) {
            SkillEffect.Trigger candidate = keyed.effect();
            if (!candidate.trigger().equals(trigger)) {
                continue;
            }
            String source = sourceOf(keyed);
            if (rescuer != null && !source.equals(rescuer) && rescues(build, source, trigger)) {
                continue;
            }
            boolean targetMissing = NEEDING_A_LIVING_TARGET.contains(candidate.action().type()) && (target == null || !target.isAlive());
            boolean nowhereToLand = !targetMissing && candidate.action().type().equals(BLINK) && !BoonActions.canBlinkBehind(player, target);
            boolean conditionHolds = candidate.condition().map(condition -> EffectEngine.holds(player, condition, context)).orElse(true);
            boolean fires = !targetMissing && !nowhereToLand && conditionHolds
                    && ModAttachments.cooldowns(player).isReady(keyed.key(), now)
                    && SkillEvents.allows(new SkillEvents.TriggerFiring(player, trigger, candidate.action().type(), target));
            if (fires && ModAttachments.cooldowns(player).tryUse(keyed.key(), now, waitAfter(candidate))) {
                boolean didSomething = run(player, candidate.action(), target, keyed.key());
                if (!didSomething) {
                    ModAttachments.cooldowns(player).release(keyed.key());
                }
                if (candidate.action().type().equals(CHEAT_DEATH)) {
                    rescuer = source;
                }
            }
        }
    }

    private static int waitAfter(SkillEffect.Trigger trigger) {
        return trigger.action().type().equals(GROW_AREA) ? Math.max(ONCE_PER_TICK, trigger.cooldownTicks()) : trigger.cooldownTicks();
    }

    private static String sourceOf(CompiledBuild.Keyed<SkillEffect.Trigger> keyed) {
        return keyed.key().substring(0, keyed.key().lastIndexOf('#'));
    }

    private static boolean rescues(CompiledBuild build, String source, String trigger) {
        return build.triggers().stream().anyMatch(other -> other.effect().trigger().equals(trigger)
                && other.effect().action().type().equals(CHEAT_DEATH) && sourceOf(other).equals(source));
    }

    private static boolean run(ServerPlayer player, SkillEffect.Action action, LivingEntity target, String sourceKey) {
        switch (action.type()) {
            case "heal" -> player.heal((float) action.amount());
            case "heal_percent" -> player.heal((float) (player.getMaxHealth() * action.amount()));
            case "self_effect" -> applyMobEffect(player, action, player);
            case "target_effect" -> applyMobEffect(player, action, target);
            case "ignite_target" -> target.igniteForTicks(action.durationTicks());
            case "gust" -> BoonActions.gust(player, action.amount());
            case "pull" -> BoonActions.pull(player, action.amount());
            case "burst" -> BoonActions.burst(player, target, action.amount(),
                    sourceKey.startsWith("celestialskilltree:legendary/berserker/rage_burst#"));
            case BLINK -> BoonActions.blinkBehind(player, target);
            case "stacking_self_effect" -> BoonActions.stackEffect(player, action);
            case "area_effect" -> {
                return BoonActions.areaEffect(player, target, action);
            }
            case "ally_effect" -> BoonActions.allyEffect(player, action);
            case "web_target" -> BoonActions.web(player, target);
            case "lunge" -> BoonActions.lunge(player, action.amount());
            case "chaos_target" -> BoonActions.chaos(player, target, action.amount());
            case "launch_target" -> BoonActions.launch(target, action.amount());
            case "smite_target" -> BoonActions.smite(player, target, action.amount());
            case "consume_allies" -> SummonActions.consumeAllies(player, action);
            case "shadow_exchange" -> SummonActions.shadowExchange(player, action);
            case "sacrifice_ally" -> SummonActions.sacrificeAlly(player, action);
            case CHEAT_DEATH -> BoonActions.cheatDeath(player, action.amount());
            case "raise_ally" -> {
                return BoonActions.raiseAlly(player, action, target);
            }
            case GROW_AREA -> BoonActions.growArea(player, action.amount());
            case "grant_experience" -> player.giveExperiencePoints((int) action.amount());
            default -> {
                ActionHandler extra = EXTRA_ACTIONS.get(action.type());
                return extra != null && extra.run(player, action);
            }
        }
        return true;
    }

    private static void applyMobEffect(ServerPlayer player, SkillEffect.Action action, LivingEntity receiver) {
        BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(action.effect())).ifPresent(mobEffect ->
                receiver.addEffect(new MobEffectInstance(mobEffect, action.durationTicks(), action.amplifier()), player));
    }
}
