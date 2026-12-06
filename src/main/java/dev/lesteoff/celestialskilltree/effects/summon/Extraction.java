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
import net.minecraft.server.level.ServerLevel;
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
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class Extraction {
    private static final int PARTICLE_TICKS = 10;
    private static final Map<UUID, Deque<Death>> OPEN = new HashMap<>();

    private Extraction() {
    }

    static final class Death {
        final String species;
        final Vec3 position;
        final float yaw;
        private final long time;
        private final boolean boss;
        private final double maxHealth;
        private final int attemptsMax;
        private final boolean corpse;
        private final int windowTicks;
        private int attemptsLeft;
        private long pausedAt = -1;
        private long pausedTicks;
        boolean staged;

        private Death(String species, Vec3 position, float yaw, long time, boolean boss, double maxHealth, int attempts, boolean corpse) {
            this.species = species;
            this.position = position;
            this.yaw = yaw;
            this.time = time;
            this.boss = boss;
            this.maxHealth = maxHealth;
            this.attemptsMax = attempts;
            this.attemptsLeft = attempts;
            this.corpse = corpse;
            this.windowTicks = ServerConfig.EXTRACTION_WINDOW_SECONDS.get() * SharedConstants.TICKS_PER_SECOND;
        }

        private long expiresAt() {
            return time + windowTicks + pausedTicks;
        }

        void pause(long now) {
            pausedAt = now;
        }

        private void resume(long now) {
            pausedTicks += now - pausedAt;
            pausedAt = -1;
        }

        private boolean paused() {
            return pausedAt >= 0;
        }

        private SoulPayloads.ExtractionPrompt window() {
            return new SoulPayloads.ExtractionPrompt(expiresAt(), attemptsLeft, attemptsMax);
        }
    }

    public static long openWindows(ServerPlayer player) {
        return live(player).size();
    }

    public static void raise(ServerPlayer player) {
        if (AriseCinematics.playing(player)) {
            return;
        }
        Death latest = live(player).peekLast();
        if (latest == null) {
            return;
        }
        SkillEvents.SoulExtracting extracting = SkillEvents.post(new SkillEvents.SoulExtracting(player, latest.species, chance(player, latest)));
        boolean success = !extracting.isCanceled() && player.getRandom().nextDouble() < extracting.getChance();
        if (latest.corpse && !latest.staged && AriseCinematics.stages(player, latest.species)) {
            AriseCinematics.start(player, latest, success);
            return;
        }
        SoulRituals.attempted(player);
        resolve(player, latest, success);
    }

    static void resolve(ServerPlayer player, Death death, boolean success) {
        var result = new SoulPayloads.SoulConversion.Result(success, death.paused());
        SoulRituals.converted(player, death.species, death.position, death.yaw, result);
        if (success) {
            forget(player, death);
            extract(player, death);
        } else if (--death.attemptsLeft <= 0) {
            forget(player, death);
        } else if (!death.paused()) {
            showBossWindow(player, death);
        }
        prompt(player);
    }

    static void resume(ServerPlayer player, Death death) {
        Deque<Death> deaths = live(player);
        if (death.paused() && deaths.remove(death)) {
            death.resume(player.serverLevel().getGameTime());
            deaths.addLast(death);
            showBossWindow(player, death);
            prompt(player);
        }
    }

    private static void forget(ServerPlayer player, Death death) {
        live(player).remove(death);
        hideBossCorpse(player.serverLevel(), death);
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
            deaths.stream().filter(death -> !death.corpse).forEach(death -> showWindow(player.serverLevel(), death));
            if (deaths.size() != before) {
                prompt(player);
            }
        }
    }

    private static void showWindow(ServerLevel level, Death death) {
        Vec3 at = death.position;
        level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 3, 0.3, 0.4, 0.3, 0.02);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            discardWindows(player.getUUID(), player.getServer().getLevel(event.getFrom()));
            prompt(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            discardWindows(player.getUUID(), player.serverLevel());
        }
    }

    private static void discardWindows(UUID owner, ServerLevel level) {
        Deque<Death> deaths = OPEN.remove(owner);
        if (deaths != null && level != null) {
            deaths.forEach(death -> hideBossCorpse(level, death));
        }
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
        String species = SoulSpecies.key(victim.getType());
        boolean corpse = AriseCinematics.stages(player, species);
        Vec3 position = corpse ? AriseCinematics.grounded(victim) : victim.position();
        float yaw = corpse ? AriseCinematics.yawToward(position, player.position()) : victim.yBodyRot;
        Death death = new Death(species, position, yaw, player.serverLevel().getGameTime(),
                SoulSpecies.isBoss(victim.getType()), victim.getMaxHealth(), attempts, corpse);
        deaths.addLast(death);
        trimWindows(player.serverLevel(), deaths, death);
        if (deaths.peekLast() == death) {
            showBossWindow(player, death);
        }
        prompt(player);
    }

    private static void trimWindows(ServerLevel level, Deque<Death> deaths, Death newest) {
        Iterator<Death> oldest = deaths.iterator();
        int limit = ServerConfig.REMEMBERED_DEATHS.get();
        while (deaths.size() > limit && oldest.hasNext()) {
            Death death = oldest.next();
            if (!death.paused()) {
                oldest.remove();
                if (death != newest) {
                    hideBossCorpse(level, death);
                }
            }
        }
    }

    private static void hideBossCorpse(ServerLevel level, Death death) {
        if (death.corpse) {
            AriseCinematics.showCorpse(level, SoulPayloads.BossCorpse.gone(death.position));
        }
    }

    private static void showBossWindow(ServerPlayer player, Death death) {
        if (death.corpse) {
            AriseCinematics.showCorpse(player.serverLevel(), new SoulPayloads.BossCorpse(death.species, death.position, death.yaw,
                    death.window(), death.time, death.windowTicks));
        }
    }

    private static Deque<Death> live(ServerPlayer player) {
        Deque<Death> deaths = OPEN.getOrDefault(player.getUUID(), new ArrayDeque<>());
        long now = player.serverLevel().getGameTime();
        deaths.removeIf(death -> !death.paused() && now >= death.expiresAt());
        if (deaths.isEmpty()) {
            OPEN.remove(player.getUUID());
        }
        return deaths;
    }

    private static double chance(ServerPlayer player, Death death) {
        ExtractionOdds odds = ServerConfig.extractionOdds();
        double ordinary = player.getData(ModAttachments.DIFFICULTY).health().ordinary();
        double strength = ExtractionOdds.strength(death.maxHealth, ordinary, AttunementEvents.healthDoublings(player));
        double seconds = (player.serverLevel().getGameTime() - death.time - death.pausedTicks) / (double) SharedConstants.TICKS_PER_SECOND;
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
                : latest.window();
        if (player.connection != null && player.connection.hasChannel(prompt)) {
            PacketDistributor.sendToPlayer(player, prompt);
        }
    }
}
