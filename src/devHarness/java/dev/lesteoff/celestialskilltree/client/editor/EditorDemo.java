package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.FrameRecorder;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

public final class EditorDemo {
    private static final double ZOOM = 1.6;
    private static final Vec2 DRAG_BY = new Vec2(30, 80);
    private static final int EMPTY_SEARCH_STEP = 12;
    private static final String RECIPE = "recipe:more_health";

    private record Beat(int frames, Supplier<Vec2> target, boolean dragging, Runnable atEnd) {
    }

    private final String nodeId;
    private final List<Beat> beats;
    private int index;
    private int frame;
    private Vec2 cursor;
    private Vec2 from;
    private Vec2 to;

    private EditorDemo(String nodeId) {
        this.nodeId = nodeId;
        this.beats = List.of(
                hold(10),
                move(22, this::node, () -> click(GLFW.GLFW_MOUSE_BUTTON_LEFT)),
                hold(24),
                new Beat(26, () -> new Vec2(node().x() + DRAG_BY.x(), node().y() + DRAG_BY.y()), true, () -> { }),
                hold(14),
                move(20, this::emptySpot, () -> click(GLFW.GLFW_MOUSE_BUTTON_RIGHT)),
                hold(14),
                move(16, () -> menuItem("menu.new_empty"), () -> click(GLFW.GLFW_MOUSE_BUTTON_LEFT)),
                hold(22),
                move(22, () -> button("add_effect"), () -> click(GLFW.GLFW_MOUSE_BUTTON_LEFT)),
                hold(14),
                move(18, this::recipe, () -> { }),
                new Beat(8, null, false, () -> click(GLFW.GLFW_MOUSE_BUTTON_LEFT)),
                hold(30),
                move(22, () -> button("apply"), () -> { }),
                hold(30));
    }

    public static final int FRAMES = new EditorDemo("").beats.stream().mapToInt(Beat::frames).sum();

    public static EditorDemo around(String nodeId) {
        EditorQa.lookAt(nodeId);
        EditorScreen screen = screen();
        screen.camera.zoomAt(screen.camera.vcx(), screen.camera.vcy(), ZOOM / screen.camera.zoomValue(), 0.01, 10);
        EditorDemo demo = new EditorDemo(nodeId);
        demo.cursor = new Vec2(screen.freeLeft() + 10, screen.height / 2.0);
        demo.cursor = demo.emptySpot();
        demo.publish(false);
        return demo;
    }

    public void tick() {
        if (index >= beats.size()) {
            return;
        }
        Beat beat = beats.get(index);
        if (frame == 0) {
            from = cursor;
            to = beat.target() == null ? cursor : beat.target().get();
            if (beat.dragging()) {
                screen().mouseClicked(cursor.x(), cursor.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
            }
        }
        frame++;
        Vec2 previous = cursor;
        double eased = CubicBezier.FREIO_LONGO.ease((double) frame / beat.frames());
        cursor = new Vec2(from.x() + (to.x() - from.x()) * eased, from.y() + (to.y() - from.y()) * eased);
        if (beat.dragging()) {
            screen().mouseDragged(cursor.x(), cursor.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT, cursor.x() - previous.x(), cursor.y() - previous.y());
        }
        publish(beat.dragging());
        if (frame >= beat.frames()) {
            if (beat.dragging()) {
                screen().mouseReleased(cursor.x(), cursor.y(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
            }
            beat.atEnd().run();
            index++;
            frame = 0;
        }
    }

    private static Beat hold(int frames) {
        return new Beat(frames, null, false, () -> { });
    }

    private static Beat move(int frames, Supplier<Vec2> target, Runnable atEnd) {
        return new Beat(frames, target, false, atEnd);
    }

    private void click(int button) {
        publish(true);
        screen().mouseClicked(cursor.x(), cursor.y(), button);
        screen().mouseReleased(cursor.x(), cursor.y(), button);
    }

    private void publish(boolean down) {
        Minecraft minecraft = Minecraft.getInstance();
        double scale = minecraft.getWindow().getGuiScale();
        GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), cursor.x() * scale, cursor.y() * scale);
        FrameRecorder.cursor(cursor.x() * scale, cursor.y() * scale, down);
    }

    private Vec2 node() {
        SkillNodeDefinition node = screen().graph().nodes().get(nodeId);
        return new Vec2(screen().camera.toScreenX(node.position().x()), screen().camera.toScreenY(node.position().y()));
    }

    private Vec2 emptySpot() {
        EditorScreen screen = screen();
        Vec2 best = cursor;
        double bestRoom = 0;
        for (int x = screen.freeLeft() + 60; x < screen.propertiesLeft() - 160; x += EMPTY_SEARCH_STEP) {
            for (int y = 80; y < screen.height - 160; y += EMPTY_SEARCH_STEP) {
                double room = roomAround(x, y);
                if (room > bestRoom) {
                    bestRoom = room;
                    best = new Vec2(x, y);
                }
            }
        }
        return best;
    }

    private double roomAround(double x, double y) {
        EditorScreen screen = screen();
        return screen.graph().nodes().values().stream()
                .mapToDouble(node -> Math.hypot(screen.camera.toScreenX(node.position().x()) - x, screen.camera.toScreenY(node.position().y()) - y))
                .min().orElse(Double.MAX_VALUE);
    }

    private Vec2 menuItem(String key) {
        return screen().menu().centerOf(EditorGui.text(key)).orElse(cursor);
    }

    private Vec2 button(String key) {
        String label = EditorGui.text(key).getString();
        return screen().children().stream().filter(IconButton.class::isInstance).map(IconButton.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(label)).findFirst()
                .map(found -> new Vec2(found.getX() + found.getWidth() / 2.0, found.getY() + found.getHeight() / 2.0)).orElse(cursor);
    }

    private Vec2 recipe() {
        return screen().picker() instanceof PickerPopup popup ? popup.centerOf(RECIPE).orElse(cursor) : cursor;
    }

    private static EditorScreen screen() {
        return (EditorScreen) Minecraft.getInstance().screen;
    }
}
