package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.Util;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class EditorPreview {
    private static final long VALIDATION_PAUSE_MILLIS = 250;

    private final SkillGraphSnapshot served;
    private SkillGraphSnapshot graph;
    private JsonObject layoutFile;
    private LayoutOverrides layout = LayoutOverrides.EMPTY;
    private ValidationReport layoutReport = new ValidationReport();
    private List<LocalIssues.Located> issues = List.of();
    private int graphVersion = -1;
    private int issuesVersion = -1;
    private long issuesAt;

    EditorPreview(SkillGraphSnapshot served) {
        this.served = served;
        this.graph = served;
    }

    SkillGraphSnapshot graph(EditorDocument document) {
        if (graphVersion == document.version()) {
            return graph;
        }
        graphVersion = document.version();
        JsonObject file = document.file(EditorDocument.LAYOUT).orElseGet(JsonObject::new);
        if (!file.equals(layoutFile)) {
            layoutFile = file.deepCopy();
            layoutReport = new ValidationReport();
            layout = EditorDocument.isDisabled(file) ? LayoutOverrides.EMPTY
                    : LayoutParser.parse(file, KnownIds.PERMISSIVE, served.treeId(), layoutReport);
            graph = LayoutApplier.apply(served, layout, layoutReport);
        }
        return graph;
    }

    List<LocalIssues.Located> issues(EditorDocument document) {
        return issues(document, false);
    }

    List<LocalIssues.Located> issues(EditorDocument document, boolean now) {
        long time = Util.getMillis();
        if (issuesVersion != document.version() && (now || time - issuesAt >= VALIDATION_PAUSE_MILLIS)) {
            issuesVersion = document.version();
            issuesAt = time;
            issues = LocalIssues.locate(LocalIssues.validate(document));
        }
        return issues;
    }

    boolean hasLocalErrors(EditorDocument document) {
        return hasLocalErrors(document, true);
    }

    boolean hasLocalErrors(EditorDocument document, boolean now) {
        graph(document);
        return issues(document, now).stream().anyMatch(LocalIssues.Located::isError) || layoutReport.hasErrors();
    }

    ValidationReport layoutReport() {
        return layoutReport;
    }

    Map<String, Vec2> pins() {
        return layout.pins();
    }

    Set<String> orphanPins() {
        return layout.pins().keySet().stream().filter(id -> !graph.contains(id)).collect(Collectors.toSet());
    }
}
