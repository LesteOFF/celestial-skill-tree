package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.editor.EditorDrafts;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.Set;

public final class EditorUsabilityQa {
    private static final double IMAGE_EDGE = 0.42;
    private static final double GRAB_OFFSET = 10;
    private static final double DRAG = 60;
    private static final double ROUNDING = 1;

    private EditorUsabilityQa() {
    }

    private static EditorScreen screen() {
        return (EditorScreen) Minecraft.getInstance().screen;
    }

    private static HandTree tree() {
        return HandTreeOperations.tree(EditorState.document().orElseThrow()).orElseThrow();
    }

    private static Vec2 onScreen(Vec2 position) {
        return new Vec2(screen().camera.toScreenX(position.x()), screen().camera.toScreenY(position.y()));
    }

    private static void click(Vec2 at, int button) {
        screen().mouseClicked(at.x(), at.y(), button);
        screen().mouseReleased(at.x(), at.y(), button);
    }

    private static void press(String key) {
        String label = EditorGui.text(key).getString();
        screen().children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(button -> button.getMessage().getString().equals(label)).findFirst().orElseThrow().onPress();
    }

    private static boolean chooseInMenu(String key) {
        var at = screen().menu().centerOf(EditorGui.text(key));
        at.ifPresent(center -> click(center, GLFW.GLFW_MOUSE_BUTTON_LEFT));
        return at.isPresent();
    }

    private static boolean requires(String nodeId, String skill) {
        return tree().nodes().stream().filter(node -> node.id().equals(nodeId)).findFirst().orElseThrow()
                .requires().toString().contains('"' + skill + '"');
    }

    public static void forgetLocalDraft() {
        new EditorDrafts(FMLPaths.GAMEDIR.get().resolve(CelestialSkillTree.MODID).resolve("drafts"), "local_world").forget();
    }

    public static boolean severalSelectedShowTheGroup() {
        return EditorQa.boxSelectsThree() && screen().properties().showsGroup();
    }

    public static boolean aClickOnTheMapAddsARequirement(String nodeId) {
        if (!EditorBugQa.startRule(nodeId, "all_of")) {
            return false;
        }
        if (screen().hasPicker()) {
            EditorQa.closeMenus();
        }
        press("choose_on_map");
        Vec2 from = screen().graph().nodes().get(nodeId).position();
        SkillNodeDefinition neighbour = screen().linkedNodes(nodeId).stream()
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(from))).orElseThrow();
        click(onScreen(neighbour.position()), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        return requires(nodeId, neighbour.id()) && screen().selection.primary().filter(nodeId::equals).isPresent();
    }

    public static boolean grabbingTheEdgeDoesNotJump(String nodeId) {
        EditorQa.lookAt(nodeId);
        Vec2 before = screen().graph().nodes().get(nodeId).position();
        Vec2 edge = onScreen(before);
        double x = edge.x() + GRAB_OFFSET;
        screen().mouseClicked(x, edge.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen().mouseDragged(x + DRAG, edge.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT, DRAG, 0);
        screen().mouseReleased(x + DRAG, edge.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        double moved = screen().graph().nodes().get(nodeId).position().x() - before.x();
        return Math.abs(moved - DRAG / screen().camera.zoomValue()) <= ROUNDING;
    }

    public static boolean theCostCanBeTyped(String nodeId) {
        EditorQa.select(nodeId);
        EditorBugQa.box("cost").orElseThrow().setValue("20");
        return tree().nodes().stream().filter(node -> node.id().equals(nodeId)).findFirst().orElseThrow().cost() == 20;
    }

    public static String goToAFarSkill(String nodeId) {
        EditorQa.lookAt(nodeId);
        Vec2 from = screen().graph().nodes().get(nodeId).position();
        String far = screen().graph().nodes().values().stream()
                .max(Comparator.comparingDouble(node -> node.position().distanceTo(from))).orElseThrow().id();
        screen().goToNode(far);
        return far;
    }

    public static boolean isOnTheMap(String nodeId) {
        Vec2 at = onScreen(screen().graph().nodes().get(nodeId).position());
        return at.x() > screen().freeLeft() && at.x() < screen().propertiesLeft() && at.y() > screen().freeTop && at.y() < screen().freeBottom;
    }

    public static boolean aLinkProblemLeadsToTheLink() {
        HandTree.HandLink link = tree().links().getFirst();
        screen().apply(new EditorOperation.SetLinkField(link.a(), link.b(), "hidden", new JsonPrimitive("yes")), true);
        screen().report.show();
        screen().refreshReport();
        screen().report.lines().stream().filter(line -> line.link().isPresent()).findFirst().ifPresent(screen()::followReportLine);
        return screen().selectedEdge != null && Set.of(screen().selectedEdge.a(), screen().selectedEdge.b()).equals(Set.of(link.a(), link.b()));
    }

    public static boolean isSelected(String nodeId) {
        return screen().selection.primary().filter(nodeId::equals).isPresent() && screen().properties().isOpen();
    }

    public static void openMoreMenu() {
        press("tool.more");
    }

    public static boolean openMoreOfASkill(String nodeId) {
        EditorQa.lookAt(nodeId);
        click(onScreen(screen().graph().nodes().get(nodeId).position()), GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        return chooseInMenu("menu.more") && screen().menu() != null;
    }

    public static boolean openEffectPicker(String nodeId) {
        EditorQa.select(nodeId);
        press("add_effect");
        return screen().hasPicker();
    }

    public static boolean aLockedImageIgnoresTheMouse() {
        TreeImage image = screen().graph().images().getFirst();
        Vec2 edge = onScreen(new Vec2(image.position().x() + image.width() * IMAGE_EDGE, image.position().y() + image.height() * IMAGE_EDGE));
        click(edge, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        if (!chooseInMenu("menu.image_lock") || !tree().images().getFirst().locked()) {
            return false;
        }
        Vec2 before = tree().images().getFirst().position();
        screen().mouseClicked(edge.x(), edge.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen().mouseDragged(edge.x() + 40, edge.y() + 30, GLFW.GLFW_MOUSE_BUTTON_LEFT, 40, 30);
        screen().mouseReleased(edge.x() + 40, edge.y() + 30, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        boolean still = tree().images().getFirst().position().equals(before);
        click(edge, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        return still && screen().menu().centerOf(EditorGui.text("menu.image_unlock")).isPresent();
    }

    public static void openShortcuts() {
        screen().openShortcuts();
    }

    public static void closeShortcuts() {
        Minecraft.getInstance().screen.onClose();
    }
}
