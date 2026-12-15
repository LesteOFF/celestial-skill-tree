package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.List;
import java.util.Optional;

public final class LocalIssues {
    private static final String RULES_SOURCE = "skill_rules/main";

    public record Located(String path, String pointer, ValidationReport.Issue issue) {
        public boolean isError() {
            return issue.severity() == ValidationReport.Severity.ERROR;
        }
    }

    private LocalIssues() {
    }

    public static ValidationReport validate(EditorDocument document) {
        ValidationReport report = new CatalogParser(KnownIds.PERMISSIVE).parse(document.toSources()).report();
        document.file(EditorDocument.LAYOUT).filter(layout -> !EditorDocument.isDisabled(layout))
                .ifPresent(layout -> LayoutParser.parse(layout, KnownIds.PERMISSIVE, EditorDocument.NAMESPACE + ":main", report));
        return report;
    }

    public static List<Located> locate(ValidationReport report) {
        return report.issues().stream().flatMap(issue -> locate(issue).stream()).toList();
    }

    public static Optional<Located> locate(ValidationReport.Issue issue) {
        return path(issue.source()).map(path -> new Located(path, pointer(issue.field()), issue));
    }

    public static Optional<String> path(String source) {
        if (source.equals(RULES_SOURCE)) {
            return Optional.of(EditorDocument.RULES);
        }
        if (source.equals(LayoutParser.SOURCE)) {
            return Optional.of(EditorDocument.LAYOUT);
        }
        int slash = source.indexOf('/');
        if (slash < 0 || source.indexOf(':') < 0) {
            return Optional.empty();
        }
        String directory = source.substring(0, slash);
        String id = source.substring(slash + 1);
        return Folder.CATALOG.stream().filter(folder -> folder.directory().equals(directory)).findFirst().map(folder -> folder.path(id));
    }

    public static String pointer(String field) {
        if (field.isEmpty()) {
            return "";
        }
        String trimmed = field.endsWith(".") ? field.substring(0, field.length() - 1) : field;
        return "/" + trimmed.replaceAll("\\[(\\d+)]", ".$1").replace('.', '/');
    }
}
