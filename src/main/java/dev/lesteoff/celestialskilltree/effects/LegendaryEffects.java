package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModDataComponents;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

public final class LegendaryEffects {
    private static final ResourceLocation PAIN_FEEDS_ID = EffectEngine.modifierId("legendary", "pain_feeds");
    private static final ResourceLocation SHIELD_WALL_ID = EffectEngine.modifierId("legendary", "shield_wall");
    private static final ResourceLocation DANCE_OF_BLADES_ID = EffectEngine.modifierId("legendary", "dance_of_blades");
    private static final ResourceLocation LEYLINE_MANA_REGEN_ID = EffectEngine.modifierId("legendary", "leyline_mana_regen");
    private static final ResourceLocation OVERDRIVE_ID = EffectEngine.modifierId("legendary", "overdrive");
    private static final ResourceLocation IRONS_MANA_REGEN = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana_regen");
    private static final String FIRST_BLOOD_TAG = "celestialskilltree_first_blood";
    static final String RICOCHET_KEY = "celestialskilltree_ricochet";
    private static final String DEADEYE_UNTIL_KEY = "celestialskilltree_deadeye_until";
    private static final String DEADEYE_BONUS_KEY = "celestialskilltree_deadeye_bonus";
    private static final double HEALTH_PER_HEART = 2.0;
    private static final double HEADSHOT_HEIGHT_SHARE = 0.72;
    private static final double LEYLINE_MOVE_EPSILON_SQR = 0.01;
    private static final int LEYLINE_PARTICLE_INTERVAL = 5;
    private static final int LEYLINE_RING_POINTS = 16;
    private static final byte FULL_PIERCE_LEVEL = 127;
    private static final float RICOCHET_SPEED = 2.5f;

    public interface ManaProvider {
        double getMana(ServerPlayer player);

        double consumeMana(ServerPlayer player, double amount);
    }

    private record TargetStreak(UUID targetId, int hits, long lastTick) {
    }

    private record PendingExecution(long tick, float healthBefore) {
    }

    private record LeylineState(Vec3 lastPos, long stillSince, Vec3 center, ResourceKey<Level> dimension,
                                boolean active, long lastParticles) {
    }

    private record BreakStreak(int count, long lastTick, long activeUntil) {
    }

    private static final Map<String, ManaProvider> MANA_PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> STORED_DAMAGE = new HashMap<>();
    private static final Map<UUID, Integer> DODGE_STACKS = new HashMap<>();
    private static final Map<UUID, TargetStreak> TARGET_STREAKS = new HashMap<>();
    private static final Map<UUID, Integer> SPELL_CAST_COUNT = new HashMap<>();
    private static final Map<UUID, LeylineState> LEYLINES = new HashMap<>();
    private static final Map<UUID, Long> CLEANSE_IMMUNE_UNTIL = new HashMap<>();
    private static final Map<UUID, BreakStreak> BREAK_STREAKS = new HashMap<>();
    private static final Set<UUID> REFLECTING = new HashSet<>();
    private static final Map<UUID, PendingExecution> PENDING_EXECUTIONS = new HashMap<>();
    private static final Set<UUID> RECASTING = new HashSet<>();
    private static final long TICKS_PER_SECOND = 20;
    private static final Map<String, BiFunction<ServerPlayer, SkillEffect.Special, Optional<String>>> COUNTERS = Map.of(
            "store_damage", LegendaryEffects::storedDamageCounter,
            "target_streak", LegendaryEffects::targetStreakCounter,
            "dodge_stacks", LegendaryEffects::dodgeCounter,
            "refund_mana", LegendaryEffects::freeSpellCounter,
            "break_streak", LegendaryEffects::breakStreakCounter);

    private LegendaryEffects() {
    }

    public static float safeCappedDamage(float damage, float maxHealth, double factor) {
        if (!Float.isFinite(damage) || damage <= 0f || !Float.isFinite(maxHealth) || maxHealth <= 0f
                || !Double.isFinite(factor) || factor <= 0.0) {
            return 0f;
        }
        double cap = maxHealth * factor;
        if (!Double.isFinite(cap) || cap <= 0.0) {
            return 0f;
        }
        return (float) Math.min(damage, cap);
    }

