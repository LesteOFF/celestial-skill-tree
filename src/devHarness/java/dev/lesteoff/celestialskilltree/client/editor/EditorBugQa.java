package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.IntStream;

public final class EditorBugQa {
    private static final int LEFT = GLFW.GLFW_MOUSE_BUTTON_LEFT;
    private static final String LAST_OPTION = "option_40";

    private EditorBugQa() {
    }

    private static EditorScreen screen() {
        return (EditorScreen) Minecraft.getInstance().screen;
    }

    private static EditorDocument document() {
        return EditorState.document().orElseThrow();
    }

    private static HandTree tree() {
        return document().tree().orElseThrow();
    }

    private static Vec2 onScreen(String nodeId) {
        SkillNodeDefinition node = screen().graph().nodes().get(nodeId);
        return new Vec2(screen().camera.toScreenX(node.position().x()), screen().camera.toScreenY(node.position().y()));
    }

    private static void click(Vec2 at) {
        screen().mouseClicked(at.x(), at.y(), LEFT);
        screen().mouseReleased(at.x(), at.y(), LEFT);
    }

    private static void press(int key) {
        screen().keyPressed(key, 0, 0);
    }

    private static String neighbourOf(String nodeId) {
        return screen().linkedNodes(nodeId).stream().filter(node -> !node.isRoot()).findFirst().orElseThrow().id();
    }

    public static boolean escapeCancelsADrag(String nodeId) {
        EditorQa.lookAt(nodeId);
        int version = document().version();
        Vec2 at = onScreen(nodeId);
        screen().mouseClicked(at.x(), at.y(), LEFT);
        screen().mouseDragged(at.x() + 40, at.y() + 30, LEFT, 40, 30);
        press(GLFW.GLFW_KEY_ESCAPE);
        boolean stillOpen = EditorQa.isOpen();
        screen().mouseReleased(at.x() + 40, at.y() + 30, LEFT);
        return stillOpen && document().version() == version && onScreen(nodeId).equals(at);
    }

    public static boolean doubleClickOpensTheHiddenPanel(String nodeId) {
        EditorQa.lookAt(nodeId);
        screen().properties().setHidden(true);
        screen().layoutPanels();
        click(onScreen(nodeId));
        click(onScreen(nodeId));
        return EditorQa.isEditingName() && screen().properties().isOpen();
    }

    public static boolean arrowKeepsTheGroupForm(String nodeId) {
        EditorQa.select(nodeId);
        screen().selection.addAll(List.of(neighbourOf(nodeId)));
        Set<String> group = Set.copyOf(screen().selection.ids());
        screen().properties().showGroupEffect(group, EffectSchema.defaultEffect("trigger"), effect -> { }, () -> { });
        press(GLFW.GLFW_KEY_RIGHT);
        return group.size() == 2 && document().canUndo() && screen().properties().editsGroup(group);
    }

    public static boolean everyMenuItemFits(String nodeId) {
        EditorQa.lookAt(nodeId);
        Vec2 at = onScreen(nodeId);
        screen().openContextMenu(screen().graph(), at.x(), at.y());
        return List.of("menu.link_from", "menu.appearance", "menu.progress", "menu.delete").stream().allMatch(EditorBugQa::isInside);
    }

    private static boolean isInside(String key) {
        return screen().menu().centerOf(EditorGui.text(key)).filter(center -> center.y() < screen().height - 10).isPresent();
    }

    public static boolean theLastOptionIsReachable() {
        List<String> options = IntStream.rangeClosed(1, 40).mapToObj(number -> "option_" + number).toList();
        screen().pick(Component.literal("Options"), options, false, IconPreview.Painter.NONE,
                Function.identity(), screen().width / 2, screen().height / 2, picked -> { });
        PickerPopup picker = (PickerPopup) screen().picker();
        for (int step = 0; step < options.size(); step++) {
            picker.scroll(0, 0, -1);
        }
        String last = options.stream().sorted(String.CASE_INSENSITIVE_ORDER).reduce((first, second) -> second).orElse(LAST_OPTION);
        return picker.centerOf(last).filter(center -> center.y() < screen().height - 10).isPresent();
    }

