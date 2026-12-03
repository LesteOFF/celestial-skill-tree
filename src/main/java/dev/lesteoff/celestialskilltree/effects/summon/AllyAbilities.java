package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

public final class AllyAbilities {
    private static final long HOLD_TICKS = 40;
    private static final long RELEASE_TIMEOUT_TICKS = 200;
    private static final String MESSAGES = "hud.celestialskilltree.summoner.ability.";
    private static final Map<Mob, Long> RELEASED_AT = new WeakHashMap<>();
    private static final Map<Mob, Long> READY_AT = new WeakHashMap<>();
    private static final Map<UUID, SoulPayloads.AbilityBar> LAST_SENT = new HashMap<>();
    private static final Map<String, Class<?>> SPECIES_CLASSES = new HashMap<>();

    private AllyAbilities() {
    }

    public static void command(ServerPlayer owner) {
        List<Mob> allies = Allies.of(owner);
        if (allies.isEmpty()) {
            return;
        }
        List<Mob> casters = commanded(owner, casters(owner));
        if (casters.isEmpty()) {
            AllyOrders.aimedEnemy(owner).ifPresentOrElse(target -> ShadowFury.command(owner, allies, target), () -> tell(owner, "no_target"));
            sync(owner);
            return;
        }
        if (owner.isShiftKeyDown()) {
            boolean hold = !held(owner, casters.getFirst());
            SoulBook book = ModAttachments.souls(owner);
            casters.forEach(caster -> book.holdAbility(Allies.markOf(caster).species(), hold));
            tell(owner, hold ? "held" : "free");
            sync(owner);
            return;
        }
        Optional<LivingEntity> target = AllyOrders.aimedEnemy(owner);
        if (target.isEmpty()) {
            tell(owner, "no_target");
            return;
        }
        long now = owner.serverLevel().getGameTime();
        List<Mob> ready = casters.stream().filter(caster -> now >= READY_AT.getOrDefault(caster, 0L)).toList();
        if (ready.isEmpty()) {
            tell(owner, "cooldown");
            return;
        }
        List<Mob> inRange = ready.stream().filter(caster -> caster.distanceTo(target.get()) <= ability(caster).orElseThrow().range()).toList();
        if (inRange.isEmpty()) {
            tell(owner, "out_of_range");
            return;
        }
        AllyOrders.focus(owner, target.get(), inRange.stream().map(Mob::getUUID).collect(Collectors.toSet()));
        inRange.forEach(caster -> release(caster, ability(caster).orElseThrow(), target.get(), now));
        sync(owner);
    }

    public static void choose(ServerPlayer owner, String species, String attack) {
        SoulBook book = ModAttachments.souls(owner);
        if (book.soul(species).isEmpty()) {
            return;
        }
        boolean known = attack.isEmpty() || speciesClass(owner, species).map(AnimationAbilities::attacks).filter(list -> list.contains(attack)).isPresent();
        if (known) {
            book.chooseAttack(species, Optional.of(attack).filter(name -> !name.isEmpty()));
            SoulSyncs.send(owner);
            sync(owner);
        }
    }

    static void steer(Mob ally, ServerPlayer owner, Brain<?> brain, BrainProfiles.Ability ability, MemoryModuleType<?> cooldown) {
        long now = ally.level().getGameTime();
        Long releasedAt = RELEASED_AT.get(ally);
        if (releasedAt == null) {
            if (held(owner, ally)) {
                hold(brain, cooldown);
            }
            return;
        }
        if (brain.hasMemoryValue(cooldown)) {
            RELEASED_AT.remove(ally);
            READY_AT.put(ally, now + (long) ability.cooldownSeconds() * SharedConstants.TICKS_PER_SECOND);
            sync(owner);
        } else if (now - releasedAt > RELEASE_TIMEOUT_TICKS) {
            RELEASED_AT.remove(ally);
        }
    }

