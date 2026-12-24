package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.mixin.LastHurtAccessor;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class CombatEvents {
    static final String ORIGIN_KEY = "celestialskilltree_origin";
    private static final double LONG_RANGE_BLOCKS = 12.0;
    private static final float LOW_HEALTH_DAMAGE_FRACTION = 0.5f;
    private static final float LOW_HEALTH_TRIGGER_FRACTION = 0.3f;
    private static final double MIN_DAMAGE_MULTIPLIER = 0.05;
    private static final double MAX_TAKEN_MULTIPLIER = 3.0;
    private static final double NO_SHOT_DISTANCE = -1;
    private static final int PROTECTED_ABOVE_TICKS = 10;
    private static final int PERFECT_BLOCK_TICKS = 15;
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
        boolean byProjectile = byProjectile(source);
        return switch (scope) {
            case "melee" -> dealt ? melee(source, player) : source.getDirectEntity() instanceof LivingEntity && !byProjectile;
            case "projectile" -> dealt ? projectile(source, player) : byProjectile;
            case "magic" -> source.is(ModTags.MAGIC) || dealt && source.is(ModTags.SPELL_DAMAGE);
            case "fire" -> source.is(DamageTypeTags.IS_FIRE);
            default -> !dealt || weapon(source, player);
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
        PacketDistributor.sendToPlayersTrackingEntity(arrow,
                new Payloads.RicochetTrail(shotOrigin(arrow), event.getRayTraceResult().getLocation()));
    }

    private static LivingEntity livingAttacker(DamageSource source, ServerPlayer victim) {
        return source.getEntity() instanceof LivingEntity attacker && attacker != victim ? attacker : null;
    }

    private static boolean absorbedByLastHit(LivingEntity victim, DamageSource source, float amount) {
        return victim.invulnerableTime > PROTECTED_ABOVE_TICKS && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)
                && amount <= ((LastHurtAccessor) victim).celestialskilltree$lastHurt();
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

    @SubscribeEvent
    public static void onVanillaCrit(CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getEntity() instanceof ServerPlayer player) {
            VANILLA_CRIT_TICK.put(player.getUUID(), player.serverLevel().getGameTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) {
            return;
        }
        DamageSource source = event.getSource();
        if (victim instanceof ServerPlayer defender && !defend(event, defender, source)) {
            return;
        }
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            attack(event, attacker, victim, source);
        }
        float markMultiplier = LegendaryEffects.markedDamageMultiplier(victim);
        if (markMultiplier != 1f) {
            event.setAmount(event.getAmount() * markMultiplier);
        }
    }

    private static boolean defend(LivingIncomingDamageEvent event, ServerPlayer defender, DamageSource source) {
        reduceDamage(event, defender, source);
        if (!absorbedByLastHit(defender, source, event.getAmount()) && dodges(defender, source)) {
            event.setCanceled(true);
            protectAfterDodge(event, defender);
            defender.level().playSound(null, defender.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 1.4f);
            LegendaryEffects.onPlayerDodge(defender);
            Triggers.fire(defender, "on_dodge", livingAttacker(source, defender));
            return false;
        }
        return true;
    }

    private static void protectAfterDodge(LivingIncomingDamageEvent event, ServerPlayer defender) {
        defender.invulnerableTime = event.getContainer().getPostAttackInvulnerabilityTicks();
        ((LastHurtAccessor) defender).celestialskilltree$setLastHurt(event.getAmount());
    }

    private static void reduceDamage(LivingIncomingDamageEvent event, ServerPlayer defender, DamageSource source) {
        EffectEngine.DamageContext context = new EffectEngine.DamageContext(livingAttacker(source, defender), shotDistance(source, defender));
        double multiplier = 1.0 + modifierSum(defender, source, false, context);
        if (source.is(ModTags.MAGIC)) {
            multiplier -= EffectEngine.attributeValue(defender, ModAttributes.MAGIC_RESISTANCE);
        }
        multiplier -= EffectEngine.attributeValue(defender, ModAttributes.DAMAGE_REDUCTION);
        if (multiplier != 1.0) {
            double clamped = Math.max(MIN_DAMAGE_MULTIPLIER, Math.min(MAX_TAKEN_MULTIPLIER, multiplier));
            event.setAmount((float) (event.getAmount() * clamped));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamagePre(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer defender) {
            event.setNewDamage(LegendaryEffects.absorbDamageWithMana(defender, event.getNewDamage()));
        }
    }

    private static boolean dodges(ServerPlayer defender, DamageSource source) {
        boolean dodgeable = !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (source.getDirectEntity() instanceof LivingEntity || byProjectile(source))
                && source.getEntity() != defender;
        double chance = EffectEngine.attributeValue(defender, ModAttributes.DODGE_CHANCE);
        return dodgeable && chance > 0 && defender.getRandom().nextDouble() < chance;
    }

    private static void attack(LivingIncomingDamageEvent event, ServerPlayer attacker, LivingEntity victim,
                               DamageSource source) {
        boolean isMelee = melee(source, attacker);
        boolean isSpell = source.is(ModTags.SPELL_DAMAGE);
        double distance = isMelee ? NO_SHOT_DISTANCE : shotDistance(source, victim);
        double bonus = modifierSum(attacker, source, true, new EffectEngine.DamageContext(victim, distance));
        if (isMelee) {
            bonus += meleeBonus(attacker);
        } else if (projectile(source, attacker)) {
            bonus += projectileBonus(attacker, source, distance);
        }
        if (isSpell || source.is(ModTags.MAGIC)) {
            bonus += LegendaryEffects.leylineMagicDamageBonus(attacker);
        }
        float plainAmount = withBonus(event.getAmount(), bonus);
        if (absorbedByLastHit(victim, source, plainAmount)) {
            event.setAmount(plainAmount);
            return;
        }
        if (projectile(source, attacker)) {
            LegendaryEffects.tryMarkHeadshot(attacker, victim, source);
        }
        float amount = withBonus(event.getAmount(), bonus + LegendaryEffects.targetStreakBonus(attacker, victim));
        if (isMelee) {
            amount = LegendaryEffects.consumeStoredMeleeDamage(attacker, amount);
        }
        boolean firstHit = LegendaryEffects.isFirstHit(attacker, victim);
        if (firstHit) {
            Triggers.fire(attacker, "on_first_hit", victim);
        }
        float firstBloodMultiplier = firstHit ? LegendaryEffects.firstHitCritMultiplier(attacker, victim) : 0f;
        if (firstBloodMultiplier > 0f) {
            amount = amount * firstBloodMultiplier;
        } else if (isMelee || isSpell || projectile(source, attacker)) {
            amount = amount * criticalMultiplier(attacker, victim, isMelee, isSpell);
        }
        if (LegendaryEffects.checkExecute(attacker, victim)) {
            amount = Math.max(amount, victim.getHealth() + victim.getAbsorptionAmount() + 100f);
        }
        event.setAmount(amount);
    }

    private static float withBonus(float amount, double bonus) {
        return (float) (amount * Math.max(MIN_DAMAGE_MULTIPLIER, 1.0 + bonus));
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
            ItemStack weapon = arrow.getWeaponItem();
            if (weapon != null && weapon.is(ModTags.itemTag(ServerConfig.CROSSBOW_TAG.get()))) {
                bonus += EffectEngine.attributeValue(attacker, ModAttributes.CROSSBOW_DAMAGE);
            } else if (arrow.isCritArrow()) {
                bonus += EffectEngine.attributeValue(attacker, ModAttributes.CHARGED_SHOT_DAMAGE);
            }
        }
        return bonus;
    }

    private static float criticalMultiplier(ServerPlayer attacker, LivingEntity victim, boolean melee, boolean spell) {
        boolean vanillaCrit = melee
                && VANILLA_CRIT_TICK.getOrDefault(attacker.getUUID(), -1L) == attacker.serverLevel().getGameTime();
        double chance = EffectEngine.attributeValue(attacker, ModAttributes.CRIT_CHANCE);
        if (!melee && !spell) {
            chance = Math.min(chance, EffectEngine.scaledCap(ServerConfig.CAP_PROJECTILE_CRIT_CHANCE));
        }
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

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getNewDamage() <= 0) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            float dealt = LegendaryEffects.finishExecute(victim, event.getNewDamage());
            afterDealingDamage(attacker, victim, source, dealt);
        }
        if (victim instanceof ServerPlayer hurt && hurt.isAlive()) {
            afterTakingDamage(hurt, source, event.getNewDamage());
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
        Triggers.fire(hurt, "on_hurt", livingAttacker(source, hurt));
        float threshold = hurt.getMaxHealth() * LOW_HEALTH_TRIGGER_FRACTION;
        float after = hurt.getHealth();
        if (after + taken >= threshold && after < threshold) {
            Triggers.fire(hurt, "on_low_health", null);
        }
    }

    @SubscribeEvent
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getEntity() instanceof ServerPlayer player) {
            LegendaryEffects.onShieldBlock(player, event.getBlockedDamage());
            LivingEntity attacker = livingAttacker(event.getDamageSource(), player);
            Triggers.fire(player, "on_block", attacker);
            if (player.getTicksUsingItem() <= PERFECT_BLOCK_TICKS) {
                Triggers.fire(player, "on_perfect_block", attacker);
            }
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
