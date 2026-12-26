package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

final class DamageLedger {
    private final Map<String, List<Float>> hits = new LinkedHashMap<>();
    private final List<String> facts = new ArrayList<>();
    private static final double SOUND_REACH = 3;
    private final Map<String, Integer> sounds = new TreeMap<>();
    private final Consumer<LivingIncomingDamageEvent> listener = this::record;
    private final Consumer<PlayLevelSoundEvent.AtEntity> entitySounds = this::hearEntity;
    private final Consumer<PlayLevelSoundEvent.AtPosition> positionSounds = this::hearPosition;
    private volatile String phase = "";

    void listen() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, listener);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayLevelSoundEvent.AtEntity.class, entitySounds);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayLevelSoundEvent.AtPosition.class, positionSounds);
    }

    void stop() {
        NeoForge.EVENT_BUS.unregister(listener);
        NeoForge.EVENT_BUS.unregister(entitySounds);
        NeoForge.EVENT_BUS.unregister(positionSounds);
    }

    void phase(String phase) {
        this.phase = phase;
    }

    synchronized void fact(String line) {
        facts.add(line);
    }

    synchronized float total(String phase, String attacker, String victim) {
        return (float) hits.entrySet().stream().filter(entry -> entry.getKey().startsWith(phase + " | " + attacker + " -> " + victim))
                .flatMap(entry -> entry.getValue().stream()).mapToDouble(Float::doubleValue).sum();
    }

    synchronized List<String> report() {
        List<String> lines = new ArrayList<>(facts);
        sounds.forEach((sound, count) -> lines.add("sound near an ally: " + sound + " x" + count));
        hits.forEach((key, amounts) -> lines.add(String.format(Locale.ROOT, "%s: %d hits, total %.1f, average %.2f, max %.2f", key,
                amounts.size(), amounts.stream().mapToDouble(Float::doubleValue).sum(),
                amounts.stream().mapToDouble(Float::doubleValue).average().orElse(0),
                amounts.stream().mapToDouble(Float::doubleValue).max().orElse(0))));
        return lines;
    }

    static String describe(Entity entity) {
        String side = Allies.isAlly(entity) ? "ally" : entity instanceof Player ? "player" : "wild";
        return side + " " + SoulSpecies.key(entity.getType());
    }

    private synchronized void record(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || phase.isEmpty()) {
            return;
        }
        String key = phase + " | " + describe(attacker) + " -> " + describe(event.getEntity()) + " (" + event.getSource().getMsgId() + ")";
        hits.computeIfAbsent(key, unused -> new ArrayList<>()).add(event.getAmount());
    }

    synchronized int allySounds() {
        return sounds.values().stream().mapToInt(Integer::intValue).sum();
    }

    private synchronized void hearEntity(PlayLevelSoundEvent.AtEntity event) {
        if (!event.isCanceled() && Allies.isAlly(event.getEntity()) && event.getSound() != null) {
            sounds.merge(phase + " | " + describe(event.getEntity()) + " " + event.getSound().value().getLocation(), 1, Integer::sum);
        }
    }

    private synchronized void hearPosition(PlayLevelSoundEvent.AtPosition event) {
        if (event.isCanceled() || event.getSound() == null) {
            return;
        }
        event.getLevel().getEntities((Entity) null, AABB.ofSize(event.getPosition(), SOUND_REACH * 2, SOUND_REACH * 2, SOUND_REACH * 2), Allies::isAlly)
                .stream().findFirst().ifPresent(ally -> sounds.merge(phase + " | near " + describe(ally) + " "
                        + event.getSound().value().getLocation(), 1, Integer::sum));
    }
}