    public static boolean aCommaIsADecimalPoint(String nodeId) {
        EditorQa.select(nodeId);
        screen().apply(new EditorOperation.SetNodeField(nodeId, "effects", JsonParser.parseString(
                "[{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":1}]")), true);
        screen().select(nodeId);
        screen().properties().openFirstEffect();
        box("amount").orElseThrow().setValue("1,5");
        JsonElement amount = tree().nodes().stream().filter(node -> node.id().equals(nodeId)).findFirst().orElseThrow()
                .effects().get(0).getAsJsonObject().get("amount");
        return amount.getAsJsonPrimitive().isNumber() && amount.getAsDouble() == 1.5;
    }

    private static Optional<EditBox> box(String field) {
        return screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .filter(box -> box.getMessage().getString().equals(field)).findFirst();
    }

    public static void refuse(String nodeId) {
        EditorState.onResult(new Payloads.EditorResult(UUID.randomUUID(), false,
                List.of("ERROR skill_nodes/" + nodeId + ": not reachable from any root"), List.of()));
        screen().report.show();
        screen().layoutPanels();
        screen().refreshReport();
    }

    public static boolean reportSaysUnreachable() {
        screen().refreshReport();
        String text = EditorGui.text("issue.unreachable").getString();
        return screen().report.lines().stream().anyMatch(line -> line.toString().contains(text) || line.toString().contains("issue.unreachable"));
    }

    public static boolean resizingClosesPopups(String nodeId) {
        Minecraft minecraft = Minecraft.getInstance();
        everyMenuItemFits(nodeId);
        screen().resize(minecraft, screen().width, screen().height);
        boolean menuClosed = screen().menu() == null;
        theLastOptionIsReachable();
        screen().resize(minecraft, screen().width, screen().height);
        return menuClosed && !screen().hasPicker();
    }

    private static void require(String nodeId, List<String> required) {
        JsonArray terms = new JsonArray();
        required.forEach(terms::add);
        JsonObject requires = new JsonObject();
        requires.add("all_of", terms);
        screen().apply(new EditorOperation.SetNodeField(nodeId, "requires", requires), true);
        EditorQa.select(nodeId);
    }

    public static boolean aLongRequirementListIsKept(String nodeId) {
        List<String> many = screen().graph().ids().stream().filter(id -> !id.equals(nodeId)).sorted().limit(40).toList();
        if (!startRule(nodeId, "all_of")) {
            return false;
        }
        box("all_of").orElseThrow().setValue(String.join(", ", many));
        JsonObject requires = tree().nodes().stream().filter(node -> node.id().equals(nodeId)).findFirst().orElseThrow().requires();
        return requires.getAsJsonArray("all_of").size() == many.size();
    }

    private static boolean startRule(String nodeId, String rule) {
        EditorQa.select(nodeId);
        if (!EditorQa.openRuleMenu()) {
            return false;
        }
        EditorQa.typeInPicker(rule);
        press(GLFW.GLFW_KEY_ENTER);
        return screen().properties().showsField(rule);
    }

    public static boolean undoWhileLinkingForgetsTheSkill(String nodeId) {
        EditorQa.lookAt(nodeId);
        if (!EditorQa.createWithEffect("attribute")) {
            return false;
        }
        String created = screen().selection.primary().orElseThrow();
        press(GLFW.GLFW_KEY_L);
        click(onScreen(created));
        pressTool("tool.undo");
        EditorQa.lookAt(nodeId);
        click(onScreen(nodeId));
        press(GLFW.GLFW_KEY_ESCAPE);
        press(GLFW.GLFW_KEY_M);
        Set<String> known = screen().graph().ids();
        return !known.contains(created) && tree().links().stream().allMatch(link -> known.contains(link.a()) && known.contains(link.b()));
    }

    private static void pressTool(String key) {
        String label = EditorGui.text(key).getString();
        screen().children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(button -> button.getMessage().getString().equals(label)).findFirst().orElseThrow().onPress();
    }

    public static void moveOutsideTheEditor(String nodeId) {
        EditorDocument changed = new EditorDocument(document().files());
        changed.apply(new EditorOperation.MoveNodes(Set.of(neighbourOf(nodeId)), new Vec2(1, 0)));
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> TreeFolder.write(server, changed));
    }

    public static boolean treeChangedOutside() {
        return SkillTreeManager.revision() != EditorState.treeRevision();
    }

    public static boolean offersToApplyOver() {
        return screen().menu() != null && isInside("confirm.apply_over");
    }

    public static void applyOver() {
        click(screen().menu().centerOf(EditorGui.text("confirm.apply_over")).orElseThrow());
    }

    public static void reloadWithARenamedSector(String name) {
        Map<String, JsonObject> files = document().files();
        EditorDocument changed = new EditorDocument(files);
        changed.apply(new EditorOperation.SetClassField(tree().classes().getFirst().id(), "name", new JsonPrimitive(name)));
        EditorState.onOpen(new Payloads.EditorOpen(EditorCodec.pack(changed.toText()), EditorState.treeRevision(), false));
    }

    public static void showTheSectors() {
        if (!screen().classList.isVisible()) {
            press(GLFW.GLFW_KEY_C);
        }
    }

    public static boolean sectorListShows(String name) {
        try {
            var rows = ClassListPanel.class.getDeclaredField("rows");
            rows.setAccessible(true);
            return rows.get(screen().classList).toString().contains(name);
        } catch (ReflectiveOperationException missing) {
            throw new IllegalStateException(missing);
        }
    }
}
