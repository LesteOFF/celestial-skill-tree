package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;

import java.util.List;
import java.util.Optional;

public final class LocalIssues {
    private static final String NODE_PREFIX = "skill_nodes/";
    private static final String TREE_PREFIX = "skill_trees/";
    private static final String REQUIREMENTS = "requirements";

    public record Located(String path, String pointer, ValidationReport.Issue issue) {
        public boolean isError() {
            return issue.severity() == ValidationReport.Severity.ERROR;
        }
    }

    private LocalIssues() {
    }

    public static ValidationReport validate(EditorDocument document) {
        ValidationReport report = new ValidationReport();
        Optional<HandTree> tree = HandTreeJson.parse(document.files(), report);
        if (tree.isPresent()) {
            HandTreeAssembler.assemble(tree.get(), KnownIds.PERMISSIVE, report);
        } else if (!report.hasErrors()) {
            report.error(HandTreeJson.TREE_FILE, "", "missing " + HandTreeJson.TREE_FILE);
        }
        return report;
    }

    public static List<Located> locate(ValidationReport report) {
        return locate(null, report);
    }

    public static List<Located> locate(EditorDocument document, ValidationReport report) {
        return report.issues().stream().map(issue -> locate(document, issue)).toList();
    }

    public static Located locate(EditorDocument document, ValidationReport.Issue issue) {
        String source = issue.source();
        if (source.equals(HandTreeJson.TREE_FILE) || source.startsWith(HandTreeJson.CLASSES_DIR)) {
            return new Located(source, pointer(issue.field()), issue);
        }
        if (source.startsWith(NODE_PREFIX)) {
            String nodeId = source.substring(NODE_PREFIX.length());
            if (document != null) {
                Optional<HandTreeOperations.Location> location = document.locateNode(nodeId);
                if (location.isPresent()) {
                    return new Located(location.get().path(), "/nodes/" + location.get().index() + pointer(issue.field()), issue);
                }
            }
            return new Located(HandTreeJson.TREE_FILE, "", issue);
        }
        if (source.startsWith(TREE_PREFIX)) {
            return new Located(HandTreeJson.TREE_FILE, "", issue);
        }
        return new Located(HandTreeJson.TREE_FILE, "", issue);
    }

    public static String pointer(String field) {
        if (field.isEmpty()) {
            return "";
        }
        String trimmed = field.endsWith(".") ? field.substring(0, field.length() - 1) : field;
        String inFile = trimmed.startsWith(REQUIREMENTS) ? "requires" + trimmed.substring(REQUIREMENTS.length()) : trimmed;
        return "/" + inFile.replaceAll("\\[(\\d+)]", ".$1").replace('.', '/');
    }
}