    public static void sync(ServerPlayer owner) {
        Map<String, SoulPayloads.AbilityState> bySpecies = new LinkedHashMap<>();
        casters(owner).forEach(caster -> bySpecies.merge(Allies.markOf(caster).species(), state(owner, caster),
                (kept, other) -> kept.readyAt() <= other.readyAt() ? kept : other));
        List<SoulPayloads.AbilityState> states = bySpecies.isEmpty() && !Allies.of(owner).isEmpty()
                ? List.of(ShadowFury.state(owner)) : List.copyOf(bySpecies.values());
        SoulPayloads.AbilityBar bar = new SoulPayloads.AbilityBar(states);
        if (!bar.equals(LAST_SENT.put(owner.getUUID(), bar))) {
            PacketDistributor.sendToPlayer(owner, bar);
        }
    }

    static Optional<BrainProfiles.Ability> ability(Mob ally) {
        Optional<BrainProfiles.Ability> chosen = Allies.ownerOf(ally).flatMap(owner -> ModAttachments.souls(owner).chosenAttack(Allies.markOf(ally).species()))
                .flatMap(attack -> AnimationAbilities.ability(ally, attack));
        return chosen.or(() -> BrainProfiles.of(ally.getType()).ability()).or(() -> AnimationAbilities.autoAbility(ally));
    }

    static boolean held(ServerPlayer owner, Mob caster) {
        return ModAttachments.souls(owner).heldAbilities().contains(Allies.markOf(caster).species());
    }

    static void tell(ServerPlayer owner, String message) {
        owner.displayClientMessage(Component.translatable(MESSAGES + message), true);
    }

    private static List<Mob> commanded(ServerPlayer owner, List<Mob> casters) {
        Optional<UUID> selected = AllyOrders.takeSelected(owner);
        List<Mob> chosen = casters.stream().filter(caster -> selected.filter(caster.getUUID()::equals).isPresent()).toList();
        return chosen.isEmpty() ? casters : chosen;
    }

    private static void release(Mob caster, BrainProfiles.Ability ability, LivingEntity target, long now) {
        ability.cooldownMemory().ifPresent(memory -> {
            caster.getBrain().eraseMemory(memory);
            RELEASED_AT.put(caster, now);
        });
        ability.animation().ifPresent(animation -> {
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            if (AnimationAbilities.play(caster, animation)) {
                READY_AT.put(caster, now + (long) ability.cooldownSeconds() * SharedConstants.TICKS_PER_SECOND);
            }
        });
    }

    private static SoulPayloads.AbilityState state(ServerPlayer owner, Mob caster) {
        BrainProfiles.Ability ability = ability(caster).orElseThrow();
        return new SoulPayloads.AbilityState(Allies.markOf(caster).species(), ability.name(), BuiltInRegistries.ITEM.getKey(ability.icon()).toString(),
                READY_AT.getOrDefault(caster, 0L), ability.cooldownSeconds() * SharedConstants.TICKS_PER_SECOND, held(owner, caster));
    }

    private static List<Mob> casters(ServerPlayer owner) {
        return Allies.of(owner).stream().filter(ally -> ability(ally).isPresent()).toList();
    }

    private static Optional<Class<?>> speciesClass(ServerPlayer owner, String species) {
        Class<?> known = SPECIES_CLASSES.get(species);
        if (known != null) {
            return Optional.of(known);
        }
        Optional<Class<?>> created = SoulSpecies.type(species).map(type -> type.create(owner.serverLevel())).map(entity -> {
            entity.discard();
            return entity.getClass();
        });
        created.ifPresent(type -> SPECIES_CLASSES.put(species, type));
        return created;
    }

    @SuppressWarnings("unchecked")
    private static void hold(Brain<?> brain, MemoryModuleType<?> cooldown) {
        brain.setMemoryWithExpiry((MemoryModuleType<Unit>) cooldown, Unit.INSTANCE, HOLD_TICKS);
    }
}
