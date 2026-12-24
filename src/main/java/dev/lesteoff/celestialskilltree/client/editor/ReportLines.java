package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.client.editor.ReportPanel.Level;
import dev.lesteoff.celestialskilltree.client.editor.ReportPanel.Line;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.IssueTexts;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.editor.ReadableIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ReportLines {
    private static final String KEY_PREFIX = "editor.celestialskilltree.";
    private static final String CRUMB = " › ";
    private static final double NEARLY_FULL = 0.8;
    private static final Pattern ISSUE = Pattern.compile("^(ERROR|WARNING|MISSING) (\\S+)(?: \\[([^\\]]*)])?: (.*)$");
    private static final Pattern NODE = Pattern.compile("skill_nodes/([a-z0-9_.-]+:[a-z0-9_./-]+)");
    private static final Pattern LINK_ENTRY = Pattern.compile("^/links/\\d+");
    private static final String CONNECTION = "skill_connections/";
    private static final String LINK_ID = "--";
    private static final Set<String> NUMBERED = Set.of("effects");

    private ReportLines() {
    }

    static List<Line> of(EditorDocument document, EditorPreview preview, SkillGraphSnapshot graph, Optional<Payloads.EditorResult> result) {
        List<Line> lines = new ArrayList<>();
        result.ifPresent(answer -> {
            answer.errors().forEach(text -> lines.add(server(document, graph, Level.ERROR, text)));
            answer.warnings().forEach(text -> lines.add(server(document, graph, Level.WARNING, text)));
        });
        for (LocalIssues.Located located : preview.issues(document)) {
            Level level = located.isError() ? Level.ERROR : Level.WARNING;
            String target = targetOf(document, graph, located);
            lines.add(new Line(level, place(document, located.path(), located.pointer()), messageText(located.issue().message()), target,
                    ReportFixes.of(document, located, target), linkOf(document, graph, located.issue().source(), located.path(), located.pointer())));
        }
        if (EditorState.servedShare() >= NEARLY_FULL) {
            lines.add(new Line(Level.WARNING, Component.empty(),
                    EditorGui.text("report.nearly_full", Math.round(EditorState.servedShare() * 100)), null));
        }
        return lines;
    }

    static Component messageText(String raw) {
        return IssueTexts.of(raw).map(text -> EditorGui.text("issue." + text.key(), text.arguments().toArray()))
                .orElseGet(() -> Component.literal(raw));
    }

    private static Line server(EditorDocument document, SkillGraphSnapshot graph, Level level, String text) {
        if (text.startsWith(KEY_PREFIX)) {
            return new Line(level, Component.empty(), Component.translatable(text), null);
        }
        Matcher node = NODE.matcher(text);
        String nodeId = node.find() ? node.group(1) : null;
        Matcher issue = ISSUE.matcher(text);
        if (!issue.matches()) {
            return new Line(level, Component.empty(), Component.literal(text), nodeId);
        }
        String source = issue.group(2);
        String field = issue.group(3) == null ? "" : issue.group(3);
        String message = issue.group(4);
        String path = HandTreeJson.TREE_FILE;
        String pointer = LocalIssues.pointer(field);
        if (source.startsWith(HandTreeJson.CLASSES_DIR)) {
            path = source;
        } else if (nodeId != null) {
            Optional<HandTreeOperations.Location> location = document.locateNode(nodeId);
            if (location.isPresent()) {
                path = location.get().path();
                pointer = "/nodes/" + location.get().index() + pointer;
            }
        }
        String target = nodeId != null ? nodeId : nodeIn(message, graph).orElse(null);
        return new Line(level, place(document, path, pointer), messageText(message), target, Optional.empty(),
                linkOf(document, graph, source, path, pointer));
    }

    private static Optional<EdgePair> linkOf(EditorDocument document, SkillGraphSnapshot graph, String source, String path, String pointer) {
        if (graph == null) {
            return Optional.empty();
        }
        Matcher entry = LINK_ENTRY.matcher(pointer);
        String wanted = source.startsWith(CONNECTION) ? source.substring(CONNECTION.length())
                : entry.find() ? document.file(path).map(file -> linkId(file, entry.group())).orElse("") : "";
        return graph.connections().stream()
                .filter(link -> wanted.equals(link.id()) || wanted.equals(link.a() + LINK_ID + link.b()) || wanted.equals(link.b() + LINK_ID + link.a()))
                .map(link -> new EdgePair(link.a(), link.b())).findFirst();
    }

    private static String linkId(JsonObject file, String linkPointer) {
        return JsonPointer.string(file, linkPointer + "/a").orElse("") + LINK_ID + JsonPointer.string(file, linkPointer + "/b").orElse("");
    }

    static Component place(EditorDocument document, String path, String pointer) {
        String[] keys = pointer.isEmpty() ? new String[0] : pointer.substring(1).split("/");
        int start = 0;
        String base = entryName(document, path);
        if (keys.length >= 2 && "nodes".equals(keys[0]) && isNumber(keys[1])) {
            String nodePointer = "/nodes/" + keys[1];
            base = nodeName(document, path, nodePointer).orElse(base);
            start = 2;
        }
        StringBuilder place = new StringBuilder(base);
        for (int index = start; index < keys.length; index++) {
            String key = keys[index];
            boolean numbered = NUMBERED.contains(key) && index + 1 < keys.length && isNumber(keys[index + 1]);
            if (isNumber(key)) {
                continue;
            }
            place.append(CRUMB).append(numbered ? EditorGui.text("crumb." + key, Integer.parseInt(keys[index + 1]) + 1).getString() : crumb(key));
        }
        return Component.literal(place.toString());
    }

    private static Optional<String> nodeName(EditorDocument document, String path, String nodePointer) {
        Optional<JsonObject> file = document.file(path);
        if (file.isEmpty()) {
            return Optional.empty();
        }
        return JsonPointer.string(file.get(), nodePointer + "/name")
                .map(name -> EditorGui.readable(name).getString())
                .or(() -> JsonPointer.string(file.get(), nodePointer + "/id").map(ReadableIds::of));
    }

    private static String crumb(String key) {
        return Component.translatableWithFallback("gui.celestialskilltree.editor.field." + key, ReadableIds.of(key)).getString();
    }

    private static String entryName(EditorDocument document, String path) {
        if (path.equals(HandTreeJson.TREE_FILE)) {
            return EditorGui.text("place.tree").getString();
        }
        if (path.equals(HandTreeJson.NO_CLASS_FILE)) {
            return EditorGui.text("no_class").getString();
        }
        if (path.startsWith(HandTreeJson.CLASSES_DIR)) {
            Optional<HandTree> tree = HandTreeOperations.tree(document);
            if (tree.isPresent()) {
                for (HandTree.HandClass handClass : tree.get().classes()) {
                    if (HandTreeJson.classFile(handClass.id()).equals(path)) {
                        return EditorGui.readable(handClass.name()).getString();
                    }
                }
            }
            String trimmed = path.substring(HandTreeJson.CLASSES_DIR.length());
            if (trimmed.endsWith(EditorDocument.JSON)) {
                trimmed = trimmed.substring(0, trimmed.length() - EditorDocument.JSON.length());
            }
            return ReadableIds.of(trimmed);
        }
        return path;
    }

    private static String targetOf(EditorDocument document, SkillGraphSnapshot graph, LocalIssues.Located located) {
        String source = located.issue().source();
        if (source.startsWith("skill_nodes/")) {
            return source.substring("skill_nodes/".length());
        }
        if (located.path().startsWith(HandTreeJson.CLASSES_DIR) && located.pointer().startsWith("/nodes/")) {
            String[] parts = located.pointer().substring(1).split("/");
            if (parts.length >= 2 && isNumber(parts[1])) {
                Optional<String> id = document.file(located.path())
                        .flatMap(file -> JsonPointer.string(file, "/nodes/" + parts[1] + "/id"));
                if (id.isPresent()) {
                    return id.get();
                }
            }
        }
        return nodeIn(located.issue().message(), graph).orElse(null);
    }

    private static boolean isNumber(String key) {
        return !key.isEmpty() && key.chars().allMatch(Character::isDigit);
    }

    private static Optional<String> nodeIn(String message, SkillGraphSnapshot graph) {
        return graph == null ? Optional.empty() : graph.ids().stream().filter(message::contains).findFirst();
    }
}
