package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class AriseCinematics {
    public static final int CONVERT_TICK = 116;
    public static final int RETURN_TICK = 140;
    public static final int END_TICK = 156;
    public static final int SUCCESS_EXIT_TICK = 196;
    public static final int SUCCESS_END_TICK = 210;
    public static final int RESIST_TICKS = 36;
    public static final double PUSHBACK_DISTANCE = 0.45;
    public static final double APPROACH_SPEED = 1.7;
    public static final int SCRIPTED_WALK_TICKS = 36;
    public static final int MAX_WALK_DELAY = 80;
    private static final double AUDIENCE = 64;
    private static final double GROUND_REACH = 24;
    private static final double MIN_APPROACH_DISTANCE = 0.36;
    private static final double STAND_GROUND_REACH = 0.75;
    private static final double PATH_SAMPLE_DISTANCE = 0.25;
    private static final Map<UUID, Scene> SCENES = new HashMap<>();

    private AriseCinematics() {
    }

    private static final class Scene {
        private final Extraction.Death death;
        private final ServerLevel level;
        private final boolean success;
        private final Vec3 ready;
        private final Vec3 end;
        private final int delay;
        private final int resist;
        private int age;

        private Scene(ServerLevel level, Extraction.Death death, boolean success, Vec3 ready, Vec3 end, int delay, int resist) {
            this.level = level;
            this.death = death;
            this.success = success;
            this.ready = ready;
            this.end = end;
            this.delay = delay;
            this.resist = resist;
        }

        private boolean reached(int tick) {
            return age == tick + delay + resist;
        }

        private boolean converted() {
            return age >= CONVERT_TICK + delay + resist;
        }
    }

    public static int resistTicks(AriseStaging staging, boolean success) {
        return success && staging.resists() ? RESIST_TICKS : 0;
    }

    public static Vec3 pushbackSpot(Vec3 ready, Vec3 end) {
        Vec3 back = ready.subtract(end);
        double horizontal = back.horizontalDistance();
        if (horizontal < 1.0E-4) {
            return end;
        }
        return end.lerp(ready, Math.min(1, PUSHBACK_DISTANCE / horizontal));
    }

    public static int exitTick(boolean success) {
        return success ? SUCCESS_EXIT_TICK : RETURN_TICK;
    }

    public static int endTick(boolean success) {
        return success ? SUCCESS_END_TICK : END_TICK;
    }

    public static int walkDelay(double distance) {
        int walking = (int) Math.ceil(distance / APPROACH_SPEED * SharedConstants.TICKS_PER_SECOND);
        return Mth.clamp(walking - SCRIPTED_WALK_TICKS, 0, MAX_WALK_DELAY);
    }

    public static boolean playing(Player player) {
        return SCENES.containsKey(player.getUUID());
    }

    static boolean stages(ServerPlayer player, String species) {
        boolean cinematic = SoulSpecies.type(species).filter(type -> type.is(ModTags.ARISE_CINEMATIC)).isPresent();
        return cinematic && ModAttachments.souls(player).soul(species).isEmpty();
    }

    static Vec3 grounded(LivingEntity victim) {
        Vec3 from = victim.position();
        HitResult floor = victim.level().clip(new ClipContext(from, from.subtract(0, GROUND_REACH, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, victim));
        return floor.getType() == HitResult.Type.MISS ? from : floor.getLocation();
    }

    static void showCorpse(ServerLevel level, SoulPayloads.BossCorpse corpse) {
        sendNear(level, corpse.position(), corpse);
    }

    static void start(ServerPlayer player, Extraction.Death death, boolean success) {
        death.staged = true;
        death.pause(player.serverLevel().getGameTime());
        AriseStaging staging = AriseStaging.of(death.species);
        Vec3 origin = player.position();
        Vec3 ready = standPoint(player, death, staging.readyMargin())
                .filter(spot -> distanceFromBody(death, spot) < distanceFromBody(death, origin))
                .filter(spot -> spot.subtract(origin).horizontalDistance() >= MIN_APPROACH_DISTANCE)
                .filter(spot -> clearPath(player, origin, spot)).orElse(origin);
        Vec3 end = standPoint(player, death, staging.contactMargin())
                .filter(spot -> distanceFromBody(death, spot) < distanceFromBody(death, ready))
                .filter(spot -> ready.distanceTo(spot) <= staging.readyMargin() && clearPath(player, ready, spot)).orElse(ready);
        int delay = walkDelay(origin.subtract(staging.kneel() ? end : ready).horizontalDistance());
        int resist = resistTicks(staging, success);
        SCENES.put(player.getUUID(), new Scene(player.serverLevel(), death, success, ready, end, delay, resist));
        player.setDeltaMovement(Vec3.ZERO);
        player.stopUsingItem();
        sendNear(player, death.position, new SoulPayloads.AriseCinematic(player.getId(), death.species, death.position, ready, end,
                ModAttachments.souls(player).color(), success, delay));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (SCENES.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (UUID owner : Map.copyOf(SCENES).keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(owner);
            if (player == null) {
                SCENES.remove(owner);
            } else {
                advance(player, SCENES.get(owner));
            }
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && playing(player) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player, true);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player, false);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player, false);
        }
    }

    private static void advance(ServerPlayer player, Scene scene) {
        scene.age++;
        if (scene.reached(CONVERT_TICK)) {
            Extraction.resolve(player, scene.death, scene.success);
        } else if (scene.reached(exitTick(scene.success))) {
            returnTo(player, scene);
        } else if (scene.age >= endTick(scene.success) + scene.delay + scene.resist) {
            SCENES.remove(player.getUUID());
            if (!scene.success) {
                Extraction.resume(player, scene.death);
            }
        }
    }

    public static float yawToward(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90;
    }

    public static float pitchToward(Vec3 from, Vec3 to) {
        Vec3 offset = to.subtract(from);
        return (float) -(Mth.atan2(offset.y, offset.horizontalDistance()) * Mth.RAD_TO_DEG);
    }

    private static void returnTo(ServerPlayer player, Scene scene) {
        Vec3 destination = scene.success ? scene.end : pushbackSpot(scene.ready, scene.end);
        player.connection.teleport(destination.x, destination.y, destination.z, yawToward(destination, scene.death.position), 0);
    }

    private static void cancel(ServerPlayer player, boolean resumeWindow) {
        Scene scene = SCENES.remove(player.getUUID());
        if (scene == null) {
            return;
        }
        if (!scene.converted()) {
            scene.death.staged = false;
        }
        if (resumeWindow) {
            Extraction.resume(player, scene.death);
        }
        sendNear(scene.level, scene.death.position, new SoulPayloads.AriseEnd(player.getId()));
    }

    private static double distanceFromBody(Extraction.Death death, Vec3 position) {
        return position.subtract(death.position).horizontalDistanceSqr();
    }

    private static Optional<Vec3> standPoint(ServerPlayer player, Extraction.Death death, double margin) {
        Vec3 facing = Vec3.directionFromRotation(0, death.yaw);
        double width = SoulSpecies.type(death.species).map(type -> (double) type.getWidth()).orElse(1.0);
        Vec3 spot = death.position.add(facing.scale(width / 2 + margin));
        BlockHitResult floor = player.level().clip(new ClipContext(spot.add(0, STAND_GROUND_REACH, 0),
                spot.add(0, -STAND_GROUND_REACH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (floor.getType() == HitResult.Type.BLOCK && !floor.isInside() && floor.getDirection() == Direction.UP
                && clearStand(player, floor.getLocation())) {
            return Optional.of(floor.getLocation());
        }
        return Optional.empty();
    }

    private static boolean clearPath(ServerPlayer player, Vec3 from, Vec3 to) {
        int samples = (int) Math.ceil(from.distanceTo(to) / PATH_SAMPLE_DISTANCE);
        for (int sample = 1; sample < samples; sample++) {
            if (!clearStand(player, from.lerp(to, sample / (double) samples))) {
                return false;
            }
        }
        return true;
    }

    private static boolean clearStand(ServerPlayer player, Vec3 spot) {
        var bounds = player.getBoundingBox().move(spot.subtract(player.position()));
        return player.level().noCollision(player, bounds)
                && !player.level().noBlockCollision(player, bounds.move(0, -0.12, 0));
    }

    private static void sendNear(ServerPlayer player, Vec3 position, CustomPacketPayload payload) {
        sendNear(player.serverLevel(), position, payload);
    }

    private static void sendNear(ServerLevel level, Vec3 position, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, position.x, position.y, position.z, AUDIENCE, payload);
    }
}
