package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.client.editor.ReportPanel.Level;
import dev.lesteoff.celestialskilltree.client.editor.ReportPanel.Line;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.ReadableIds;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.generation.TreeRules;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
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
    private static final Pattern ISSUE = Pattern.compile("^(ERROR|WARNING|MISSING) (\\S+)(?: \\[([^\\]]*)])?: (.*)$");
    private static final Pattern NODE = Pattern.compile("skill_nodes/([a-z0-9_.-]+:[a-z0-9_./-]+)");
    private static final Set<String> NUMBERED = Set.of("notables", "effects", "loose_nodes");
    private static final Set<String> SECTIONS = Set.of("hub", "trunk", "gate", "minor");

    private ReportLines() {
    }

    static List<Line> of(EditorDocument document, EditorPreview preview, SkillGraphSnapshot graph, Optional<Payloads.EditorResult> result) {
        List<Line> lines = new ArrayList<>();
        result.ifPresent(answer -> {
            answer.errors().forEach(text -> lines.add(server(document, Level.ERROR, text)));
            answer.warnings().forEach(text -> lines.add(server(document, Level.WARNING, text)));
        });
        preview.issues(document).forEach(located -> lines.add(new Line(located.isError() ? Level.ERROR : Level.WARNING,
                place(document, located.path(), located.pointer()), Component.literal(located.issue().message()), located.path())));
        Component layout = EditorGui.text("place.layout");
        preview.layoutReport().issues().forEach(issue -> lines.add(new Line(issue.severity() == ValidationReport.Severity.ERROR ? Level.ERROR
                : Level.WARNING, layout, Component.literal(issue.message()), nodeIn(issue.message(), graph).orElse(EditorDocument.LAYOUT))));
        preview.orphanPins().forEach(id -> lines.add(new Line(Level.WARNING, layout, EditorGui.text("report.orphan_pin", id), EditorDocument.LAYOUT)));
        thinClasses(document).forEach(lines::add);
        return lines;
    }

    private static Line server(EditorDocument document, Level level, String text) {
        if (text.startsWith(KEY_PREFIX)) {
            return new Line(level, Component.empty(), Component.translatable(text), null);
        }
        Matcher node = NODE.matcher(text);
        String nodeId = node.find() ? node.group(1) : null;
        Matcher issue = ISSUE.matcher(text);
        if (!issue.matches()) {
            return new Line(level, Component.empty(), Component.literal(text), nodeId);
        }
        Optional<String> path = LocalIssues.path(issue.group(2));
        String field = issue.group(3) == null ? "" : issue.group(3);
        Component place = path.map(found -> place(document, found, LocalIssues.pointer(field))).orElse(Component.literal(issue.group(2)));
        return new Line(level, place, Component.literal(issue.group(4)), nodeId != null ? nodeId : path.orElse(null));
    }

    static Component place(EditorDocument document, String path, String pointer) {
        StringBuilder place = new StringBuilder(entryName(document, path));
        String[] keys = pointer.isEmpty() ? new String[0] : pointer.substring(1).split("/");
        for (int index = 0; index < keys.length; index++) {
            String key = keys[index];
            boolean numbered = NUMBERED.contains(key) && index + 1 < keys.length && isNumber(keys[index + 1]);
            if (isNumber(key)) {
                continue;
            }
            place.append(CRUMB).append(numbered ? EditorGui.text("crumb." + key, Integer.parseInt(keys[index + 1]) + 1).getString() : crumb(key));
        }
        return Component.literal(place.toString());
    }

    private static String crumb(String key) {
        String fallback = ReadableIds.of(key);
        if (SECTIONS.contains(key)) {
            return EditorGui.text("schema." + key).getString();
        }
        return Component.translatableWithFallback("gui.celestialskilltree.editor.field." + key, fallback).getString();
    }

    private static String entryName(EditorDocument document, String path) {
        if (path.equals(EditorDocument.LAYOUT)) {
            return EditorGui.text("place.layout").getString();
        }
        if (path.equals(EditorDocument.RULES)) {
            return EditorGui.text("schema.rules").getString();
        }
        return Folder.of(path).map(folder -> {
            String id = Folder.id(path);
            return document.entry(folder, id).flatMap(json -> JsonPointer.string(json, "name")).map(name -> EditorGui.readable(name).getString())
                    .orElseGet(() -> ReadableIds.of(id));
        }).orElse(path);
    }

    private static boolean isNumber(String key) {
        return !key.isEmpty() && key.chars().allMatch(Character::isDigit);
    }

    private static Optional<String> nodeIn(String message, SkillGraphSnapshot graph) {
        return graph.ids().stream().filter(message::contains).findFirst();
    }

    private static List<Line> thinClasses(EditorDocument document) {
        int needed = document.entry(Folder.RULES, EditorDocument.NAMESPACE + ":main").map(rules -> rules.get("min_themes_for_own_class"))
                .filter(value -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()).map(JsonElement::getAsInt)
                .orElse(TreeRules.DEFAULT.minThemesForOwnClass());
        List<String> themeClasses = document.ids(Folder.THEMES).stream().map(id -> document.entry(Folder.THEMES, id).orElseGet(JsonObject::new))
                .flatMap(theme -> JsonPointer.string(theme, "class").stream()).toList();
        List<Line> lines = new ArrayList<>();
        for (String classId : document.ids(Folder.CLASSES)) {
            long themes = themeClasses.stream().filter(classId::equals).count();
            if (themes < needed) {
                String path = Folder.CLASSES.path(classId);
                lines.add(new Line(Level.WARNING, place(document, path, ""), EditorGui.text("report.thin_class", classId, themes, needed), path));
            }
        }
        return lines;
    }
}
