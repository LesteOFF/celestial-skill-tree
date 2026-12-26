package dev.lesteoff.celestialskilltree.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.AllyMode;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import dev.lesteoff.celestialskilltree.progression.Difficulty;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class StateCodecs {
    public static final Codec<Allocation> ALLOCATION = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("node").forGetter(Allocation::nodeId),
            Codec.INT.optionalFieldOf("rank", 1).forGetter(Allocation::rank),
            Codec.INT.fieldOf("paid").forGetter(Allocation::paidCost),
            Codec.LONG.fieldOf("order").forGetter(Allocation::acquisitionIndex)
    ).apply(i, Allocation::new));

    private static final MapCodec<PlayerSkillState> CORE = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("schema", PlayerSkillState.SCHEMA_VERSION).forGetter(s -> PlayerSkillState.SCHEMA_VERSION),
            Codec.STRING.optionalFieldOf("tree", "celestialskilltree:main").forGetter(PlayerSkillState::treeId),
            Codec.STRING.optionalFieldOf("starting_root").forGetter(PlayerSkillState::startingRoot),
            ALLOCATION.listOf().optionalFieldOf("allocations", List.of()).forGetter(PlayerSkillState::orderedAllocations),
            Codec.LONG.optionalFieldOf("next_order", 0L).forGetter(PlayerSkillState::nextAcquisition),
            Codec.INT.optionalFieldOf("purchased", 0).forGetter(PlayerSkillState::purchasedPoints),
            Codec.INT.optionalFieldOf("net_granted", 0).forGetter(PlayerSkillState::netGrantedPoints),
            Codec.INT.optionalFieldOf("available", 0).forGetter(PlayerSkillState::availablePoints),
            Codec.LONG.optionalFieldOf("lifetime_spent", 0L).forGetter(PlayerSkillState::lifetimeSpent),
            Codec.LONG.optionalFieldOf("lifetime_refunded", 0L).forGetter(PlayerSkillState::lifetimeRefunded),
            Codec.LONG.optionalFieldOf("revision", 0L).forGetter(PlayerSkillState::stateRevision),
            Codec.STRING.optionalFieldOf("graph_fingerprint", "").forGetter(PlayerSkillState::reconciledFingerprint),
            Codec.STRING.listOf().optionalFieldOf("migrations", List.of()).forGetter(s -> List.copyOf(s.migrationMarkers())),
            Codec.STRING.listOf().optionalFieldOf("audit", List.of()).forGetter(PlayerSkillState::audit),
            Codec.STRING.optionalFieldOf("sign").forGetter(PlayerSkillState::sign),
            Codec.STRING.listOf().optionalFieldOf("discoveries", List.of()).forGetter(s -> List.copyOf(s.discoveries()))
    ).apply(i, StateCodecs::restore));

    public static final Codec<PlayerSkillState> STATE = RecordCodecBuilder.create(i -> i.group(
            CORE.forGetter(state -> state),
            Codec.STRING.listOf().optionalFieldOf("disabled", List.of()).forGetter(s -> List.copyOf(s.disabled()))
    ).apply(i, PlayerSkillState::withRestoredDisabled));

    private static final Codec<Difficulty.Sample> DIFFICULTY_SAMPLE = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("type").forGetter(Difficulty.Sample::type),
            Codec.DOUBLE.fieldOf("value").forGetter(Difficulty.Sample::value)
    ).apply(i, Difficulty.Sample::new));

    public static final Codec<Difficulty> DIFFICULTY = RecordCodecBuilder.create(i -> i.group(
            DIFFICULTY_SAMPLE.listOf().optionalFieldOf("health", List.of()).forGetter(difficulty -> difficulty.health().samples()),
            DIFFICULTY_SAMPLE.listOf().optionalFieldOf("damage", List.of()).forGetter(difficulty -> difficulty.damage().samples())
    ).apply(i, Difficulty::new));

    public static final Codec<Soul> SOUL = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("level").forGetter(Soul::level),
            Codec.DOUBLE.optionalFieldOf("xp", 0.0).forGetter(Soul::xp),
            Codec.STRING.listOf().optionalFieldOf("nodes", List.of()).forGetter(Soul::nodes),
            Codec.STRING.optionalFieldOf("name").forGetter(Soul::name),
            Codec.LONG.optionalFieldOf("cooldown_until", 0L).forGetter(Soul::cooldownUntil),
            Codec.BOOL.optionalFieldOf("awaiting_approval", false).forGetter(Soul::awaitingApproval),
            Codec.BOOL.optionalFieldOf("summoned", false).forGetter(Soul::summoned)
    ).apply(i, Soul::new));

    private static final Codec<AllyMode> ALLY_MODE = Codec.STRING.xmap(
            name -> Arrays.stream(AllyMode.values()).filter(mode -> mode.name().equals(name)).findFirst().orElse(AllyMode.FOLLOW),
            AllyMode::name);

    public static final Codec<SoulBook> SOULS = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, SOUL).optionalFieldOf("souls", Map.of()).forGetter(SoulBook::souls),
            Codec.STRING.optionalFieldOf("selected").forGetter(SoulBook::selected),
            Codec.INT.optionalFieldOf("color", SoulBook.DEFAULT_COLOR).forGetter(SoulBook::color),
            ALLY_MODE.optionalFieldOf("mode", AllyMode.FOLLOW).forGetter(SoulBook::mode),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf)
                    .optionalFieldOf("held_abilities", Set.of()).forGetter(SoulBook::heldAbilities),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("chosen_attacks", Map.of()).forGetter(SoulBook::chosenAttacks),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("best_marks", Map.of()).forGetter(SoulBook::bestMarks)
    ).apply(i, SoulBook::new));

    public static final Codec<SoulRules> SOUL_RULES = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.listOf().fieldOf("grade_starts").forGetter(SoulRules::gradeStarts),
            Codec.DOUBLE.fieldOf("xp_base").forGetter(SoulRules::xpBase),
            Codec.DOUBLE.fieldOf("xp_exponent").forGetter(SoulRules::xpExponent),
            Codec.DOUBLE.fieldOf("bonus_per_level").forGetter(SoulRules::bonusPerLevel),
            Codec.DOUBLE.fieldOf("seal_at_normal").forGetter(SoulRules::sealAtNormal),
            Codec.DOUBLE.fieldOf("seal_at_marshal").forGetter(SoulRules::sealAtMarshal),
            Codec.INT.fieldOf("boss_slots").forGetter(SoulRules::bossSlots)
    ).apply(i, SoulRules::new));

    public static final Codec<ClassProgress> CLASSES = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("essence", 0).forGetter(ClassProgress::essence),
            Codec.STRING.listOf().optionalFieldOf("milestone_keys", List.of()).forGetter(p -> List.copyOf(p.awardedMilestones())),
            Codec.STRING.listOf().optionalFieldOf("unlocked", List.of()).forGetter(p -> List.copyOf(p.unlocked())),
            Codec.STRING.listOf().optionalFieldOf("active", List.of()).forGetter(ClassProgress::active),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("points", Map.of()).forGetter(ClassProgress::allPoints),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.INT)).optionalFieldOf("nodes", Map.of())
                    .forGetter(ClassProgress::allPaidNodes),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("species_grants", Map.of()).forGetter(ClassProgress::allSpeciesGrants)
    ).apply(i, ClassProgress::new));

    private StateCodecs() {
    }

    @SuppressWarnings("unused")
    private static PlayerSkillState restore(int schema, String tree, Optional<String> root, List<Allocation> allocs,
                                            long next, int purchased, int granted, int available, long spent,
                                            long refunded, long revision, String fp, List<String> markers,
                                            List<String> audit, Optional<String> sign, List<String> discoveries) {
        PlayerSkillState state = PlayerSkillState.restore(tree, root.orElse(null), allocs, next, purchased, granted, available, spent,
                refunded, revision, fp, markers, audit).withRestoredSign(sign).withRestoredDiscoveries(discoveries);
        if (state.repairedOnLoad()) {
            CelestialSkillTree.LOGGER.warn("Repaired an inconsistent skill point ledger (purchased {}, granted {}, available {}); now granted {}, available {}",
                    purchased, granted, available, state.netGrantedPoints(), state.availablePoints());
        }
        return state;
    }
}
