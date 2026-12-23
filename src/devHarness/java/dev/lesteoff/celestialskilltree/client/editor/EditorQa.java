package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class EditorQa {
    private static final double CLOSE_ZOOM = 1.2;
    private static final double DRAG_X = 46;
    private static final double DRAG_Y = 34;

    private EditorQa() {
    }

    public static boolean isStartChoiceOpen() {
        return Minecraft.getInstance().screen instanceof StartChoiceScreen screen
                && screen.mode() == StartChoiceScreen.Mode.CHOOSE_START;
    }

    public static void chooseFromCurrent() {
        if (Minecraft.getInstance().screen instanceof StartChoiceScreen screen) {
            screen.chooseFromCurrent();
        }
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

    public static SkillGraphSnapshot currentGraph() {
        return graph();
    }

    public static String notable() {
        SkillGraphSnapshot graph = graph();
        return graph.nodes().values().stream().filter(node -> node.type() == NodeType.NOTABLE && !node.traits().amplifiesNeighbours())
                .map(SkillNodeDefinition::id).sorted().findFirst().orElseThrow();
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

    public static boolean nodePanelShowsKindAndClass() {
        PropertyPanel properties = screen().properties();
        return properties.isOpen() && properties.showsField("kind") && properties.showsField("class");
    }

    public static Optional<String> conditionalNode() {
        EditorDocument document = EditorState.document().orElseThrow();
        return HandTreeOperations.tree(document).stream()
                .flatMap(tree -> tree.nodes().stream())
                .filter(EditorQa::hasCondition)
                .map(HandTree.HandNode::id)
                .findFirst();
    }

    private static boolean hasCondition(HandTree.HandNode node) {
        for (JsonElement effect : node.effects()) {
            if (effect.isJsonObject() && effect.getAsJsonObject().has("condition")) {
                return true;
            }
        }
        return false;
    }

    public static void openMenuAtCenter() {
        EditorScreen screen = screen();
        screen.openContextMenu(graph(), screen.camera.vcx() - 60, screen.camera.vcy() - 40);
    }

    public static void openFirstClassMenu() {
        EditorScreen screen = screen();
        if (!screen.classList.isVisible()) {
            screen.keyPressed(GLFW.GLFW_KEY_C, 0, 0);
        }
        screen.mouseClicked(screen.classList.rowCenterX(), screen.classList.firstRowCenterY(), GLFW.GLFW_MOUSE_BUTTON_RIGHT);
    }

    public static void closeMenus() {
        screen().keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
    }

    public static boolean openIconPicker(String nodeId) {
        select(nodeId);
        SkillNodeDefinition node = graph().node(nodeId).orElseThrow();
        EditorScreen screen = screen();
        screen.pickIcon(node.icon(), Optional.of(node.sector()), true, screen.propertiesLeft() - 230, 40, picked -> { });
        return screen.hasPicker();
    }

    public static boolean openRuleMenu() {
        return pressPanelButton("add_rule");
    }

    public static boolean openAddEffectMenu() {
        return pressPanelButton("add_effect");
    }

    private static boolean pressPanelButton(String key) {
        EditorScreen screen = screen();
        for (int step = 0; step < 60; step++) {
            screen.mouseScrolled(screen.width - 20, screen.height / 2.0, -1);
        }
        String label = EditorGui.text(key).getString();
        Optional<IconButton> button = screen.children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(label)).findFirst();
        button.ifPresent(IconButton::onPress);
        return button.isPresent() && screen.hasPicker();
    }

    public static void typeInPicker(String text) {
        text.chars().forEach(character -> screen().charTyped((char) character, 0));
    }

    public static void breakTheFirstEffectAmount(String nodeId) {
        EditorDocument document = EditorState.document().orElseThrow();
        HandTreeOperations.Location location = HandTreeOperations.locateNode(document.files(), nodeId).orElseThrow();
        document.apply(new EditorOperation.SetField(location.path(), "/nodes/" + location.index() + "/effects/0/amount", new JsonPrimitive(5000)));
        screen().select(nodeId);
        screen().report.show();
        screen().layoutPanels();
    }

    public static boolean hoverPlayerPreview(String nodeId) {
        select(nodeId);
        EditorScreen screen = screen();
        for (int step = 0; step < 60; step++) {
            screen.mouseScrolled(screen.width - 20, screen.height / 2.0, -1);
        }
        String label = EditorGui.text("player_preview").getString();
        Optional<IconButton> button = screen.children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(label)).findFirst();
        button.ifPresent(found -> {
            Minecraft minecraft = Minecraft.getInstance();
            double scale = minecraft.getWindow().getGuiScale();
            GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), (found.getX() + 20) * scale, (found.getY() + 6) * scale);
        });
        return button.isPresent();
    }

    public static void parkCursor() {
        Minecraft minecraft = Minecraft.getInstance();
        EditorScreen screen = screen();
        double scale = minecraft.getWindow().getGuiScale();
        GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), (screen.freeLeft() + screen.propertiesLeft()) / 2.0 * scale, screen.height / 2.0 * scale);
    }

    public static boolean showTour() {
        screen().startTour();
        return screen().hasTour();
    }

    public static void nextTourStop() {
        screen().nextTourStop();
    }

    public static void endTour() {
        screen().endTour();
    }

    public static boolean fixFromReport() {
        EditorScreen screen = screen();
        screen.refreshReport();
        Optional<ReportFixes.Fix> fix = screen.report.lines().stream().flatMap(line -> line.fix().stream()).findFirst();
        fix.ifPresent(found -> screen.apply(found.operation(), true));
        return fix.isPresent();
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
        if (screen().report.isOpen()) {
            screen().report.toggle();
            screen().layoutPanels();
        }
        screen().select("");
    }

    public static Vec2 dragInPreview(String nodeId) {
        lookAt(nodeId);
        EditorScreen screen = screen();
        SkillNodeDefinition node = graph().nodes().get(nodeId);
        double x = screen.camera.toScreenX(node.position().x());
        double y = screen.camera.toScreenY(node.position().y());
        screen.mouseClicked(x, y, 0);
        screen.mouseDragged(x + DRAG_X / 2, y + DRAG_Y / 2, 0, DRAG_X / 2, DRAG_Y / 2);
        screen.mouseDragged(x + DRAG_X, y + DRAG_Y, 0, DRAG_X / 2, DRAG_Y / 2);
        screen.mouseReleased(x + DRAG_X, y + DRAG_Y, 0);
        return new Vec2(Math.round(screen.camera.toTreeX(x + DRAG_X)), Math.round(screen.camera.toTreeY(y + DRAG_Y)));
    }

    public static boolean previewShows(String nodeId, Vec2 position) {
        return graph().node(nodeId).map(node -> node.position().distanceTo(position) < 1).orElse(false);
    }

    public static void apply() {
        screen().apply();
    }

    public static boolean treeShows(String nodeId, Vec2 position) {
        return ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).map(node -> node.position().distanceTo(position) < 1)
                .orElse(false);
    }

    public static boolean clean() {
        return EditorState.document().map(document -> !document.isDirty()).orElse(false);
    }

    public static boolean boxSelectsThree() {
        EditorScreen screen = screen();
        screen.select("");
        SkillGraphSnapshot graph = graph();
        SkillNodeDefinition anchor = graph.nodes().get(notable());
        List<SkillNodeDefinition> cluster = graph.nodes().values().stream()
                .sorted(Comparator.comparingDouble(node -> node.position().distanceTo(anchor.position())))
                .limit(3)
                .toList();
        double minTX = cluster.stream().mapToDouble(node -> node.position().x()).min().orElse(0);
        double maxTX = cluster.stream().mapToDouble(node -> node.position().x()).max().orElse(0);
        double minTY = cluster.stream().mapToDouble(node -> node.position().y()).min().orElse(0);
        double maxTY = cluster.stream().mapToDouble(node -> node.position().y()).max().orElse(0);
        double freeLeft = screen.freeLeft();
        double freeRight = screen.propertiesLeft();
        double freeTop = screen.freeTop;
        double freeBottom = screen.freeBottom;
        double freeW = Math.max(120, freeRight - freeLeft);
        double freeH = Math.max(120, freeBottom - freeTop);
        double span = Math.max(40, Math.max(maxTX - minTX, maxTY - minTY));
        double targetZoom = Math.max(0.1, Math.min(CLOSE_ZOOM, Math.min(freeW, freeH) * 0.45 / span));
        screen.cameraPlaced = true;
        screen.camera.zoomAt(screen.camera.vcx(), screen.camera.vcy(), targetZoom / screen.camera.zoomValue(), 0.01, 10);
        double freeCX = (freeLeft + freeRight) / 2.0;
        double freeCY = (freeTop + freeBottom) / 2.0;
        double centerX = (minTX + maxTX) / 2.0 + (screen.camera.vcx() - freeCX) / targetZoom;
        double centerY = (minTY + maxTY) / 2.0 + (screen.camera.vcy() - freeCY) / targetZoom;
        screen.camera.centerOn(centerX, centerY);
        double minSX = cluster.stream().mapToDouble(node -> screen.camera.toScreenX(node.position().x())).min().orElse(freeCX);
        double maxSX = cluster.stream().mapToDouble(node -> screen.camera.toScreenX(node.position().x())).max().orElse(freeCX);
        double minSY = cluster.stream().mapToDouble(node -> screen.camera.toScreenY(node.position().y())).min().orElse(freeCY);
        double maxSY = cluster.stream().mapToDouble(node -> screen.camera.toScreenY(node.position().y())).max().orElse(freeCY);
        double pad = 24;
        double x0 = Math.max(freeLeft + 4, minSX - pad);
        double y0 = Math.max(freeTop + 4, minSY - pad);
        double x1 = Math.min(freeRight - 4, maxSX + pad);
        double y1 = Math.min(freeBottom - 4, maxSY + pad);
        for (int step = 0; step < 6 && hitsAnyNode(graph, screen, x0, y0); step++) {
            x0 = Math.max(freeLeft + 4, x0 - 10);
            y0 = Math.max(freeTop + 4, y0 - 10);
        }
        screen.mouseClicked(x0, y0, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen.mouseDragged((x0 + x1) / 2.0, (y0 + y1) / 2.0, GLFW.GLFW_MOUSE_BUTTON_LEFT, (x1 - x0) / 2.0, (y1 - y0) / 2.0);
        screen.mouseDragged(x1, y1, GLFW.GLFW_MOUSE_BUTTON_LEFT, (x1 - x0) / 2.0, (y1 - y0) / 2.0);
        screen.mouseReleased(x1, y1, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        return screen.selection.size() >= 3;
    }

    private static boolean hitsAnyNode(SkillGraphSnapshot graph, EditorScreen screen, double sx, double sy) {
        return graph.nodes().values().stream().anyMatch(node ->
                Math.hypot(sx - screen.camera.toScreenX(node.position().x()), sy - screen.camera.toScreenY(node.position().y()))
                        <= GraphRenderer.screenRadius(node, screen.camera) + 4);
    }

    public static boolean arrowsMoveSelection() {
        EditorScreen screen = screen();
        String id = screen.selection.primary().orElseThrow();
        Vec2 before = graph().nodes().get(id).position();
        screen.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
        Vec2 after = graph().nodes().get(id).position();
        return Math.abs(after.x() - (before.x() + 1.0)) < 1e-6 && Math.abs(after.y() - before.y()) < 1e-6;
    }

    public static void copyId(String nodeId) {
        screen().copyNodeId(nodeId);
    }

    public static boolean isOnTheClipboard(String nodeId) {
        return nodeId.equals(Minecraft.getInstance().keyboardHandler.getClipboard());
    }

    public static void openShortcuts() {
        screen().openShortcuts();
    }

    public static boolean isShortcutsOpen() {
        return Minecraft.getInstance().screen instanceof ShortcutsScreen;
    }

    public static void closeShortcuts() {
        if (Minecraft.getInstance().screen instanceof ShortcutsScreen shortcuts) {
            shortcuts.onClose();
        }
    }

    public static boolean createWithEffectOpensItsForm() {
        if (!createWithEffect("damage_modifier")) {
            return false;
        }
        PropertyPanel properties = screen().properties();
        return properties.isOpen() && properties.showsField("direction") && properties.showsField("scope");
    }

    public static void cancelStartChoice() {
        Minecraft.getInstance().screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
    }

    public static void renameThenClickTheDescription(String nodeId) {
        select(nodeId);
        startInlineNameEdit();
        typeInPicker("Renamed");
        screen().properties().commitInlineNameEdit();
        screen().focusWidget(descriptionBox().orElseThrow());
    }

    public static boolean typingReachesTheDescription(String nodeId) {
        typeInPicker("abc");
        String written = graph().node(nodeId).orElseThrow().descriptionKey();
        return written.contains("abc") && descriptionBox().filter(box -> box.isFocused() && box.getValue().equals(written)).isPresent();
    }

    private static Optional<EditBox> descriptionBox() {
        return screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .filter(box -> box.getMessage().getString().equals("text")).findFirst();
    }

    public static boolean removeTheOnlyEffectWithAClick() {
        if (!createWithEffect("damage_modifier")) {
            return false;
        }
        String label = EditorGui.text("remove").getString();
        Optional<IconButton> remove = screen().children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(button -> button.getMessage().getString().equals(label)).findFirst();
        remove.ifPresent(button -> {
            screen().focusWidget(button);
            button.onPress();
        });
        return remove.isPresent();
    }

    public static boolean enterIsHarmless() {
        int version = EditorState.document().orElseThrow().version();
        screen().keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        return EditorState.document().orElseThrow().version() == version;
    }

    public static int sendToASilentServer() {
        EditorState.beginApply();
        return EditorState.document().orElseThrow().files().hashCode();
    }

    public static boolean staysLockedAt(int contents, String nodeId) {
        EditorScreen screen = screen();
        screen.select(nodeId);
        screen.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
        screen.keyPressed(GLFW.GLFW_KEY_DELETE, 0, 0);
        return isWaitingForTheServer() && EditorState.document().orElseThrow().files().hashCode() == contents;
    }

    public static boolean refusalKeepsTheEdits(int contents) {
        EditorState.onResult(new Payloads.EditorResult(EditorState.pendingApply().orElseThrow(), false, List.of(), List.of()));
        return !isWaitingForTheServer() && !clean() && EditorState.document().orElseThrow().files().hashCode() == contents;
    }

    public static boolean isWaitingForTheServer() {
        return EditorState.pendingApply().isPresent();
    }

    public static boolean isEditing() {
        return EditorState.editing();
    }

    public static void rename(String nodeId, String name) {
        screen().apply(new EditorOperation.SetNodeField(nodeId, "name", new JsonPrimitive(name)), true);
    }

    public static boolean isNamed(String nodeId, String name) {
        return isOpen() && graph().node(nodeId).orElseThrow().nameKey().equals(name);
    }

    public static void writeAWrongSize(String nodeId) {
        select(nodeId);
        screen().apply(new EditorOperation.SetNodeField(nodeId, "size", new JsonPrimitive("1,5")), true);
    }

    public static boolean openAttributePicker() {
        if (!createWithEffect("attribute")) {
            return false;
        }
        EditorScreen screen = screen();
        String armor = Labels.of(EffectSchema.Kind.ATTRIBUTE, "minecraft:generic.armor", EditorState.document().orElseThrow());
        Optional<IconButton> field = screen.children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(armor)).findFirst();
        field.ifPresent(IconButton::onPress);
        return field.isPresent() && screen.hasPicker();
    }

    private static boolean createWithEffect(String effectType) {
        EditorScreen screen = screen();
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return false;
        }
        double centerX = (screen.freeLeft() + screen.propertiesLeft()) / 2.0;
        double centerY = (screen.freeTop + screen.freeBottom) / 2.0;
        Vec2 at = new Vec2(screen.camera.toTreeX(centerX), screen.camera.toTreeY(centerY));
        HandTree tree = HandTreeOperations.tree(EditorState.document().orElseThrow()).orElse(HandTree.EMPTY);
        Optional<String> classId = EditorScreen.nearestClass(graph, tree, at);
        screen.createNodeWithEffect(tree, classId, at, effectType);
        return true;
    }

    public static void startInlineNameEdit() {
        screen().properties().startInlineNameEdit();
    }

    public static boolean isEditingName() {
        return screen().properties().isEditingName();
    }

    public static void applyShapesAndSizesPreview(String anchorId) {
        lookAt(anchorId);
        SkillGraphSnapshot graph = graph();
        SkillNodeDefinition anchor = graph.nodes().get(anchorId);
        List<SkillNodeDefinition> targets = graph.nodes().values().stream()
                .sorted(Comparator.comparingDouble(node -> node.position().distanceTo(anchor.position())))
                .limit(3)
                .toList();
        List<String> shapes = List.of("keystone", "notable", "major");
        List<Integer> colors = List.of(0x5CE1E6, 0xFF6E6E, 0x6BE59C);
        List<Double> sizes = List.of(1.75, 0.75);
        List<EditorOperation> ops = new java.util.ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            String id = targets.get(i).id();
            ops.add(new EditorOperation.SetNodeField(id, "shape", new JsonPrimitive(shapes.get(i))));
            ops.add(new EditorOperation.SetNodeField(id, "color", new JsonPrimitive(colors.get(i))));
            if (i < sizes.size()) {
                ops.add(new EditorOperation.SetNodeField(id, "size", new JsonPrimitive(sizes.get(i))));
            }
        }
        screen().apply(new EditorOperation.Batch(ops), true);
        screen().select(anchorId);
        double avgX = targets.stream().mapToDouble(n -> n.position().x()).average().orElse(anchor.position().x());
        double avgY = targets.stream().mapToDouble(n -> n.position().y()).average().orElse(anchor.position().y());
        EditorScreen screen = screen();
        screen.camera.zoomAt(screen.camera.vcx(), screen.camera.vcy(), 0.75 / screen.camera.zoomValue(), 0.01, 10);
        screen.camera.centerOn(avgX, avgY);
    }

    public static void applyCurvePreview(String anchorId) {
        lookAt(anchorId);
        SkillGraphSnapshot graph = graph();
        SkillConnection connection = graph.connections().stream()
                .filter(conn -> !conn.isPortal() && (conn.a().equals(anchorId) || conn.b().equals(anchorId)))
                .findFirst()
                .orElseThrow();
        Vec2 a = graph.nodes().get(connection.a()).position();
        Vec2 b = graph.nodes().get(connection.b()).position();
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double len = Math.max(1.0, Math.hypot(dx, dy));
        double nx = -dy / len;
        double ny = dx / len;
        Vec2 c1 = new Vec2(a.x() + dx * 0.33 + nx * 45.0, a.y() + dy * 0.33 + ny * 45.0);
        Vec2 c2 = new Vec2(a.x() + dx * 0.67 - nx * 45.0, a.y() + dy * 0.67 - ny * 45.0);
        JsonArray curve = new JsonArray();
        curve.add(HandTreeJson.serializeVec2(c1));
        curve.add(HandTreeJson.serializeVec2(c2));
        screen().apply(new EditorOperation.SetLinkField(connection.a(), connection.b(), "curve", curve), true);
        SkillGraphSnapshot updated = graph();
        SkillConnection updatedConn = updated.connections().stream()
                .filter(conn -> conn.a().equals(connection.a()) && conn.b().equals(connection.b()))
                .findFirst()
                .orElse(connection);
        screen().startCurveEdit(updated, updatedConn);
    }

    public static boolean curveSurvivesClickingAway() {
        EditorScreen screen = screen();
        Vec2 handle = firstCurveHandle();
        double x = screen.camera.toScreenX(handle.x());
        double y = screen.camera.toScreenY(handle.y());
        screen.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen.mouseDragged(x + 30, y + 30, GLFW.GLFW_MOUSE_BUTTON_LEFT, 30, 30);
        screen.mouseReleased(x + 30, y + 30, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        Vec2 dragged = firstCurveHandle();
        screen.mouseClicked(x + 90, y + 90, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen.mouseReleased(x + 90, y + 90, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        return dragged.distanceTo(handle) > 1 && firstCurveHandle().equals(dragged);
    }

    private static Vec2 firstCurveHandle() {
        return HandTreeOperations.tree(EditorState.document().orElseThrow()).orElseThrow().links().stream()
                .filter(link -> link.curve().size() == 2).findFirst().orElseThrow().curve().get(0);
    }

    public static void applyHiddenLinkPreview(String anchorId) {
        lookAt(anchorId);
        SkillGraphSnapshot graph = graph();
        SkillConnection connection = graph.connections().stream()
                .filter(conn -> !conn.isPortal() && (conn.a().equals(anchorId) || conn.b().equals(anchorId)))
                .findFirst()
                .orElseThrow();
        screen().apply(new EditorOperation.SetLinkField(connection.a(), connection.b(), "hidden", new JsonPrimitive(true)), true);
        screen().select("");
    }

    public static boolean openImagePicker(String anchorId) {
        lookAt(anchorId);
        EditorScreen screen = screen();
        HandTree tree = HandTreeOperations.tree(EditorState.document().orElseThrow()).orElseThrow();
        screen.pickAndAddImage(tree, graph().nodes().get(anchorId).position(), screen.width / 2, screen.height / 3);
        return screen.picker() instanceof IconPickerPopup;
    }

    public static boolean pickTheFirstImage() {
        screen().keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
        screen().keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        return !screen().hasPicker() && HandTreeOperations.tree(EditorState.document().orElseThrow()).orElseThrow().images().size() == 1;
    }

    public static void requireAnotherSkill(String nodeId) {
        JsonArray required = new JsonArray();
        required.add(anotherSkill(nodeId));
        JsonObject rules = new JsonObject();
        rules.add("all_of", required);
        screen().apply(new EditorOperation.SetNodeField(nodeId, "requires", rules), true);
        select(nodeId);
    }

    public static void scrollThePanelToTheEnd() {
        EditorScreen screen = screen();
        for (int step = 0; step < 30; step++) {
            screen.mouseScrolled(screen.width - 40, screen.height / 2.0, -1);
        }
    }

    public static void renameTheRequiredSkill(String nodeId) {
        screen().apply(new EditorOperation.SetNodeField(anotherSkill(nodeId), "name", new JsonPrimitive("Renamed Skill")), false);
    }

    private static String anotherSkill(String nodeId) {
        return graph().ids().stream().filter(id -> !id.equals(nodeId)).sorted().findFirst().orElseThrow();
    }

    public static void applyImagesPreview(String anchorId) {
        lookAt(anchorId);
        SkillNodeDefinition anchor = graph().nodes().get(anchorId);
        Vec2 base = anchor.position();
        HandTree.HandImage image = new HandTree.HandImage(
                "qa_image",
                "celestialskilltree:textures/skill_icons/hub_arcanist.png",
                "",
                new Vec2(base.x() - 48.0, base.y() - 36.0),
                48.0,
                48.0,
                30.0,
                "center"
        );
        HandTree.HandImage label = new HandTree.HandImage(
                "qa_text",
                "",
                "Celestial Path",
                new Vec2(base.x() + 6.0, base.y() + 44.0),
                110.0,
                18.0,
                0.0,
                "center"
        );
        screen().apply(new EditorOperation.Batch(List.of(
                new EditorOperation.AddImage(image),
                new EditorOperation.AddImage(label)
        )), true);
        screen().selectImage("qa_image");
        screen().imageHandles().setMode(ImageHandles.Mode.ROTATE);
    }

    public static boolean imagesPreviewPresent() {
        SkillGraphSnapshot graph = graph();
        return graph != null
                && graph.images().stream().anyMatch(img -> img.id().equals("qa_image") && img.rotation() == 30.0)
                && graph.images().stream().anyMatch(img -> img.id().equals("qa_text") && "Celestial Path".equals(img.text()));
    }
}
