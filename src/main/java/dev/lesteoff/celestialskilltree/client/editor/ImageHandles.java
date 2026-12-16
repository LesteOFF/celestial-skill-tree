package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.render.LineBatch;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.render.Shapes;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ImageHandles {
    public enum Mode { NONE, RESIZE, ROTATE }

    private static final double MIN_SIZE = 4.0;
    private static final double MIN_HIT_HALF = 8.0;
    private static final double HANDLE_HIT = 9.0;
    private static final double ROTATE_STEM = 22.0;
    private static final double CORNER_HALF = 3.5;
    private static final double ROTATE_RADIUS = 5.5;
    private static final double SNAP_GRID = 10.0;
    private static final double ROTATE_STEP = 15.0;
    private static final double SIZE_STEP = 16.0;
    private static final int HANDLE_FILL = 0xFF141824;
    private static final int HANDLE_ACTIVE = 0xFFFFFFFF;
    private static final int BADGE_FILL = 0xD00B1118;

    private String imageId;
    private Mode mode = Mode.NONE;
    private int activeHandle = -1;
    private double startWidth;
    private double startHeight;
    private double startRotation;
    private Vec2 startPosition;
    private double dragOffsetX;
    private double dragOffsetY;
    private double previewWidth;
    private double previewHeight;
    private double previewRotation;
    private Vec2 previewPosition;

    public String selectedId() {
        return imageId;
    }

    public Mode mode() {
        return mode;
    }

    public boolean isDragging() {
        return activeHandle >= 0 && imageId != null;
    }

    public void select(String id) {
        if (id == null || id.isEmpty()) {
            clear();
            return;
        }
        if (!id.equals(imageId)) {
            mode = Mode.NONE;
            activeHandle = -1;
        }
        imageId = id;
    }

    public void setMode(Mode next) {
        mode = imageId == null || next == null ? Mode.NONE : next;
        activeHandle = -1;
    }

    public void clear() {
        imageId = null;
        mode = Mode.NONE;
        activeHandle = -1;
    }

    public void cancelDragOrMode() {
        if (activeHandle >= 0) {
            activeHandle = -1;
            previewWidth = startWidth;
            previewHeight = startHeight;
            previewRotation = startRotation;
            previewPosition = startPosition;
        } else {
            mode = Mode.NONE;
        }
    }

    public static Optional<TreeImage> hitImage(List<TreeImage> images, Camera camera, double mouseX, double mouseY) {
        if (images == null || images.isEmpty()) {
            return Optional.empty();
        }
        double tx = camera.toTreeX(mouseX);
        double ty = camera.toTreeY(mouseY);
        for (int i = images.size() - 1; i >= 0; i--) {
            TreeImage image = images.get(i);
            Vec2 local = toLocal(image, tx, ty);
            if (Math.abs(local.x()) <= Math.max(MIN_HIT_HALF, image.width() / 2.0)
                    && Math.abs(local.y()) <= Math.max(MIN_HIT_HALF, image.height() / 2.0)) {
                return Optional.of(image);
            }
        }
        return Optional.empty();
    }

    public static double fitWidth(TreeImage image, Vec2 dims) {
        if (dims == null || dims.x() <= 0 || dims.y() <= 0) {
            return image.width();
        }
        return Math.max(1.0, Math.round(image.height() * (dims.x() / dims.y()) * SIZE_STEP) / SIZE_STEP);
    }

    public static double fitHeight(TreeImage image, Vec2 dims) {
        if (dims == null || dims.x() <= 0 || dims.y() <= 0) {
            return image.height();
        }
        return Math.max(1.0, Math.round(image.width() * (dims.y() / dims.x()) * SIZE_STEP) / SIZE_STEP);
    }

    public static double normalizeDegrees(double degrees) {
        double wrapped = ((degrees % 360.0) + 360.0) % 360.0;
        return wrapped > 180.0 ? wrapped - 360.0 : wrapped;
    }

    public int handleAt(List<TreeImage> images, Camera camera, double mouseX, double mouseY) {
        Optional<TreeImage> current = findSelected(images);
        if (current.isEmpty()) {
            return -1;
        }
        TreeImage image = current.get();
        if (mode == Mode.RESIZE) {
            Vec2[] corners = cornerScreenPositions(image, camera);
            int best = -1;
            double bestDist = HANDLE_HIT;
            for (int i = 0; i < corners.length; i++) {
                double dist = Math.hypot(mouseX - corners[i].x(), mouseY - corners[i].y());
                if (dist <= bestDist) {
                    bestDist = dist;
                    best = i;
                }
            }
            return best;
        }
        if (mode == Mode.ROTATE) {
            Vec2 knob = rotateKnobScreenPosition(image, camera);
            return Math.hypot(mouseX - knob.x(), mouseY - knob.y()) <= HANDLE_HIT ? 4 : -1;
        }
        return -1;
    }

    public void beginHandleDrag(List<TreeImage> images, int handle) {
        findSelected(images).ifPresent(image -> {
            captureStart(image);
            activeHandle = handle;
        });
    }

    public void beginMove(List<TreeImage> images, String id, Camera camera, double mouseX, double mouseY) {
        select(id);
        findSelected(images).ifPresent(image -> {
            captureStart(image);
            activeHandle = 5;
            dragOffsetX = image.position().x() - camera.toTreeX(mouseX);
            dragOffsetY = image.position().y() - camera.toTreeY(mouseY);
        });
    }

    public void updateDrag(Camera camera, double mouseX, double mouseY, boolean shiftHeld, boolean ctrlHeld) {
        if (!isDragging() || startPosition == null) {
            return;
        }
        double tx = camera.toTreeX(mouseX);
        double ty = camera.toTreeY(mouseY);
        if (activeHandle >= 0 && activeHandle <= 3) {
            Vec2 local = toLocal(startPosition, previewRotation, tx, ty);
            double nextW = Math.max(MIN_SIZE, Math.abs(local.x()) * 2.0);
            double nextH = Math.max(MIN_SIZE, Math.abs(local.y()) * 2.0);
            if (shiftHeld && startWidth > 0 && startHeight > 0) {
                double aspect = startWidth / startHeight;
                if (nextW / startWidth >= nextH / startHeight) {
                    nextH = Math.max(MIN_SIZE, nextW / aspect);
                } else {
                    nextW = Math.max(MIN_SIZE, nextH * aspect);
                }
            }
            if (!ctrlHeld) {
                nextW = Math.max(MIN_SIZE, snapSixteenth(nextW));
                nextH = Math.max(MIN_SIZE, snapSixteenth(nextH));
            }
            previewWidth = nextW;
            previewHeight = nextH;
            return;
        }
        if (activeHandle == 4) {
            double deg = normalizeDegrees(Math.toDegrees(Math.atan2(ty - startPosition.y(), tx - startPosition.x())) + 90.0);
            previewRotation = ctrlHeld
                    ? Math.round(deg * 10.0) / 10.0
                    : normalizeDegrees(Math.round(deg / ROTATE_STEP) * ROTATE_STEP);
            return;
        }
        if (activeHandle == 5) {
            double x = tx + dragOffsetX;
            double y = ty + dragOffsetY;
            previewPosition = shiftHeld
                    ? new Vec2(Math.round(x / SNAP_GRID) * SNAP_GRID, Math.round(y / SNAP_GRID) * SNAP_GRID)
                    : new Vec2(Math.round(x), Math.round(y));
        }
    }

    public Optional<EditorOperation> endDrag(boolean commit) {
        if (!isDragging()) {
            return Optional.empty();
        }
        int finishedHandle = activeHandle;
        String targetId = imageId;
        activeHandle = -1;
        if (!commit || targetId == null) {
            previewWidth = startWidth;
            previewHeight = startHeight;
            previewRotation = startRotation;
            previewPosition = startPosition;
            return Optional.empty();
        }
        if (finishedHandle >= 0 && finishedHandle <= 3) {
            List<EditorOperation> ops = new ArrayList<>();
            if (previewWidth != startWidth) {
                ops.add(new EditorOperation.SetImageField(targetId, "width", new JsonPrimitive(previewWidth)));
            }
            if (previewHeight != startHeight) {
                ops.add(new EditorOperation.SetImageField(targetId, "height", new JsonPrimitive(previewHeight)));
            }
            if (ops.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(ops.size() == 1 ? ops.get(0) : new EditorOperation.Batch(ops));
        }
        if (finishedHandle == 4) {
            return previewRotation == startRotation
                    ? Optional.empty()
                    : Optional.of(new EditorOperation.SetImageField(targetId, "rotation", new JsonPrimitive(previewRotation)));
        }
        if (finishedHandle == 5 && !previewPosition.equals(startPosition)) {
            return Optional.of(new EditorOperation.SetImageField(targetId, "position", HandTreeJson.serializeVec2(previewPosition)));
        }
        return Optional.empty();
    }

    public List<TreeImage> applyPreview(List<TreeImage> images) {
        if (!isDragging() || images == null || images.isEmpty()) {
            return images;
        }
        List<TreeImage> updated = new ArrayList<>(images.size());
        for (TreeImage image : images) {
            if (image.id().equals(imageId)) {
                updated.add(new TreeImage(image.id(), image.texture(), image.text(), previewPosition,
                        previewWidth, previewHeight, previewRotation, image.align()));
            } else {
                updated.add(image);
            }
        }
        return updated;
    }

    public void render(GuiGraphics graphics, Font font, List<TreeImage> images, Camera camera, int mouseX, int mouseY) {
        Optional<TreeImage> selected = findSelected(applyPreview(images));
        if (selected.isEmpty()) {
            return;
        }
        TreeImage image = selected.get();
        Vec2[] corners = cornerScreenPositions(image, camera);
        int borderColor = mode == Mode.NONE ? Palette.PENDING : Palette.GOLD;
        LineBatch line = new LineBatch(graphics);
        for (int i = 0; i < 4; i++) {
            Vec2 a = corners[i];
            Vec2 b = corners[(i + 1) % 4];
            line.segment(a.x(), a.y(), b.x(), b.y(), 1.5f, borderColor);
        }
        int hovered = isDragging() ? activeHandle : handleAt(List.of(image), camera, mouseX, mouseY);
        if (mode == Mode.RESIZE) {
            for (int i = 0; i < corners.length; i++) {
                boolean active = hovered == i;
                double half = active ? CORNER_HALF + 1.0 : CORNER_HALF;
                float cx = (float) corners[i].x();
                float cy = (float) corners[i].y();
                line.rect((float) (cx - half - 1), (float) (cy - half - 1), (float) (cx + half + 1), (float) (cy + half + 1),
                        active ? HANDLE_ACTIVE : Palette.GOLD);
                line.rect((float) (cx - half), (float) (cy - half), (float) (cx + half), (float) (cy + half), HANDLE_FILL);
            }
            line.draw();
            return;
        }
        if (mode == Mode.ROTATE) {
            Vec2 topMid = rotateToScreen(image, 0.0, -image.height() / 2.0, camera);
            Vec2 knob = rotateKnobScreenPosition(image, camera);
            boolean active = hovered == 4;
            line.segment(topMid.x(), topMid.y(), knob.x(), knob.y(), 1.5f, Palette.GOLD);
            Shapes.fillCircle(line, knob.x(), knob.y(), ROTATE_RADIUS, HANDLE_FILL);
            Shapes.outlineCircle(line, knob.x(), knob.y(), ROTATE_RADIUS, active ? 2.2f : 1.6f,
                    active ? HANDLE_ACTIVE : Palette.GOLD);
            line.draw();
            String badge = Math.round(image.rotation()) + "°";
            int bx = (int) Math.round(knob.x() + 10);
            int by = (int) Math.round(knob.y() - font.lineHeight / 2.0);
            int bw = font.width(badge) + 6;
            int bh = font.lineHeight + 4;
            graphics.fill(bx, by, bx + bw, by + bh, BADGE_FILL);
            graphics.renderOutline(bx, by, bw, bh, Palette.GOLD);
            graphics.drawString(font, badge, bx + 3, by + 2, Palette.GOLD, true);
            return;
        }
        line.draw();
    }

    private Optional<TreeImage> findSelected(List<TreeImage> images) {
        if (imageId == null || images == null) {
            return Optional.empty();
        }
        for (TreeImage image : images) {
            if (image.id().equals(imageId)) {
                return Optional.of(image);
            }
        }
        return Optional.empty();
    }

    private void captureStart(TreeImage image) {
        startWidth = image.width();
        startHeight = image.height();
        startRotation = image.rotation();
        startPosition = image.position();
        previewWidth = startWidth;
        previewHeight = startHeight;
        previewRotation = startRotation;
        previewPosition = startPosition;
    }

    private static double snapSixteenth(double value) {
        return Math.round(value * SIZE_STEP) / SIZE_STEP;
    }

    private static Vec2 toLocal(TreeImage image, double tx, double ty) {
        return toLocal(image.position(), image.rotation(), tx, ty);
    }

    private static Vec2 toLocal(Vec2 center, double rotationDegrees, double tx, double ty) {
        double dx = tx - center.x();
        double dy = ty - center.y();
        double rad = Math.toRadians(rotationDegrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vec2(dx * cos + dy * sin, -dx * sin + dy * cos);
    }

    private static Vec2[] cornerScreenPositions(TreeImage image, Camera camera) {
        double hw = image.width() / 2.0;
        double hh = image.height() / 2.0;
        return new Vec2[]{
                rotateToScreen(image, -hw, -hh, camera),
                rotateToScreen(image, hw, -hh, camera),
                rotateToScreen(image, hw, hh, camera),
                rotateToScreen(image, -hw, hh, camera)
        };
    }

    private static Vec2 rotateKnobScreenPosition(TreeImage image, Camera camera) {
        Vec2 topMid = rotateToScreen(image, 0.0, -image.height() / 2.0, camera);
        double rad = Math.toRadians(image.rotation());
        return new Vec2(topMid.x() + ROTATE_STEM * Math.sin(rad), topMid.y() - ROTATE_STEM * Math.cos(rad));
    }

    private static Vec2 rotateToScreen(TreeImage image, double lx, double ly, Camera camera) {
        double rad = Math.toRadians(image.rotation());
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double wx = image.position().x() + lx * cos - ly * sin;
        double wy = image.position().y() + lx * sin + ly * cos;
        return new Vec2(camera.toScreenX(wx), camera.toScreenY(wy));
    }
}
