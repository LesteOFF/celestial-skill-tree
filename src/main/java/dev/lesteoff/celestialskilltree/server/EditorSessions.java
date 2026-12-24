package dev.lesteoff.celestialskilltree.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public final class EditorSessions {
    public static final int PERMISSION = 3;
    public static final String NO_PERMISSION = "editor.celestialskilltree.no_permission";
    public static final String NOT_HOLDER = "editor.celestialskilltree.not_holder";
    public static final String STALE = "editor.celestialskilltree.stale";
    public static final String NOT_LOADED = "editor.celestialskilltree.not_loaded";
    public static final String TOO_BIG = "editor.celestialskilltree.too_big";
    private static final String TOO_BIG_DETAIL = "editor.celestialskilltree.too_big.detail";
    public static final String UNREADABLE = "editor.celestialskilltree.unreadable";
    public static final String BROKEN_FILES = "editor.celestialskilltree.broken_files";
    public static final String RATE_LIMITED = "editor.celestialskilltree.rate_limited";
    public static final String LOCKED = "message.celestialskilltree.editor.locked";
    public static final String MODE_ON = "message.celestialskilltree.editor.mode_on";
    public static final String MODE_OFF = "message.celestialskilltree.editor.mode_off";
    public static final String BROKEN_TREE = "message.celestialskilltree.editor.broken_tree";
    private static final String OPEN_KEY = "key.celestialskilltree.open";

    private record Holder(UUID id, String name) {
    }

    private static Holder holder;
    private static volatile Map<String, String> openedFiles;

    private EditorSessions() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return player.hasPermissions(PERMISSION);
    }

    public static synchronized Optional<String> claim(ServerPlayer player) {
        if (holder != null && !holder.id().equals(player.getUUID()) && stillEditing(player.server, holder.id())) {
            return Optional.of(holder.name());
        }
        if (!holds(player)) {
            openedFiles = null;
        }
        holder = new Holder(player.getUUID(), player.getGameProfile().getName());
        return Optional.empty();
    }

    private static boolean stillEditing(MinecraftServer server, UUID id) {
        ServerPlayer editor = server.getPlayerList().getPlayer(id);
        return editor != null && canEdit(editor);
    }

    public static synchronized void release(ServerPlayer player) {
        if (holds(player)) {
            holder = null;
            openedFiles = null;
        }
    }

    public static synchronized boolean holds(ServerPlayer player) {
        return holder != null && holder.id().equals(player.getUUID());
    }

    public static boolean toggle(ServerPlayer player) {
        if (!canEdit(player)) {
            return false;
        }
        if (holds(player)) {
            release(player);
            SkillService.send(player, new Payloads.EditorClose());
            player.sendSystemMessage(Component.translatable(MODE_OFF));
            return true;
        }
        Optional<String> editing = claim(player);
        if (editing.isPresent()) {
            player.sendSystemMessage(Component.translatable(LOCKED, editing.get()));
            return false;
        }
        if (!GeneratedTree.defaultTreeExists()) {
            release(player);
            SkillService.send(player, new Payloads.EditorChooseStart());
            return true;
        }
        if (!GeneratedTree.usesDefault(player.server)) {
            release(player);
            SkillService.send(player, new Payloads.EditorConfirmSwitch());
            return true;
        }
        if (sendDocument(player)) {
            player.sendSystemMessage(Component.translatable(MODE_ON, Component.keybind(OPEN_KEY)));
        }
        return true;
    }

    private static boolean claimToOpen(ServerPlayer player) {
        if (!canEdit(player)) {
            return false;
        }
        Optional<String> editing = claim(player);
        editing.ifPresent(name -> player.sendSystemMessage(Component.translatable(LOCKED, name)));
        return editing.isEmpty();
    }

    public static void onStart(Payloads.EditorStart message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            start(player, message.fromScratch());
        }
    }

    public static boolean start(ServerPlayer player, boolean fromScratch) {
        if (!claimToOpen(player)) {
            return false;
        }
        EditorDocument document = TreeFolder.startDocument(player.server, fromScratch, player.clientInformation().language());
        if (!sendOpen(player, document, true)) {
            return false;
        }
        player.sendSystemMessage(Component.translatable(MODE_ON, Component.keybind(OPEN_KEY)));
        return true;
    }

    public static void onSwitchAccepted(Payloads.EditorSwitchAccepted message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            acceptSwitch(player);
        }
    }

    public static boolean acceptSwitch(ServerPlayer player) {
        if (!claimToOpen(player)) {
            return false;
        }
        if (!GeneratedTree.defaultTreeExists()) {
            SkillService.send(player, new Payloads.EditorChooseStart());
            return false;
        }
        GeneratedTree.switchToDefault(player.server);
        if (!sendDocument(player)) {
            return false;
        }
        player.sendSystemMessage(Component.translatable(MODE_ON, Component.keybind(OPEN_KEY)));
        return true;
    }

    public static void onApply(Payloads.EditorApply message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SkillService.send(player, apply(player, message));
        }
    }

    public static Payloads.EditorResult apply(ServerPlayer player, Payloads.EditorApply message) {
        Optional<String> refusal = refusal(player, message);
        if (refusal.isPresent()) {
            return refused(message.requestId(), refusal.get());
        }
        Optional<Map<String, String>> files = EditorCodec.unpack(message.changedFiles(), EditorCodec.MAX_DOCUMENT_BYTES);
        if (files.isEmpty() || files.get().size() > GraphParser.MAX_NODES) {
            return refused(message.requestId(), TOO_BIG);
        }
        Optional<EditorDocument> onDisk = TreeFolder.currentDocument(player.server);
        if (onDisk.isEmpty() && GeneratedTree.defaultTreeExists()) {
            return refused(message.requestId(), BROKEN_FILES);
        }
        EditorDocument document = onDisk.orElseGet(() -> new EditorDocument(Map.of()));
        boolean mustMatchDisk = message.expectedTreeRevision() != Payloads.EditorApply.ANY_REVISION;
        if (mustMatchDisk && editedOutside(document, files.get().keySet())) {
            return refused(message.requestId(), STALE);
        }
        Set<String> classFilesBefore = declaredClassFiles(document);
        for (Map.Entry<String, String> file : files.get().entrySet()) {
            if (file.getValue().isEmpty()) {
                document.apply(new EditorOperation.RemoveFile(file.getKey()));
                continue;
            }
            Optional<JsonElement> json = parse(file.getValue());
            if (json.isEmpty() || !json.get().isJsonObject()) {
                return refused(message.requestId(), UNREADABLE);
            }
            document.apply(new EditorOperation.ReplaceFile(file.getKey(), json.get().getAsJsonObject()));
        }
        pruneOrphanedClassFiles(document, classFilesBefore);
        TreeFolder.Result result = TreeFolder.write(player.server, document);
        boolean ok = !result.report().hasErrors();
        if (ok) {
            CelestialSkillTree.LOGGER.info("[skill editor] {} applied {} file(s): {}", player.getGameProfile().getName(), result.written().size(),
                    result.written());
            openedFiles = TreeFolder.currentDocument(player.server).map(EditorDocument::toText).orElse(null);
            if (!result.loaded()) {
                return refused(message.requestId(), NOT_LOADED);
            }
            player.server.tell(new TickTask(player.server.getTickCount(), () -> {
                if (!holds(player) || !sendDocument(player)) {
                    SkillService.send(player, new Payloads.EditorClose());
                }
            }));
        }
        return Payloads.EditorResult.of(message.requestId(), ok, lines(result.report().errors()), lines(result.report().warnings()));
    }

    private static boolean editedOutside(EditorDocument onDisk, Set<String> changedPaths) {
        Map<String, String> opened = openedFiles;
        if (opened == null) {
            return false;
        }
        Map<String, String> current = onDisk.toText();
        return changedPaths.stream().anyMatch(path -> !Objects.equals(opened.get(path), current.get(path)));
    }

    public static void forget(ServerPlayer player) {
        release(player);
    }

    public static void onGrant(Payloads.EditorGrant message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            grant(player, message.nodeId(), message.owned(), message.withPrevious());
        }
    }

    public static boolean grant(ServerPlayer player, String markedId, boolean owned, boolean withPrevious) {
        if (!canEdit(player) || !holds(player)) {
            return false;
        }
        SkillGraphSnapshot graph = SkillTreeManager.graph().orElse(null);
        if (graph == null || !graph.contains(markedId)) {
            return false;
        }
        String nodeId = graph.canonical(markedId);
        PlayerSkillState state = ModAttachments.state(player);
        if (owned) {
            if (withPrevious) {
                for (String id : pathFromRoots(graph, state, nodeId)) {
                    state.grantForEditor(id, graph.nodes().get(id).isRoot());
                }
            } else {
                state.grantForEditor(nodeId, graph.nodes().get(nodeId).isRoot());
            }
        } else if (withPrevious) {
            Set<String> kept = Reconciler.survivors(state, graph, Set.of(nodeId));
            for (String id : List.copyOf(state.allocations().keySet())) {
                if (id.equals(nodeId) || !kept.contains(id)) {
                    state.revokeForEditor(id);
                }
            }
        } else {
            state.revokeForEditor(nodeId);
            if (state.startingRoot().isEmpty()) {
                state.allocations().keySet().stream()
                        .filter(id -> graph.node(id).map(SkillNodeDefinition::isRoot).orElse(false))
                        .findFirst()
                        .ifPresent(state::setStartingRoot);
            }
        }
        CelestialSkillTree.LOGGER.info("[skill editor] {} {} {}", player.getGameProfile().getName(),
                owned ? "granted" : "revoked", nodeId);
        SkillService.resync(player);
        return true;
    }

    public static void onReload(Payloads.EditorReload message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            reload(player);
        }
    }

    public static boolean reload(ServerPlayer player) {
        if (!canEdit(player) || !holds(player)) {
            return false;
        }
        Optional<EditorDocument> document = TreeFolder.currentDocument(player.server);
        if (document.isPresent()) {
            return sendOpen(player, document.get(), false);
        }
        if (GeneratedTree.defaultTreeExists()) {
            SkillService.send(player, refused(Payloads.EditorReload.REQUEST_ID, BROKEN_FILES));
            return false;
        }
        return sendOpen(player, TreeFolder.startDocument(player.server, SkillTreeManager.graph().isEmpty(), player.clientInformation().language()), true);
    }

    private static List<String> pathFromRoots(SkillGraphSnapshot graph, PlayerSkillState state, String target) {
        Optional<String> preferred = state.startingRoot().filter(graph::contains);
        if (preferred.isPresent()) {
            List<String> fromPreferred = shortestPath(graph, List.of(preferred.get()), target);
            if (!fromPreferred.isEmpty()) {
                return fromPreferred;
            }
        }
        List<String> fromAnyRoot = shortestPath(graph, graph.roots(), target);
        return fromAnyRoot.isEmpty() ? List.of(target) : fromAnyRoot;
    }

    private static List<String> shortestPath(SkillGraphSnapshot graph, List<String> starts, String target) {
        if (starts.isEmpty()) {
            return List.of();
        }
        Map<String, String> parent = new HashMap<>();
        Queue<String> queue = new ArrayDeque<>();
        for (String start : starts) {
            if (graph.contains(start) && !parent.containsKey(start)) {
                parent.put(start, start);
                queue.add(start);
            }
        }
        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (current.equals(target)) {
                List<String> path = new ArrayList<>();
                String step = target;
                while (true) {
                    path.add(step);
                    String prev = parent.get(step);
                    if (prev.equals(step)) {
                        break;
                    }
                    step = prev;
                }
                Collections.reverse(path);
                return path;
            }
            for (String next : graph.neighbours(current)) {
                if (!parent.containsKey(next)) {
                    parent.put(next, current);
                    queue.add(next);
                }
            }
        }
        return List.of();
    }

    private static void pruneOrphanedClassFiles(EditorDocument document, Set<String> classFilesBefore) {
        if (document.file(HandTreeJson.TREE_FILE).isEmpty()) {
            return;
        }
        Set<String> declared = declaredClassFiles(document);
        List<String> toRemove = new ArrayList<>();
        document.files().forEach((path, json) -> {
            boolean undeclared = path.startsWith(HandTreeJson.CLASSES_DIR) && !declared.contains(path);
            if (undeclared && (classFilesBefore.contains(path) || isEmptyClassFile(json))) {
                toRemove.add(path);
            }
        });
        toRemove.forEach(path -> document.apply(new EditorOperation.RemoveFile(path)));
    }

    private static Set<String> declaredClassFiles(EditorDocument document) {
        Set<String> declared = new HashSet<>();
        JsonElement classesElement = document.file(HandTreeJson.TREE_FILE).map(tree -> tree.get("classes")).orElse(null);
        if (classesElement != null && classesElement.isJsonArray()) {
            for (JsonElement entry : classesElement.getAsJsonArray()) {
                if (!entry.isJsonObject()) {
                    continue;
                }
                JsonElement idElement = entry.getAsJsonObject().get("id");
                if (idElement != null && idElement.isJsonPrimitive() && idElement.getAsJsonPrimitive().isString()) {
                    String id = idElement.getAsString();
                    if (Ids.isValid(id)) {
                        declared.add(HandTreeJson.classFile(id));
                    }
                }
            }
        }
        return declared;
    }

    private static boolean isEmptyClassFile(JsonObject json) {
        return isMissingOrEmptyArray(json, "nodes") && isMissingOrEmptyArray(json, "links");
    }

    private static boolean isMissingOrEmptyArray(JsonObject json, String key) {
        if (!json.has(key)) {
            return true;
        }
        JsonElement element = json.get(key);
        return element.isJsonArray() && element.getAsJsonArray().isEmpty();
    }

    private static Optional<String> refusal(ServerPlayer player, Payloads.EditorApply message) {
        if (!canEdit(player)) {
            return Optional.of(NO_PERMISSION);
        }
        if (!holds(player)) {
            return Optional.of(NOT_HOLDER);
        }
        if (!SkillRequests.withinRateLimit(player)) {
            return Optional.of(RATE_LIMITED);
        }
        int expected = message.expectedTreeRevision();
        if (expected != Payloads.EditorApply.ANY_REVISION && expected != SkillTreeManager.revision()) {
            return Optional.of(STALE);
        }
        return Optional.empty();
    }

    private static boolean sendDocument(ServerPlayer player) {
        Optional<EditorDocument> document = TreeFolder.currentDocument(player.server);
        if (document.isEmpty()) {
            release(player);
            player.sendSystemMessage(Component.translatable(BROKEN_TREE, TreeFolder.folder().toAbsolutePath().normalize().toString()));
            return false;
        }
        return sendOpen(player, document.get(), false);
    }

    private static boolean sendOpen(ServerPlayer player, EditorDocument document, boolean unsaved) {
        Map<String, String> files = document.toText();
        byte[] packed = EditorCodec.pack(files);
        if (packed.length > EditorCodec.MAX_PACKED_BYTES) {
            release(player);
            player.sendSystemMessage(tooBig(files, packed.length));
            return false;
        }
        openedFiles = unsaved ? Map.of() : files;
        SkillService.send(player, new Payloads.EditorOpen(packed, SkillTreeManager.revision(), unsaved));
        return true;
    }

    public static Component tooBig(Map<String, String> files, int packedBytes) {
        return Component.translatable(TOO_BIG_DETAIL, EditorCodec.kilobytes(packedBytes),
                EditorCodec.kilobytes(EditorCodec.MAX_PACKED_BYTES), EditorCodec.largestFile(files));
    }

    private static Optional<JsonElement> parse(String text) {
        try {
            return Optional.of(JsonParser.parseString(text));
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    private static Payloads.EditorResult refused(UUID requestId, String reason) {
        return Payloads.EditorResult.of(requestId, false, List.of(reason), List.of());
    }

    private static List<String> lines(List<ValidationReport.Issue> issues) {
        return issues.stream().map(ValidationReport.Issue::toString).toList();
    }
}
