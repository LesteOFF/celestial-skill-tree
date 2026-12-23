package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.generation.StarDraw.StarBonus;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

public final class LegendaryDrawer {
    public static final int LUCKY_WORLD_ONE_IN = 10;
    public static final int THIRD_LEGENDARY_ONE_IN = 40;
    public static final int SHORTCUT_ONE_IN = 100;
    private static final long LEGENDARY_SEED_SPREAD = 131L;
    private static final long LEGENDARY_SEED_OFFSET = 7_919L;
    private static final long SHORTCUT_SEED_SPREAD = 197L;
    private static final long SHORTCUT_SEED_OFFSET = 104_729L;
    private static final long STAR_SEED_SPREAD = 251L;
    private static final long STAR_SEED_OFFSET = 104_743L;
    private static final int STAR_BONUS_COUNT = 2;
    private static final int MIN_STAR_PERCENT_STEPS = 5;
    private static final int STAR_PERCENT_RANGE = 6;
    private static final Set<String> DEFAULT_BLOCKED_ATTRIBUTES = Set.of("neoforge:creative_flight");
    private static final Set<String> IMPERCEPTIBLE_ATTRIBUTES = Set.of("minecraft:generic.step_height");

    private LegendaryDrawer() {
    }

    public static Map<String, List<String>> draw(Function<String, List<LegendaryDefinition>> legendariesOf, List<String> classIds, long seed,
                                                 TreeDraw previous) {
        Random random = new Random(seed * LEGENDARY_SEED_SPREAD + LEGENDARY_SEED_OFFSET);
        List<String> eligibleForExtra = classIds.stream()
                .filter(id -> legendariesOf.apply(id).size() >= 2)
                .toList();
        boolean luckyWorld = random.nextInt(LUCKY_WORLD_ONE_IN) == 0 && !eligibleForExtra.isEmpty();
        String luckyClass = luckyWorld ? eligibleForExtra.get(random.nextInt(eligibleForExtra.size())) : null;
        boolean tripleLegendary = luckyWorld
                && random.nextInt(THIRD_LEGENDARY_ONE_IN) == 0
                && legendariesOf.apply(luckyClass).size() >= 3;
        Optional<String> savedLuckyClass = classIds.stream().filter(id -> savedLegendaries(previous, id).size() >= 2).findFirst();
        String extraClass = savedLuckyClass.orElse(luckyClass);
        int extraTarget = savedLuckyClass.map(id -> savedLegendaries(previous, id).size()).orElse(tripleLegendary ? 3 : 2);

        Map<String, List<String>> drawn = new LinkedHashMap<>();
        for (String classId : classIds) {
            List<LegendaryDefinition> unused = new ArrayList<>(legendariesOf.apply(classId));
            int count = Math.min(classId.equals(extraClass) ? extraTarget : 1, unused.size());
            drawn.put(classId, pickForSector(unused, count, savedLegendaries(previous, classId), random));
        }
        return Map.copyOf(drawn);
    }

    private static List<String> savedLegendaries(TreeDraw previous, String classId) {
        return previous.of(classId).map(TreeDraw.ClassDraw::legendaries).orElse(List.of());
    }

    public static Optional<String> shortcutClass(List<String> classIds, long seed) {
        if (classIds.isEmpty()) {
            return Optional.empty();
        }
        Random random = new Random(seed * SHORTCUT_SEED_SPREAD + SHORTCUT_SEED_OFFSET);
        if (random.nextInt(SHORTCUT_ONE_IN) != 0) {
            return Optional.empty();
        }
        return Optional.of(classIds.get(random.nextInt(classIds.size())));
    }

    public static Optional<StarDraw> drawStar(long seed, Optional<StarDraw> previous) {
        List<String> unused = new ArrayList<>(starAttributes());
        if (unused.isEmpty()) {
            return Optional.empty();
        }
        List<StarBonus> chosen = new ArrayList<>();
        if (previous.isPresent()) {
            for (StarBonus bonus : previous.get().bonuses()) {
                if (chosen.size() < STAR_BONUS_COUNT && unused.remove(bonus.attribute())) {
                    chosen.add(bonus);
                }
            }
        }
        Random random = new Random(seed * STAR_SEED_SPREAD + STAR_SEED_OFFSET);
        while (chosen.size() < STAR_BONUS_COUNT && !unused.isEmpty()) {
            String attribute = unused.remove(random.nextInt(unused.size()));
            double percent = (MIN_STAR_PERCENT_STEPS + random.nextInt(STAR_PERCENT_RANGE)) / 100.0;
            chosen.add(new StarBonus(attribute, percent));
        }
        return Optional.of(new StarDraw(List.copyOf(chosen)));
    }

    private static List<String> pickForSector(List<LegendaryDefinition> unused, int count, List<String> previous, Random random) {
        List<String> chosen = new ArrayList<>(count);
        for (String id : previous) {
            if (chosen.size() < count && unused.removeIf(legendary -> legendary.id().equals(id))) {
                chosen.add(id);
            }
        }
        while (chosen.size() < count && !unused.isEmpty()) {
            chosen.add(takeWeighted(unused, random).id());
        }
        return List.copyOf(chosen);
    }

    private static LegendaryDefinition takeWeighted(List<LegendaryDefinition> candidates, Random random) {
        int totalWeight = candidates.stream().mapToInt(LegendaryDefinition::weight).sum();
        int roll = random.nextInt(totalWeight);
        for (int index = 0; index < candidates.size(); index++) {
            roll -= candidates.get(index).weight();
            if (roll < 0) {
                return candidates.remove(index);
            }
        }
        throw new IllegalStateException("weights changed while drawing legendaries");
    }

    public static List<String> starAttributes() {
        Set<String> blocked = blockedAttributes();
        AttributeSupplier player = DefaultAttributes.getSupplier(EntityType.PLAYER);
        return BuiltInRegistries.ATTRIBUTE.holders()
                .filter(attribute -> attribute.value().getStyle(true) == Attribute.Sentiment.POSITIVE.getStyle(true))
                .filter(attribute -> percentBonusWorks(player, attribute))
                .map(attribute -> attribute.key().location().toString())
                .filter(id -> !blocked.contains(id) && !IMPERCEPTIBLE_ATTRIBUTES.contains(id))
                .sorted()
                .toList();
    }

    private static boolean percentBonusWorks(AttributeSupplier player, Holder<Attribute> attribute) {
        if (!player.hasAttribute(attribute)) {
            return false;
        }
        double base = player.getBaseValue(attribute);
        double weakestBonus = base * (1 + MIN_STAR_PERCENT_STEPS / 100.0);
        return attribute.value().sanitizeValue(weakestBonus) > base;
    }

    private static Set<String> blockedAttributes() {
        if (!ServerConfig.SPEC.isLoaded()) {
            return DEFAULT_BLOCKED_ATTRIBUTES;
        }
        Set<String> blocked = new HashSet<>();
        ServerConfig.STAR_BLOCKED_ATTRIBUTES.get().forEach(blocked::add);
        return blocked;
    }
}
