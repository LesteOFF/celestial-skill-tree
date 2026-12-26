package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.AllyMode;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class AllyOrders {
    private static final Map<UUID, Focus> FOCUS = new HashMap<>();
    private static final Map<UUID, UUID> SELECTED = new HashMap<>();

    private record Focus(WeakReference<LivingEntity> target, Set<UUID> troops) {
        boolean commands(Entity ally) {
            return troops.isEmpty() || troops.contains(ally.getUUID());
        }
    }

    private AllyOrders() {
    }

    public static void order(ServerPlayer owner) {
        Optional<LivingEntity> aimed = aimedAt(owner, living -> owns(owner, living) || !Allies.spares(owner, living));
        if (aimed.filter(living -> owns(owner, living)).isPresent()) {
            select(owner, aimed.get());
        } else if (aimed.isPresent()) {
            focus(owner, aimed.get());
        } else if (owner.isShiftKeyDown()) {
            cycleMode(owner);
        } else {
            aimedBlock(owner).ifPresent(spot -> sendTo(owner, spot));
        }
    }

    public static Optional<LivingEntity> focusOf(ServerPlayer owner) {
        Optional<LivingEntity> focus = Optional.ofNullable(FOCUS.get(owner.getUUID())).map(Focus::target).map(WeakReference::get)
                .filter(LivingEntity::isAlive).filter(target -> target.level() == owner.level());
        if (focus.isEmpty()) {
            FOCUS.remove(owner.getUUID());
        }
        return focus;
    }

    public static Optional<LivingEntity> focusFor(ServerPlayer owner, Entity ally) {
        return focusOf(owner).filter(target -> FOCUS.get(owner.getUUID()).commands(ally));
    }

    private static boolean owns(ServerPlayer owner, Entity entity) {
        return Allies.isAlly(entity) && Allies.markOf(entity).owner().equals(owner.getUUID());
    }

    private static void select(ServerPlayer owner, LivingEntity ally) {
        SELECTED.put(owner.getUUID(), ally.getUUID());
        PacketDistributor.sendToPlayer(owner, new SoulPayloads.AllyFocus(ally.getId()));
    }

    private static void focus(ServerPlayer owner, LivingEntity target) {
        focus(owner, target, Optional.ofNullable(SELECTED.remove(owner.getUUID())).map(Set::of).orElse(Set.of()));
    }

    static Optional<UUID> takeSelected(ServerPlayer owner) {
        return Optional.ofNullable(SELECTED.remove(owner.getUUID()));
    }

    static Optional<LivingEntity> aimedEnemy(ServerPlayer owner) {
        return aimedAt(owner, living -> !Allies.spares(owner, living));
    }

    static void focus(ServerPlayer owner, LivingEntity target, Set<UUID> troops) {
        Focus focus = new Focus(new WeakReference<>(target), troops);
        FOCUS.put(owner.getUUID(), focus);
        Allies.of(owner).stream().filter(focus::commands).forEach(ally -> ally.setTarget(target));
        PacketDistributor.sendToPlayer(owner, new SoulPayloads.AllyFocus(target.getId()));
    }

    private static void sendTo(ServerPlayer owner, Vec3 spot) {
        Set<UUID> troops = Optional.ofNullable(SELECTED.remove(owner.getUUID())).map(Set::of).orElse(Set.of());
        FOCUS.remove(owner.getUUID());
        ModAttachments.souls(owner).mode(AllyMode.GUARD);
        Allies.of(owner).forEach(ally -> {
            boolean sent = troops.isEmpty() || troops.contains(ally.getUUID());
            ally.setTarget(null);
            AllyGoals.anchorAt(ally, sent ? spot : ally.position());
        });
        PacketDistributor.sendToPlayer(owner, SoulPayloads.AllyFocus.NONE);
        SoulSyncs.send(owner);
    }

    public static void cycleMode(ServerPlayer owner) {
        SoulBook book = ModAttachments.souls(owner);
        book.mode(book.mode().next());
        FOCUS.remove(owner.getUUID());
        SELECTED.remove(owner.getUUID());
        PacketDistributor.sendToPlayer(owner, SoulPayloads.AllyFocus.NONE);
        Allies.of(owner).forEach(ally -> {
            ally.setTarget(null);
            AllyGoals.anchorHere(ally);
        });
        SoulSyncs.send(owner);
    }

    private static Optional<Vec3> aimedBlock(ServerPlayer owner) {
        BlockHitResult hit = sight(owner);
        return hit.getType() == HitResult.Type.BLOCK ? Optional.of(Vec3.atBottomCenterOf(hit.getBlockPos().above())) : Optional.empty();
    }

    private static BlockHitResult sight(Player owner) {
        Vec3 eye = owner.getEyePosition();
        return owner.level().clip(new ClipContext(eye, eye.add(owner.getViewVector(1).scale(ServerConfig.FOCUS_RANGE.get())),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
    }

    public static Optional<LivingEntity> aimedAt(Player owner, Predicate<LivingEntity> wanted) {
        double range = ServerConfig.FOCUS_RANGE.get();
        Vec3 eye = owner.getEyePosition();
        Vec3 look = owner.getViewVector(1);
        Vec3 reach = sight(owner).getLocation();
        AABB swept = owner.getBoundingBox().expandTowards(look.scale(range)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(owner, eye, reach, swept,
                candidate -> candidate instanceof LivingEntity living && living.isAlive() && !living.getBoundingBox().contains(eye) && wanted.test(living),
                eye.distanceToSqr(reach));
        return Optional.ofNullable(hit).map(EntityHitResult::getEntity).map(LivingEntity.class::cast);
    }
}
