package dev.lesteoff.celestialskilltree.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.client.screen.NodeState;
import dev.lesteoff.celestialskilltree.client.screen.TreeRegion;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GraphRenderer {
    private static final String FRAMES = "textures/gui/skill_tree/frames/";
    private static final int TEXTURE_SIZE = 32;
    private static final int UNLOCKS_COLOR = 0xD9E9E3D8;
    private static final double EDGE_OPEN_ALPHA = 0.55;
    private static final double EDGE_OPEN_ALPHA_HC = 0.75;
    private static final double CULLING_REACH = 1.6;
    private static final double DENSE_NODE_SPACING = 60;
    private static final double DENSE_NODE_SHARE = 0.95;
    private static final float LEARNED_EDGE_EXTRA = 1.0f;
    private static final float MARKED_EDGE_EXTRA = 0.5f;
    private static final double FULL_EDGE_EXTRA_ZOOM = 0.5;
    private static final double MIN_LOCK_MARK_RADIUS = 5;
    private static final double MIN_DETAIL_RADIUS = 5;
    private static final double MIN_ICON_RADIUS = 1.5;
    private static final String ICON_FOLDER = "textures/skill_icons/";
    private static final int ICON_PIXELS = 32;
    private static final int ICON_SNAP_STEP = ICON_PIXELS / 2;
    private static final double ICON_SNAP_TOLERANCE = 1.15;
    private static final double SMALL_NODE_RADIUS = 8;
    private static final double SMALL_NODE_ICON_BOOST = 1.25;
    private static final int PORTAL_LINK_TILE_WIDTH = 16;
    private static final int PORTAL_LINK_LANE_HEIGHT = 8;
    private static final int PORTAL_LINK_LANE_GAP = 1;
    private static final double PORTAL_LINK_SPEED = 24;
    private static final float DISABLED_SHADE = 0.42f;
    private static final float STAR_LOCKED_SHADE = 0.48f;
    private static final float DORMANT_DISK_ALPHA = 0.75f;
    private static final double DISK_PER_RADIUS = 2.4;
    private static final double DISK_SPIN_SPEED = 0.4;
    private static final double PIP_RADIUS_PER_NODE_RADIUS = 0.24;
    private static final double MIN_PIP_RADIUS = 2.5;
    private static final double PIP_STEP_PER_PIP_RADIUS = 1.45;
    private static final double PIP_DROP_PER_RADIUS = 1.3;
    private static final float[] NO_TINT = {1f, 1f, 1f};
    private static final float[] NO_CLASS_TINT = tintOf(Palette.TEXT_DIM);
    private static final float[] ALLOCATED_TINT = tintOf(Palette.ALLOCATED);
    private static final float[] HIDDEN_TINT = {0.72f, 0.5f, 1f};
    private static final float[] SILHOUETTE_TINT = {0.2f, 0.1f, 0.34f};
    private static final float[] PORTAL_TINT = {0.5f, 0.84f, 0.91f};
    private static final float[] PENDING_TINT = PORTAL_TINT;
    private static final float[] AVAILABLE_TINT = {0.95f, 0.82f, 0.36f};
    private static final float[] LEGENDARY_TINT = {1f, 0.84f, 0.34f};
    private static final float[] STAR_TINT = {0.45f, 0.78f, 1f};
    private static final float[] EMPTY_PIP_TINT = {0.4f, 0.4f, 0.46f};
    private static final int STRIP_FRAMES = 3;
    private static final int DIM_FRAME = 0;
    private static final int DISC_FRAME = 1;
    private static final int LIT_FRAME = 2;
    private static final int HOLE_DISK = 0;
    private static final int CURVE_STEPS = 24;
    private static final double DASH_LENGTH = 6.0;
    private static final double GAP_LENGTH = 5.0;
    private static final String TINTABLE_FRAMES = "tinted/";
    private static final String PLAIN_FRAME = "keystone";
    private static final float COLORED_DIM_SHADE = 0.6f;
    private static final Map<String, ResourceLocation> FRAME_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> ICON_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> ICON_SPRITE_CACHE = new HashMap<>();

    public enum Mark {
        LOCK, CONFLICT, SEALED
    }

    public interface StateLookup {
        NodeState state(String id);
    }

    public record Ranks(int owned, int pending, int max) {
        public static final Ranks NONE = new Ranks(0, 0, 1);

        boolean shown() {
            return max > 1;
        }
    }

    public interface Fade {
        Fade NONE = (screenX, screenY) -> 1f;

        float at(double screenX, double screenY);
    }

    private GraphRenderer() {
    }

    public static ResourceLocation frameTex(String name) {
        return FRAME_CACHE.computeIfAbsent(name, frame -> frame.contains(":") ? ResourceLocation.parse(frame)
                : ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, FRAMES + frame + ".png"));
    }

    public static ResourceLocation iconTex(String id) {
        return ICON_CACHE.computeIfAbsent(id, ResourceLocation::parse);
    }

    private static ResourceLocation iconSpriteId(String id) {
        return ICON_SPRITE_CACHE.computeIfAbsent(id, icon -> {
            ResourceLocation texture = iconTex(icon);
            String path = texture.getPath();
            return path.startsWith(ICON_FOLDER) && path.endsWith(".png")
                    ? texture.withPath("skill_icons/" + path.substring(ICON_FOLDER.length(), path.length() - 4)) : null;
        });
    }

    private static TextureAtlasSprite itemSprite(String id) {
        ResourceLocation location = iconTex(id);
        if (location.getPath().endsWith(".png") || !BuiltInRegistries.ITEM.containsKey(location)) {
            return null;
        }
        return Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(BuiltInRegistries.ITEM.get(location))
                .getParticleIcon();
    }

    private static TextureAtlasSprite iconSprite(String id) {
        TextureAtlasSprite item = itemSprite(id);
        if (item != null) {
            return item;
        }
        ResourceLocation spriteId = iconSpriteId(id);
        TextureAtlasSprite sprite = spriteId == null ? null : Minecraft.getInstance().getGuiSprites().getSprite(spriteId);
        return sprite == null || sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : sprite;
    }

    public static void drawIcon(GuiGraphics graphics, String id, double centerX, double centerY, double radius) {
        TextureAtlasSprite sprite = iconSprite(id);
        if (sprite == null) {
            draw(graphics, iconTex(id), centerX, centerY, radius);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - radius, centerY - radius, 0);
        float scale = (float) (2 * radius / TEXTURE_SIZE);
        graphics.pose().scale(scale, scale, 1f);
        graphics.blit(0, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE, sprite);
        graphics.pose().popPose();
    }

    private static double crispIconRadius(double radius, double guiScale) {
        double crisp = Math.floor(2 * radius * guiScale * ICON_SNAP_TOLERANCE / ICON_SNAP_STEP) * ICON_SNAP_STEP;
        return crisp < ICON_PIXELS ? radius : crisp / (2 * guiScale);
    }

    private static double onPixelGrid(double center, double radius, double guiScale) {
        return Math.round((center - radius) * guiScale) / guiScale + radius;
    }

    private static void icon(SpriteBatch batch, String id, double x, double y, double radius, float red, float green, float blue) {
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        radius = crispIconRadius(radius, guiScale);
        x = onPixelGrid(x, radius, guiScale);
        y = onPixelGrid(y, radius, guiScale);
        SpriteBatch.Layer layer = 2 * radius * guiScale < ICON_PIXELS ? SpriteBatch.Layer.SMOOTH_ICON : SpriteBatch.Layer.ICON;
        TextureAtlasSprite sprite = iconSprite(id);
        if (sprite == null) {
            batch.add(layer, iconTex(id), x, y, radius, 0, red, green, blue, 1f);
            return;
        }
        batch.add(layer, sprite.atlasLocation(), sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(),
                x, y, radius, 0, red, green, blue, 1f);
    }

    public static double diameter(NodeType nodeType) {
        return switch (nodeType) {
            case MINOR -> 32;
            case MAJOR -> 33;
            case NOTABLE -> 34;
            case KEYSTONE -> 48;
            case LEGENDARY -> 56;
            case ROOT -> 60;
            case STAR -> 64;
            case PORTAL -> 60;
        };
    }

    private static boolean held(NodeState state) {
        return state == NodeState.ALLOCATED || state == NodeState.PENDING;
    }

    public static float edgeWidth(Camera camera) {
        return (float) Math.max(1.0, Math.min(3.0, 1.5 * Math.sqrt(camera.zoomValue())));
    }

    public static void edges(GuiGraphics graphics, SkillGraphSnapshot graph, Camera camera, StateLookup states,
                             Set<String> routePreview, String hoveredId, Fade fade) {
        edges(graphics, graph, camera, states, routePreview, hoveredId, fade, false);
    }

    public static void edges(GuiGraphics graphics, SkillGraphSnapshot graph, Camera camera, StateLookup states,
                             Set<String> routePreview, String hoveredId, Fade fade, boolean showHidden) {
        float baseWidth = edgeWidth(camera);
        float extraShare = (float) Math.min(1.0, camera.zoomValue() / FULL_EDGE_EXTRA_ZOOM);
        float learnedWidth = baseWidth + LEARNED_EDGE_EXTRA * extraShare;
        float markedWidth = baseWidth + MARKED_EDGE_EXTRA * extraShare;
        boolean highContrast = ClientConfig.HIGH_CONTRAST.get();
        int inactiveColor = highContrast ? Palette.EDGE_INACTIVE_HC : Palette.EDGE_INACTIVE;
        int openColor = Shapes.withAlpha(Palette.GOLD, highContrast ? EDGE_OPEN_ALPHA_HC : EDGE_OPEN_ALPHA);
        LineBatch inactive = new LineBatch(graphics);
        LineBatch active = new LineBatch(graphics);
        for (SkillConnection connection : graph.connections()) {
            if (connection.hidden() && !showHidden) {
                continue;
            }
            NodeState a = states.state(connection.a());
            NodeState b = states.state(connection.b());
            boolean unseen = a == NodeState.HIDDEN || b == NodeState.HIDDEN;
            boolean secret = !showHidden && entersHiddenRegion(graph, connection);
            if (connection.isPortal() || unseen || secret || !lit(graph, connection, camera, fade)) {
                continue;
            }
            if (connection.hidden()) {
                dashedPolyline(inactive, graph, connection, camera, baseWidth, Shapes.withAlpha(Palette.TEXT_DIM, 0.75));
            } else if (a == NodeState.ALLOCATED && b == NodeState.ALLOCATED) {
                polyline(active, graph, connection, camera, learnedWidth, Palette.ALLOCATED);
            } else if (held(a) && held(b)) {
                polyline(active, graph, connection, camera, markedWidth, Palette.PENDING);
            } else {
                polyline(inactive, graph, connection, camera, baseWidth, leadsOn(connection, a, b) ? openColor : inactiveColor);
                if (routePreview.contains(connection.a()) && routePreview.contains(connection.b())) {
                    polyline(active, graph, connection, camera, markedWidth, Palette.GOLD);
                } else if (unlocks(connection, hoveredId, a, b)) {
                    polyline(active, graph, connection, camera, markedWidth, UNLOCKS_COLOR);
                }
            }
        }
        inactive.draw();
        active.draw();
    }

    private static boolean leadsOn(SkillConnection connection, NodeState a, NodeState b) {
        return held(a) && b == NodeState.AVAILABLE && passableFrom(connection, connection.a())
                || held(b) && a == NodeState.AVAILABLE && passableFrom(connection, connection.b());
    }

    private static boolean unlocks(SkillConnection connection, String hoveredId, NodeState a, NodeState b) {
        if (hoveredId == null) {
            return false;
        }
        return connection.a().equals(hoveredId) && !held(b)
                || connection.b().equals(hoveredId) && !held(a) && passableFrom(connection, hoveredId);
    }

    private static boolean passableFrom(SkillConnection connection, String from) {
        return connection.a().equals(from) || !connection.directed();
    }

    private static boolean lit(SkillGraphSnapshot graph, SkillConnection connection, Camera camera, Fade fade) {
        return grown(graph.nodes().get(connection.a()), camera, fade) && grown(graph.nodes().get(connection.b()), camera, fade);
    }

    private static boolean grown(SkillNodeDefinition node, Camera camera, Fade fade) {
        return fade.at(camera.toScreenX(node.position().x()), camera.toScreenY(node.position().y())) >= 1f;
    }

    private static boolean entersHiddenRegion(SkillGraphSnapshot graph, SkillConnection connection) {
        return TreeRegion.isHidden(graph.nodes().get(connection.a())) != TreeRegion.isHidden(graph.nodes().get(connection.b()));
    }

    public static List<Vec2> pathPoints(SkillGraphSnapshot graph, SkillConnection connection) {
        Vec2 a = graph.nodes().get(connection.a()).position();
        Vec2 b = graph.nodes().get(connection.b()).position();
        if (connection.points().size() == 2) {
            return CubicBezier.sample(a, connection.points().get(0), connection.points().get(1), b, CURVE_STEPS);
        }
        if (connection.points().isEmpty()) {
            return List.of(a, b);
        }
        List<Vec2> result = new ArrayList<>(connection.points().size() + 2);
        result.add(a);
        result.addAll(connection.points());
        result.add(b);
        return List.copyOf(result);
    }

    private static void polyline(LineBatch batch, SkillGraphSnapshot graph, SkillConnection connection, Camera camera,
                                 float width, int argb) {
        List<Vec2> points = pathPoints(graph, connection);
        for (int i = 0; i < points.size() - 1; i++) {
            segment(batch, camera, points.get(i), points.get(i + 1), width, argb);
        }
    }

    private static void dashedPolyline(LineBatch batch, SkillGraphSnapshot graph, SkillConnection connection, Camera camera,
                                       float width, int argb) {
        List<Vec2> points = pathPoints(graph, connection);
        double cycle = DASH_LENGTH + GAP_LENGTH;
        double offset = 0;
        for (int i = 0; i < points.size() - 1; i++) {
            double x0 = camera.toScreenX(points.get(i).x());
            double y0 = camera.toScreenY(points.get(i).y());
            double x1 = camera.toScreenX(points.get(i + 1).x());
            double y1 = camera.toScreenY(points.get(i + 1).y());
            double len = Math.hypot(x1 - x0, y1 - y0);
            if (len < 1e-4) {
                continue;
            }
            double dx = (x1 - x0) / len;
            double dy = (y1 - y0) / len;
            double pos = 0;
            while (pos < len) {
                double phase = (offset + pos) % cycle;
                if (phase < DASH_LENGTH) {
                    double drawEnd = Math.min(len, pos + (DASH_LENGTH - phase));
                    double sx0 = x0 + dx * pos;
                    double sy0 = y0 + dy * pos;
                    double sx1 = x0 + dx * drawEnd;
                    double sy1 = y0 + dy * drawEnd;
                    if (segmentVisible(camera, sx0, sy0, sx1, sy1)) {
                        batch.segment(sx0, sy0, sx1, sy1, width, argb);
                    }
                    pos = drawEnd;
                } else {
                    pos += cycle - phase;
                }
            }
            offset += len;
        }
    }

    private static void segment(LineBatch batch, Camera camera, Vec2 from, Vec2 to, float width, int argb) {
        double fromX = camera.toScreenX(from.x());
        double fromY = camera.toScreenY(from.y());
        double toX = camera.toScreenX(to.x());
        double toY = camera.toScreenY(to.y());
        if (segmentVisible(camera, fromX, fromY, toX, toY)) {
            batch.segment(fromX, fromY, toX, toY, width, argb);
        }
    }

    private static boolean segmentVisible(Camera camera, double x0, double y0, double x1, double y1) {
        return Math.max(x0, x1) >= camera.left() && Math.min(x0, x1) <= camera.right()
                && Math.max(y0, y1) >= camera.top() && Math.min(y0, y1) <= camera.bottom();
    }

    public static void portalLinks(GuiGraphics graphics, SkillGraphSnapshot graph, Camera camera, String selectedId, Fade fade,
                                   double time) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (SkillConnection connection : graph.connections()) {
            boolean selected = connection.a().equals(selectedId) || connection.b().equals(selectedId);
            if (connection.isPortal() && selected && lit(graph, connection, camera, fade)) {
                portalLink(graphics, graph, connection, camera, time);
            }
        }
        RenderSystem.disableBlend();
    }

    private static void portalLink(GuiGraphics graphics, SkillGraphSnapshot graph, SkillConnection connection, Camera camera,
                                   double time) {
        Vec2 from = graph.nodes().get(connection.a()).position();
        Vec2 to = graph.nodes().get(connection.b()).position();
        double fromX = camera.toScreenX(from.x());
        double fromY = camera.toScreenY(from.y());
        double deltaX = camera.toScreenX(to.x()) - fromX;
        double deltaY = camera.toScreenY(to.y()) - fromY;
        int length = (int) Math.hypot(deltaX, deltaY);
        float scroll = ClientConfig.REDUCED_MOTION.get() ? 0 : (float) ((time * PORTAL_LINK_SPEED) % PORTAL_LINK_TILE_WIDTH);
        ResourceLocation texture = frameTex("portal_link");
        graphics.pose().pushPose();
        graphics.pose().translate(fromX, fromY, 0);
        graphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(deltaY, deltaX)));
        graphics.blit(texture, 0, -PORTAL_LINK_LANE_HEIGHT - PORTAL_LINK_LANE_GAP, length, PORTAL_LINK_LANE_HEIGHT, -scroll, 0,
                length, PORTAL_LINK_LANE_HEIGHT, PORTAL_LINK_TILE_WIDTH, 2 * PORTAL_LINK_LANE_HEIGHT);
        graphics.blit(texture, 0, PORTAL_LINK_LANE_GAP, length, PORTAL_LINK_LANE_HEIGHT, scroll, 0,
                length, PORTAL_LINK_LANE_HEIGHT, -PORTAL_LINK_TILE_WIDTH, 2 * PORTAL_LINK_LANE_HEIGHT);
        graphics.pose().popPose();
    }

    public static double screenRadius(SkillNodeDefinition node, Camera camera) {
        double scaled = diameter(node.type()) * node.size() * camera.zoomValue() * ClientConfig.UI_SCALE.get() / 2;
        double minimum = switch (node.type()) {
            case MINOR -> 3.2;
            case MAJOR -> 3.3;
            case NOTABLE -> 3.4;
            case KEYSTONE -> 4.4;
            case LEGENDARY -> 4.8;
            case ROOT -> 5.2;
            case STAR -> 5.5;
            case PORTAL -> 5.2;
        };
        return Math.max(scaled, Math.min(minimum * Math.min(1.0, node.size()), roomBetweenNeighbours(node.type(), camera)));
    }

    private static double roomBetweenNeighbours(NodeType type, Camera camera) {
        boolean dense = type == NodeType.MINOR || type == NodeType.MAJOR || type == NodeType.NOTABLE;
        return dense ? DENSE_NODE_SPACING * camera.zoomValue() * DENSE_NODE_SHARE / 2 : Double.MAX_VALUE;
    }

    public static void node(SpriteBatch batch, SkillNodeDefinition node, Camera camera, NodeState state,
                            boolean affordable, boolean focused, boolean searchHit, boolean portalActive, boolean disabled,
                            Ranks ranks, Fade fade, double time) {
        node(batch, node, camera, state, affordable, focused, searchHit, portalActive, disabled, ranks, fade, time, false);
    }

    public static void node(SpriteBatch batch, SkillNodeDefinition node, Camera camera, NodeState state,
                            boolean affordable, boolean focused, boolean searchHit, boolean portalActive, boolean disabled,
                            Ranks ranks, Fade fade, double time, boolean favored) {
        double x = camera.toScreenX(node.position().x());
        double y = camera.toScreenY(node.position().y());
        double radius = screenRadius(node, camera) * fade.at(x, y);
        if (radius <= 0) {
            return;
        }
        double reach = radius * CULLING_REACH;
        boolean offScreen = x + reach < camera.left() || x - reach > camera.right()
                || y + reach < camera.top() || y - reach > camera.bottom();
        if (offScreen) {
            return;
        }
        boolean inHiddenRegion = TreeRegion.isHidden(node);
        if (state == NodeState.HIDDEN) {
            if (inHiddenRegion) {
                batch.add(SpriteBatch.Layer.FRAME, frameTex(node.frame()), DIM_FRAME, STRIP_FRAMES, x, y, radius, 0,
                        SILHOUETTE_TINT[0], SILHOUETTE_TINT[1], SILHOUETTE_TINT[2], 1f);
            }
            return;
        }
        boolean detailed = radius >= MIN_DETAIL_RADIUS;
        if (detailed && node.traits().amplifiesNeighbours()) {
            drawGravityWell(batch, x, y, radius, held(state), time);
        }
        if (detailed && node.type() == NodeType.PORTAL && (portalActive || held(state))) {
            drawPortalSwirl(batch, x, y, radius, portalActive, time);
        }
        if (!disabled) {
            drawGlow(batch, node, state, affordable, x, y, radius, time);
        }
        float[] tint = nodeTint(node, state, inHiddenRegion);
        float[] frameTint = node.type() == NodeType.LEGENDARY && node.frame().equals(PLAIN_FRAME) ? LEGENDARY_TINT : tint;
        boolean lockedStar = node.type() == NodeType.STAR && state == NodeState.LOCKED;
        float frameShade = disabled ? DISABLED_SHADE : lockedStar ? STAR_LOCKED_SHADE : 1f;
        float iconShade = disabled ? DISABLED_SHADE : lockedStar ? STAR_LOCKED_SHADE : shade(state, affordable);
        drawFrame(batch, node, state, x, y, radius, frameTint, frameShade);
        if (radius >= MIN_ICON_RADIUS) {
            icon(batch, node.icon(), x, y, radius * iconScale(node, radius), iconShade * tint[0], iconShade * tint[1],
                    iconShade * tint[2]);
        }
        drawStateMark(batch, node, state, x, y, radius, time);
        if (detailed && ranks.shown()) {
            drawRankPips(batch, ranks, x, y, radius);
        }
        if (favored) {
            batch.add(SpriteBatch.Layer.FRONT, frameTex("ring"), x, y, Math.max(2.5, radius * 1.38), 0,
                    0.34f, 1f, 1f, 1f);
        }
        if (searchHit) {
            batch.add(SpriteBatch.Layer.FRONT, frameTex("ring"), x, y, radius * 1.25);
        }
        if (focused) {
            batch.add(SpriteBatch.Layer.FRONT, frameTex("focus"), x, y, radius * 1.2 + 2);
        }
    }

    private static float[] nodeTint(SkillNodeDefinition node, NodeState state, boolean inHiddenRegion) {
        if (inHiddenRegion) {
            return HIDDEN_TINT;
        }
        boolean litStar = node.type() == NodeType.STAR && state != NodeState.LOCKED;
        return !litStar && HandTreeAssembler.NO_CLASS.equals(node.sector()) ? NO_CLASS_TINT : NO_TINT;
    }

    private static void drawFrame(SpriteBatch batch, SkillNodeDefinition node, NodeState state, double x, double y, double radius,
                                  float[] tint, float shade) {
        ResourceLocation strip = frameTex(node.frame());
        int frame = state == NodeState.ALLOCATED ? LIT_FRAME : DIM_FRAME;
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        radius = Math.max(1, Math.round(2 * radius * guiScale)) / (2 * guiScale);
        x = onPixelGrid(x, radius, guiScale);
        y = onPixelGrid(y, radius, guiScale);
        batch.add(SpriteBatch.Layer.FRAME, strip, DISC_FRAME, STRIP_FRAMES, x, y, radius, 0, shade * tint[0], shade * tint[1],
                shade * tint[2], 1f);
        if (node.color().isEmpty()) {
            batch.add(SpriteBatch.Layer.FRAME, strip, frame, STRIP_FRAMES, x, y, radius, 0, shade * tint[0], shade * tint[1],
                    shade * tint[2], 1f);
            return;
        }
        int color = node.color().get();
        float rimShade = shade * (state == NodeState.ALLOCATED ? 1f : COLORED_DIM_SHADE);
        String tintable = HandTreeJson.SHAPES.contains(node.frame()) ? node.frame() : PLAIN_FRAME;
        batch.add(SpriteBatch.Layer.FRAME, frameTex(TINTABLE_FRAMES + tintable), frame, STRIP_FRAMES, x, y, radius, 0,
                rimShade * tint[0] * channel(color, 16), rimShade * tint[1] * channel(color, 8), rimShade * tint[2] * channel(color, 0), 1f);
    }

    private static float channel(int rgb, int shift) {
        return ((rgb >> shift) & 0xFF) / 255f;
    }

    private static float[] tintOf(int rgb) {
        return new float[]{channel(rgb, 16), channel(rgb, 8), channel(rgb, 0)};
    }

    public static void drawNodeFrame(GuiGraphics graphics, ResourceLocation strip, double centerX, double centerY, double radius) {
        drawNodeFrame(graphics, strip, centerX, centerY, radius, true);
    }

    public static void drawNodeFrame(GuiGraphics graphics, ResourceLocation strip, double centerX, double centerY, double radius,
                                     boolean lit) {
        draw(graphics, strip, DISC_FRAME, STRIP_FRAMES, centerX, centerY, radius);
        draw(graphics, strip, lit ? LIT_FRAME : DIM_FRAME, STRIP_FRAMES, centerX, centerY, radius);
    }

    private static void drawRankPips(SpriteBatch batch, Ranks ranks, double x, double y, double radius) {
        double pipRadius = Math.max(MIN_PIP_RADIUS, radius * PIP_RADIUS_PER_NODE_RADIUS);
        double step = pipRadius * PIP_STEP_PER_PIP_RADIUS;
        double first = x - step * (ranks.max() - 1) / 2;
        double row = y + radius * PIP_DROP_PER_RADIUS;
        for (int index = 0; index < ranks.max(); index++) {
            float[] tint = pipTint(ranks, index);
            batch.add(SpriteBatch.Layer.FRONT, frameTex("pip"), first + index * step, row, pipRadius, 0, tint[0], tint[1], tint[2], 1f);
        }
    }

    private static float[] pipTint(Ranks ranks, int index) {
        if (index < ranks.owned()) {
            return ALLOCATED_TINT;
        }
        return index < ranks.owned() + ranks.pending() ? PENDING_TINT : EMPTY_PIP_TINT;
    }

    private static void drawGlow(SpriteBatch batch, SkillNodeDefinition node, NodeState state, boolean affordable, double x, double y,
                                 double radius, double time) {
        float glow = ClientConfig.GLOW_INTENSITY.get().floatValue();
        if (glow <= 0) {
            return;
        }
        boolean still = ClientConfig.REDUCED_MOTION.get();
        if (node.type() == NodeType.LEGENDARY) {
            float pulse = still ? 0.85f : (float) (0.7 + 0.25 * Math.sin(time * 2.2));
            batch.add(SpriteBatch.Layer.GLOW, frameTex("ring"), x, y, radius * 1.18, still ? 0 : time * 0.4,
                    LEGENDARY_TINT[0], LEGENDARY_TINT[1], LEGENDARY_TINT[2], Math.min(1f, pulse * glow));
            return;
        }
        if (node.type() == NodeType.STAR && state != NodeState.LOCKED) {
            float pulse = still ? 0.9f : (float) (0.75 + 0.25 * Math.sin(time * 2.6));
            batch.add(SpriteBatch.Layer.GLOW, frameTex("ring"), x, y, radius * 1.24, still ? 0 : -time * 0.5,
                    STAR_TINT[0], STAR_TINT[1], STAR_TINT[2], Math.min(1f, pulse * glow));
            return;
        }
        if (state == NodeState.AVAILABLE && affordable) {
            float pulse = still ? 0.8f : (float) (0.65 + 0.25 * Math.sin(time * 2.4));
            batch.add(SpriteBatch.Layer.GLOW, frameTex("ring"), x, y, radius * 1.12, 0, AVAILABLE_TINT[0], AVAILABLE_TINT[1],
                    AVAILABLE_TINT[2], Math.min(1f, pulse * glow));
        }
    }

    private static void drawPortalSwirl(SpriteBatch batch, double x, double y, double radius, boolean active, double time) {
        boolean still = ClientConfig.REDUCED_MOTION.get();
        double speed = active ? 2.4 : 0.6;
        float pulse = still ? 0.8f : (float) (0.7 + 0.3 * Math.sin(time * 3));
        float alpha = active ? pulse : 0.45f;
        batch.add(SpriteBatch.Layer.BACK, frameTex("ring"), x, y, radius * 1.1, still ? 0 : time * speed,
                PORTAL_TINT[0], PORTAL_TINT[1], PORTAL_TINT[2], alpha);
        batch.add(SpriteBatch.Layer.BACK, frameTex("ring"), x, y, radius * (active ? 1.22 + 0.04 * pulse : 1.18),
                still ? 0 : -time * speed * 0.6, PORTAL_TINT[0], PORTAL_TINT[1], PORTAL_TINT[2], alpha);
    }

    private static void drawGravityWell(SpriteBatch batch, double x, double y, double radius, boolean held, double time) {
        double spin = ClientConfig.REDUCED_MOTION.get() ? 0 : -time * DISK_SPIN_SPEED;
        batch.add(SpriteBatch.Layer.BACK, frameTex("black_hole"), HOLE_DISK, STRIP_FRAMES, x, y, radius * DISK_PER_RADIUS, spin,
                1f, 1f, 1f, held ? 1f : DORMANT_DISK_ALPHA);
    }

    private static double iconScale(SkillNodeDefinition node, double radius) {
        double scale = switch (node.type()) {
            case MINOR -> 0.56;
            case MAJOR -> 0.55;
            case NOTABLE -> 0.53;
            case KEYSTONE, LEGENDARY, STAR -> 0.41;
            case ROOT -> 0.47;
            case PORTAL -> 0.51;
        };
        return radius < SMALL_NODE_RADIUS ? scale * SMALL_NODE_ICON_BOOST : scale;
    }

    private static float shade(NodeState state, boolean affordable) {
        boolean highContrast = ClientConfig.HIGH_CONTRAST.get();
        return switch (state) {
            case LOCKED -> highContrast ? 0.78f : 0.62f;
            case CONFLICTING, SEALED -> highContrast ? 0.72f : 0.5f;
            case AVAILABLE -> affordable ? 1f : 0.7f;
            default -> 1f;
        };
    }

    private static void drawStateMark(SpriteBatch batch, SkillNodeDefinition node, NodeState state, double x, double y, double radius, double time) {
        switch (state) {
            case PENDING -> batch.add(SpriteBatch.Layer.FRONT, frameTex("ring"), x, y, radius * 1.12,
                    ClientConfig.REDUCED_MOTION.get() ? 0 : time * 0.8, PENDING_TINT[0], PENDING_TINT[1], PENDING_TINT[2], 1f);
            case CONFLICTING -> mark(batch, Mark.CONFLICT, x, y, radius * 0.9);
            case SEALED -> mark(batch, Mark.SEALED, x, y, radius * 0.9);
            case LOCKED -> {
                if (node.type() == NodeType.STAR && radius > MIN_LOCK_MARK_RADIUS) {
                    mark(batch, Mark.LOCK, x, y, Math.max(2.5, radius * 0.48));
                } else if (radius > MIN_LOCK_MARK_RADIUS) {
                    mark(batch, Mark.LOCK, x + radius * 0.62, y + radius * 0.62, Math.max(3, radius * 0.42));
                }
            }
            default -> {
            }
        }
    }

    private static void mark(SpriteBatch batch, Mark mark, double x, double y, double radius) {
        batch.add(SpriteBatch.Layer.FRONT, frameTex("marks"), mark.ordinal(), STRIP_FRAMES, x, y, radius, 0, 1f, 1f, 1f, 1f);
    }

    public static void drawMark(GuiGraphics graphics, Mark mark, double centerX, double centerY, double radius) {
        draw(graphics, frameTex("marks"), mark.ordinal(), STRIP_FRAMES, centerX, centerY, radius);
    }

    public static void draw(GuiGraphics graphics, ResourceLocation texture, double centerX, double centerY, double radius) {
        draw(graphics, texture, 0, 1, centerX, centerY, radius);
    }

    public static void draw(GuiGraphics graphics, ResourceLocation texture, int frame, int frames, double centerX, double centerY,
                             double radius) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - radius, centerY - radius, 0);
        float scale = (float) (2 * radius / TEXTURE_SIZE);
        graphics.pose().scale(scale, scale, 1f);
        graphics.blit(texture, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE, frame * TEXTURE_SIZE, 0, TEXTURE_SIZE, TEXTURE_SIZE,
                frames * TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.pose().popPose();
    }
}
