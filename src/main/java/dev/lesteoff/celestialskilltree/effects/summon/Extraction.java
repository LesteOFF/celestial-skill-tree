package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.AttunementEvents;
import dev.lesteoff.celestialskilltree.effects.BossRewards;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.progression.ExtractionOdds;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.SharedConstants;
import net.minecraft.core.particles.ParticleTypes;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class Extraction {
    private static final int PARTICLE_TICKS = 10;
    private static final Map<UUID, Deque<Death>> OPEN = new HashMap<>();

    private Extraction() {
    }

    private static final class Death {
        private final String species;
        private final Vec3 position;
        private final float yaw;
        private final long time;
        private final boolean boss;
        private final double maxHealth;
        private final int attemptsMax;
        private int attemptsLeft;

        private Death(String species, Vec3 position, float yaw, long time, boolean boss, double maxHealth, int attempts) {
            this.species = species;
            this.position = position;
            this.yaw = yaw;
            this.time = time;
            this.boss = boss;
            this.maxHealth = maxHealth;
            this.attemptsMax = attempts;
            this.attemptsLeft = attempts;
        }

        private long expiresAt() {
            return time + (long) ServerConfig.EXTRACTION_WINDOW_SECONDS.get() * SharedConstants.TICKS_PER_SECOND;
        }
    }

    public static long openWindows(ServerPlayer player) {
        return live(player).size();
    }

    public static void raise(ServerPlayer player) {
        Deque<Death> deaths = live(player);
        Death latest = deaths.peekLast();
        if (latest == null) {
            return;
        }
        SkillEvents.SoulExtracting extracting = SkillEvents.post(new SkillEvents.SoulExtracting(player, latest.species, chance(player, latest)));
        boolean success = !extracting.isCanceled() && player.getRandom().nextDouble() < extracting.getChance();
        SoulRituals.attempted(player);
        SoulRituals.converted(player, latest.species, latest.position, latest.yaw, success);
        if (success) {
            deaths.remove(latest);
            extract(player, latest);
        } else if (--latest.attemptsLeft <= 0) {
            deaths.remove(latest);
        }
        prompt(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.isCanceled() || victim.level().isClientSide() || victim instanceof Player || Allies.isAlly(victim)) {
            return;
        }
        extractor(event.getSource().getEntity())
                .filter(ClassRequests::isSummoner)
                .filter(player -> SoulSpecies.eligible(player.serverLevel(), victim.getType()))
                .ifPresent(player -> remember(player, victim));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % PARTICLE_TICKS != 0 || OPEN.isEmpty()) {
            return;
        }
        for (UUID owner : Map.copyOf(OPEN).keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(owner);
            if (player == null) {
                OPEN.remove(owner);
                continue;
            }
            int before = OPEN.getOrDefault(owner, new ArrayDeque<>()).size();
            Deque<Death> deaths = live(player);
            deaths.forEach(death -> player.serverLevel().sendParticles(ParticleTypes.SOUL, death.position.x, death.position.y + 0.5,
                    death.position.z, 3, 0.3, 0.4, 0.3, 0.02));
            if (deaths.size() != before) {
                prompt(player);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        OPEN.remove(event.getEntity().getUUID());
    }

    private static Optional<ServerPlayer> extractor(Entity killer) {
        if (BossRewards.isRealPlayer(killer)) {
            return Optional.of((ServerPlayer) killer);
        }
        return killer == null ? Optional.empty() : Allies.ownerOf(killer);
    }

    private static void remember(ServerPlayer player, LivingEntity victim) {
        Deque<Death> deaths = OPEN.computeIfAbsent(player.getUUID(), uuid -> new ArrayDeque<>());
        int attempts = ServerConfig.BASE_ATTEMPTS.get() + (int) player.getAttributeValue(ModAttributes.EXTRACTION_ATTEMPTS);
        deaths.addLast(new Death(SoulSpecies.key(victim.getType()), victim.position(), victim.yBodyRot, player.serverLevel().getGameTime(),
                SoulSpecies.isBoss(victim.getType()), victim.getMaxHealth(), attempts));
        while (deaths.size() > ServerConfig.REMEMBERED_DEATHS.get()) {
            deaths.removeFirst();
        }
        prompt(player);
    }

    private static Deque<Death> live(ServerPlayer player) {
        Deque<Death> deaths = OPEN.getOrDefault(player.getUUID(), new ArrayDeque<>());
        long now = player.serverLevel().getGameTime();
        deaths.removeIf(death -> now >= death.expiresAt());
        if (deaths.isEmpty()) {
            OPEN.remove(player.getUUID());
        }
        return deaths;
    }

    private static double chance(ServerPlayer player, Death death) {
        ExtractionOdds odds = ServerConfig.extractionOdds();
        double ordinary = player.getData(ModAttachments.DIFFICULTY).health().ordinary();
        double strength = ExtractionOdds.strength(death.maxHealth, ordinary, AttunementEvents.healthDoublings(player));
        double seconds = (player.serverLevel().getGameTime() - death.time) / (double) SharedConstants.TICKS_PER_SECOND;
        return odds.chance(strength, seconds, player.getAttributeValue(ModAttributes.EXTRACTION_CHANCE), death.boss);
    }

    private static void extract(ServerPlayer player, Death death) {
        boolean newSoul = ModAttachments.souls(player).learn(death.species);
        if (!newSoul) {
            SoulProgress.grantXp(player, death.species, death.maxHealth);
        }
        ClassRequests.rewardExtraction(player, death.species);
        Triggers.fire(player, Triggers.ON_EXTRACT, null);
        SkillEvents.post(new SkillEvents.SoulExtracted(player, death.species, newSoul));
        SoulSyncs.send(player);
    }

    private static void prompt(ServerPlayer player) {
        Death latest = OPEN.getOrDefault(player.getUUID(), new ArrayDeque<>()).peekLast();
        SoulPayloads.ExtractionPrompt prompt = latest == null ? SoulPayloads.ExtractionPrompt.NONE
                : new SoulPayloads.ExtractionPrompt(latest.expiresAt(), latest.attemptsLeft, latest.attemptsMax);
        if (player.connection != null && player.connection.hasChannel(prompt)) {
            PacketDistributor.sendToPlayer(player, prompt);
        }
    }
}