    public static void onPlayerDamaged(ServerPlayer player, DamageSource source, float taken) {
        CompiledBuild build = EffectEngine.build(player);
        build.special("store_damage").ifPresent(special -> storeDamage(player, taken, special.cap()));
        build.special("reflect_damage").ifPresent(special -> reflectMelee(player, source, taken, special));
        resetDodgeStacks(player);
        syncMissingHealthSpeed(player, build);
    }

    public static void onPlayerDodge(ServerPlayer player) {
        Optional<SkillEffect.Special> dance = EffectEngine.build(player).special("dodge_stacks");
        if (dance.isEmpty()) {
            return;
        }
        int cap = Math.max(1, (int) dance.get().cap());
        int stacks = Math.min(cap, DODGE_STACKS.getOrDefault(player.getUUID(), 0) + 1);
        DODGE_STACKS.put(player.getUUID(), stacks);
        applyDodgeStacksModifier(player, stacks * dance.get().amount());
    }

    public static float consumeStoredMeleeDamage(ServerPlayer attacker, float baseDamage) {
        Optional<SkillEffect.Special> store = EffectEngine.build(attacker).special("store_damage");
        if (store.isEmpty()) {
            return baseDamage;
        }
        Float stored = STORED_DAMAGE.remove(attacker.getUUID());
        if (stored == null || stored <= 0f) {
            return baseDamage;
        }
        float bonus = safeCappedDamage(stored, attacker.getMaxHealth(), store.get().cap());
        return baseDamage + bonus;
    }

    public static double targetStreakBonus(ServerPlayer attacker, LivingEntity victim) {
        Optional<SkillEffect.Special> momentum = EffectEngine.build(attacker).special("target_streak");
        if (momentum.isEmpty()) {
            return 0.0;
        }
        long now = attacker.serverLevel().getGameTime();
        int window = momentum.get().durationTicks();
        TargetStreak previous = TARGET_STREAKS.get(attacker.getUUID());
        boolean sameTarget = previous != null && previous.targetId().equals(victim.getUUID());
        if (previous != null && !sameTarget && previous.lastTick() == now) {
            return 0.0;
        }
        int hits = sameTarget && now - previous.lastTick() <= window
                ? previous.hits() + 1
                : 1;
        TARGET_STREAKS.put(attacker.getUUID(), new TargetStreak(victim.getUUID(), hits, now));
        double raw = (hits - 1) * momentum.get().amount();
        return Math.min(momentum.get().cap(), Math.max(0.0, raw));
    }

    static boolean isFirstHit(ServerPlayer attacker, LivingEntity victim) {
        CompoundTag seen = victim.getPersistentData().getCompound(FIRST_BLOOD_TAG);
        String key = attacker.getUUID().toString();
        if (seen.getBoolean(key)) {
            return false;
        }
        seen.putBoolean(key, true);
        victim.getPersistentData().put(FIRST_BLOOD_TAG, seen);
        return true;
    }

