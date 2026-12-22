package dev.lesteoff.celestialskilltree.graph;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public final class SkillGraphSnapshot {
    private static final int FINGERPRINT_BYTES = 12;

    private final String treeId;
    private final Map<String, SkillNodeDefinition> nodes;
    private final List<SkillConnection> connections;
    private final Map<String, List<String>> accessFrom;
    private final Map<String, List<String>> neighbours;
    private final Map<String, List<String>> ringNeighbours;
    private final List<Sector> sectors;
    private final List<String> roots;
    private final Map<String, ExclusiveGroup> groups;
    private final Map<String, String> portalTwins;
    private final Map<String, String> originals;
    private final Optional<String> startView;
    private final List<TreeImage> images;
    private final double minX;
    private final double minY;
    private final double maxX;
    private final double maxY;
    private final String fingerprint;

    public SkillGraphSnapshot(String treeId, Collection<SkillNodeDefinition> nodeDefs, List<SkillConnection> connections,
                              List<Sector> sectors, List<ExclusiveGroup> groups) {
        this(treeId, nodeDefs, connections, sectors, groups, Optional.empty());
    }

    public SkillGraphSnapshot(String treeId, Collection<SkillNodeDefinition> nodeDefs, List<SkillConnection> connections,
                              List<Sector> sectors, List<ExclusiveGroup> groups, Optional<String> startView) {
        this(treeId, nodeDefs, connections, sectors, groups, startView, List.of());
    }

    public SkillGraphSnapshot(String treeId, Collection<SkillNodeDefinition> nodeDefs, List<SkillConnection> connections,
                              List<Sector> sectors, List<ExclusiveGroup> groups, Optional<String> startView, List<TreeImage> images) {
        this.treeId = treeId;
        Map<String, SkillNodeDefinition> sorted = new TreeMap<>();
        for (SkillNodeDefinition node : nodeDefs) {
            sorted.put(node.id(), node);
        }
        this.nodes = Collections.unmodifiableMap(new LinkedHashMap<>(sorted));
        this.connections = List.copyOf(connections);
        this.originals = originals(nodes.values());
        this.accessFrom = adjacency(connections, false, originals);
        this.neighbours = adjacency(connections, true, originals);
        this.ringNeighbours = adjacency(connections.stream().filter(SkillConnection::isRing).toList(), true, originals);
        this.sectors = List.copyOf(sectors);
        this.roots = nodes.values().stream().filter(SkillNodeDefinition::isRoot).map(SkillNodeDefinition::id).toList();
        Map<String, ExclusiveGroup> groupsById = new LinkedHashMap<>();
        for (ExclusiveGroup group : groups) {
            groupsById.put(group.id(), group);
        }
        this.groups = Collections.unmodifiableMap(groupsById);
        this.portalTwins = portalTwins(connections);
        this.startView = startView == null ? Optional.empty() : startView;
        this.images = images == null ? List.of() : List.copyOf(images);
        this.minX = nodes.values().stream().mapToDouble(node -> node.position().x()).min().orElse(0);
        this.minY = nodes.values().stream().mapToDouble(node -> node.position().y()).min().orElse(0);
        this.maxX = nodes.values().stream().mapToDouble(node -> node.position().x()).max().orElse(0);
        this.maxY = nodes.values().stream().mapToDouble(node -> node.position().y()).max().orElse(0);
        this.fingerprint = computeFingerprint();
    }

    private static Map<String, String> originals(Collection<SkillNodeDefinition> nodes) {
        Map<String, String> originals = new HashMap<>();
        nodes.forEach(node -> node.mirrorOf().ifPresent(original -> originals.put(node.id(), original)));
        return Collections.unmodifiableMap(originals);
    }

    private static Map<String, List<String>> adjacency(List<SkillConnection> connections, boolean ignoreDirection,
                                                       Map<String, String> originals) {
        Map<String, List<String>> adjacent = new HashMap<>();
        for (SkillConnection connection : connections) {
            String a = originals.getOrDefault(connection.a(), connection.a());
            String b = originals.getOrDefault(connection.b(), connection.b());
            if (a.equals(b)) {
                continue;
            }
            adjacent.computeIfAbsent(b, id -> new ArrayList<>()).add(a);
            if (ignoreDirection || !connection.directed()) {
                adjacent.computeIfAbsent(a, id -> new ArrayList<>()).add(b);
            }
        }
        adjacent.replaceAll((id, others) -> others.stream().distinct().sorted().toList());
        return Collections.unmodifiableMap(adjacent);
    }

    public String canonical(String id) {
        return originals.getOrDefault(id, id);
    }

    public List<String> canonical(Collection<String> ids) {
        return ids.stream().map(this::canonical).distinct().toList();
    }

    private static Map<String, String> portalTwins(List<SkillConnection> connections) {
        Map<String, String> twins = new HashMap<>();
        for (SkillConnection connection : connections) {
            if (connection.isPortal()) {
                twins.putIfAbsent(connection.a(), connection.b());
                twins.putIfAbsent(connection.b(), connection.a());
            }
        }
        return Collections.unmodifiableMap(twins);
    }

    private String computeFingerprint() {
        StringBuilder content = new StringBuilder(treeId);
        for (SkillNodeDefinition node : nodes.values()) {
            content.append('|').append(node);
        }
        connections.stream().map(SkillConnection::toString).sorted().forEach(text -> content.append('|').append(text));
        groups.values().forEach(group -> content.append('|').append(group));
        sectors.forEach(sector -> sector.specialization().ifPresent(profile ->
                content.append("|specialization:").append(sector.id()).append('|').append(profile)));
        startView.ifPresent(id -> content.append("|start:").append(id));
        images.forEach(image -> content.append('|').append(image));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < FINGERPRINT_BYTES; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public String treeId() {
        return treeId;
    }

    public Map<String, SkillNodeDefinition> nodes() {
        return nodes;
    }

    public Optional<SkillNodeDefinition> node(String id) {
        return Optional.ofNullable(nodes.get(id));
    }

    public boolean contains(String id) {
        return nodes.containsKey(id);
    }

    public boolean anyKeystone(Collection<String> ids) {
        return ids.stream().anyMatch(id -> node(id).filter(node -> node.type() == NodeType.KEYSTONE).isPresent());
    }

    public List<SkillConnection> connections() {
        return connections;
    }

    public List<String> accessFrom(String id) {
        return accessFrom.getOrDefault(canonical(id), List.of());
    }

    public List<String> neighbours(String id) {
        return neighbours.getOrDefault(canonical(id), List.of());
    }

    public List<String> amplifiedNeighbours(String blackHoleId) {
        List<String> ring = ringNeighbours.getOrDefault(canonical(blackHoleId), List.of());
        return ring.isEmpty() ? neighbours(blackHoleId) : ring;
    }

    public boolean amplifies(String blackHoleId, String nodeId) {
        return node(blackHoleId).filter(node -> node.traits().amplifiesNeighbours()).isPresent()
                && amplifiedNeighbours(blackHoleId).contains(canonical(nodeId));
    }

    public List<Sector> sectors() {
        return sectors;
    }

    public List<String> roots() {
        return roots;
    }

    public Map<String, ExclusiveGroup> exclusiveGroups() {
        return groups;
    }

    public Optional<String> portalDestination(String nodeId) {
        return Optional.ofNullable(portalTwins.get(nodeId));
    }

    public Optional<String> startView() {
        return startView;
    }

    public List<TreeImage> images() {
        return images;
    }

    public Optional<ExclusiveGroup> groupOf(String nodeId) {
        SkillNodeDefinition node = nodes.get(nodeId);
        if (node == null || node.exclusiveGroup().isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(groups.get(node.exclusiveGroup().get()));
    }

    public double minX() {
        return minX;
    }

    public double minY() {
        return minY;
    }

    public double maxX() {
        return maxX;
    }

    public double maxY() {
        return maxY;
    }

    public String fingerprint() {
        return fingerprint;
    }

    public Set<String> ids() {
        return nodes.keySet();
    }
}
