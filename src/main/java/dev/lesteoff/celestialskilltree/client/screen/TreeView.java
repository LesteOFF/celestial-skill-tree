package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.classes.ClassTreeSkin;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.SpriteBatch;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

final class TreeView {
    private static final double DRAG_THRESHOLD = 4;
    private static final double FIT_MARGIN = 60;
    private static final double MIN_ZOOM = Camera.FIT_MIN_ZOOM;
    private static final double MAX_ZOOM = 3;
    private static final double MAX_FIT_ZOOM = 1.5;
    private static final double ZOOM_STEP = 1.15;

    private final Camera camera = new Camera();
    private final SpriteBatch sprites = new SpriteBatch();
    private int top;
    private boolean fitted;
    private boolean dragging;
    private boolean pressedHere;
    private double pressX;
    private double pressY;

    Camera camera() {
        return camera;
    }

    void layout(int areaLeft, int areaTop, int width, int height, Optional<SkillGraphSnapshot> graph) {
        top = areaTop;
        camera.setViewport(areaLeft, areaTop, width, height);
        graph.filter(unused -> !fitted).ifPresent(shown -> {
            camera.fit(shown.minX(), shown.minY(), shown.maxX(), shown.maxY(), FIT_MARGIN);
            camera.zoomAt(camera.vcx(), camera.vcy(), 1, MIN_ZOOM, MAX_FIT_ZOOM);
            fitted = true;
        });
    }

    void render(GuiGraphics graphics, int width, int height, SkillGraphSnapshot graph, Map<String, NodeState> states,
                Predicate<SkillNodeDefinition> affordable, ClassTreeSkin skin, Optional<String> hovered, double time) {
        graphics.enableScissor(0, top, width, height);
        GraphRenderer.edges(graphics, graph, camera, states::get, Set.of(), hovered.orElse(null), GraphRenderer.Fade.NONE);
        for (SkillNodeDefinition node : graph.nodes().values()) {
            boolean focused = hovered.filter(node.id()::equals).isPresent();
            GraphRenderer.node(sprites, node.withLook(skin.icon(node), skin.frame(node)), camera, states.get(node.id()),
                    affordable.test(node), focused, false, false, false, GraphRenderer.Ranks.NONE, GraphRenderer.Fade.NONE, time);
        }
        sprites.draw(graphics);
        RenderSystem.enableBlend();
        graphics.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        graphics.disableScissor();
    }

    Optional<SkillNodeDefinition> hovered(SkillGraphSnapshot graph, double mouseX, double mouseY) {
        if (mouseY < top) {
            return Optional.empty();
        }
        return graph.nodes().values().stream()
                .filter(node -> Math.hypot(mouseX - camera.toScreenX(node.position().x()), mouseY - camera.toScreenY(node.position().y()))
                        <= GraphRenderer.screenRadius(node, camera))
                .findFirst();
    }

    void press(double mouseX, double mouseY) {
        pressX = mouseX;
        pressY = mouseY;
        dragging = false;
        pressedHere = true;
    }

    boolean drag(double mouseX, double mouseY, double dragX, double dragY) {
        if (!pressedHere) {
            return false;
        }
        if (Math.hypot(mouseX - pressX, mouseY - pressY) > DRAG_THRESHOLD) {
            dragging = true;
        }
        if (dragging) {
            camera.pan(dragX, dragY);
        }
        return true;
    }

    boolean releaseIsClick(int button) {
        boolean click = pressedHere && !dragging && button == 0;
        pressedHere = false;
        dragging = false;
        return click;
    }

    void scroll(double mouseX, double mouseY, double scrollY) {
        camera.zoomAt(mouseX, mouseY, Math.pow(ZOOM_STEP, scrollY), MIN_ZOOM, MAX_ZOOM);
    }
}
