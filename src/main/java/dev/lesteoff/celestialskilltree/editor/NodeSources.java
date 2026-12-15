package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;

import java.util.List;
import java.util.OptionalInt;

public final class NodeSources {
    public static final String EFFECTS = "/effects";
    private static final String TRUNK = "/trunk_";
    private static final String GATE = "/gate_";

    public record Source(EntrySchema schema, String path, String pointer) {
        public String field(String name) {
            return pointer + "/" + name;
        }
    }

    private NodeSources() {
    }

    public static List<Source> of(EditorDocument document, SkillNodeDefinition node) {
        OptionalInt loose = indexById(document.file(EditorDocument.LAYOUT).map(layout -> layout.get(LayoutParser.LOOSE_NODES)).orElse(null),
                node.id());
        if (loose.isPresent()) {
            return List.of(new Source(EntrySchema.LOOSE, EditorDocument.LAYOUT, "/" + LayoutParser.LOOSE_NODES + "/" + loose.getAsInt()));
        }
        String classFile = Folder.CLASSES.path(node.sector());
        if (node.type() == NodeType.ROOT) {
            return List.of(new Source(EntrySchema.CLASS, classFile, ""), new Source(EntrySchema.HUB, classFile, "/hub"));
        }
        if (node.type() == NodeType.PORTAL) {
            return List.of();
        }
        if (node.type() == NodeType.KEYSTONE) {
            return List.of(new Source(EntrySchema.KEYSTONE, Folder.KEYSTONES.path(node.id()), ""));
        }
        if (node.id().contains(TRUNK)) {
            return List.of(new Source(EntrySchema.TRUNK, classFile, "/trunk"));
        }
        if (node.id().contains(GATE) && node.cluster().equals(node.sector())) {
            return List.of(new Source(EntrySchema.GATE, classFile, "/gate"));
        }
        String themeFile = Folder.THEMES.path(node.cluster());
        if (node.type() == NodeType.MINOR) {
            return List.of(new Source(EntrySchema.THEME, themeFile, ""), new Source(EntrySchema.MINOR, themeFile, "/minor"));
        }
        String localId = node.id().substring(node.id().lastIndexOf('/') + 1);
        OptionalInt notable = indexById(document.file(themeFile).map(theme -> theme.get("notables")).orElse(null), localId);
        return notable.isPresent() ? List.of(new Source(EntrySchema.NOTABLE, themeFile, "/notables/" + notable.getAsInt())) : List.of();
    }

    private static OptionalInt indexById(JsonElement array, String id) {
        if (array == null || !array.isJsonArray()) {
            return OptionalInt.empty();
        }
        JsonArray entries = array.getAsJsonArray();
        for (int index = 0; index < entries.size(); index++) {
            if (JsonPointer.string(entries.get(index), "id").filter(id::equals).isPresent()) {
                return OptionalInt.of(index);
            }
        }
        return OptionalInt.empty();
    }
}
