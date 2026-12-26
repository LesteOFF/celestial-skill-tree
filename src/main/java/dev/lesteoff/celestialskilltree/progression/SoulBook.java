package dev.lesteoff.celestialskilltree.progression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class SoulBook {
    public static final int DEFAULT_COLOR = 0x4B3FBF;
    private static final int RGB_MASK = 0xFFFFFF;

    private final Map<String, Soul> souls = new LinkedHashMap<>();
    private Optional<String> selected = Optional.empty();
    private int color = DEFAULT_COLOR;
    private AllyMode mode = AllyMode.FOLLOW;
    private final Set<String> heldAbilities = new HashSet<>();
    private final Map<String, String> chosenAttacks = new HashMap<>();
    private final Map<String, Double> bestMarks = new HashMap<>();

    public SoulBook() {
    }

    public SoulBook(Map<String, Soul> souls, Optional<String> selected, int color, AllyMode mode, Set<String> heldAbilities,
                    Map<String, String> chosenAttacks, Map<String, Double> bestMarks) {
        this.souls.putAll(souls);
        this.selected = selected;
        this.color = color & RGB_MASK;
        this.mode = mode;
        this.heldAbilities.addAll(heldAbilities);
        this.chosenAttacks.putAll(chosenAttacks);
        this.bestMarks.putAll(bestMarks);
    }

    public record XpGain(int fromLevel, int toLevel, List<Integer> gradesEntered) {
        static final XpGain NONE = new XpGain(0, 0, List.of());
    }

    public SoulBook copy() {
        return new SoulBook(souls, selected, color, mode, heldAbilities, chosenAttacks, bestMarks);
    }

    public boolean learn(String species) {
        return souls.putIfAbsent(species, Soul.fresh()) == null;
    }

    public Optional<Soul> soul(String species) {
        return Optional.ofNullable(souls.get(species));
    }

    public Map<String, Soul> souls() {
        return Collections.unmodifiableMap(souls);
    }

    public XpGain addXp(String species, double amount, boolean boss, SoulRules rules) {
        Soul soul = souls.get(species);
        if (soul == null || soul.awaitingApproval()) {
            return soul == null ? XpGain.NONE : new XpGain(soul.level(), soul.level(), List.of());
        }
        int cap = levelCap(species, rules);
        int level = soul.level();
        double xp = soul.xp() + amount;
        boolean awaiting = false;
        List<Integer> entered = new ArrayList<>();
        while (level < cap && xp >= rules.xpToNext(level)) {
            if (boss && entersGrade(level + 1, rules)) {
                xp = rules.xpToNext(level);
                awaiting = true;
                break;
            }
            xp -= rules.xpToNext(level);
            level++;
            if (entersGrade(level, rules)) {
                entered.add(rules.gradeOf(level));
            }
        }
        souls.put(species, soul.withProgress(level, level >= cap ? 0 : xp, awaiting));
        return new XpGain(soul.level(), level, entered);
    }

    public boolean approve(String species, SoulRules rules) {
        Soul soul = souls.get(species);
        if (soul == null || !soul.awaitingApproval() || soul.level() >= levelCap(species, rules)) {
            return false;
        }
        souls.put(species, soul.withProgress(soul.level() + 1, 0, false));
        return true;
    }

    public void addNode(String species, String nodeId) {
        souls.computeIfPresent(species, (key, soul) -> soul.withNode(nodeId));
    }

    public void startCooldown(String species, long until) {
        souls.computeIfPresent(species, (key, soul) -> soul.withCooldown(until));
    }

    public boolean ready(String species, long gameTime) {
        Soul soul = souls.get(species);
        return soul != null && gameTime >= soul.cooldownUntil();
    }

    public boolean markSummoned(String species) {
        Soul soul = souls.get(species);
        if (soul == null || soul.summoned()) {
            return false;
        }
        souls.put(species, soul.withSummoned());
        return true;
    }

    public void rename(String species, String name) {
        souls.computeIfPresent(species, (key, soul) -> soul.withName(Optional.of(name).filter(text -> !text.isEmpty())));
    }

    public Optional<String> selected() {
        return selected;
    }

    public void select(String species) {
        if (souls.containsKey(species)) {
            selected = Optional.of(species);
        }
    }

    public int color() {
        return color;
    }

    public void color(int rgb) {
        color = rgb & RGB_MASK;
    }

    public AllyMode mode() {
        return mode;
    }

    public void mode(AllyMode newMode) {
        mode = newMode;
    }

    public Set<String> heldAbilities() {
        return Collections.unmodifiableSet(heldAbilities);
    }

    public void holdAbility(String species, boolean held) {
        if (held) {
            heldAbilities.add(species);
        } else {
            heldAbilities.remove(species);
        }
    }

    public Map<String, String> chosenAttacks() {
        return Collections.unmodifiableMap(chosenAttacks);
    }

    public Optional<String> chosenAttack(String species) {
        return Optional.ofNullable(chosenAttacks.get(species));
    }

    public void chooseAttack(String species, Optional<String> attack) {
        attack.ifPresentOrElse(name -> chosenAttacks.put(species, name), () -> chosenAttacks.remove(species));
    }

    public Map<String, Double> bestMarks() {
        return Collections.unmodifiableMap(bestMarks);
    }

    public double bestMark(String species) {
        return bestMarks.getOrDefault(species, 0.0);
    }

    public void recordMark(String species, double progress) {
        if (progress > 0) {
            bestMarks.merge(species, progress, Math::max);
        }
    }

    private int levelCap(String species, SoulRules rules) {
        boolean anotherAtMax = souls.entrySet().stream()
                .anyMatch(entry -> !entry.getKey().equals(species) && entry.getValue().level() >= rules.maxLevel());
        return anotherAtMax ? rules.maxLevel() - 1 : rules.maxLevel();
    }

    private static boolean entersGrade(int level, SoulRules rules) {
        return rules.gradeOf(level) > rules.gradeOf(level - 1);
    }
}
