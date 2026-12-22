package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingGetProjectileEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class CombatEvents {
    static final String ORIGIN_KEY = "celestialskilltree_origin";
    private static final double LONG_RANGE_BLOCKS = 12.0;
    private static final float LOW_HEALTH_DAMAGE_FRACTION = 0.5f;
    private static final float LOW_HEALTH_TRIGGER_FRACTION = 0.3f;
    private static final double MIN_DAMAGE_MULTIPLIER = 0.05;
    private static final double MAX_TAKEN_MULTIPLIER = 3.0;
    private static final double NO_SHOT_DISTANCE = -1;
    private static final Map<UUID, Long> VANILLA_CRIT_TICK = new HashMap<>();

    private CombatEvents() {
    }

    static boolean melee(DamageSource source, ServerPlayer player) {
        return source.getEntity() == player && source.getDirectEntity() == player && source.is(DamageTypes.PLAYER_ATTACK);
    }

    static boolean byProjectile(DamageSource source) {
        return source.is(DamageTypeTags.IS_PROJECTILE) || source.is(ModTags.COUNTS_AS_PROJECTILE);
    }

    static boolean projectile(DamageSource source, ServerPlayer player) {
        boolean firedShot = source.getDirectEntity() == player ? source.is(ModTags.COUNTS_AS_PROJECTILE) : byProjectile(source);
        return source.getEntity() == player && firedShot;
    }

    static boolean weapon(DamageSource source, ServerPlayer player) {
        return melee(source, player) || projectile(source, player);
    }

    static boolean inScope(String scope, DamageSource source, ServerPlayer player, boolean dealt) {
        if (SkillEffect.isTagScope(scope)) {
            return source.is(ModTags.damageTag(SkillEffect.tagOf(scope)));
        }
        if (dealt && !weapon(source, player)) {
            return false;
        }
        boolean byProjectile = byProjectile(source);
        return switch (scope) {
            case "melee" -> dealt ? melee(source, player) : source.getDirectEntity() instanceof LivingEntity && !byProjectile;
            case "projectile" -> dealt ? projectile(source, player) : byProjectile;
            case "magic" -> source.is(ModTags.MAGIC);
            case "fire" -> source.is(DamageTypeTags.IS_FIRE);
            default -> true;
        };
    }

    static double shotDistance(DamageSource source, LivingEntity victim) {
        Entity direct = source.getDirectEntity();
        if (direct == null || !direct.getPersistentData().contains(ORIGIN_KEY)) {
            return NO_SHOT_DISTANCE;
        }
        return shotOrigin(direct).distanceTo(victim.position());
    }

    private static Vec3 shotOrigin(Entity projectile) {
        CompoundTag origin = projectile.getPersistentData().getCompound(ORIGIN_KEY);
        return new Vec3(origin.getDouble("x"), origin.getDouble("y"), origin.getDouble("z"));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRicochetImpact(ProjectileImpactEvent event) {
        Projectile arrow = event.getProjectile();
        if (arrow.level().isClientSide() || !arrow.getPersistentData().contains(LegendaryEffects.RICOCHET_KEY)
                || !arrow.getPersistentData().contains(ORIGIN_KEY)) {
            return;
        }
        NetworkSetup.sendToTracking(arrow,
                new Payloads.RicochetTrail(shotOrigin(arrow), event.getRayTraceResult().getLocation()));
    }

    private static LivingEntity livingAttacker(DamageSource source) {
        return source.getEntity() instanceof LivingEntity attacker ? attacker : null;
    }

    private static double modifierSum(ServerPlayer player, DamageSource source, boolean dealt,
                                      EffectEngine.DamageContext context) {
        double sum = 0;
        for (CompiledBuild.Keyed<SkillEffect.DamageModifier> keyed : EffectEngine.build(player).damage()) {
            SkillEffect.DamageModifier modifier = keyed.effect();
            boolean applies = modifier.dealt() == dealt && inScope(modifier.scope(), source, player, dealt)
                    && modifier.condition().map(condition -> EffectEngine.holds(player, condition, context)).orElse(true);
            if (applies) {
                sum += modifier.amount();
            }
        }
        return sum;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Projectile projectile)) {
            return;
        }
        if (projectile.getOwner() instanceof ServerPlayer shooter) {
            rememberOrigin(projectile);
            if (projectile instanceof AbstractArrow arrow) {
                LegendaryEffects.onArrowJoin(arrow, shooter);
            }
        }
    }

    @SubscribeEvent
    public static void onGetProjectile(LivingGetProjectileEvent event) {
        LegendaryEffects.onGetProjectile(event);
    }

    public static void rememberOrigin(Entity projectile) {
        if (projectile.getPersistentData().contains(ORIGIN_KEY)) {
            return;
        }
        CompoundTag origin = new CompoundTag();
        origin.putDouble("x", projectile.getX());
        origin.putDouble("y", projectile.getY());
        origin.putDouble("z", projectile.getZ());
        projectile.getPersistentData().put(ORIGIN_KEY, origin);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVanillaCrit(CriticalHitEvent event) {
        boolean critical = event.getResult() == Event.Result.ALLOW
                || event.getResult() == Event.Result.DEFAULT && event.isVanillaCritical();
        if (critical && event.getEntity() instanceof ServerPlayer player) {
            VANILLA_CRIT_TICK.put(player.getUUID(), player.serverLevel().getGameTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAttacked(LivingAttackEvent event) {
        DamageSource source = event.getSource();
        if (event.getEntity() instanceof ServerPlayer defender && dodges(defender, source)) {
            event.setCanceled(true);
            defender.level().playSound(null, defender.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 1.4f);
            LegendaryEffects.onPlayerDodge(defender);
            Triggers.fire(defender, "on_dodge", livingAttacker(source));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncomingDamage(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) {
            return;
        }
        DamageSource source = event.getSource();
        if (victim instanceof ServerPlayer defender) {
            defend(event, defender, source);
        }
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            attack(event, attacker, victim, source);
        }
        float markMultiplier = LegendaryEffects.markedDamageMultiplier(victim);
        if (markMultiplier != 1f) {
            event.setAmount(event.getAmount() * markMultiplier);
        }
    }

    private static void defend(LivingHurtEvent event, ServerPlayer defender, DamageSource source) {
        EffectEngine.DamageContext context = new EffectEngine.DamageContext(livingAttacker(source), shotDistance(source, defender));
        double multiplier = 1.0 + modifierSum(defender, source, false, context);
        if (source.is(ModTags.MAGIC)) {
            multiplier -= EffectEngine.attributeValue(defender, ModAttributes.MAGIC_RESISTANCE);
        }
        multiplier -= EffectEngine.attributeValue(defender, ModAttributes.DAMAGE_REDUCTION);
        if (multiplier != 1.0) {
            double clamped = Math.max(MIN_DAMAGE_MULTIPLIER, Math.min(MAX_TAKEN_MULTIPLIER, multiplier));
            event.setAmount((float) (event.getAmount() * clamped));
        }
        event.setAmount(LegendaryEffects.absorbDamageWithMana(defender, event.getAmount()));
    }

    private static boolean dodges(ServerPlayer defender, DamageSource source) {
        boolean dodgeable = !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !defender.isInvulnerableTo(source) && !defender.getAbilities().invulnerable
                && (source.getDirectEntity() instanceof LivingEntity || byProjectile(source))
                && source.getEntity() != defender;
        double chance = EffectEngine.attributeValue(defender, ModAttributes.DODGE_CHANCE);
        return dodgeable && chance > 0 && defender.getRandom().nextDouble() < chance;
    }

    private static void attack(LivingHurtEvent event, ServerPlayer attacker, LivingEntity victim,
                               DamageSource source) {
        boolean isMelee = melee(source, attacker);
        boolean isSpell = source.is(ModTags.SPELL_DAMAGE);
        double distance = isMelee ? NO_SHOT_DISTANCE : shotDistance(source, victim);
        double bonus = modifierSum(attacker, source, true, new EffectEngine.DamageContext(victim, distance));
        if (isMelee) {
            bonus += meleeBonus(attacker);
        } else if (projectile(source, attacker)) {
            bonus += projectileBonus(attacker, source, distance);
            LegendaryEffects.tryMarkHeadshot(attacker, victim, source);
        }
        if (isSpell || source.is(ModTags.MAGIC)) {
            bonus += LegendaryEffects.leylineMagicDamageBonus(attacker);
        }
        bonus += LegendaryEffects.targetStreakBonus(attacker, victim);
        float amount = (float) (event.getAmount() * Math.max(MIN_DAMAGE_MULTIPLIER, 1.0 + bonus));
        if (isMelee) {
            amount = LegendaryEffects.consumeStoredMeleeDamage(attacker, amount);
        }
        float firstBloodMultiplier = LegendaryEffects.firstHitCritMultiplier(attacker, victim);
        if (firstBloodMultiplier > 0f) {
            amount = amount * firstBloodMultiplier;
        } else if (isMelee || isSpell) {
            amount = amount * criticalMultiplier(attacker, victim, isSpell);
        }
        if (LegendaryEffects.checkExecute(attacker, victim)) {
            amount = Math.max(amount, victim.getHealth() + victim.getAbsorptionAmount() + 100f);
        }
        event.setAmount(amount);
    }

    private static double meleeBonus(ServerPlayer attacker) {
        ItemStack weapon = attacker.getMainHandItem();
        double bonus = 0;
        if (WeaponClasses.isLight(weapon)) {
            bonus += EffectEngine.attributeValue(attacker, ModAttributes.LIGHT_WEAPON_DAMAGE);
        }
        if (WeaponClasses.isHeavy(weapon)) {
            bonus += EffectEngine.attributeValue(attacker, ModAttributes.HEAVY_WEAPON_DAMAGE);
        }
        if (attacker.getHealth() < attacker.getMaxHealth() * LOW_HEALTH_DAMAGE_FRACTION) {
            bonus += EffectEngine.attributeValue(attacker, ModAttributes.LOW_HEALTH_DAMAGE);
        }
        return bonus;
    }

    private static double projectileBonus(ServerPlayer attacker, DamageSource source, double distance) {
        double bonus = EffectEngine.attributeValue(attacker, ModAttributes.PROJECTILE_DAMAGE);
        if (distance > LONG_RANGE_BLOCKS) {
            bonus += EffectEngine.attributeValue(attacker, ModAttributes.LONG_RANGE_DAMAGE);
        }
        if (source.getDirectEntity() instanceof AbstractArrow arrow) {
            boolean crossbow = arrow.shotFromCrossbow() || attacker.getMainHandItem().is(ModTags.itemTag(ServerConfig.CROSSBOW_TAG.get()));
            if (crossbow) {
                bonus += EffectEngine.attributeValue(attacker, ModAttributes.CROSSBOW_DAMAGE);
            } else if (arrow.isCritArrow()) {
                bonus += EffectEngine.attributeValue(attacker, ModAttributes.CHARGED_SHOT_DAMAGE);
            }
        }
        return bonus;
    }

    private static float criticalMultiplier(ServerPlayer attacker, LivingEntity victim, boolean spell) {
        boolean vanillaCrit = !spell
                && VANILLA_CRIT_TICK.getOrDefault(attacker.getUUID(), -1L) == attacker.serverLevel().getGameTime();
        double chance = EffectEngine.attributeValue(attacker, ModAttributes.CRIT_CHANCE);
        boolean treeCrit = !vanillaCrit && chance > 0 && attacker.getRandom().nextDouble() < chance;
        if (treeCrit) {
            attacker.level().playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.2f);
        }
        if (treeCrit || vanillaCrit) {
            Triggers.fire(attacker, "on_crit", victim);
        }
        if (treeCrit && spell) {
            Triggers.fire(attacker, Triggers.ON_SPELL_CRIT, victim);
        }
        if (!treeCrit) {
            return 1f;
        }
        float multiplier = (float) (1.0 + EffectEngine.attributeValue(attacker, ModAttributes.CRIT_DAMAGE));
        SkillEvents.post(new SkillEvents.TreeCriticalHit(attacker, victim, multiplier));
        return multiplier;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamagePost(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getAmount() <= 0) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            event.setAmount(LegendaryEffects.finishExecute(victim, event.getAmount()));
            afterDealingDamage(attacker, victim, source, event.getAmount());
        }
        if (victim instanceof ServerPlayer hurt && hurt.getHealth() - event.getAmount() > 0) {
            afterTakingDamage(hurt, source, event.getAmount());
        }
    }

    private static void afterDealingDamage(ServerPlayer attacker, LivingEntity victim, DamageSource source, float dealt) {
        if (melee(source, attacker) || source.is(ModTags.SPELL_DAMAGE)) {
            double lifesteal = EffectEngine.attributeValue(attacker, ModAttributes.LIFESTEAL);
            boolean ready = lifesteal > 0 && ModAttachments.cooldowns(attacker).tryUse("lifesteal",
                    attacker.serverLevel().getGameTime(), ServerConfig.LIFESTEAL_COOLDOWN_TICKS.get());
            if (ready) {
                attacker.heal((float) (dealt * lifesteal));
            }
        } else if (projectile(source, attacker) && source.getDirectEntity() instanceof AbstractArrow arrow && arrow.isCritArrow()) {
            Triggers.fire(attacker, "on_full_charge_hit", victim, new EffectEngine.DamageContext(victim, shotDistance(source, victim)));
        }
    }

    private static void afterTakingDamage(ServerPlayer hurt, DamageSource source, float taken) {
        LegendaryEffects.onPlayerDamaged(hurt, source, taken);
        Triggers.fire(hurt, "on_hurt", livingAttacker(source));
        float threshold = hurt.getMaxHealth() * LOW_HEALTH_TRIGGER_FRACTION;
        float after = hurt.getHealth() - taken;
        if (after + taken >= threshold && after < threshold) {
            Triggers.fire(hurt, "on_low_health", null);
        }
    }

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player) {
            LegendaryEffects.onShieldBlock(player, event.getBlockedDamage());
            Triggers.fire(player, "on_block", livingAttacker(event.getDamageSource()));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFatalBlow(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Triggers.fire(player, Triggers.ON_FATAL_BLOW, null);
            if (player.getHealth() > 0) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        boolean killedByPlayer = !event.getEntity().level().isClientSide()
                && event.getSource().getEntity() instanceof ServerPlayer && event.getSource().getEntity() != event.getEntity();
        if (!killedByPlayer) {
            return;
        }
        ServerPlayer killer = (ServerPlayer) event.getSource().getEntity();
        LegendaryEffects.onKillRepairHeld(killer);
        Triggers.fire(killer, "on_kill", event.getEntity());
        if (projectile(event.getSource(), killer)) {
            LegendaryEffects.onProjectileKill(killer, event.getEntity(), event.getSource());
            Triggers.fire(killer, "on_projectile_kill", null);
        }
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            double bonus = EffectEngine.attributeValue(player, ModAttributes.HEALING_RECEIVED);
            if (bonus != 0) {
                event.setAmount((float) Math.max(0, event.getAmount() * (1.0 + bonus)));
            }
        }
    }

    public static void forget(UUID id) {
        VANILLA_CRIT_TICK.remove(id);
    }
}