    static float firstHitCritMultiplier(ServerPlayer attacker, LivingEntity victim) {
        Optional<SkillEffect.Special> firstBlood = EffectEngine.build(attacker).special("first_hit_crit");
        if (firstBlood.isEmpty()) {
            return 0f;
        }
        attacker.level().playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.2f);
        Triggers.fire(attacker, "on_crit", victim);
        return (float) firstBlood.get().amount();
    }

    public static void onArrowJoin(AbstractArrow arrow, ServerPlayer shooter) {
        if (!EffectEngine.build(shooter).hasSpecial("piercing_arrows")) {
            return;
        }
        CompoundTag data = new CompoundTag();
        arrow.addAdditionalSaveData(data);
        data.putByte("PierceLevel", FULL_PIERCE_LEVEL);
        arrow.readAdditionalSaveData(data);
        if (arrow.getPickupItemStackOrigin().is(ItemTags.ARROWS)) {
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
    }

    public static void onGetProjectile(LivingGetProjectileEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer shooter) || !EffectEngine.build(shooter).hasSpecial("piercing_arrows")) {
            return;
        }
        ItemStack ammo = event.getProjectileItemStack();
        event.setProjectileItemStack(ammo.isEmpty() ? new ItemStack(Items.ARROW) : ammo.copy());
    }

    public static void onProjectileKill(ServerPlayer killer, LivingEntity fallen, DamageSource source) {
        Optional<SkillEffect.Special> ricochet = EffectEngine.build(killer).special("ricochet");
        if (ricochet.isEmpty() || !(source.getDirectEntity() instanceof Projectile projectile)) {
            return;
        }
        int bounces = projectile.getPersistentData().getInt(RICOCHET_KEY);
        if (bounces >= (int) ricochet.get().cap()) {
            return;
        }
        double radius = ricochet.get().amount();
        Optional<LivingEntity> nextTarget = killer.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        fallen.getBoundingBox().inflate(radius),
                        candidate -> candidate != fallen && BoonActions.isFoe(candidate, killer))
                .stream()
                .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(fallen)));
        if (nextTarget.isEmpty()) {
            return;
        }
        LivingEntity next = nextTarget.get();
        ItemStack weapon = projectile instanceof AbstractArrow arrow && arrow.getWeaponItem() != null
                ? arrow.getWeaponItem() : new ItemStack(Items.BOW);
        Arrow bounced = new Arrow(killer.serverLevel(), killer, new ItemStack(Items.ARROW), weapon);
        Vec3 origin = fallen.getEyePosition();
        bounced.setPos(origin.x, origin.y, origin.z);
        Vec3 delta = next.getEyePosition().subtract(origin);
        bounced.shoot(delta.x, delta.y, delta.z, RICOCHET_SPEED, 0f);
        bounced.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        if (projectile instanceof AbstractArrow originalArrow) {
            bounced.setBaseDamage(originalArrow.getBaseDamage());
            bounced.setCritArrow(originalArrow.isCritArrow());
        }
        bounced.getPersistentData().putInt(RICOCHET_KEY, bounces + 1);
        killer.serverLevel().addFreshEntity(bounced);
    }

    public static void tryMarkHeadshot(ServerPlayer attacker, LivingEntity victim, DamageSource source) {
        if (source.getDirectEntity() instanceof Projectile projectile
                && projectile.getY() >= victim.getY() + victim.getBbHeight() * HEADSHOT_HEIGHT_SHARE) {
            applyHeadshotMark(attacker, victim);
        }
    }

    public static void applyHeadshotMark(ServerPlayer attacker, LivingEntity victim) {
        EffectEngine.build(attacker).special("mark_target").ifPresent(special -> {
            int duration = Math.max(1, special.durationTicks());
            long until = victim.level().getGameTime() + duration;
            victim.getPersistentData().putLong(DEADEYE_UNTIL_KEY, until);
            victim.getPersistentData().putDouble(DEADEYE_BONUS_KEY, special.amount());
            victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, duration, 0, false, false, true), attacker);
        });
    }

    public static float markedDamageMultiplier(LivingEntity victim) {
        CompoundTag data = victim.getPersistentData();
        if (!data.contains(DEADEYE_UNTIL_KEY)) {
            return 1f;
        }
        if (data.getLong(DEADEYE_UNTIL_KEY) < victim.level().getGameTime()) {
            data.remove(DEADEYE_UNTIL_KEY);
            data.remove(DEADEYE_BONUS_KEY);
            return 1f;
        }
        return (float) (1.0 + Math.max(0.0, data.getDouble(DEADEYE_BONUS_KEY)));
    }

    public static boolean checkExecute(ServerPlayer attacker, LivingEntity victim) {
        Optional<SkillEffect.Special> execute = EffectEngine.build(attacker).special("execute");
        if (execute.isEmpty() || victim instanceof Player || !victim.isAlive() || victim.getType().is(ModTags.EXECUTE_IMMUNE)) {
            return false;
        }
        float maxHealth = victim.getMaxHealth();
        if (maxHealth <= 0f) {
            return false;
        }
        if (victim.getHealth() < maxHealth * execute.get().amount()) {
            long now = victim.level().getGameTime();
            PENDING_EXECUTIONS.values().removeIf(stale -> stale.tick() != now);
            PENDING_EXECUTIONS.put(victim.getUUID(), new PendingExecution(now, victim.getHealth()));
            return true;
        }
        return false;
    }

    public static float finishExecute(LivingEntity victim, float dealt) {
        PendingExecution execution = PENDING_EXECUTIONS.remove(victim.getUUID());
        if (execution == null || execution.tick() != victim.level().getGameTime()) {
            return dealt;
        }
        if (victim.isAlive()) {
            victim.setHealth(0f);
        }
        return Math.min(dealt, execution.healthBefore());
    }

    public static void onShieldBlock(ServerPlayer player, float blockedDamage) {
        EffectEngine.build(player).special("block_absorption").ifPresent(special -> {
            float absorption = safeCappedDamage((float) (blockedDamage * special.amount()), player.getMaxHealth(), special.cap());
            if (absorption > 0f) {
                float current = player.getAbsorptionAmount();
                AttributeInstance maxAbsorption = player.getAttribute(Attributes.MAX_ABSORPTION);
                if (maxAbsorption != null) {
                    AttributeModifier earlierBlock = maxAbsorption.getModifier(SHIELD_WALL_ID);
                    double stillHeld = earlierBlock == null ? 0.0 : Math.min(earlierBlock.amount(), current);
                    maxAbsorption.addOrUpdateTransientModifier(new AttributeModifier(SHIELD_WALL_ID,
                            Math.max(stillHeld, absorption), AttributeModifier.Operation.ADD_VALUE));
                }
                player.setAbsorptionAmount(Math.max(current, absorption));
            }
        });
    }

    public static void registerManaProvider(String id, ManaProvider provider) {
        MANA_PROVIDERS.put(id, provider);
    }

    public static void unregisterManaProvider(String id) {
        MANA_PROVIDERS.remove(id);
    }

    public static boolean shouldRefundMana(ServerPlayer player) {
        Optional<SkillEffect.Special> endlessWell = EffectEngine.build(player).special("refund_mana");
        if (endlessWell.isEmpty()) {
            return false;
        }
        int interval = Math.max(1, (int) Math.round(endlessWell.get().amount()));
        int next = SPELL_CAST_COUNT.getOrDefault(player.getUUID(), 0) + 1;
        if (next >= interval) {
            SPELL_CAST_COUNT.put(player.getUUID(), 0);
            return true;
        }
        SPELL_CAST_COUNT.put(player.getUUID(), next);
        return false;
    }

    public static boolean isRecasting(ServerPlayer player) {
        return RECASTING.contains(player.getUUID());
    }

    public static boolean tryStartRecast(ServerPlayer player) {
        if (RECASTING.contains(player.getUUID())) {
            return false;
        }
        Optional<SkillEffect.Special> twinCast = EffectEngine.build(player).special("recast_spell");
        if (twinCast.isEmpty() || player.getRandom().nextDouble() >= twinCast.get().amount()) {
            return false;
        }
        RECASTING.add(player.getUUID());
        return true;
    }

    public static void endRecast(ServerPlayer player) {
        RECASTING.remove(player.getUUID());
    }

    public static float absorbDamageWithMana(ServerPlayer player, float incoming) {
        if (!Float.isFinite(incoming) || incoming <= 0f) {
            return incoming;
        }
        Optional<SkillEffect.Special> manaShield = EffectEngine.build(player).special("mana_shield");
        if (manaShield.isEmpty() || MANA_PROVIDERS.isEmpty()) {
            return incoming;
        }
        double share = Math.max(0.0, Math.min(1.0, manaShield.get().amount()));
        double desiredRaw = incoming * share;
        float desired = Double.isFinite(desiredRaw)
                ? safeCappedDamage((float) Math.min(Float.MAX_VALUE, desiredRaw), player.getMaxHealth(), manaShield.get().cap())
                : safeCappedDamage(Float.MAX_VALUE, player.getMaxHealth(), manaShield.get().cap());
        if (desired <= 0f) {
            return incoming;
        }
        double remaining = desired;
        double absorbed = 0.0;
        for (ManaProvider provider : MANA_PROVIDERS.values()) {
            if (remaining <= 0.0) {
                break;
            }
            double available = provider.getMana(player);
            if (!Double.isFinite(available) || available <= 0.0) {
                continue;
            }
            double spent = provider.consumeMana(player, Math.min(available, remaining));
            if (Double.isFinite(spent) && spent > 0.0) {
                absorbed += spent;
                remaining -= spent;
            }
        }
        return (float) Math.max(0.0, incoming - absorbed);
    }

    public static void tickLeyline(ServerPlayer player) {
        Optional<SkillEffect.Special> leyline = EffectEngine.build(player).special("leyline");
        if (leyline.isEmpty() || !player.isAlive()) {
            clearLeyline(player);
            return;
        }
        Vec3 pos = player.position();
        ResourceKey<Level> dimension = player.level().dimension();
        long now = player.serverLevel().getGameTime();
        double radius = Math.max(1.0, leyline.get().cap());
        int delay = Math.max(1, leyline.get().durationTicks());
        LeylineState current = LEYLINES.get(player.getUUID());
        if (current != null && current.active()) {
            boolean inside = current.dimension().equals(dimension)
                    && horizontalDistanceSqr(pos, current.center()) <= radius * radius;
            if (inside) {
                applyLeylineManaRegen(player, true);
                if (now - current.lastParticles() >= LEYLINE_PARTICLE_INTERVAL) {
                    emitLeylineRing(player, current.center(), radius);
                    LEYLINES.put(player.getUUID(), new LeylineState(pos, current.stillSince(), current.center(), dimension, true, now));
                }
                return;
            }
            applyLeylineManaRegen(player, false);
            LEYLINES.put(player.getUUID(), new LeylineState(pos, now, pos, dimension, false, 0L));
            return;
        }
        if (current == null || !current.dimension().equals(dimension)
                || pos.distanceToSqr(current.lastPos()) > LEYLINE_MOVE_EPSILON_SQR) {
            applyLeylineManaRegen(player, false);
            LEYLINES.put(player.getUUID(), new LeylineState(pos, now, pos, dimension, false, 0L));
            return;
        }
        if (now - current.stillSince() >= delay) {
            LEYLINES.put(player.getUUID(), new LeylineState(pos, current.stillSince(), pos, dimension, true, now));
            applyLeylineManaRegen(player, true);
            emitLeylineRing(player, pos, radius);
        }
    }

    public static boolean inLeyline(ServerPlayer player) {
        LeylineState state = LEYLINES.get(player.getUUID());
        return state != null && state.active() && state.dimension().equals(player.level().dimension());
    }

    public static double leylineMagicDamageBonus(ServerPlayer player) {
        if (!inLeyline(player)) {
            return 0.0;
        }
        return EffectEngine.build(player).special("leyline").map(SkillEffect.Special::amount).orElse(0.0);
    }

    public static boolean hasPerpetualPotion(ServerPlayer player) {
        return EffectEngine.build(player).hasSpecial("perpetual_potion");
    }

    public static int potionAmplifyBonus(ServerPlayer player) {
        return EffectEngine.build(player).special("potion_amplify")
                .map(special -> Math.max(1, (int) Math.round(special.amount()))).orElse(0);
    }

    public static void onPotionDrunk(ServerPlayer player) {
        EffectEngine.build(player).special("cleanse").ifPresent(special -> {
            List.copyOf(player.getActiveEffects()).stream()
                    .filter(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                    .forEach(effect -> player.removeEffect(effect.getEffect()));
            int immunityTicks = Math.max(1, special.durationTicks());
            CLEANSE_IMMUNE_UNTIL.put(player.getUUID(), player.serverLevel().getGameTime() + immunityTicks);
        });
    }

    public static boolean isCleanseImmune(ServerPlayer player) {
        Long until = CLEANSE_IMMUNE_UNTIL.get(player.getUUID());
        if (until == null) {
            return false;
        }
        if (player.serverLevel().getGameTime() > until) {
            CLEANSE_IMMUNE_UNTIL.remove(player.getUUID());
            return false;
        }
        return true;
    }

    public static boolean preventsDurabilityLoss(ServerPlayer player) {
        return EffectEngine.build(player).hasSpecial("no_durability_loss");
    }

    public static void onBlockBroken(ServerPlayer player) {
        Optional<SkillEffect.Special> overdrive = EffectEngine.build(player).special("break_streak");
        if (overdrive.isEmpty()) {
            return;
        }
        long now = player.serverLevel().getGameTime();
        int required = Math.max(1, (int) Math.round(overdrive.get().amount()));
        int maxGap = Math.max(1, (int) Math.round(overdrive.get().cap()));
        int duration = Math.max(1, overdrive.get().durationTicks());
        BreakStreak previous = BREAK_STREAKS.get(player.getUUID());
        long activeUntil = previous == null ? 0L : previous.activeUntil();
        int next = previous != null && now - previous.lastTick() <= maxGap ? previous.count() + 1 : 1;
        if (next >= required) {
            activeUntil = now + duration;
            next = 0;
        }
        BREAK_STREAKS.put(player.getUUID(), new BreakStreak(next, now, activeUntil));
        syncOverdrive(player);
    }

    public static boolean hasOverdrive(ServerPlayer player) {
        BreakStreak state = BREAK_STREAKS.get(player.getUUID());
        return state != null && state.activeUntil() >= player.serverLevel().getGameTime()
                && EffectEngine.build(player).hasSpecial("break_streak");
    }

    public static void onKillRepairHeld(ServerPlayer player) {
        EffectEngine.build(player).special("repair_held").ifPresent(special -> {
            ItemStack held = player.getMainHandItem();
            if (held.isEmpty() || !held.isDamageableItem() || held.getDamageValue() <= 0) {
                return;
            }
            int repaired = Math.max(1, (int) Math.round(held.getMaxDamage() * special.amount()));
            held.setDamageValue(Math.max(0, held.getDamageValue() - repaired));
        });
    }

    public static double petInheritanceShare(ServerPlayer owner, double baseShare) {
        return EffectEngine.build(owner).special("pet_inheritance_full")
                .map(special -> Math.max(baseShare, special.amount())).orElse(baseShare);
    }

    public static boolean rollsTwinBirth(ServerPlayer breeder) {
        return EffectEngine.build(breeder).special("twin_birth")
                .filter(special -> breeder.getRandom().nextDouble() < special.amount()).isPresent();
    }

    public static void applyMasterChef(ServerPlayer cook, ItemStack stack, boolean doublesPortion) {
        Optional<SkillEffect.Special> masterChef = EffectEngine.build(cook).special("double_cook");
        if (masterChef.isEmpty()) {
            return;
        }
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null) {
            return;
        }
        int extraNutrition = Math.max(1, (int) Math.round(masterChef.get().amount()));
        float extraSaturation = (float) Math.max(1.0, masterChef.get().cap());
        stack.set(DataComponents.FOOD, new FoodProperties(food.nutrition() + extraNutrition,
                food.saturation() + extraSaturation, food.canAlwaysEat(), food.eatSeconds(),
                food.usingConvertsTo(), food.effects()));
        if (!stack.has(ModDataComponents.COOKED)) {
            stack.set(ModDataComponents.COOKED, CookedFood.of(0, List.of()));
        }
        if (doublesPortion) {
            cook.getInventory().placeItemBackInInventory(stack.copy());
        }
    }

    public static void syncPlayer(ServerPlayer player) {
        CompiledBuild build = EffectEngine.build(player);
        syncMissingHealthSpeed(player, build);
        if (!build.hasSpecial("block_absorption") || player.getAbsorptionAmount() <= 0f) {
            AttributeInstance maxAbsorption = player.getAttribute(Attributes.MAX_ABSORPTION);
            if (maxAbsorption != null) {
                maxAbsorption.removeModifier(SHIELD_WALL_ID);
            }
        }
        if (!build.hasSpecial("dodge_stacks")) {
            resetDodgeStacks(player);
        }
        if (!build.hasSpecial("perpetual_potion")) {
            ConsumptionEvents.endPerpetualEffects(player);
        }
        syncOverdrive(player);
        tickLeyline(player);
        build.special("taunt").ifPresent(special -> applyTaunt(player, special.amount()));
    }

    public static Map<String, String> counters(ServerPlayer player) {
        CompiledBuild build = EffectEngine.build(player);
        Map<String, String> counters = new TreeMap<>();
        COUNTERS.forEach((kind, counter) -> build.special(kind).flatMap(special -> counter.apply(player, special))
                .ifPresent(text -> counters.put(kind, text)));
        return counters;
    }

    private static Optional<String> storedDamageCounter(ServerPlayer player, SkillEffect.Special special) {
        return Optional.ofNullable(STORED_DAMAGE.get(player.getUUID())).map(stored -> "+" + Math.max(1, Math.round(stored)));
    }

    private static Optional<String> targetStreakCounter(ServerPlayer player, SkillEffect.Special special) {
        long now = player.serverLevel().getGameTime();
        return Optional.ofNullable(TARGET_STREAKS.get(player.getUUID()))
                .filter(streak -> now - streak.lastTick() <= special.durationTicks())
                .map(streak -> "+" + Math.round(100 * Math.min(special.cap(), streak.hits() * special.amount())) + "%");
    }

    private static Optional<String> dodgeCounter(ServerPlayer player, SkillEffect.Special special) {
        return Optional.ofNullable(DODGE_STACKS.get(player.getUUID())).map(stacks -> "x" + stacks);
    }

    private static Optional<String> freeSpellCounter(ServerPlayer player, SkillEffect.Special special) {
        return Optional.ofNullable(SPELL_CAST_COUNT.get(player.getUUID())).filter(casts -> casts > 0)
                .map(casts -> casts + "/" + Math.max(1, Math.round(special.amount())));
    }

    private static Optional<String> breakStreakCounter(ServerPlayer player, SkillEffect.Special special) {
        long now = player.serverLevel().getGameTime();
        BreakStreak streak = BREAK_STREAKS.get(player.getUUID());
        if (streak == null) {
            return Optional.empty();
        }
        if (streak.activeUntil() >= now) {
            return Optional.of((streak.activeUntil() - now) / TICKS_PER_SECOND + 1 + "s");
        }
        boolean stillCounting = streak.count() > 0 && now - streak.lastTick() <= Math.max(1, Math.round(special.cap()));
        return stillCounting ? Optional.of(streak.count() + "/" + Math.max(1, Math.round(special.amount()))) : Optional.empty();
    }

    public static void forget(UUID playerId) {
        STORED_DAMAGE.remove(playerId);
        DODGE_STACKS.remove(playerId);
        TARGET_STREAKS.remove(playerId);
        SPELL_CAST_COUNT.remove(playerId);
        LEYLINES.remove(playerId);
        CLEANSE_IMMUNE_UNTIL.remove(playerId);
        BREAK_STREAKS.remove(playerId);
        REFLECTING.remove(playerId);
        RECASTING.remove(playerId);
    }

    private static void syncOverdrive(ServerPlayer player) {
        AttributeInstance miningSpeed = player.getAttribute(ModAttributes.MINING_SPEED);
        if (miningSpeed == null) {
            return;
        }
        if (!hasOverdrive(player)) {
            miningSpeed.removeModifier(OVERDRIVE_ID);
            return;
        }
        miningSpeed.removeModifier(OVERDRIVE_ID);
        double baseBonus = miningSpeed.getValue();
        double delta = 1.0 + Math.max(-0.9, baseBonus);
        miningSpeed.addOrUpdateTransientModifier(new AttributeModifier(OVERDRIVE_ID, delta,
                AttributeModifier.Operation.ADD_VALUE));
    }

    private static void clearLeyline(ServerPlayer player) {
        LEYLINES.remove(player.getUUID());
        applyLeylineManaRegen(player, false);
    }

    private static double horizontalDistanceSqr(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    private static void applyLeylineManaRegen(ServerPlayer player, boolean active) {
        BuiltInRegistries.ATTRIBUTE.getHolder(IRONS_MANA_REGEN).ifPresent(attribute -> {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) {
                return;
            }
            if (!active) {
                instance.removeModifier(LEYLINE_MANA_REGEN_ID);
            } else if (!instance.hasModifier(LEYLINE_MANA_REGEN_ID)) {
                instance.addTransientModifier(new AttributeModifier(LEYLINE_MANA_REGEN_ID, 1.0,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        });
    }

    private static void emitLeylineRing(ServerPlayer player, Vec3 center, double radius) {
        for (int i = 0; i < LEYLINE_RING_POINTS; i++) {
            double angle = (Math.PI * 2.0 * i) / LEYLINE_RING_POINTS;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            player.serverLevel().sendParticles(ParticleTypes.END_ROD, x, center.y + 0.15, z, 1, 0.0, 0.02, 0.0, 0.0);
        }
    }

    private static void resetDodgeStacks(ServerPlayer player) {
        DODGE_STACKS.remove(player.getUUID());
        AttributeInstance critDamage = player.getAttribute(ModAttributes.CRIT_DAMAGE);
        if (critDamage != null) {
            critDamage.removeModifier(DANCE_OF_BLADES_ID);
        }
    }

    private static void applyDodgeStacksModifier(ServerPlayer player, double bonus) {
        AttributeInstance critDamage = player.getAttribute(ModAttributes.CRIT_DAMAGE);
        if (critDamage == null) {
            return;
        }
        if (bonus <= 0.0) {
            critDamage.removeModifier(DANCE_OF_BLADES_ID);
            return;
        }
        critDamage.addOrUpdateTransientModifier(new AttributeModifier(DANCE_OF_BLADES_ID, bonus,
                AttributeModifier.Operation.ADD_VALUE));
    }

    private static void storeDamage(ServerPlayer player, float taken, double capFactor) {
        float maxHealth = player.getMaxHealth();
        float added = safeCappedDamage(taken, maxHealth, capFactor);
        if (added <= 0f) {
            return;
        }
        float cap = safeCappedDamage(Float.MAX_VALUE, maxHealth, capFactor);
        float current = STORED_DAMAGE.getOrDefault(player.getUUID(), 0f);
        STORED_DAMAGE.put(player.getUUID(), Math.min(cap, current + added));
    }

    private static void reflectMelee(ServerPlayer player, DamageSource source, float taken, SkillEffect.Special special) {
        if (CombatEvents.byProjectile(source) || !(source.getDirectEntity() instanceof LivingEntity attacker)
                || attacker == player || !attacker.isAlive()) {
            return;
        }
        float reflected = safeCappedDamage((float) (taken * special.amount()), player.getMaxHealth(), special.cap());
        if (reflected <= 0f || !REFLECTING.add(player.getUUID())) {
            return;
        }
        try {
            attacker.hurt(player.damageSources().thorns(player), reflected);
        } finally {
            REFLECTING.remove(player.getUUID());
        }
    }

    private static void syncMissingHealthSpeed(ServerPlayer player, CompiledBuild build) {
        AttributeInstance instance = player.getAttribute(Attributes.ATTACK_SPEED);
        if (instance == null) {
            return;
        }
        Optional<SkillEffect.Special> painFeeds = build.special("missing_health_attack_speed");
        if (painFeeds.isEmpty()) {
            instance.removeModifier(PAIN_FEEDS_ID);
            return;
        }
        double missingHearts = Math.max(0.0, (player.getMaxHealth() - player.getHealth()) / HEALTH_PER_HEART);
        double bonus = missingHearts * painFeeds.get().amount();
        if (bonus <= 0.0) {
            instance.removeModifier(PAIN_FEEDS_ID);
            return;
        }
        instance.addOrUpdateTransientModifier(new AttributeModifier(PAIN_FEEDS_ID, bonus,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static void applyTaunt(ServerPlayer player, double radius) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || radius <= 0.0) {
            return;
        }
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius),
                entity -> entity instanceof Enemy && entity.isAlive() && entity.getTarget() != player && !isTamed(entity) && !isCalm(entity))) {
            mob.setTarget(player);
        }
    }

    private static boolean isCalm(Mob mob) {
        return mob instanceof NeutralMob neutral && !neutral.isAngry();
    }

    private static boolean isTamed(Mob mob) {
        return mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null;
    }
}
