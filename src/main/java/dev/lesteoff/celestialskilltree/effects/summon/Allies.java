package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.effects.BoonActions;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EliteMobs;
import dev.lesteoff.celestialskilltree.effects.PetInheritance;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class Allies {
    public static final String SUMMONED_TAG = "celestialskilltree.summoned";
    public static final int REVEAL_TICKS = 30;
    private static final double SUMMON_DISTANCE = 2.5;
    private static final String SOUL_KIND = "soul";
    private static final String POWER_KIND = "seal";
    private static final String MULTIPLY_TOTAL = "add_multiplied_total";
    private static final int SUN_SHIELD_TICKS = 60;
    private static final double MARTYR_BLAST_SHARE = 0.5;
    private static final ResourceLocation DOMAIN_MODIFIER = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "monarch_domain");
    private static final List<Holder<Attribute>> DOMAIN_ATTRIBUTES = List.of(Attributes.ATTACK_DAMAGE, Attributes.ARMOR);
    private static final Map<UUID, List<Mob>> BY_OWNER = new HashMap<>();

    private Allies() {
    }

    public static Optional<Mob> summon(ServerPlayer player) {
        SoulBook book = ModAttachments.souls(player);
        int cap = (int) player.getAttributeValue(ModAttributes.SUMMON_CAP);
        ServerLevel level = player.serverLevel();
        Optional<String> species = book.selected().filter(key -> book.ready(key, level.getGameTime()));
        Optional<EntityType<?>> type = species.flatMap(SoulSpecies::type).filter(candidate -> SoulSpecies.eligible(level, candidate));
        if (cap < 1 || type.isEmpty()) {
            return Optional.empty();
        }
        boolean boss = SoulSpecies.isBoss(type.get());
        SoulRules rules = ServerConfig.soulRules();
        List<Mob> active = of(player);
        int dismissed = SoulRules.dismissCount(active.stream().map(ally -> slotsOf(ally, rules)).toList(), cap, rules.slotsFor(boss));
        if (dismissed < 0 || !SkillEvents.allows(new SkillEvents.AllySummoning(player, species.get()))) {
            return Optional.empty();
        }
        Entity created = type.get().create(level);
        if (!(created instanceof Mob ally)) {
            return Optional.empty();
        }
        active.subList(0, dismissed).forEach(Allies::dismiss);
        prepare(ally, player, species.get(), boss, book.soul(species.get()).orElseThrow(), rules);
        register(player, ally);
        if (!level.addFreshEntity(ally)) {
            forget(ally);
            return Optional.empty();
        }
        PetInheritance.inherit(ally, player);
        ally.setNoAi(true);
        boolean debut = (boss || type.get().is(ModTags.ARISE_CINEMATIC)) && book.markSummoned(species.get());
        if (debut) {
            PacketDistributor.sendToPlayer(player, look(ally, player, true));
        }
        SoulRituals.summoned(player, ally);
        Triggers.fire(player, Triggers.ON_SUMMON, ally);
        SoulSyncs.send(player);
        return Optional.of(ally);
    }

    public static SoulPayloads.AllyLook look(Mob ally, ServerPlayer owner) {
        return look(ally, owner, false);
    }

    public static SoulPayloads.AllyLook look(Mob ally, ServerPlayer owner, boolean debut) {
        return new SoulPayloads.AllyLook(ally.getId(), ModAttachments.souls(owner).color(), markOf(ally).summonedAt(), owner.getId(), debut);
    }

    public static boolean revealing(Mob ally) {
        return ally.level().getGameTime() - markOf(ally).summonedAt() < REVEAL_TICKS;
    }

    static void finishReveal(Mob ally) {
        if (ally.isNoAi() && !revealing(ally)) {
            ally.setNoAi(false);
        }
    }

    public static List<Mob> of(ServerPlayer owner) {
        return new ArrayList<>(BY_OWNER.getOrDefault(owner.getUUID(), List.of()).stream().filter(Mob::isAlive).toList());
    }

    public static int usedSlots(ServerPlayer owner) {
        SoulRules rules = ServerConfig.soulRules();
        return of(owner).stream().mapToInt(ally -> slotsOf(ally, rules)).sum();
    }

    public static boolean isAlly(Entity entity) {
        return entity.hasData(ModAttachments.ALLY) && entity.getData(ModAttachments.ALLY).present();
    }

    public static AllyMark markOf(Entity entity) {
        return isAlly(entity) ? entity.getData(ModAttachments.ALLY) : AllyMark.NONE;
    }

    public static Optional<ServerPlayer> ownerOf(Entity entity) {
        if (!isAlly(entity) || entity.getServer() == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(entity.getServer().getPlayerList().getPlayer(markOf(entity).owner()));
    }

    public static boolean spares(Entity actor, Entity other) {
        if (actor == null || other == null) {
            return false;
        }
        Optional<UUID> side = side(actor);
        return actor == other || side.isPresent() && side.equals(side(other)) || actor.isAlliedTo(other) || sparedByOwner(actor, other);
    }

    public static void dismiss(Mob ally) {
        ally.discard();
    }

    public static void dismissAll(ServerPlayer owner) {
        of(owner).forEach(Allies::dismiss);
    }

    public static void onAllyDied(Mob ally) {
        AllyMark mark = markOf(ally);
        ownerOf(ally).ifPresent(owner -> {
            boolean martyr = owner.getAttributeValue(ModAttributes.MARTYR) > 0;
            if (martyr) {
                BoonActions.burst(owner, ally, ally.getMaxHealth() * MARTYR_BLAST_SHARE, false);
            }
            int seconds = mark.boss() ? ServerConfig.BOSS_SOUL_COOLDOWN_SECONDS.get() : ServerConfig.SOUL_COOLDOWN_SECONDS.get();
            double recovery = 1 - owner.getAttributeValue(ModAttributes.SOUL_RECOVERY);
            double martyrdom = martyr ? 2 : 1;
            long ticks = Math.round(seconds * SharedConstants.TICKS_PER_SECOND * recovery * martyrdom);
            ModAttachments.souls(owner).startCooldown(mark.species(), owner.serverLevel().getGameTime() + ticks);
            SoulSyncs.send(owner);
        });
    }

    public static void refreshDomain(ServerPlayer owner) {
        double bonus = owner.getAttributeValue(ModAttributes.MONARCH_DOMAIN);
        double radius = ServerConfig.MONARCH_DOMAIN_RADIUS.get();
        for (Mob ally : of(owner)) {
            boolean inside = bonus > 0 && ally.level() == owner.level() && ally.distanceToSqr(owner) <= radius * radius;
            DOMAIN_ATTRIBUTES.forEach(attribute -> Optional.ofNullable(ally.getAttribute(attribute)).ifPresent(instance -> {
                AttributeModifier current = instance.getModifier(DOMAIN_MODIFIER);
                if (!inside) {
                    instance.removeModifier(DOMAIN_MODIFIER);
                } else if (current == null || current.amount() != bonus) {
                    instance.removeModifier(DOMAIN_MODIFIER);
                    instance.addTransientModifier(new AttributeModifier(DOMAIN_MODIFIER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }));
        }
    }

    public static void enforceLimits(ServerPlayer owner) {
        double maxDistance = ServerConfig.DISMISS_DISTANCE.get();
        long lifetime = (long) ServerConfig.BOSS_LIFETIME_SECONDS.get() * SharedConstants.TICKS_PER_SECOND;
        long now = owner.serverLevel().getGameTime();
        for (Mob ally : of(owner)) {
            AllyMark mark = markOf(ally);
            boolean strayed = ally.level() != owner.level() || ally.distanceToSqr(owner) > maxDistance * maxDistance;
            boolean expired = mark.boss() && now - mark.summonedAt() >= lifetime;
            if (strayed || expired) {
                dismiss(ally);
            } else {
                shieldFromSun(ally);
                BossBars.hide(ally);
            }
        }
        AllyAbilities.sync(owner);
    }

    static boolean registered(Entity entity) {
        return entity instanceof Mob mob && BY_OWNER.getOrDefault(markOf(entity).owner(), List.of()).contains(mob);
    }

    static void forget(Mob ally) {
        List<Mob> owned = BY_OWNER.get(markOf(ally).owner());
        if (owned != null) {
            owned.remove(ally);
            if (owned.isEmpty()) {
                BY_OWNER.remove(markOf(ally).owner());
            }
        }
    }

    static void forgetEveryone() {
        BY_OWNER.clear();
    }

    private static void register(ServerPlayer owner, Mob ally) {
        BY_OWNER.computeIfAbsent(owner.getUUID(), uuid -> new ArrayList<>()).add(ally);
    }

    private static Optional<UUID> side(Entity entity) {
        if (entity instanceof Player) {
            return Optional.of(entity.getUUID());
        }
        if (isAlly(entity)) {
            return Optional.of(markOf(entity).owner());
        }
        return entity instanceof OwnableEntity owned ? Optional.ofNullable(owned.getOwnerUUID()) : Optional.empty();
    }

    private static boolean sparedByOwner(Entity ally, Entity victim) {
        return victim instanceof Player player && ownerOf(ally).filter(owner -> !owner.canHarmPlayer(player)).isPresent();
    }

    private static int slotsOf(Mob ally, SoulRules rules) {
        return rules.slotsFor(markOf(ally).boss());
    }

    private static void prepare(Mob ally, ServerPlayer owner, String species, boolean boss, Soul soul, SoulRules rules) {
        ServerLevel level = owner.serverLevel();
        placeInFront(ally, owner);
        EventHooks.finalizeMobSpawn(ally, level, level.getCurrentDifficultyAt(ally.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        settle(ally);
        ally.setData(ModAttachments.ALLY, new AllyMark(owner.getUUID(), species, level.getGameTime(), boss));
        ally.addTag(SUMMONED_TAG);
        ally.setPersistenceRequired();
        ally.setCanPickUpLoot(false);
        ally.setSilent(true);
        BossBars.hide(ally);
        shieldFromSun(ally);
        EliteMobs.applyAttributeSums(ally, SOUL_KIND, soulSums(soul, rules));
        EliteMobs.applyAttributeSums(ally, POWER_KIND, healthSums(power(boss, soul, rules) - 1));
        soul.name().ifPresent(name -> {
            ally.setCustomName(Component.literal(name));
            ally.setCustomNameVisible(true);
        });
        AllyGoals.install(ally);
        ally.setHealth(ally.getMaxHealth());
    }

    private static void placeInFront(Mob ally, ServerPlayer owner) {
        Vec3 ahead = owner.position().add(Vec3.directionFromRotation(0, owner.getYRot()).scale(SUMMON_DISTANCE));
        ally.moveTo(ahead.x, ahead.y, ahead.z, owner.getYRot(), 0);
        if (!owner.serverLevel().noCollision(ally)) {
            ally.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), 0);
        }
    }

    private static void settle(Mob ally) {
        ally.setBaby(false);
        Entity vehicle = ally.getVehicle();
        if (vehicle != null) {
            ally.stopRiding();
            vehicle.discard();
        }
        List.copyOf(ally.getPassengers()).forEach(passenger -> {
            passenger.stopRiding();
            passenger.discard();
        });
    }

    private static void shieldFromSun(Mob ally) {
        ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, SUN_SHIELD_TICKS, 0, false, false));
    }

    private static Map<CompiledBuild.AttributeKey, Double> soulSums(Soul soul, SoulRules rules) {
        Map<CompiledBuild.AttributeKey, Double> sums = new HashMap<>(nodeSums(soul.nodes()));
        healthAndDamage(rules.levelBonus(soul.level())).forEach((key, amount) -> sums.merge(key, amount, Double::sum));
        return sums;
    }

    public static double power(Mob ally) {
        AllyMark mark = markOf(ally);
        SoulRules rules = ServerConfig.soulRules();
        return ownerOf(ally).flatMap(owner -> ModAttachments.souls(owner).soul(mark.species()))
                .map(soul -> power(mark.boss(), soul, rules)).orElse(rules.power(mark.boss(), 0));
    }

    private static double power(boolean boss, Soul soul, SoulRules rules) {
        return rules.power(boss, rules.gradeOf(soul.level()));
    }

    private static Map<CompiledBuild.AttributeKey, Double> healthSums(double amount) {
        return Map.of(CompiledBuild.sumKey(Attributes.MAX_HEALTH.getRegisteredName(), MULTIPLY_TOTAL), amount);
    }

    private static Map<CompiledBuild.AttributeKey, Double> healthAndDamage(double amount) {
        return Map.of(CompiledBuild.sumKey(Attributes.MAX_HEALTH.getRegisteredName(), MULTIPLY_TOTAL), amount,
                CompiledBuild.sumKey(Attributes.ATTACK_DAMAGE.getRegisteredName(), MULTIPLY_TOTAL), amount);
    }

    private static Map<CompiledBuild.AttributeKey, Double> nodeSums(List<String> nodeIds) {
        Optional<SkillGraphSnapshot> graph = SkillTreeManager.graph();
        if (graph.isEmpty() || nodeIds.isEmpty()) {
            return Map.of();
        }
        Map<String, List<SkillEffect>> sources = new HashMap<>();
        nodeIds.forEach(nodeId -> graph.get().node(nodeId).map(SkillNodeDefinition::effects).ifPresent(effects -> sources.put(nodeId, effects)));
        return CompiledBuild.compile(graph.get(), new PlayerSkillState(), sources).attributeSums();
    }
}
