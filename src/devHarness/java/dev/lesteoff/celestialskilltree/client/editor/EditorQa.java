package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.NodeSources.Source;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;

public final class EditorQa {
    private static final double CLOSE_ZOOM = 1.2;
    private static final double DRAG_X = 46;
    private static final double DRAG_Y = 34;

    private EditorQa() {
    }

    public static boolean isOpen() {
        return Minecraft.getInstance().screen instanceof EditorScreen && EditorState.document().isPresent();
    }

    private static EditorScreen screen() {
        return (EditorScreen) Minecraft.getInstance().screen;
    }

    private static SkillGraphSnapshot graph() {
        return screen().graph();
    }

    public static String notable() {
        SkillGraphSnapshot graph = graph();
        return graph.nodes().values().stream().filter(node -> node.type() == NodeType.NOTABLE && !node.traits().amplifiesNeighbours())
                .filter(node -> !node.cluster().equals(node.sector())).map(SkillNodeDefinition::id).sorted().findFirst().orElseThrow();
    }

    public static void lookAt(String nodeId) {
        SkillNodeDefinition node = graph().nodes().get(nodeId);
        EditorScreen screen = screen();
        screen.cameraPlaced = true;
        screen.camera.zoomAt(screen.camera.vcx(), screen.camera.vcy(), CLOSE_ZOOM / screen.camera.zoomValue(), 0.01, 10);
        screen.camera.centerOn(node.position().x(), node.position().y());
    }

    public static void select(String nodeId) {
        lookAt(nodeId);
        screen().select(nodeId);
    }

    public static Optional<Source> conditionalNotable() {
        EditorDocument document = EditorState.document().orElseThrow();
        for (String theme : document.ids(Folder.THEMES)) {
            JsonObject json = document.entry(Folder.THEMES, theme).orElseThrow();
            if (!json.has("notables")) {
                continue;
            }
            for (int index = 0; index < json.getAsJsonArray("notables").size(); index++) {
                if (hasCondition(json.getAsJsonArray("notables").get(index))) {
                    return Optional.of(new Source(EntrySchema.NOTABLE, Folder.THEMES.path(theme), "/notables/" + index));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean hasCondition(JsonElement notable) {
        if (!notable.getAsJsonObject().has("effects")) {
            return false;
        }
        for (JsonElement effect : notable.getAsJsonObject().getAsJsonArray("effects")) {
            if (effect.getAsJsonObject().has("condition")) {
                return true;
            }
        }
        return false;
    }

    public static void show(Source source) {
        screen().select(List.of(source));
    }

    public static void openMenuAtCenter() {
        EditorScreen screen = screen();
        screen.openContextMenu(graph(), screen.camera.vcx() - 60, screen.camera.vcy() - 40);
    }

    public static void closeMenus() {
        screen().keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
    }

    public static void openCatalog() {
        EditorScreen screen = screen();
        if (!screen.catalog.isOpen()) {
            screen.catalog.toggle();
        }
        screen.layoutPanels();
    }

    public static void breakTheFirstEffectAmount(Source source) {
        EditorDocument document = EditorState.document().orElseThrow();
        document.apply(new EditorOperation.SetField(source.path(), source.pointer() + "/effects/0/amount", new JsonPrimitive(5000)));
        screen().select(List.of(source));
        screen().report.show();
        screen().layoutPanels();
    }

    public static boolean reportHasErrors() {
        return screen().graph() != null && EditorState.document().map(document -> new EditorPreview(screen().graph())
                .hasLocalErrors(document)).orElse(false);
    }

    public static void undoAll() {
        EditorDocument document = EditorState.document().orElseThrow();
        while (document.undo()) {
            document.endTyping();
        }
        screen().select(List.of());
    }

    public static Vec2 dragAndApply(String nodeId) {
        EditorScreen screen = screen();
        SkillNodeDefinition node = graph().nodes().get(nodeId);
        double x = screen.camera.toScreenX(node.position().x());
        double y = screen.camera.toScreenY(node.position().y());
        screen.mouseClicked(x, y, 0);
        screen.mouseDragged(x + DRAG_X / 2, y + DRAG_Y / 2, 0, DRAG_X / 2, DRAG_Y / 2);
        screen.mouseDragged(x + DRAG_X, y + DRAG_Y, 0, DRAG_X / 2, DRAG_Y / 2);
        screen.mouseReleased(x + DRAG_X, y + DRAG_Y, 0);
        Vec2 pinned = new Vec2(Math.round(screen.camera.toTreeX(x + DRAG_X)), Math.round(screen.camera.toTreeY(y + DRAG_Y)));
        screen.apply();
        return pinned;
    }

    public static boolean treeShows(String nodeId, Vec2 position) {
        return ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).map(node -> node.position().distanceTo(position) < 1)
                .orElse(false);
    }

    public static boolean clean() {
        return EditorState.document().map(document -> !document.isDirty()).orElse(false);
    }
}
