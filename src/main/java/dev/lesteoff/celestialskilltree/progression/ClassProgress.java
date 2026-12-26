package dev.lesteoff.celestialskilltree.progression;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ClassProgress {
    private int essence;
    private final Set<String> awardedMilestones = new TreeSet<>();
    private final Set<String> unlocked = new TreeSet<>();
    private final List<String> active = new ArrayList<>();
    private final Map<String, Integer> points = new HashMap<>();
    private final Map<String, Map<String, Integer>> paidNodes = new HashMap<>();
    private final Map<String, Integer> speciesGrants = new HashMap<>();

    public ClassProgress() {
    }

    public ClassProgress(int essence, Collection<String> awardedMilestones, Collection<String> unlocked, List<String> active,
                         Map<String, Integer> points, Map<String, Map<String, Integer>> paidNodes, Map<String, Integer> speciesGrants) {
        this.essence = essence;
        this.awardedMilestones.addAll(awardedMilestones);
        this.unlocked.addAll(unlocked);
        this.active.addAll(active);
        this.points.putAll(points);
        paidNodes.forEach((classId, paid) -> this.paidNodes.put(classId, new LinkedHashMap<>(paid)));
        this.speciesGrants.putAll(speciesGrants);
    }

    public ClassProgress copy() {
        return new ClassProgress(essence, awardedMilestones, unlocked, active, points, paidNodes, speciesGrants);
    }

    public int essence() {
        return essence;
    }

    public void addEssence(int amount) {
        essence += amount;
    }

    public boolean markMilestone(String key) {
        return awardedMilestones.add(key);
    }

    public Set<String> awardedMilestones() {
        return Collections.unmodifiableSet(awardedMilestones);
    }

    public boolean unlock(String classId, int cost) {
        if (unlocked.contains(classId) || essence < cost) {
            return false;
        }
        essence -= cost;
        unlocked.add(classId);
        return true;
    }

    public boolean isUnlocked(String classId) {
        return unlocked.contains(classId);
    }

    public Set<String> unlocked() {
        return Collections.unmodifiableSet(unlocked);
    }

    public boolean activate(String classId, int maxActive) {
        if (!unlocked.contains(classId) || active.contains(classId)) {
            return false;
        }
        while (!active.isEmpty() && active.size() >= maxActive) {
            active.removeFirst();
        }
        active.add(classId);
        return true;
    }

    public void deactivate(String classId) {
        active.remove(classId);
    }

    public boolean trimActive(int maxActive) {
        boolean trimmed = false;
        while (active.size() > maxActive) {
            active.removeFirst();
            trimmed = true;
        }
        return trimmed;
    }

    public boolean isActive(String classId) {
        return active.contains(classId);
    }

    public List<String> active() {
        return Collections.unmodifiableList(active);
    }

    public void addPoints(String classId, int amount) {
        points.merge(classId, amount, Integer::sum);
    }

    public int points(String classId) {
        return points.getOrDefault(classId, 0);
    }

    public Map<String, Integer> allPoints() {
        return Collections.unmodifiableMap(points);
    }

    public boolean buyNode(String classId, String nodeId, int cost, Set<String> requires) {
        Set<String> owned = nodes(classId);
        if (!isActive(classId) || owned.contains(nodeId) || points(classId) < cost || !owned.containsAll(requires)) {
            return false;
        }
        addPoints(classId, -cost);
        paidNodes.computeIfAbsent(classId, key -> new LinkedHashMap<>()).put(nodeId, cost);
        return true;
    }

    public Set<String> nodes(String classId) {
        return Collections.unmodifiableSet(paidNodes.getOrDefault(classId, Map.of()).keySet());
    }

    public Map<String, Map<String, Integer>> allPaidNodes() {
        return Collections.unmodifiableMap(paidNodes);
    }

    public int refundNode(String classId, String nodeId) {
        Map<String, Integer> paid = paidNodes.get(classId);
        Integer cost = paid == null ? null : paid.remove(nodeId);
        if (cost == null) {
            return 0;
        }
        addPoints(classId, cost);
        return cost;
    }

    public int refundMissing(String classId, Set<String> existingIds) {
        Map<String, Integer> paid = paidNodes.get(classId);
        if (paid == null) {
            return 0;
        }
        int refund = 0;
        for (var iterator = paid.entrySet().iterator(); iterator.hasNext(); ) {
            var entry = iterator.next();
            if (!existingIds.contains(entry.getKey())) {
                refund += entry.getValue();
                iterator.remove();
            }
        }
        addPoints(classId, refund);
        return refund;
    }

    public int speciesGrants(String species) {
        return speciesGrants.getOrDefault(species, 0);
    }

    public void countSpeciesGrant(String species) {
        speciesGrants.merge(species, 1, Integer::sum);
    }

    public Map<String, Integer> allSpeciesGrants() {
        return Collections.unmodifiableMap(speciesGrants);
    }
}
