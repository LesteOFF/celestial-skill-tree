package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record CompiledBuild(Map<AttributeKey, Double> attributeSums, List<Keyed<SkillEffect.ConditionalAttribute>> conditional,
                            List<Keyed<SkillEffect.DamageModifier>> damage, List<Keyed<SkillEffect.Trigger>> triggers,
                            List<Keyed<SkillEffect.Seasoning>> seasonings,
                            List<Keyed<SkillEffect.ConditionalEffect>> conditionalEffects,
                            List<Keyed<SkillEffect.Special>> specials) {
    public static final CompiledBuild EMPTY = new CompiledBuild(Map.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

    public CompiledBuild(Map<AttributeKey, Double> attributeSums, List<Keyed<SkillEffect.ConditionalAttribute>> conditional,
                         List<Keyed<SkillEffect.DamageModifier>> damage, List<Keyed<SkillEffect.Trigger>> triggers,
                         List<Keyed<SkillEffect.Seasoning>> seasonings) {
        this(attributeSums, conditional, damage, triggers, seasonings, List.of(), List.of());
    }

    public Optional<SkillEffect.Special> special(String kind) {
        return specials.stream().map(Keyed::effect).filter(special -> special.kind().equals(kind)).findFirst();
    }

    public boolean hasSpecial(String kind) {
        return special(kind).isPresent();
    }

    @FunctionalInterface
    public interface Tuning {
        Tuning NONE = (effect, hidden) -> effect;

        SkillEffect apply(SkillEffect effect, boolean hidden);
    }

    public record Keyed<T>(String key, T effect) {
    }

    public record AttributeKey(String attribute, String operation) implements Comparable<AttributeKey> {
        public String id() {
            return attribute + "|" + operation;
        }

        @Override
        public int compareTo(AttributeKey other) {
            return id().compareTo(other.id());
        }
    }

    public static AttributeKey sumKey(String attribute, String operation) {
        return new AttributeKey(attribute, operation);
    }

    public static CompiledBuild compile(SkillGraphSnapshot graph, PlayerSkillState state) {
        return compile(graph, state, Map.of());
    }

    public static CompiledBuild compile(SkillGraphSnapshot graph, PlayerSkillState state,
                                        Map<String, List<SkillEffect>> extraSources) {
        return compile(graph, state, extraSources, Set.of());
    }

    public static CompiledBuild compile(SkillGraphSnapshot graph, PlayerSkillState state,
                                        Map<String, List<SkillEffect>> extraSources, Set<String> silenced) {
        return compile(graph, state, extraSources, silenced, Tuning.NONE);
    }

    public static CompiledBuild compile(SkillGraphSnapshot graph, PlayerSkillState state, Map<String, List<SkillEffect>> extraSources,
                                        Set<String> silenced, Tuning tuning) {
        Collector collector = new Collector(tuning);
        for (String id : state.allocations().keySet()) {
            if (silenced.contains(id) || state.isDisabled(id)) {
                continue;
            }
            SkillNodeDefinition node = graph.nodes().get(id);
            if (node != null) {
                List<SkillEffect> effects = node.effects().stream().map(effect -> atRank(effect, ranks(node, state))).toList();
                collector.addAll(id, effects, strength(graph, state, node), node.traits().hiddenUntil().isPresent());
            }
        }
        extraSources.forEach((sourceId, effects) -> collector.addAll(sourceId, effects, 1.0, false));
        return collector.build();
    }

    public static double strength(SkillGraphSnapshot graph, PlayerSkillState state, SkillNodeDefinition node) {
        return amplification(graph, state, node.id()) * ranks(node, state);
    }

    private static SkillEffect atRank(SkillEffect effect, int rank) {
        return effect instanceof SkillEffect.Seasoning seasoning ? seasoning.atRank(rank) : effect;
    }

    private static int ranks(SkillNodeDefinition node, PlayerSkillState state) {
        return Math.max(SkillNodeDefinition.SINGLE_RANK, Math.min(Math.max(SkillNodeDefinition.SINGLE_RANK, node.maxRank()), state.rank(node.id())));
    }

    private static double amplification(SkillGraphSnapshot graph, PlayerSkillState state, String nodeId) {
        double strongest = NodeTraits.NO_MULTIPLIER;
        for (String neighbour : graph.neighbours(nodeId)) {
            SkillNodeDefinition next = graph.nodes().get(neighbour);
            if (next != null && state.isAllocated(neighbour) && graph.amplifies(neighbour, nodeId)) {
                strongest = Math.max(strongest, next.traits().neighbourMultiplier());
            }
        }
        return strongest;
    }

    public static SkillEffect scaled(SkillEffect effect, double factor) {
        if (effect instanceof SkillEffect.Attribute attribute) {
            return new SkillEffect.Attribute(attribute.attribute(), attribute.operation(), attribute.amount() * factor);
        }
        if (effect instanceof SkillEffect.ConditionalAttribute conditional) {
            return new SkillEffect.ConditionalAttribute(conditional.attribute(),
                    conditional.operation(), conditional.amount() * factor, conditional.condition());
        }
        if (effect instanceof SkillEffect.DamageModifier damage) {
            return new SkillEffect.DamageModifier(damage.dealt(), damage.scope(), damage.amount() * factor, damage.condition());
        }
        if (effect instanceof SkillEffect.Trigger || effect instanceof SkillEffect.Seasoning
                || effect instanceof SkillEffect.ConditionalEffect || effect instanceof SkillEffect.Special) {
            return effect;
        }
        throw new IllegalStateException("Unexpected effect " + effect);
    }

    private static final class Collector {
        private final Tuning tuning;
        private final Map<AttributeKey, Double> attributeSums = new HashMap<>();
        private final List<Keyed<SkillEffect.ConditionalAttribute>> conditional = new ArrayList<>();
        private final List<Keyed<SkillEffect.DamageModifier>> damage = new ArrayList<>();
        private final List<Keyed<SkillEffect.Trigger>> triggers = new ArrayList<>();
        private final List<Keyed<SkillEffect.Seasoning>> seasonings = new ArrayList<>();
        private final List<Keyed<SkillEffect.ConditionalEffect>> conditionalEffects = new ArrayList<>();
        private final List<Keyed<SkillEffect.Special>> specials = new ArrayList<>();

        Collector(Tuning tuning) {
            this.tuning = tuning;
        }

        void addAll(String sourceId, List<SkillEffect> effects, double factor, boolean hidden) {
            for (int i = 0; i < effects.size(); i++) {
                SkillEffect effect = tuning.apply(effects.get(i), hidden);
                add(sourceId, i, factor == 1.0 ? effect : scaled(effect, factor));
            }
        }

        private void add(String sourceId, int index, SkillEffect effect) {
            if (effect instanceof SkillEffect.Attribute attribute) {
                attributeSums.merge(sumKey(attribute.attribute(), attribute.operation()), attribute.amount(), Double::sum);
            } else if (effect instanceof SkillEffect.ConditionalAttribute conditionalAttribute) {
                conditional.add(new Keyed<>(key(sourceId, index), conditionalAttribute));
            } else if (effect instanceof SkillEffect.DamageModifier damageModifier) {
                damage.add(new Keyed<>(key(sourceId, index), damageModifier));
            } else if (effect instanceof SkillEffect.Trigger trigger) {
                triggers.add(new Keyed<>(key(sourceId, index), trigger));
            } else if (effect instanceof SkillEffect.Seasoning seasoning) {
                seasonings.add(new Keyed<>(key(sourceId, index), seasoning));
            } else if (effect instanceof SkillEffect.ConditionalEffect conditionalEffect) {
                conditionalEffects.add(new Keyed<>(key(sourceId, index), conditionalEffect));
            } else if (effect instanceof SkillEffect.Special special) {
                specials.add(new Keyed<>(key(sourceId, index), special));
            }
        }

        private static String key(String sourceId, int index) {
            return sourceId + "#" + index;
        }

        CompiledBuild build() {
            return new CompiledBuild(Map.copyOf(attributeSums), List.copyOf(conditional), List.copyOf(damage), List.copyOf(triggers),
                    List.copyOf(seasonings), List.copyOf(conditionalEffects), List.copyOf(specials));
        }
    }
}
