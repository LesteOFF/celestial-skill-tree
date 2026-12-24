package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.LineBatch;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.render.Shapes;
import dev.lesteoff.celestialskilltree.client.render.SpriteBatch;
import dev.lesteoff.celestialskilltree.client.render.TreeImageRenderer;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.client.screen.CameraGlide;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import dev.lesteoff.celestialskilltree.client.screen.NodeState;
import dev.lesteoff.celestialskilltree.client.screen.SkillTooltips;
import dev.lesteoff.celestialskilltree.client.screen.TooltipPanel;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.EntryTemplates;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class EditorScreen extends Screen implements PropertyPanel.Host, ClassListPanel.Host {
    enum Tool { MOVE, LINK }

    private record MapPick(String nodeId, Supplier<Set<String>> chosen, Consumer<String> toggle) {
    }

    private static final double FIT_MARGIN = 40;
    private static final double MAX_FIT_ZOOM = 1.0;
    private static final double HIT_MARGIN = 2;
    private static final double EDGE_HIT = 4;
    private static final double CURVE_HANDLE_RADIUS = 5.5;
    private static final double CURVE_HANDLE_HIT = 9.0;
    private static final int CURVE_PREVIEW_STEPS = 24;
    private static final int CURVE_HANDLE_FILL = 0xFF141824;
    private static final double DRAG_THRESHOLD = 3;
    private static final double GRID = 10;
    private static final long MESSAGE_MILLIS = 4000;
    private static final int TOP_BAR = 22;
    private static final int PLAYER_PREVIEW_WIDTH = 200;
    private static final int STATUS_BAR = 14;
    private static final int BAR_BUTTON = 18;
    private static final int BAR_PAD = 2;
    private static final int BAR_GAP = 1;
    private static final int BAR_SEPARATOR = 9;
    private static final int TITLE_GAP = 6;
    private static final int COMPACT_BAR = 560;
    private static final int MIN_ZOOM_STEPS = 1;
    private static final int DRAFT_SAVE_TICKS = 60 * 20;
    private static final int SHORT_SCREEN = 300;
    private static final int NARROW_SCREEN = 600;
    private static final int ACTION_SIZE = 18;
    private static final int MIN_ACTION_SIZE = 8;
    private static final int EDITED_MARK = 4;
    private static final String HINT_SEPARATOR = " · ";
    private static final String CRUMB_SEPARATOR = " › ";
    private static final int HINT_PAD = 8;
    private static final int TOAST_HEIGHT = 16;
    private static final int CHIP_PAD = 5;
    private static final int STATUS_GAP = 10;
    private static final int BOX_FILL = 0x284C8DFF;
    private static final int BOX_BORDER = 0xC04C8DFF;
    private static final long DOUBLE_CLICK_MILLIS = 350;
    private static final int AWAY = -1;

    private record ReportKey(int version, Object issues, Object report, Object result, Object graph) {
    }

    final Camera camera = new Camera();
    private boolean classesOpen;
    private final CameraGlide glide = new CameraGlide();
    private final SpriteBatch sprites = new SpriteBatch();
    private final PropertyPanel properties = new PropertyPanel(this);
    final ClassListPanel classList = new ClassListPanel(this);
    final ReportPanel report = new ReportPanel(this::followReportLine, operation -> apply(operation, true));
    private final List<IconButton> barButtons = new ArrayList<>();
    private final List<Integer> barSeparators = new ArrayList<>();
    private IconButton moveTool;
    private IconButton linkTool;
    private IconButton undoTool;
    private IconButton redoTool;
    private IconButton classesToggle;
    private int barToolsLeft;
    private int chipLeft;
    private int chipRight;
    int freeTop;
    int freeBottom;
    private int mouseAtX;
    private int mouseAtY;
    private int problemsLeft;
    private int problemsRight;
    private ReportKey reportKey;
    private IconButton linkAction;
    private IconButton deleteAction;
    private SkillGraphSnapshot dragBase;
    private Vec2 dragShownAt;
    private SkillGraphSnapshot dragShown;
    private EditorPreview preview;
    private SkillGraphSnapshot served;
    private Tool tool = Tool.MOVE;
    final Selection selection = new Selection();
    private String inspectedNode;
    EdgePair selectedEdge;
    private EdgePair editingCurveEdge;
    private Vec2 curveHandle1;
    private Vec2 curveHandle2;
    private int dragCurveHandle = -1;
    private String linkFrom;
    private MapPick mapPick;
    private String hoverNode;
    private String dragNode;
    private Vec2 grabbedAt;
    private String dragImage;
    private Vec2 dragAt;
    private final ImageHandles imageHandles = new ImageHandles();
    private boolean pressed;
    private boolean moved;
    private boolean boxSelecting;
    private boolean spaceHeld;
    private double pressX;
    private double pressY;
    private EditorPopup picker;
    private String iconPreview;
    private ContextMenu menu;
    private UUID awaitedResult;
    private int ticksSinceDraft;
    private Component message;
    private long messageUntil;
    boolean cameraPlaced;
    private IconButton applyButton;
    private EditorTour tour;
    private IconButton discardButton;
    private IconButton moreButton;
    private boolean structuralChange;
    private String lastClickNode;
    private long lastClickMillis;

    public EditorScreen() {
        super(EditorGui.text("title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public EditorDocument document() {
        return EditorState.document().orElseThrow();
    }

    @Override
    public Font font() {
        return font;
    }

    @Override
    protected void init() {
        EditorState.listen(this::onStateChanged);
        EditorState.pendingApply().ifPresent(pending -> awaitedResult = pending);
        camera.setViewport(0, 0, width, height);
        closePicker();
        menu = null;
        layoutTools();
        classList.init();
        layoutPanels();
        properties.rebuild();
        if (tour == null && !ClientConfig.EDITOR_TOUR_SEEN.get()) {
            startTour();
        }
    }

    void startTour() {
        tour = new EditorTour(List.of(
                new EditorTour.Stop(EditorGui.text("tour.map"), () -> (freeLeft() + propertiesLeft() - EditorTour.WIDTH) / 2, () -> height / 2 - 40),
                new EditorTour.Stop(EditorGui.text("tour.inspector"), () -> propertiesLeft() - EditorTour.WIDTH - EditorGui.EDGE, () -> TOP_BAR + 40),
                new EditorTour.Stop(EditorGui.text("tour.apply"), () -> width - EditorTour.WIDTH - EditorGui.EDGE, () -> TOP_BAR + EditorGui.GAP)),
                EditorGui::popup, this::endTour);
    }

    void endTour() {
        tour = null;
        ClientConfig.EDITOR_TOUR_SEEN.set(true);
        ClientConfig.SPEC.save();
    }

    void nextTourStop() {
        if (tour != null) {
            tour.next();
        }
    }

    boolean hasTour() {
        return tour != null;
    }

    private void layoutTools() {
        barButtons.forEach(this::removeWidget);
        barButtons.clear();
        barSeparators.clear();
        int y = (TOP_BAR - BAR_BUTTON) / 2;
        classesToggle = barTool(BAR_PAD, y, EditorIcons.PANEL_LEFT, "tool.classes", this::toggleClasses);
        boolean compact = width < COMPACT_BAR;
        Component applyLabel = EditorGui.text("apply");
        int applyWidth = Math.max(IconButton.labelledWidth(font, applyLabel), IconButton.labelledWidth(font, EditorGui.text("applying")));
        int x = width - BAR_PAD - applyWidth;
        applyButton = barButton(new IconButton(x, y, applyWidth, BAR_BUTTON, IconButton.Icon.sprite(EditorIcons.CHECK), applyLabel,
                pressed -> apply()).centered().style(IconButton.Style.PRIMARY));
        Component discardLabel = EditorGui.text("discard");
        int discardWidth = compact ? BAR_BUTTON : IconButton.labelledWidth(font, discardLabel);
        x -= EditorGui.GAP + discardWidth;
        discardButton = barButton(new IconButton(x, y, discardWidth, BAR_BUTTON, IconButton.Icon.sprite(EditorIcons.CLOSE), discardLabel,
                pressed -> confirmDiscard()).centered().style(IconButton.Style.GHOST));
        discardButton.setTooltip(Tooltip.create(discardLabel));
        int chipWidth = compact ? 0 : font.width(EditorGui.text("state.dirty")) + 2 * CHIP_PAD;
        chipRight = x - TITLE_GAP;
        chipLeft = chipRight - chipWidth;
        x = compact ? x - TITLE_GAP : chipLeft - TITLE_GAP;
        moreButton = barTool(x -= BAR_BUTTON, y, EditorIcons.MORE, "tool.more", this::openMoreMenu);
        x = separator(x);
        redoTool = barTool(x -= BAR_BUTTON, y, EditorIcons.REDO, "tool.redo", this::redo);
        undoTool = barTool(x -= BAR_BUTTON + BAR_GAP, y, EditorIcons.UNDO, "tool.undo", this::undo);
        x = separator(x);
        int addX = x - BAR_BUTTON;
        barTool(x -= BAR_BUTTON, y, EditorIcons.PLUS, "tool.add", () -> openAddMenu(addX, TOP_BAR));
        linkTool = barTool(x -= BAR_BUTTON + BAR_GAP, y, EditorIcons.LINK, "tool.link", () -> chooseTool(Tool.LINK));
        moveTool = barTool(x -= BAR_BUTTON + BAR_GAP, y, EditorIcons.MOVE, "tool.move", () -> chooseTool(Tool.MOVE));
        barToolsLeft = x;
        linkAction = addRenderableWidget(nodeAction(EditorIcons.LINK, "action.link", () -> {
            chooseTool(Tool.LINK);
            linkFrom = selection.primary().orElse(null);
        }));
        deleteAction = addRenderableWidget(nodeAction(EditorIcons.TRASH, "action.delete", this::deleteSelection));
        refreshButtons();
    }

    private int separator(int x) {
        int middle = x - BAR_SEPARATOR / 2 - 1;
        barSeparators.add(middle);
        return x - BAR_SEPARATOR;
    }

    private IconButton barButton(IconButton button) {
        barButtons.add(addRenderableWidget(button));
        return button;
    }

    private IconButton barTool(int x, int y, ResourceLocation icon, String key, Runnable action) {
        IconButton button = new IconButton(x, y, BAR_BUTTON, BAR_BUTTON, IconButton.Icon.sprite(icon), EditorGui.text(key), pressed -> action.run())
                .style(IconButton.Style.GHOST);
        button.setTooltip(Tooltip.create(EditorGui.text(key + ".hint")));
        return barButton(button);
    }

    private IconButton nodeAction(ResourceLocation icon, String key, Runnable action) {
        IconButton button = IconButton.square(ACTION_SIZE, icon, EditorGui.text(key), pressed -> action.run()).style(IconButton.Style.SECONDARY);
        button.setTooltip(Tooltip.create(EditorGui.text(key)));
        button.visible = false;
        return button;
    }

    private void openMoreMenu() {
        openMenuUnder(moreButton, List.of(
                new ContextMenu.Item(EditorIcons.PANEL_RIGHT, EditorGui.text(properties.isHidden() ? "menu.show_inspector" : "menu.hide_inspector"),
                        this::toggleInspector),
                new ContextMenu.Item(EditorIcons.HELP, EditorGui.text("tool.shortcuts"), this::openShortcuts),
                new ContextMenu.Item(EditorIcons.RELOAD, EditorGui.text("tool.reload"), this::requestReload, !busy())));
    }

    private void openMenuUnder(IconButton button, List<ContextMenu.Item> items) {
        openMenu(items, button.getX(), button.getY() + button.getHeight() + 2);
    }

    private void toggleClasses() {
        classesOpen = !classesOpen;
        layoutPanels();
    }

    private void toggleInspector() {
        properties.setHidden(!properties.isHidden());
        layoutPanels();
    }

    private void toggleReport() {
        report.toggle();
        layoutPanels();
    }

    int propertiesLeft() {
        return properties.isOpen() ? width - PropertyPanel.widthFor(width) : width;
    }

    void layoutPanels() {
        int panelHeight = height - TOP_BAR - STATUS_BAR;
        classList.bounds(0, TOP_BAR, ClassListPanel.widthFor(width), panelHeight, classesOpen && !(narrow() && properties.isOpen()));
        properties.bounds(width - PropertyPanel.widthFor(width), TOP_BAR, PropertyPanel.widthFor(width), panelHeight);
        int mapLeft = freeLeft();
        report.bounds(mapLeft, height - STATUS_BAR, propertiesLeft() - mapLeft, height < SHORT_SCREEN ? 2 : 5);
        freeTop = TOP_BAR;
        freeBottom = height - STATUS_BAR - (report.isOpen() ? report.height() : 0);
    }

    private boolean narrow() {
        return width < NARROW_SCREEN;
    }

    int freeLeft() {
        return classList.isVisible() ? classList.width() : 0;
    }

    @Override
    public void focusOn(Vec2 position) {
        double freeX = (freeLeft() + propertiesLeft() - EditorGui.GAP) / 2.0;
        double freeY = (freeTop + freeBottom) / 2.0;
        glide.to(camera, new Vec2(position.x() + (camera.vcx() - freeX) / camera.zoomValue(),
                position.y() + (camera.vcy() - freeY) / camera.zoomValue()));
    }

    void reloaded() {
        awaitedResult = null;
        classList.cancelRename();
        cancelCurveEdit();
        selectedEdge = null;
        linkFrom = null;
        mapPick = null;
        preview = null;
        structuralChange = true;
        flash(EditorGui.text("reloaded"));
    }

    private void onStateChanged() {
        EditorState.lastResult().filter(result -> result.requestId().equals(awaitedResult)).ifPresent(result -> {
            flash(resultText(result));
            if (!result.ok()) {
                awaitedResult = null;
                report.show();
                layoutPanels();
                if (result.errors().contains(EditorSessions.STALE)) {
                    offerApplyOver();
                }
            }
        });
    }

    private static Component resultText(Payloads.EditorResult result) {
        if (result.ok()) {
            return EditorGui.text("applied");
        }
        return result.requestId().equals(Payloads.EditorReload.REQUEST_ID) ? Component.translatable(EditorSessions.BROKEN_FILES)
                : EditorGui.text("apply_failed", result.errors().size());
    }

    private boolean busy() {
        return EditorState.pendingApply().isPresent();
    }

    SkillGraphSnapshot graph() {
        SkillGraphSnapshot current = ClientSkillState.graph().orElse(null);
        if (preview == null || current != served) {
            served = current;
            preview = current == null ? null : new EditorPreview(current);
        }
        return preview == null ? null : preview.graph(document());
    }

    private SkillGraphSnapshot shownGraph() {
        SkillGraphSnapshot graph = graph();
        if (graph == null || dragNode == null || dragAt == null || !graph.contains(dragNode)) {
            return graph;
        }
        if (graph != dragBase || !dragAt.equals(dragShownAt)) {
            Vec2 origin = graph.nodes().get(dragNode).position();
            double dx = dragAt.x() - origin.x();
            double dy = dragAt.y() - origin.y();
            List<SkillNodeDefinition> nodes = graph.nodes().values().stream()
                    .map(node -> selection.contains(node.id())
                            ? node.withPosition(new Vec2(node.position().x() + dx, node.position().y() + dy))
                            : node)
                    .toList();
            List<SkillConnection> connections = graph.connections().stream()
                    .map(link -> selection.contains(link.a()) && selection.contains(link.b()) ? shifted(link, dx, dy) : link)
                    .toList();
            dragShown = new SkillGraphSnapshot(graph.treeId(), nodes, connections, graph.sectors(),
                    List.copyOf(graph.exclusiveGroups().values()), graph.startView(), graph.images());
            dragBase = graph;
            dragShownAt = dragAt;
        }
        return dragShown;
    }

    private static SkillConnection shifted(SkillConnection link, double dx, double dy) {
        List<Vec2> points = link.points().stream().map(point -> new Vec2(point.x() + dx, point.y() + dy)).toList();
        return new SkillConnection(link.id(), link.a(), link.b(), link.directed(), link.style(), points, link.bridge(), link.corridor(),
                link.hidden());
    }

    @Override
    public void tick() {
        super.tick();
        if (EditorState.document().isEmpty()) {
            onClose();
            return;
        }
        if (++ticksSinceDraft >= DRAFT_SAVE_TICKS) {
            ticksSinceDraft = 0;
            EditorState.saveDraft();
        }
        if (structuralChange) {
            structuralChange = false;
            refreshPanel();
        }
        refreshButtons();
        refreshReport();
    }

    private void refreshPanel() {
        boolean stale = properties.showsGroup();
        SkillGraphSnapshot graph = graph();
        if (graph != null) {
            selection.retainValid(graph.nodes().keySet());
            stale |= inspectedNode != null && !graph.contains(inspectedNode);
            if (imageHandles.selectedId() != null
                    && graph.images().stream().noneMatch(img -> img.id().equals(imageHandles.selectedId()))) {
                imageHandles.clear();
                stale |= inspectedNode == null;
            }
        }
        if (stale) {
            inspectSelection();
        } else if (inspectedNode != null) {
            refreshInspected();
        } else if (imageHandles.selectedId() != null) {
            inspectImage(imageHandles.selectedId());
        } else {
            properties.rebuild();
        }
    }

    void refreshReport() {
        SkillGraphSnapshot graph = graph();
        if (preview == null || graph == null) {
            return;
        }
        Optional<Payloads.EditorResult> result = EditorState.resultForTheseEdits();
        ReportKey key = new ReportKey(document().version(), preview.issues(document()), preview.report(), result.orElse(null), graph);
        if (key.equals(reportKey)) {
            return;
        }
        reportKey = key;
        int before = report.height();
        report.lines(ReportLines.of(document(), preview, graph, result));
        if (report.height() != before) {
            layoutPanels();
        }
    }

    private void refreshButtons() {
        if (applyButton == null || EditorState.document().isEmpty()) {
            return;
        }
        int changes = document().changedCount();
        boolean localErrors = preview != null && preview.hasLocalErrors(document(), false);
        boolean ready = changes > 0 && !busy() && !localErrors;
        applyButton.setMessage(EditorGui.text(busy() ? "applying" : "apply"));
        applyButton.active = ready;
        applyButton.choose(ready);
        applyButton.setTooltip(localErrors ? Tooltip.create(EditorGui.text("apply_blocked")) : null);
        discardButton.active = changes > 0 && !busy();
        moveTool.choose(tool == Tool.MOVE);
        linkTool.choose(tool == Tool.LINK);
        classesToggle.choose(classesOpen);
        undoTool.active = document().canUndo();
        redoTool.active = document().canRedo();
    }

    private void placeCamera(SkillGraphSnapshot graph) {
        if (cameraPlaced) {
            return;
        }
        camera.fit(graph.minX(), graph.minY(), graph.maxX(), graph.maxY(), FIT_MARGIN);
        camera.zoomAt(camera.vcx(), camera.vcy(), 1.0, 0.0, MAX_FIT_ZOOM);
        cameraPlaced = true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        BackgroundRenderer.render(graphics, width, height, camera.centerX(), camera.centerY(), Util.getMillis() / 1000.0);
        graphics.fill(0, 0, width, height, EditorGui.CANVAS_SCRIM);
        SkillGraphSnapshot graph = shownGraph();
        if (graph == null || EditorState.document().isEmpty()) {
            graphics.drawCenteredString(font, EditorGui.text("waiting"), width / 2, height / 2, Palette.textDim());
            return;
        }
        placeCamera(graph);
        hoverNode = overlayAt(mouseX, mouseY) ? null : nodeAt(graph, mouseX, mouseY);
        List<TreeImage> shownImages = imageHandles.applyPreview(graph.images());
        TreeImageRenderer.render(graphics, font, shownImages, camera);
        GraphRenderer.edges(graphics, graph, camera, id -> NodeState.AVAILABLE, Set.of(), null, GraphRenderer.Fade.NONE, true);
        GraphRenderer.portalLinks(graphics, graph, camera, selection.primary().orElse(null), GraphRenderer.Fade.NONE, Util.getMillis() / 1000.0);
        renderSelectedEdge(graphics, graph);
        double time = Util.getMillis() / 1000.0;
        Set<String> chosen = mapPick == null ? Set.of() : mapPick.chosen().get();
        for (SkillNodeDefinition node : graph.nodes().values()) {
            boolean focused = selection.contains(node.id()) || node.id().equals(hoverNode);
            boolean marked = node.id().equals(linkFrom) || chosen.contains(node.id());
            GraphRenderer.node(sprites, withIconPreview(node), camera, NodeState.AVAILABLE, true, focused, marked, false, false,
                    GraphRenderer.Ranks.NONE, GraphRenderer.Fade.NONE, time);
        }
        sprites.draw(graphics);
        renderCurveEditor(graphics, graph, mouseX, mouseY);
        imageHandles.render(graphics, font, graph.images(), camera, mouseX, mouseY);
        renderEdited(graphics, graph);
        renderLinkBand(graphics, graph, mouseAtX, mouseAtY);
        renderSelectionBox(graphics, mouseX, mouseY);
        renderPanels(graphics, mouseX, mouseY);
    }

    private void renderSelectionBox(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!boxSelecting) {
            return;
        }
        int x0 = (int) Math.round(Math.min(pressX, mouseX));
        int y0 = (int) Math.round(Math.min(pressY, mouseY));
        int x1 = (int) Math.round(Math.max(pressX, mouseX));
        int y1 = (int) Math.round(Math.max(pressY, mouseY));
        if (x1 > x0 && y1 > y0) {
            graphics.fill(x0, y0, x1, y1, BOX_FILL);
            graphics.renderOutline(x0, y0, x1 - x0, y1 - y0, BOX_BORDER);
        }
    }

    private void renderEdited(GuiGraphics graphics, SkillGraphSnapshot graph) {
        for (String id : document().editedNodes()) {
            graph.node(id).ifPresent(node -> {
                double radius = GraphRenderer.screenRadius(node, camera);
                int x = (int) (camera.toScreenX(node.position().x()) - radius * 0.75) - EDITED_MARK / 2;
                int y = (int) (camera.toScreenY(node.position().y()) - radius * 0.75) - EDITED_MARK / 2;
                graphics.fill(x - 1, y - 1, x + EDITED_MARK + 1, y + EDITED_MARK + 1, EditorGui.BG);
                graphics.fill(x, y, x + EDITED_MARK, y + EDITED_MARK, EditorGui.ACCENT);
            });
        }
    }

    private void renderLinkBand(GuiGraphics graphics, SkillGraphSnapshot graph, int mouseX, int mouseY) {
        if (tool != Tool.LINK || linkFrom == null) {
            return;
        }
        graph.node(linkFrom).ifPresent(node -> {
            LineBatch line = new LineBatch(graphics);
            line.segment(camera.toScreenX(node.position().x()), camera.toScreenY(node.position().y()), mouseX, mouseY,
                    GraphRenderer.edgeWidth(camera) + 1f, EditorGui.ACCENT);
            line.draw();
        });
    }

    private void placeNodeActions() {
        SkillGraphSnapshot graph = EditorState.document().isPresent() ? graph() : null;
        Optional<SkillNodeDefinition> node = graph == null || selection.size() != 1 || pressed
                ? Optional.empty()
                : selection.primary().flatMap(graph::node);
        List<IconButton> shown = new ArrayList<>();
        node.ifPresent(selected -> {
            shown.add(linkAction);
            shown.add(deleteAction);
        });
        List.of(linkAction, deleteAction).forEach(button -> button.visible = false);
        if (node.isEmpty()) {
            return;
        }
        SkillNodeDefinition selected = node.get();
        double radius = GraphRenderer.screenRadius(selected, camera);
        int size = (int) Math.max(MIN_ACTION_SIZE, Math.min(ACTION_SIZE, Math.round(radius)));
        int total = shown.size() * (size + 2) - 2;
        int x = (int) camera.toScreenX(selected.position().x()) - total / 2;
        int y = (int) (camera.toScreenY(selected.position().y()) + radius) + 4;
        if (overlayAt(x, y) || overlayAt(x + total, y + size) || y + size > height || x < 0 || x + total > width) {
            return;
        }
        for (IconButton button : shown) {
            button.setX(x);
            button.setY(y);
            button.setWidth(size);
            button.setHeight(size);
            button.visible = true;
            x += size + 2;
        }
    }

    private void renderPanels(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTopBar(graphics);
        renderStatusBar(graphics);
        classList.render(graphics, mouseX, mouseY);
        if (properties.isOpen()) {
            properties.render(graphics, mouseX, mouseY);
        }
        report.render(graphics, font, mouseX, mouseY);
        renderModeHint(graphics);
        renderToast(graphics);
    }

    private void renderSelectedEdge(GuiGraphics graphics, SkillGraphSnapshot graph) {
        if (selectedEdge == null || selectedEdge.equals(editingCurveEdge)
                || !graph.contains(selectedEdge.a()) || !graph.contains(selectedEdge.b())) {
            return;
        }
        Optional<SkillConnection> connection = findConnection(graph, selectedEdge);
        if (connection.isEmpty()) {
            return;
        }
        List<Vec2> points = GraphRenderer.pathPoints(graph, connection.get());
        LineBatch line = new LineBatch(graphics);
        float width = GraphRenderer.edgeWidth(camera) + 2f;
        for (int i = 0; i < points.size() - 1; i++) {
            line.segment(
                    camera.toScreenX(points.get(i).x()), camera.toScreenY(points.get(i).y()),
                    camera.toScreenX(points.get(i + 1).x()), camera.toScreenY(points.get(i + 1).y()),
                    width, EditorGui.ACCENT);
        }
        line.draw();
    }

    private void renderCurveEditor(GuiGraphics graphics, SkillGraphSnapshot graph, int mouseX, int mouseY) {
        if (editingCurveEdge == null) {
            return;
        }
        if (!graph.contains(editingCurveEdge.a()) || !graph.contains(editingCurveEdge.b())
                || findConnection(graph, editingCurveEdge).isEmpty()) {
            cancelCurveEdit();
            return;
        }
        Vec2 a = graph.nodes().get(editingCurveEdge.a()).position();
        Vec2 b = graph.nodes().get(editingCurveEdge.b()).position();
        LineBatch line = new LineBatch(graphics);
        int tangentColor = Shapes.withAlpha(Palette.PENDING, 0.55);
        line.segment(camera.toScreenX(a.x()), camera.toScreenY(a.y()),
                camera.toScreenX(curveHandle1.x()), camera.toScreenY(curveHandle1.y()), 1.2f, tangentColor);
        line.segment(camera.toScreenX(b.x()), camera.toScreenY(b.y()),
                camera.toScreenX(curveHandle2.x()), camera.toScreenY(curveHandle2.y()), 1.2f, tangentColor);
        List<Vec2> points = CubicBezier.sample(a, curveHandle1, curveHandle2, b, CURVE_PREVIEW_STEPS);
        float curveWidth = GraphRenderer.edgeWidth(camera) + 1.5f;
        for (int i = 0; i < points.size() - 1; i++) {
            line.segment(
                    camera.toScreenX(points.get(i).x()), camera.toScreenY(points.get(i).y()),
                    camera.toScreenX(points.get(i + 1).x()), camera.toScreenY(points.get(i + 1).y()),
                    curveWidth, Palette.GOLD);
        }
        int hovered = dragCurveHandle >= 0 ? dragCurveHandle : curveHandleAt(mouseX, mouseY);
        drawCurveHandle(line, curveHandle1, hovered == 0);
        drawCurveHandle(line, curveHandle2, hovered == 1);
        line.draw();
    }

    private void drawCurveHandle(LineBatch line, Vec2 handle, boolean active) {
        double sx = camera.toScreenX(handle.x());
        double sy = camera.toScreenY(handle.y());
        Shapes.fillCircle(line, sx, sy, CURVE_HANDLE_RADIUS, CURVE_HANDLE_FILL);
        Shapes.outlineCircle(line, sx, sy, CURVE_HANDLE_RADIUS, active ? 2.2f : 1.6f,
                active ? Palette.GOLD : Palette.PENDING);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mouseAtX = mouseX;
        mouseAtY = mouseY;
        glide.step(camera);
        placeNodeActions();
        boolean covered = popupAt(mouseX, mouseY);
        super.render(graphics, covered ? AWAY : mouseX, covered ? AWAY : mouseY, partialTick);
        renderOverlays(graphics, mouseX, mouseY, partialTick);
    }

    private void renderTopBar(GuiGraphics graphics) {
        graphics.fill(0, 0, width, TOP_BAR, EditorGui.PANEL);
        graphics.fill(0, TOP_BAR - 1, width, TOP_BAR, EditorGui.LINE);
        int textY = (TOP_BAR - font.lineHeight) / 2 + 1;
        int x = BAR_PAD + BAR_BUTTON + TITLE_GAP;
        int room = barToolsLeft - TITLE_GAP - x;
        Component title = EditorGui.text("status");
        graphics.drawString(font, EditorGui.clip(font, title.getString(), Math.max(0, room)), x, textY, EditorGui.TEXT, false);
        x += font.width(title) + TITLE_GAP;
        String crumb = fitted(breadcrumb(), barToolsLeft - TITLE_GAP - x);
        if (!crumb.isEmpty() && x < barToolsLeft) {
            graphics.drawString(font, crumb, x, textY, EditorGui.MUTED, false);
        }
        int separatorTop = (TOP_BAR - BAR_SEPARATOR - 2) / 2;
        barSeparators.forEach(middle -> graphics.fill(middle, separatorTop, middle + 1, separatorTop + BAR_SEPARATOR + 2, EditorGui.FIELD_BORDER));
        renderChangeChip(graphics, textY);
    }

    private String breadcrumb() {
        SkillGraphSnapshot graph = graph();
        if (graph == null || inspectedNode == null) {
            return "";
        }
        return graph.node(inspectedNode).map(node -> {
            String home = HandTreeAssembler.NO_CLASS.equals(node.sector())
                    ? EditorGui.text("no_class").getString()
                    : Labels.of(EffectSchema.Kind.CLASS, node.sector(), document());
            return home + CRUMB_SEPARATOR + EditorGui.readable(node.nameKey()).getString();
        }).orElse("");
    }

    private void renderChangeChip(GuiGraphics graphics, int textY) {
        if (chipRight <= chipLeft) {
            return;
        }
        int changes = document().changedCount();
        Component text = EditorGui.text(busy() ? "applying" : changes > 0 ? "state.dirty" : "state.clean");
        int chipWidth = font.width(text) + 2 * CHIP_PAD;
        int left = chipRight - chipWidth;
        graphics.drawString(font, text, left + CHIP_PAD, textY, changes > 0 || busy() ? EditorGui.DIM : EditorGui.FAINT, false);
    }

    private void renderStatusBar(GuiGraphics graphics) {
        int top = height - STATUS_BAR;
        graphics.fill(0, top, width, height, EditorGui.PANEL);
        graphics.fill(0, top, width, top + 1, EditorGui.LINE);
        int textY = top + (STATUS_BAR - font.lineHeight) / 2 + 1;
        int x = BAR_PAD + 2;
        x = statusText(graphics, Math.round(camera.zoomValue() * 100) + "%", x, textY, EditorGui.MUTED);
        SkillGraphSnapshot graph = graph();
        if (graph != null) {
            x = statusText(graphics, EditorGui.text("status.skills", graph.nodes().size()).getString(), x, textY, EditorGui.MUTED);
        }
        long errors = report.errors();
        Component problems = errors > 0 ? EditorGui.text("status.problems", errors) : EditorGui.text("status.ok");
        problemsLeft = x;
        x = statusText(graphics, problems.getString(), x, textY, errors > 0 ? EditorGui.WARN : EditorGui.OK);
        problemsRight = x - STATUS_GAP;
        String hint = fitted(hint().getString(), width - BAR_PAD - x);
        graphics.drawString(font, hint, width - BAR_PAD - font.width(hint), textY, EditorGui.FAINT, false);
    }

    private int statusText(GuiGraphics graphics, String text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, false);
        return x + font.width(text) + STATUS_GAP;
    }

    private void renderModeHint(GuiGraphics graphics) {
        if (tool != Tool.LINK && mapPick == null && editingCurveEdge == null && imageHandles.mode() == ImageHandles.Mode.NONE) {
            return;
        }
        pill(graphics, hint().getString(), freeTop + EditorGui.GAP + 2);
    }

    private void renderToast(GuiGraphics graphics) {
        if (message == null || Util.getMillis() >= messageUntil) {
            return;
        }
        pill(graphics, message.getString(), freeBottom - TOAST_HEIGHT - EditorGui.GAP - 2);
    }

    private void pill(GuiGraphics graphics, String text, int y) {
        int left = freeLeft();
        int right = propertiesLeft();
        String shown = fitted(text, right - left - 4 * HINT_PAD);
        if (shown.isEmpty()) {
            return;
        }
        int pillWidth = font.width(shown) + 2 * HINT_PAD;
        int x = (left + right - pillWidth) / 2;
        EditorGui.popup(graphics, x, y, pillWidth, TOAST_HEIGHT);
        graphics.drawString(font, shown, x + HINT_PAD, y + (TOAST_HEIGHT - font.lineHeight) / 2 + 1, EditorGui.TEXT, false);
    }

    private String fitted(String text, int room) {
        String shown = text;
        while (font.width(shown) > room && shown.contains(HINT_SEPARATOR)) {
            shown = shown.substring(0, shown.lastIndexOf(HINT_SEPARATOR));
        }
        return font.width(shown) > room ? EditorGui.clip(font, shown, Math.max(0, room)) : shown;
    }

    private Component hint() {
        if (busy()) {
            return EditorGui.text("applying");
        }
        if (getFocused() instanceof EditBox) {
            return EditorGui.text("hint.typing");
        }
        if (mapPick != null) {
            return EditorGui.text("hint.pick_skills", mapPick.chosen().get().size());
        }
        if (editingCurveEdge != null) {
            return EditorGui.text("hint.curve");
        }
        if (imageHandles.mode() == ImageHandles.Mode.RESIZE) {
            return EditorGui.text("hint.image_resize");
        }
        if (imageHandles.mode() == ImageHandles.Mode.ROTATE) {
            return EditorGui.text("hint.image_rotate");
        }
        if (pressed && moved && dragNode != null) {
            return EditorGui.text("hint.drag");
        }
        if (tool == Tool.LINK) {
            return EditorGui.text(linkFrom == null ? "hint.link_first" : "hint.link_second");
        }
        if (selectedEdge != null) {
            return EditorGui.text("hint.edge");
        }
        return EditorGui.text(hoverNode != null ? "hint.node" : "hint.idle");
    }

    private void renderOverlays(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, EditorGui.PANEL_LAYER);
        if (menu != null) {
            menu.render(graphics, font, mouseX, mouseY);
        }
        if (picker != null) {
            picker.render(graphics, font, mouseX, mouseY, partialTick);
        }
        if (hoverNode != null && picker == null && menu == null && !pressed && tour == null) {
            renderNodeTooltip(graphics, mouseX, mouseY);
        }
        if (tour != null) {
            tour.render(graphics, font, width, height, mouseX, mouseY);
        }
        properties.playerPreviewNode().flatMap(id -> shownGraph() == null ? Optional.empty() : shownGraph().node(id))
                .ifPresent(node -> renderPlayerTooltip(graphics, node, mouseX, mouseY));
        graphics.pose().popPose();
    }

    private void renderPlayerTooltip(GuiGraphics graphics, SkillNodeDefinition node, int mouseX, int mouseY) {
        ClientSkillState.state().ifPresent(state -> TooltipPanel.render(graphics, minecraft.font,
                SkillTooltips.build(shownGraph(), state, List.of(), node, NodeState.AVAILABLE, 0, Optional.empty(), false),
                PLAYER_PREVIEW_WIDTH, mouseX, mouseY));
    }

    private void renderNodeTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        SkillGraphSnapshot graph = graph();
        graph.node(hoverNode).ifPresent(node -> {
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(EditorGui.readable(node.nameKey()).getVisualOrderText());
            lines.add(Component.literal(kindOf(node)).withStyle(style -> style.withColor(Palette.HEADING)).getVisualOrderText());
            if (document().editedNodes().contains(node.id())) {
                lines.add(EditorGui.text("edited").withStyle(style -> style.withColor(Palette.GOLD)).getVisualOrderText());
            }
            lines.add(EditorGui.text("tooltip.actions").withStyle(style -> style.withColor(Palette.textDim())).getVisualOrderText());
            lines.add(Component.literal(node.id()).withStyle(style -> style.withColor(Palette.textDim())).getVisualOrderText());
            TooltipPanel.render(graphics, font, lines, mouseX, mouseY, propertiesLeft() - EditorGui.GAP);
        });
    }

    private String kindOf(SkillNodeDefinition node) {
        String kind = Labels.value(node.type().name().toLowerCase(Locale.ROOT));
        String home = HandTreeAssembler.NO_CLASS.equals(node.sector())
                ? EditorGui.text("no_class").getString()
                : Labels.of(EffectSchema.Kind.CLASS, node.sector(), document());
        return kind + " · " + home;
    }

    private boolean popupAt(double mouseX, double mouseY) {
        return (picker != null && picker.contains(mouseX, mouseY)) || (menu != null && menu.contains(mouseX, mouseY));
    }

    private boolean overlayAt(double mouseX, double mouseY) {
        return popupAt(mouseX, mouseY)
                || classList.contains(mouseX, mouseY)
                || properties.contains(mouseX, mouseY)
                || report.contains(mouseX, mouseY)
                || mouseY < TOP_BAR
                || mouseY >= height - STATUS_BAR;
    }

    private String nodeAt(SkillGraphSnapshot graph, double mouseX, double mouseY) {
        return graph.nodes().values().stream()
                .filter(node -> distance(node, mouseX, mouseY) <= GraphRenderer.screenRadius(node, camera) + HIT_MARGIN)
                .min(Comparator.comparingDouble(node -> distance(node, mouseX, mouseY))).map(SkillNodeDefinition::id).orElse(null);
    }

    private double distance(SkillNodeDefinition node, double mouseX, double mouseY) {
        return Math.hypot(mouseX - camera.toScreenX(node.position().x()), mouseY - camera.toScreenY(node.position().y()));
    }

    private Optional<SkillConnection> edgeAt(SkillGraphSnapshot graph, double mouseX, double mouseY) {
        return graph.connections().stream().filter(connection -> !connection.isPortal())
                .filter(connection -> edgeDistance(graph, connection, mouseX, mouseY) <= EDGE_HIT)
                .min(Comparator.comparingDouble(connection -> edgeDistance(graph, connection, mouseX, mouseY)));
    }

    private double edgeDistance(SkillGraphSnapshot graph, SkillConnection connection, double mouseX, double mouseY) {
        List<Vec2> points = GraphRenderer.pathPoints(graph, connection);
        double best = Double.MAX_VALUE;
        for (int i = 0; i < points.size() - 1; i++) {
            double ax = camera.toScreenX(points.get(i).x());
            double ay = camera.toScreenY(points.get(i).y());
            double bx = camera.toScreenX(points.get(i + 1).x());
            double by = camera.toScreenY(points.get(i + 1).y());
            best = Math.min(best, segmentDistance(ax, ay, bx, by, mouseX, mouseY));
        }
        return best;
    }

    private static double segmentDistance(double ax, double ay, double bx, double by, double px, double py) {
        double length = (bx - ax) * (bx - ax) + (by - ay) * (by - ay);
        double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * (bx - ax) + (py - ay) * (by - ay)) / length));
        return Math.hypot(px - (ax + t * (bx - ax)), py - (ay + t * (by - ay)));
    }

    private Optional<SkillConnection> findConnection(SkillGraphSnapshot graph, EdgePair pair) {
        for (SkillConnection connection : graph.connections()) {
            if ((connection.a().equals(pair.a()) && connection.b().equals(pair.b()))
                    || (connection.a().equals(pair.b()) && connection.b().equals(pair.a()))) {
                return Optional.of(connection);
            }
        }
        return Optional.empty();
    }

    private int curveHandleAt(double mouseX, double mouseY) {
        if (editingCurveEdge == null) {
            return -1;
        }
        double d1 = Math.hypot(mouseX - camera.toScreenX(curveHandle1.x()), mouseY - camera.toScreenY(curveHandle1.y()));
        double d2 = Math.hypot(mouseX - camera.toScreenX(curveHandle2.x()), mouseY - camera.toScreenY(curveHandle2.y()));
        if (d1 <= CURVE_HANDLE_HIT && d1 <= d2) {
            return 0;
        }
        return d2 <= CURVE_HANDLE_HIT ? 1 : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (busy()) {
            return true;
        }
        if (tour != null && tour.click(mouseX, mouseY)) {
            return true;
        }
        if (picker != null) {
            if (!picker.contains(mouseX, mouseY)) {
                closePicker();
            } else {
                picker.click(mouseX, mouseY);
            }
            return true;
        }
        if (menu != null) {
            ContextMenu open = menu;
            menu = null;
            open.click(mouseX, mouseY);
            return true;
        }
        if (classList.isRenaming() && !classList.renameContains(mouseX, mouseY)) {
            classList.commitRename();
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (mouseX >= problemsLeft && mouseX < problemsRight && mouseY >= height - STATUS_BAR) {
            toggleReport();
            return true;
        }
        if (getFocused() != null) {
            setFocused(null);
            document().endTyping();
        }
        if (classList.click(mouseX, mouseY, button)) {
            return true;
        }
        if (report.click(mouseX, mouseY) || properties.click(mouseX, mouseY, button) || overlayAt(mouseX, mouseY)) {
            return true;
        }
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            mapPick = null;
            openContextMenu(graph, mouseX, mouseY);
            return true;
        }
        if (editingCurveEdge != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int handle = curveHandleAt(mouseX, mouseY);
            if (handle >= 0) {
                dragCurveHandle = handle;
                pressed = true;
                moved = false;
                pressX = mouseX;
                pressY = mouseY;
                return true;
            }
        }
        boolean grabs = tool == Tool.MOVE && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !spaceHeld && mapPick == null;
        if (grabs) {
            int imageHandle = imageHandles.handleAt(unlockedImages(graph), camera, mouseX, mouseY);
            if (imageHandle >= 0) {
                imageHandles.beginHandleDrag(graph.images(), imageHandle);
                pressed = true;
                moved = false;
                pressX = mouseX;
                pressY = mouseY;
                return true;
            }
        }
        pressed = true;
        moved = false;
        boxSelecting = false;
        pressX = mouseX;
        pressY = mouseY;
        dragNode = grabs ? nodeAt(graph, mouseX, mouseY) : null;
        grabbedAt = new Vec2(camera.toTreeX(mouseX), camera.toTreeY(mouseY));
        dragImage = null;
        if (grabs && dragNode == null && edgeAt(graph, mouseX, mouseY).isEmpty()) {
            dragImage = ImageHandles.hitImage(unlockedImages(graph), camera, mouseX, mouseY).map(TreeImage::id)
                    .filter(id -> id.equals(imageHandles.selectedId())).orElse(null);
        }
        return true;
    }

    private List<TreeImage> unlockedImages(SkillGraphSnapshot graph) {
        Set<String> locked = currentHandTree().images().stream().filter(HandTree.HandImage::locked).map(HandTree.HandImage::id)
                .collect(Collectors.toSet());
        return graph.images().stream().filter(image -> !locked.contains(image.id())).toList();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!pressed) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        moved |= Math.hypot(mouseX - pressX, mouseY - pressY) > DRAG_THRESHOLD;
        if (!moved) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || spaceHeld) {
            glide.stop();
            camera.pan(dragX, dragY);
            return true;
        }
        if (dragCurveHandle >= 0) {
            double x = camera.toTreeX(mouseX);
            double y = camera.toTreeY(mouseY);
            Vec2 next = hasShiftDown()
                    ? new Vec2(Math.round(x / GRID) * GRID, Math.round(y / GRID) * GRID)
                    : new Vec2(Math.round(x), Math.round(y));
            if (dragCurveHandle == 0) {
                curveHandle1 = next;
            } else {
                curveHandle2 = next;
            }
            return true;
        }
        if (imageHandles.isDragging()) {
            imageHandles.updateDrag(camera, mouseX, mouseY, hasShiftDown(), hasControlDown());
            return true;
        }
        SkillGraphSnapshot graph = graph();
        if (dragNode != null && graph != null && graph.contains(dragNode)) {
            if (!selection.contains(dragNode)) {
                select(dragNode);
            }
            Vec2 origin = graph.nodes().get(dragNode).position();
            double x = origin.x() + camera.toTreeX(mouseX) - grabbedAt.x();
            double y = origin.y() + camera.toTreeY(mouseY) - grabbedAt.y();
            dragAt = hasShiftDown()
                    ? new Vec2(Math.round(x / GRID) * GRID, Math.round(y / GRID) * GRID)
                    : new Vec2(Math.round(x), Math.round(y));
        } else if (dragImage != null) {
            if (graph != null) {
                imageHandles.beginMove(graph.images(), dragImage, camera, pressX, pressY);
                imageHandles.updateDrag(camera, mouseX, mouseY, hasShiftDown(), hasControlDown());
            }
        } else if (tool == Tool.MOVE && mapPick == null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            boxSelecting = true;
        } else {
            glide.stop();
            camera.pan(dragX, dragY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!pressed) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        pressed = false;
        if (dragCurveHandle >= 0) {
            dragCurveHandle = -1;
            if (moved) {
                saveCurve();
            }
            return true;
        }
        if (imageHandles.isDragging()) {
            Optional<EditorOperation> op = imageHandles.endDrag(moved);
            if (moved && op.isPresent()) {
                apply(op.get(), true);
                inspectImage(imageHandles.selectedId());
            } else if (!moved && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                clickTree(mouseX, mouseY);
            }
            dragImage = null;
            return true;
        }
        if (moved && dragNode != null && dragAt != null) {
            commitNodeDrag();
        } else if (boxSelecting) {
            finishBoxSelection(mouseX, mouseY);
        } else if (!moved && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            clickTree(mouseX, mouseY);
        }
        forgetDrag();
        return true;
    }

    private void forgetDrag() {
        pressed = false;
        boxSelecting = false;
        dragNode = null;
        dragImage = null;
        dragAt = null;
        dragBase = null;
        dragShownAt = null;
        dragShown = null;
    }

    private void cancelDrag() {
        if (dragCurveHandle >= 0) {
            cancelCurveEdit();
        }
        if (imageHandles.isDragging()) {
            imageHandles.cancelDragOrMode();
        }
        forgetDrag();
    }

    private void commitNodeDrag() {
        SkillGraphSnapshot graph = graph();
        if (graph == null || !graph.contains(dragNode)) {
            return;
        }
        Vec2 origin = graph.nodes().get(dragNode).position();
        double dx = dragAt.x() - origin.x();
        double dy = dragAt.y() - origin.y();
        apply(new EditorOperation.MoveNodes(selection.ids(), new Vec2(dx, dy)), false);
        refreshInspected();
    }

    private void refreshInspected() {
        if (inspectedNode != null && !properties.editsGroup(selection.ids())) {
            inspect(inspectedNode);
        }
    }

    private void finishBoxSelection(double mouseX, double mouseY) {
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return;
        }
        double minX = Math.min(pressX, mouseX);
        double maxX = Math.max(pressX, mouseX);
        double minY = Math.min(pressY, mouseY);
        double maxY = Math.max(pressY, mouseY);
        List<String> inside = graph.nodes().values().stream()
                .filter(node -> {
                    double sx = camera.toScreenX(node.position().x());
                    double sy = camera.toScreenY(node.position().y());
                    return sx >= minX && sx <= maxX && sy >= minY && sy <= maxY;
                })
                .map(SkillNodeDefinition::id)
                .toList();
        selectedEdge = null;
        imageHandles.clear();
        linkFrom = null;
        if (hasControlDown()) {
            selection.toggleAll(inside);
        } else {
            selection.clear();
            selection.addAll(inside);
        }
        inspectSelection();
    }

    private void clickTree(double mouseX, double mouseY) {
        SkillGraphSnapshot graph = graph();
        String clicked = nodeAt(graph, mouseX, mouseY);
        if (mapPick != null) {
            pickOnMap(clicked);
            return;
        }
        if (clicked != null && tool == Tool.LINK) {
            link(clicked);
            return;
        }
        if (clicked != null) {
            if (hasAltDown()) {
                inspectWithoutSelecting(clicked);
            } else if (hasControlDown()) {
                selectedEdge = null;
                linkFrom = null;
                selection.toggle(clicked);
                inspectSelection();
            } else {
                long now = Util.getMillis();
                boolean doubleClick = clicked.equals(lastClickNode) && now - lastClickMillis <= DOUBLE_CLICK_MILLIS;
                lastClickNode = doubleClick ? null : clicked;
                lastClickMillis = doubleClick ? 0L : now;
                select(clicked);
                if (doubleClick) {
                    properties.setHidden(false);
                    layoutPanels();
                    properties.focusName();
                }
            }
            return;
        }
        Optional<SkillConnection> edge = edgeAt(graph, mouseX, mouseY);
        if (edge.isPresent()) {
            selectEdge(new EdgePair(edge.get().a(), edge.get().b()));
            return;
        }
        Optional<TreeImage> image = ImageHandles.hitImage(unlockedImages(graph), camera, mouseX, mouseY);
        if (image.isPresent()) {
            selectImage(image.get().id());
            return;
        }
        clearSelection();
        properties.hide();
        layoutPanels();
    }

    private void selectEdge(EdgePair edge) {
        clearSelection();
        selectedEdge = edge;
        properties.hide();
        layoutPanels();
        flash(EditorGui.text("edge_selected"));
    }

    @Override
    public void pickSkillsOnMap(String nodeId, Supplier<Set<String>> chosen, Consumer<String> toggle) {
        chooseTool(Tool.MOVE);
        cancelCurveEdit();
        mapPick = new MapPick(nodeId, chosen, toggle);
    }

    private void pickOnMap(String clicked) {
        if (clicked == null) {
            mapPick = null;
            return;
        }
        String skill = originalOf(clicked).orElse(clicked);
        if (!skill.equals(mapPick.nodeId())) {
            mapPick.toggle().accept(skill);
        }
    }

    private void link(String clicked) {
        if (linkFrom == null || linkFrom.equals(clicked)) {
            linkFrom = clicked;
            return;
        }
        apply(new EditorOperation.AddLink(new HandTree.HandLink(linkFrom, clicked, "path", List.of(), false)), true);
        linkFrom = null;
    }

    void select(String nodeId) {
        selectedEdge = null;
        imageHandles.clear();
        cancelCurveEdit();
        linkFrom = null;
        mapPick = null;
        selection.set(nodeId);
        inspect(selection.primary().orElse(null));
    }

    @Override
    public void goToNode(String nodeId) {
        select(nodeId);
        SkillGraphSnapshot graph = graph();
        if (graph != null) {
            graph.node(nodeId).ifPresent(node -> focusOn(node.position()));
        }
    }

    void selectImage(String imageId) {
        clearSelection();
        if (imageId == null || imageId.isEmpty()) {
            properties.hide();
            layoutPanels();
            return;
        }
        imageHandles.select(imageId);
        inspectImage(imageId);
    }

    private void inspectImage(String imageId) {
        if (imageId == null) {
            properties.hide();
        } else {
            HandTreeOperations.locateImageIndex(document().files(), imageId)
                    .ifPresentOrElse(
                            index -> properties.show(List.of(new PropertyPanel.Target(
                                    EntrySchema.IMAGE, HandTreeJson.TREE_FILE, "/images/" + index, imageId))),
                            properties::hide);
        }
        layoutPanels();
    }

    ImageHandles imageHandles() {
        return imageHandles;
    }

    private void inspectWithoutSelecting(String nodeId) {
        selectedEdge = null;
        inspect(nodeId);
    }

    private void inspectSelection() {
        mapPick = null;
        if (selection.size() < 2) {
            inspect(selection.primary().orElse(null));
            return;
        }
        inspectedNode = null;
        properties.showGroup(selection.size(), groupItems(Set.copyOf(selection.ids())));
        layoutPanels();
    }

    private void inspect(String nodeId) {
        inspectedNode = nodeId;
        if (nodeId == null) {
            properties.hide();
        } else {
            document().locateNode(nodeId)
                    .ifPresentOrElse(
                            loc -> properties.show(List.of(new PropertyPanel.Target(EntrySchema.NODE, loc.path(), "/nodes/" + loc.index(), nodeId))),
                            properties::hide);
        }
        layoutPanels();
    }

    PropertyPanel properties() {
        return properties;
    }

    private void clearSelection() {
        selection.clear();
        inspectedNode = null;
        selectedEdge = null;
        imageHandles.clear();
        cancelCurveEdit();
        linkFrom = null;
        mapPick = null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (picker != null && picker.contains(mouseX, mouseY)) {
            picker.scroll(mouseX, mouseY, scrollY);
        } else if (menu != null && menu.contains(mouseX, mouseY)) {
            menu.scroll(scrollY);
        } else if (classList.contains(mouseX, mouseY)) {
            classList.scroll(scrollY);
        } else if (properties.contains(mouseX, mouseY)) {
            properties.scroll(scrollY);
        } else if (report.contains(mouseX, mouseY)) {
            report.scroll(scrollY);
        } else if (scrollY != 0) {
            camera.zoomAt(mouseX, mouseY, Math.pow(ClientConfig.ZOOM_STEP.get(), Math.signum(scrollY) * MIN_ZOOM_STEPS),
                    ClientConfig.ZOOM_MIN.get(), ClientConfig.ZOOM_MAX.get());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (busy()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                onClose();
            }
            return true;
        }
        if (tour != null && key == GLFW.GLFW_KEY_ESCAPE) {
            endTour();
            return true;
        }
        if (picker != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                closePicker();
                return true;
            }
            return picker.keyPressed(key, scanCode, modifiers);
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && pressed) {
            cancelDrag();
            return true;
        }
        if (key == GLFW.GLFW_KEY_F1) {
            openShortcuts();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (menu != null || linkFrom != null || mapPick != null)) {
            menu = null;
            linkFrom = null;
            mapPick = null;
            return true;
        }
        if (editingCurveEdge != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
                cancelCurveEdit();
                return true;
            }
        }
        if (imageHandles.mode() != ImageHandles.Mode.NONE) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                imageHandles.setMode(ImageHandles.Mode.NONE);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                imageHandles.cancelDragOrMode();
                return true;
            }
        }
        if (classList.isRenaming()) {
            return classList.keyPressed(key, scanCode, modifiers);
        }
        if (getFocused() instanceof EditBox) {
            boolean history = hasControlDown() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y);
            boolean done = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
            if (!done && !history) {
                return super.keyPressed(key, scanCode, modifiers);
            }
            setFocused(null);
            document().endTyping();
            if (!history) {
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_SPACE) {
            spaceHeld = true;
            return true;
        }
        if (hasControlDown() && key == GLFW.GLFW_KEY_A) {
            SkillGraphSnapshot graph = graph();
            if (graph != null) {
                selectedEdge = null;
                imageHandles.clear();
                linkFrom = null;
                selection.clear();
                selection.addAll(graph.ids());
                inspectSelection();
            }
            return true;
        }
        if (hasControlDown() && key == GLFW.GLFW_KEY_C && !selection.isEmpty()) {
            copySelection();
            return true;
        }
        if (hasControlDown() && key == GLFW.GLFW_KEY_V) {
            pasteAt(new Vec2(camera.toTreeX(mouseAtX), camera.toTreeY(mouseAtY)), !hasShiftDown());
            return true;
        }
        if (!selection.isEmpty() && isArrowKey(key)) {
            nudgeSelection(key);
            return true;
        }
        if (hasControlDown() && key == GLFW.GLFW_KEY_Z) {
            if (hasShiftDown()) {
                redo();
            } else {
                undo();
            }
            return true;
        }
        if (hasControlDown() && key == GLFW.GLFW_KEY_Y) {
            redo();
            return true;
        }
        if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) {
            deleteSelection();
            return true;
        }
        if (key == GLFW.GLFW_KEY_M) {
            chooseTool(Tool.MOVE);
            return true;
        }
        if (key == GLFW.GLFW_KEY_L) {
            chooseTool(Tool.LINK);
            return true;
        }
        if (key == GLFW.GLFW_KEY_N) {
            openAddMenu(mouseAtX, mouseAtY);
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) {
            toggleReport();
            return true;
        }
        if (key == GLFW.GLFW_KEY_C && !hasControlDown()) {
            toggleClasses();
            return true;
        }
        if (key == GLFW.GLFW_KEY_I) {
            toggleInspector();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            spaceHeld = false;
        }
        return super.keyReleased(key, scanCode, modifiers);
    }

    private static boolean isArrowKey(int key) {
        return key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN
                || key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT;
    }

    private void nudgeSelection(int key) {
        double step = hasShiftDown() ? GRID : 1;
        double dx = key == GLFW.GLFW_KEY_LEFT ? -step : key == GLFW.GLFW_KEY_RIGHT ? step : 0;
        double dy = key == GLFW.GLFW_KEY_UP ? -step : key == GLFW.GLFW_KEY_DOWN ? step : 0;
        document().nudge(new EditorOperation.MoveNodes(selection.ids(), new Vec2(dx, dy)));
        refreshInspected();
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        if (busy()) {
            return true;
        }
        if (picker != null) {
            return picker.charTyped(typed, modifiers);
        }
        if (classList.isRenaming()) {
            return classList.charTyped(typed, modifiers);
        }
        return super.charTyped(typed, modifiers);
    }

    private void chooseTool(Tool chosen) {
        tool = chosen;
        linkFrom = null;
        mapPick = null;
        if (chosen == Tool.LINK) {
            cancelCurveEdit();
        }
    }

    private void undo() {
        if (document().undo()) {
            onHistoryMoved();
        }
    }

    private void redo() {
        if (document().redo()) {
            onHistoryMoved();
        }
    }

    private void onHistoryMoved() {
        cancelCurveEdit();
        mapPick = null;
        structuralChange = true;
        if (linkFrom != null && document().locateNode(linkFrom).isEmpty()) {
            linkFrom = null;
        }
    }

    private void deleteSelection() {
        if (selectedEdge != null) {
            cancelCurveEdit();
            apply(new EditorOperation.RemoveLink(selectedEdge.a(), selectedEdge.b()), true);
            selectedEdge = null;
            return;
        }
        if (selection.isEmpty()) {
            if (imageHandles.selectedId() != null) {
                apply(new EditorOperation.RemoveImage(imageHandles.selectedId()), true);
                clearSelection();
                properties.hide();
                layoutPanels();
            }
            return;
        }
        List<EditorOperation> removals = selection.ids().stream()
                .<EditorOperation>map(EditorOperation.RemoveNode::new)
                .toList();
        apply(new EditorOperation.Batch(removals), true);
        clearSelection();
        properties.hide();
        layoutPanels();
    }

    void openContextMenu(SkillGraphSnapshot graph, double mouseX, double mouseY) {
        String node = nodeAt(graph, mouseX, mouseY);
        if (node != null) {
            if (selection.size() >= 2 && selection.contains(node)) {
                openGroupMenu(node, mouseX, mouseY);
                return;
            }
            select(node);
            List<ContextMenu.Item> items = new ArrayList<>(List.of(
                    new ContextMenu.Item(EditorIcons.LINK, EditorGui.text("menu.link_from"), () -> {
                        chooseTool(Tool.LINK);
                        linkFrom = node;
                    }),
                    new ContextMenu.Item(EditorIcons.ui("class"), EditorGui.text("menu.change_class"),
                            () -> changeNodeClass(node, (int) mouseX, (int) mouseY)),
                    new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.appearance"), () -> openMenu(List.of(
                            new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.change_size"),
                                    () -> changeNodeSize(node, (int) mouseX, (int) mouseY)),
                            new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.change_shape"),
                                    () -> pickShape(Set.of(node), EditorGui.text("menu.change_shape"), (int) mouseX, (int) mouseY)),
                            new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.change_color"),
                                    () -> pickColor(Set.of(node), EditorGui.text("menu.change_color"), (int) mouseX, (int) mouseY))),
                            mouseX, mouseY))));
            originalOf(node).ifPresent(original -> items.add(0, new ContextMenu.Item(EditorIcons.COPY,
                    EditorGui.text("menu.edit_original"), () -> goToNode(original))));
            boolean applied = ClientSkillState.graph().filter(tree -> tree.contains(node)).isPresent();
            items.add(new ContextMenu.Item(EditorIcons.CHECK, EditorGui.text(applied ? "menu.progress" : "menu.progress_unapplied"),
                    () -> openProgressMenu(node, mouseX, mouseY), applied));
            items.add(new ContextMenu.Item(EditorIcons.ui("more"), EditorGui.text("menu.more"), () -> openMoreNodeMenu(node, mouseX, mouseY)));
            items.add(new ContextMenu.Item(EditorIcons.TRASH, EditorGui.text("menu.delete"), this::deleteSelection));
            openMenu(items, mouseX, mouseY);
            return;
        }
        Optional<SkillConnection> edge = edgeAt(graph, mouseX, mouseY);
        if (edge.isPresent()) {
            SkillConnection connection = edge.get();
            clearSelection();
            selectedEdge = new EdgePair(connection.a(), connection.b());
            properties.hide();
            layoutPanels();
            List<ContextMenu.Item> items = new ArrayList<>();
            items.add(new ContextMenu.Item(EditorIcons.LINK, EditorGui.text("menu.edit_curve"),
                    () -> startCurveEdit(graph, connection)));
            if (!connection.points().isEmpty()) {
                items.add(new ContextMenu.Item(EditorIcons.ui("unpin"), EditorGui.text("menu.clear_curve"),
                        () -> apply(new EditorOperation.SetLinkField(connection.a(), connection.b(), "curve", JsonNull.INSTANCE), true)));
            }
            boolean hidden = connection.hidden();
            items.add(new ContextMenu.Item(EditorIcons.ui("appearance"),
                    EditorGui.text(hidden ? "menu.show_link" : "menu.hide_link"),
                    () -> apply(new EditorOperation.SetLinkField(connection.a(), connection.b(), "hidden",
                            hidden ? JsonNull.INSTANCE : new JsonPrimitive(true)), true)));
            items.add(new ContextMenu.Item(EditorIcons.TRASH, EditorGui.text("menu.delete"), this::deleteSelection));
            openMenu(items, mouseX, mouseY);
            return;
        }
        Optional<TreeImage> image = ImageHandles.hitImage(imageHandles.applyPreview(graph.images()), camera, mouseX, mouseY);
        List<TreeImage> unlocked = unlockedImages(graph);
        if (image.isPresent() && unlocked.stream().noneMatch(free -> free.id().equals(image.get().id()))) {
            List<ContextMenu.Item> items = addItems(graph, mouseX, mouseY);
            items.add(new ContextMenu.Item(EditorIcons.line("lock"), EditorGui.text("menu.image_unlock"), () -> lockImage(image.get().id(), false)));
            openMenu(items, mouseX, mouseY);
            return;
        }
        if (image.isPresent()) {
            TreeImage hit = image.get();
            selectImage(hit.id());
            List<ContextMenu.Item> items = new ArrayList<>();
            items.add(new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.image_resize"),
                    () -> imageHandles.setMode(ImageHandles.Mode.RESIZE)));
            items.add(new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.image_rotate"),
                    () -> imageHandles.setMode(ImageHandles.Mode.ROTATE)));
            if (hit.hasTexture()) {
                items.add(new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.image_fit_width"),
                        () -> TreeImageRenderer.textureDimensions(hit.texture()).ifPresent(dims ->
                                apply(new EditorOperation.SetImageField(hit.id(), "width",
                                        new JsonPrimitive(ImageHandles.fitWidth(hit, dims))), true))));
                items.add(new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.image_fit_height"),
                        () -> TreeImageRenderer.textureDimensions(hit.texture()).ifPresent(dims ->
                                apply(new EditorOperation.SetImageField(hit.id(), "height",
                                        new JsonPrimitive(ImageHandles.fitHeight(hit, dims))), true))));
            }
            items.add(new ContextMenu.Item(EditorIcons.line("lock"), EditorGui.text("menu.image_lock"), () -> {
                lockImage(hit.id(), true);
                flash(EditorGui.text("image_locked"));
            }));
            items.add(new ContextMenu.Item(EditorIcons.field("id").orElse(EditorIcons.PLUS), EditorGui.text("menu.copy_id"),
                    () -> copyNodeId(hit.id())));
            items.add(new ContextMenu.Item(EditorIcons.TRASH, EditorGui.text("menu.delete"), this::deleteSelection));
            openMenu(items, mouseX, mouseY);
            return;
        }
        openAddMenu(mouseX, mouseY);
    }

    private void lockImage(String imageId, boolean locked) {
        apply(new EditorOperation.SetImageField(imageId, "locked", locked ? new JsonPrimitive(true) : JsonNull.INSTANCE), true);
        selectImage(locked ? null : imageId);
    }

    private void openMoreNodeMenu(String node, double mouseX, double mouseY) {
        List<ContextMenu.Item> items = new ArrayList<>(List.of(
                new ContextMenu.Item(EditorIcons.field("id").orElse(EditorIcons.PLUS), EditorGui.text("menu.copy_id"), () -> copyNodeId(node)),
                new ContextMenu.Item(HudSprites.HOME, EditorGui.text("menu.set_start_view"), () -> {
                    apply(new EditorOperation.SetStartView(Optional.of(node)), false);
                    flash(EditorGui.text("start_view_set", node));
                })));
        if (currentHandTree().startView().isPresent()) {
            items.add(new ContextMenu.Item(EditorIcons.CLOSE, EditorGui.text("menu.clear_start_view"), () -> {
                apply(new EditorOperation.SetStartView(Optional.empty()), false);
                flash(EditorGui.text("start_view_cleared"));
            }));
        }
        items.add(new ContextMenu.Item(EditorIcons.ui("unpin"), EditorGui.text("menu.hide_node_links"), () -> hideNodeLinks(node)));
        openMenu(items, mouseX, mouseY);
    }

    private void openProgressMenu(String node, double mouseX, double mouseY) {
        openMenu(List.of(
                new ContextMenu.Item(EditorIcons.CHECK, EditorGui.text("menu.grant"), () -> sendGrant(node, true, false)),
                new ContextMenu.Item(EditorIcons.CHECK, EditorGui.text("menu.grant_path"), () -> sendGrant(node, true, true)),
                new ContextMenu.Item(EditorIcons.CLOSE, EditorGui.text("menu.ungrant"), () -> sendGrant(node, false, false)),
                new ContextMenu.Item(EditorIcons.CLOSE, EditorGui.text("menu.ungrant_following"), () -> sendGrant(node, false, true))),
                mouseX, mouseY);
    }

    void startCurveEdit(SkillGraphSnapshot graph, SkillConnection connection) {
        clearSelection();
        selectedEdge = new EdgePair(connection.a(), connection.b());
        editingCurveEdge = selectedEdge;
        dragCurveHandle = -1;
        Vec2 a = graph.nodes().get(connection.a()).position();
        Vec2 b = graph.nodes().get(connection.b()).position();
        List<Vec2> curve = currentHandTree().links().stream()
                .filter(link -> (link.a().equals(connection.a()) && link.b().equals(connection.b()))
                        || (link.a().equals(connection.b()) && link.b().equals(connection.a())))
                .findFirst()
                .map(HandTree.HandLink::curve)
                .orElse(connection.points());
        if (curve.size() == 2) {
            curveHandle1 = curve.get(0);
            curveHandle2 = curve.get(1);
        } else {
            curveHandle1 = new Vec2(a.x() + (b.x() - a.x()) / 3.0, a.y() + (b.y() - a.y()) / 3.0);
            curveHandle2 = new Vec2(a.x() + 2.0 * (b.x() - a.x()) / 3.0, a.y() + 2.0 * (b.y() - a.y()) / 3.0);
        }
    }

    private void saveCurve() {
        JsonArray curve = new JsonArray();
        curve.add(HandTreeJson.serializeVec2(curveHandle1));
        curve.add(HandTreeJson.serializeVec2(curveHandle2));
        apply(new EditorOperation.SetLinkField(editingCurveEdge.a(), editingCurveEdge.b(), "curve", curve), true);
    }

    private void cancelCurveEdit() {
        editingCurveEdge = null;
        dragCurveHandle = -1;
    }

    private void hideNodeLinks(String nodeId) {
        List<EditorOperation> steps = new ArrayList<>();
        for (HandTree.HandLink link : currentHandTree().links()) {
            if (link.a().equals(nodeId) || link.b().equals(nodeId)) {
                steps.add(new EditorOperation.SetLinkField(link.a(), link.b(), "hidden", new JsonPrimitive(true)));
            }
        }
        if (!steps.isEmpty()) {
            apply(new EditorOperation.Batch(steps), true);
        }
    }

    private void changeNodeSize(String nodeId, int anchorX, int anchorY) {
        List<String> options = GroupActions.SIZES.stream().map(size -> String.format(Locale.ROOT, "%.2f", size)).toList();
        pick(EditorGui.text("menu.change_size"), options, false, IconPreview.Painter.NONE, raw -> raw + "×", anchorX, anchorY, picked -> {
            try {
                double size = Double.parseDouble(picked);
                apply(new EditorOperation.SetNodeField(nodeId, "size", size == 1.0 ? null : new JsonPrimitive(size)), true);
            } catch (NumberFormatException ignored) {
            }
        });
    }

    private void pickShape(Set<String> targets, Component title, int anchorX, int anchorY) {
        IconPreview.Painter frame = (graphics, raw, x, y) -> {
            GraphRenderer.drawNodeFrame(graphics, GraphRenderer.frameTex(raw), x + EditorIcons.SIZE / 2.0,
                    y + EditorIcons.SIZE / 2.0, EditorIcons.SIZE / 2.0);
            return true;
        };
        pick(title, HandTreeJson.SHAPES, true, frame, raw -> EditorGui.text("frame." + raw).getString(), anchorX, anchorY,
                picked -> apply(GroupActions.setShapeOfAll(picked, targets), true));
    }

    private void pickColor(Set<String> targets, Component title, int anchorX, int anchorY) {
        pick(title, Choices.PALETTE, true, HexColor::swatch, Function.identity(), anchorX, anchorY,
                picked -> apply(GroupActions.setColorOfAll(HexColor.parse(picked), targets), true));
    }

    @Override
    public void copyNodeId(String id) {
        Minecraft.getInstance().keyboardHandler.setClipboard(id);
        flash(EditorGui.text("copied_id", id));
    }

    @Override
    public void deleteNode(String nodeId) {
        selectedEdge = null;
        selection.set(nodeId);
        deleteSelection();
    }

    @Override
    public List<SkillNodeDefinition> linkedNodes(String nodeId) {
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return List.of();
        }
        return graph.connections().stream().filter(connection -> !connection.isPortal())
                .map(connection -> connection.a().equals(nodeId) ? connection.b() : connection.b().equals(nodeId) ? connection.a() : null)
                .filter(other -> other != null).distinct()
                .flatMap(other -> graph.node(other).stream()).toList();
    }

    void openShortcuts() {
        menu = null;
        Minecraft.getInstance().setScreen(new ShortcutsScreen(this));
    }

    private void openGroupMenu(String clickedNode, double mouseX, double mouseY) {
        Set<String> targets = Set.copyOf(selection.ids());
        List<ContextMenu.Item> items = new ArrayList<>(List.of(
                new ContextMenu.Item(EditorIcons.LINK, EditorGui.text("group.link_all_to"),
                        () -> apply(GroupActions.linkAllTo(clickedNode, targets), true)),
                new ContextMenu.Item(EditorIcons.LINK, EditorGui.text("group.link_to_all"),
                        () -> apply(GroupActions.linkToAll(clickedNode, targets), true)),
                new ContextMenu.Item(EditorIcons.ui("unpin"), EditorGui.text("group.unlink_from"),
                        () -> apply(GroupActions.unlinkFrom(clickedNode, targets), true))));
        items.addAll(groupItems(targets));
        openMenu(items, mouseX, mouseY);
    }

    private List<ContextMenu.Item> groupItems(Set<String> targets) {
        return List.of(
                new ContextMenu.Item(EditorIcons.ui("effects"), EditorGui.text("group.add_effect"), () -> pickGroupEffect(targets)),
                new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("group.set_size"), () -> pickGroupSize(targets)),
                new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("group.set_shape"),
                        () -> pickShape(targets, EditorGui.text("group.set_shape"), mouseAtX, mouseAtY)),
                new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("group.set_color"),
                        () -> pickColor(targets, EditorGui.text("group.set_color"), mouseAtX, mouseAtY)),
                new ContextMenu.Item(EditorIcons.ui("class"), EditorGui.text("group.set_class"), () -> pickGroupClass(targets)),
                new ContextMenu.Item(EditorIcons.field("exclusive_with").orElse(EditorIcons.PLUS), EditorGui.text("group.make_exclusive"),
                        () -> apply(GroupActions.makeExclusive(targets), true)),
                new ContextMenu.Item(EditorIcons.TRASH, EditorGui.text("group.delete_all"), () -> deleteGroup(targets)));
    }

    private void pickGroupEffect(Set<String> targets) {
        properties.pickEffect(EditorGui.text("group.add_effect"), mouseAtX, mouseAtY, effect -> {
            properties.showGroupEffect(targets, effect, edited -> {
                apply(GroupActions.addEffectToAll(edited, targets), true);
                inspectSelection();
            }, this::inspectSelection);
            layoutPanels();
        });
    }

    private void pickGroupSize(Set<String> targets) {
        List<String> options = GroupActions.SIZES.stream().map(size -> String.format(Locale.ROOT, "%.2f", size)).toList();
        pick(EditorGui.text("group.set_size"), options, false, IconPreview.Painter.NONE, raw -> raw + "×", mouseAtX, mouseAtY, picked -> {
            try {
                apply(GroupActions.setSizeOfAll(Double.parseDouble(picked), targets), true);
            } catch (NumberFormatException ignored) {
            }
        });
    }

    private void pickGroupClass(Set<String> targets) {
        EditorDocument document = document();
        List<String> classIds = HandTreeOperations.tree(document)
                .map(tree -> tree.classes().stream().map(HandTree.HandClass::id).toList())
                .orElse(List.of());
        pick(EditorGui.text("group.set_class"), classIds, true, IconPreview.of(EffectSchema.Kind.CLASS, document),
                raw -> Labels.of(EffectSchema.Kind.CLASS, raw, document), mouseAtX, mouseAtY,
                picked -> apply(GroupActions.setClassOfAll(picked.isEmpty() ? Optional.empty() : Optional.of(picked), targets), true));
    }

    private void deleteGroup(Set<String> targets) {
        apply(GroupActions.deleteAll(targets), true);
        clearSelection();
        properties.hide();
        layoutPanels();
    }

    private void changeNodeClass(String nodeId, int anchorX, int anchorY) {
        EditorDocument document = document();
        List<String> classIds = HandTreeOperations.tree(document)
                .map(tree -> tree.classes().stream().map(HandTree.HandClass::id).toList())
                .orElse(List.of());
        pick(EditorGui.text("menu.change_class"), classIds, true, IconPreview.of(EffectSchema.Kind.CLASS, document),
                raw -> Labels.of(EffectSchema.Kind.CLASS, raw, document), anchorX, anchorY, picked -> {
                    apply(new EditorOperation.SetNodeClass(nodeId, picked.isEmpty() ? Optional.empty() : Optional.of(picked)), true);
                    select(nodeId);
                });
    }

    private HandTree currentHandTree() {
        return preview != null ? preview.handTree(document()).orElse(HandTree.EMPTY)
                : HandTreeOperations.tree(document()).orElse(HandTree.EMPTY);
    }

    private void copySelection() {
        EditorState.clipboard().copy(currentHandTree(), selection.ids());
        if (EditorState.clipboard().isEmpty()) {
            return;
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(EditorState.clipboard().toClipboardString());
        flash(EditorGui.text("copied_nodes", EditorState.clipboard().size()));
    }

    private void pasteAt(Vec2 at, boolean withLinks) {
        NodeClipboard clipboard = resolveClipboard();
        if (!clipboard.isEmpty()) {
            applyPaste(clipboard.paste(currentHandTree(), at, withLinks));
        }
    }

    private Optional<String> originalOf(String nodeId) {
        return currentHandTree().nodes().stream()
                .filter(handNode -> handNode.id().equals(nodeId))
                .findFirst()
                .flatMap(HandTree.HandNode::mirrorOf);
    }

    private void pasteMirrorsAt(Vec2 at) {
        NodeClipboard clipboard = resolveClipboard();
        if (!clipboard.isEmpty()) {
            applyPaste(clipboard.pasteAsMirrors(currentHandTree(), at));
        }
    }

    private void applyPaste(EditorOperation.Batch batch) {
        if (batch.steps().isEmpty()) {
            return;
        }
        apply(batch, true);
        List<String> pastedIds = batch.steps().stream()
                .filter(EditorOperation.AddNode.class::isInstance)
                .map(step -> ((EditorOperation.AddNode) step).node().id())
                .toList();
        selectedEdge = null;
        imageHandles.clear();
        linkFrom = null;
        selection.clear();
        selection.addAll(pastedIds);
        inspectSelection();
    }

    private NodeClipboard resolveClipboard() {
        String system = Minecraft.getInstance().keyboardHandler.getClipboard();
        if (system != null && system.startsWith(NodeClipboard.CLIPBOARD_PREFIX)) {
            NodeClipboard loaded = new NodeClipboard();
            if (loaded.loadFromClipboardString(system)) {
                EditorState.clipboard().loadFromClipboardString(system);
                return loaded;
            }
        }
        return EditorState.clipboard();
    }

    private boolean hasClipboard() {
        if (!EditorState.clipboard().isEmpty()) {
            return true;
        }
        String system = Minecraft.getInstance().keyboardHandler.getClipboard();
        return system != null && system.startsWith(NodeClipboard.CLIPBOARD_PREFIX);
    }

    private void openAddMenu(double mouseX, double mouseY) {
        SkillGraphSnapshot graph = graph();
        if (graph != null) {
            openMenu(addItems(graph, mouseX, mouseY), mouseX, mouseY);
        }
    }

    private List<ContextMenu.Item> addItems(SkillGraphSnapshot graph, double mouseX, double mouseY) {
        HandTree tree = currentHandTree();
        Vec2 at = new Vec2(camera.toTreeX(mouseX), camera.toTreeY(mouseY));
        Optional<String> classId = nearestClass(graph, tree, at);
        List<ContextMenu.Item> items = new ArrayList<>(List.of(
                new ContextMenu.Item(EditorIcons.ui("effects"), EditorGui.text("menu.new_with_effect"),
                        () -> pickNewNodeWithEffect(tree, classId, at, (int) mouseX, (int) mouseY)),
                new ContextMenu.Item(EditorIcons.ui("minor"), EditorGui.text("menu.new_empty"),
                        () -> addNode(EntryTemplates.emptyNode(tree, classId, at, defaultName("skill")))),
                new ContextMenu.Item(EditorIcons.ui("keystone"), EditorGui.text("menu.new_keystone"),
                        () -> addNode(EntryTemplates.keystoneNode(tree, classId, at, defaultName("keystone"), defaultName("keystone_text")))),
                new ContextMenu.Item(EditorIcons.value("notable").orElse(EditorIcons.ui("notables")), EditorGui.text("menu.new_black_hole"),
                        () -> addNode(EntryTemplates.blackHoleNode(tree, classId, at, defaultName("black_hole")))),
                new ContextMenu.Item(EditorIcons.ui("hub"), EditorGui.text("menu.new_root"),
                        () -> addNode(EntryTemplates.rootNode(tree, classId, at, defaultName("root")))),
                new ContextMenu.Item(EditorIcons.ui("class"), EditorGui.text("menu.new_class_here"),
                        () -> addClassHere(tree, at)),
                new ContextMenu.Item(EditorIcons.ui("appearance"), EditorGui.text("menu.add_image"),
                        () -> pickAndAddImage(tree, at, (int) mouseX, (int) mouseY)),
                new ContextMenu.Item(EditorIcons.field("text").orElse(EditorIcons.ui("appearance")), EditorGui.text("menu.add_text"),
                        () -> addTextImage(tree, at))));
        if (hasClipboard()) {
            items.add(new ContextMenu.Item(EditorIcons.COPY, EditorGui.text("menu.paste"),
                    () -> pasteAt(at, true)));
            items.add(new ContextMenu.Item(EditorIcons.COPY, EditorGui.text("menu.paste_no_links"),
                    () -> pasteAt(at, false)));
            items.add(new ContextMenu.Item(EditorIcons.COPY, EditorGui.text("menu.paste_mirror"),
                    () -> pasteMirrorsAt(at)));
        }
        return items;
    }

    void pickAndAddImage(HandTree tree, Vec2 at, int anchorX, int anchorY) {
        pickIcon("", Optional.empty(), false, anchorX, anchorY, picked -> {
            HandTree.HandImage created = EntryTemplates.newImage(tree, picked, at);
            apply(new EditorOperation.AddImage(created), true);
            selectImage(created.id());
        });
    }

    private void addTextImage(HandTree tree, Vec2 at) {
        HandTree.HandImage created = EntryTemplates.newText(tree, EditorGui.text("default_text").getString(), at);
        apply(new EditorOperation.AddImage(created), true);
        selectImage(created.id());
    }

    private void pickNewNodeWithEffect(HandTree tree, Optional<String> classId, Vec2 at, int anchorX, int anchorY) {
        properties.pickEffect(EditorGui.text("menu.new_with_effect"), anchorX, anchorY,
                effect -> createNodeWithEffect(tree, classId, at, effect));
    }

    void createNodeWithEffect(HandTree tree, Optional<String> classId, Vec2 at, JsonObject effect) {
        addNode(EntryTemplates.nodeWithEffect(tree, classId, at, defaultName("skill"), effect));
        properties.openFirstEffect();
    }

    private static String defaultName(String kind) {
        return EditorGui.text("default_name." + kind).getString();
    }

    private void addClassHere(HandTree tree, Vec2 at) {
        HandTree.HandClass newClass = EntryTemplates.newClass(tree, defaultName("class"));
        HandTree.HandNode root = EntryTemplates.rootNode(tree, Optional.of(newClass.id()), at, defaultName("root"));
        apply(new EditorOperation.Batch(List.of(
                new EditorOperation.AddClass(newClass),
                new EditorOperation.AddNode(root)
        )), true);
        select(root.id());
        properties.focusName();
    }

    @Override
    public void openMenu(List<ContextMenu.Item> items, double mouseX, double mouseY) {
        menu = new ContextMenu(items);
        menu.place(font, (int) mouseX, (int) mouseY, width, height);
    }

    private void addNode(HandTree.HandNode node) {
        List<EditorOperation> steps = new ArrayList<>();
        steps.add(new EditorOperation.AddNode(node));
        SkillGraphSnapshot graph = graph();
        if (graph != null) {
            nearestNode(graph, node.position())
                    .ifPresent(neighbour -> steps.add(new EditorOperation.AddLink(new HandTree.HandLink(neighbour, node.id(), "path", List.of(), false))));
        }
        apply(new EditorOperation.Batch(steps), true);
        select(node.id());
        properties.focusName();
    }

    static Optional<String> nearestClass(SkillGraphSnapshot graph, HandTree tree, Vec2 at) {
        Optional<String> byRoot = graph.nodes().values().stream()
                .filter(node -> node.type() == NodeType.ROOT && !HandTreeAssembler.NO_CLASS.equals(node.sector()))
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(at)))
                .map(SkillNodeDefinition::sector);
        if (byRoot.isPresent()) {
            return byRoot;
        }
        Optional<String> byNode = graph.nodes().values().stream()
                .filter(node -> !HandTreeAssembler.NO_CLASS.equals(node.sector()))
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(at)))
                .map(SkillNodeDefinition::sector);
        if (byNode.isPresent()) {
            return byNode;
        }
        return tree.classes().isEmpty() ? Optional.empty() : Optional.of(tree.classes().get(0).id());
    }

    private static Optional<String> nearestNode(SkillGraphSnapshot graph, Vec2 at) {
        return graph.nodes().values().stream().filter(node -> node.type() != NodeType.PORTAL)
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(at))).map(SkillNodeDefinition::id);
    }

    void followReportLine(ReportPanel.Line line) {
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return;
        }
        Optional<SkillConnection> link = line.link().flatMap(pair -> findConnection(graph, pair));
        if (link.isPresent()) {
            selectEdge(line.link().get());
            List<Vec2> points = GraphRenderer.pathPoints(graph, link.get());
            focusOn(points.size() == 2 ? middle(points.get(0), points.get(1)) : points.get(points.size() / 2));
        } else if (line.target() != null && graph.contains(line.target())) {
            goToNode(line.target());
        }
    }

    private static Vec2 middle(Vec2 a, Vec2 b) {
        return new Vec2((a.x() + b.x()) / 2, (a.y() + b.y()) / 2);
    }

    void apply() {
        apply(EditorState.treeRevision());
    }

    private void apply(int expectedRevision) {
        if (busy() || !document().isDirty()) {
            return;
        }
        if (preview != null && preview.hasLocalErrors(document())) {
            report.show();
            layoutPanels();
            return;
        }
        Map<String, String> files = new TreeMap<>(EditorDocument.toText(document().changedFiles()));
        for (String removed : document().removedFiles()) {
            files.put(removed, "");
        }
        byte[] changed = EditorCodec.pack(files);
        Map<String, String> wholeTree = document().toText();
        int largest = Math.max(changed.length, EditorCodec.pack(wholeTree).length);
        if (largest > EditorCodec.MAX_PACKED_BYTES) {
            flash(EditorSessions.tooBig(wholeTree, largest));
            return;
        }
        awaitedResult = EditorState.beginApply();
        PacketDistributor.sendToServer(new Payloads.EditorApply(awaitedResult, expectedRevision, changed));
        flash(EditorGui.text("applying", document().changedCount()));
    }

    private void offerApplyOver() {
        openMenuUnder(applyButton, List.of(
                new ContextMenu.Item(EditorIcons.CHECK, EditorGui.text("confirm.apply_over"), () -> apply(Payloads.EditorApply.ANY_REVISION)),
                new ContextMenu.Item(EditorIcons.CLOSE, EditorGui.text("confirm.keep"), () -> { })));
    }

    private void sendGrant(String node, boolean owned, boolean withPrevious) {
        PacketDistributor.sendToServer(new Payloads.EditorGrant(node, owned, withPrevious));
        flash(EditorGui.text("granted"));
    }

    private void requestReload() {
        if (busy()) {
            return;
        }
        if (!document().isDirty()) {
            sendReload();
            return;
        }
        openMenuUnder(moreButton, List.of(
                new ContextMenu.Item(EditorIcons.RELOAD, EditorGui.text("confirm.reload"),
                        this::sendReload),
                new ContextMenu.Item(EditorIcons.CHECK, EditorGui.text("confirm.keep"), () -> { })));
    }

    private void sendReload() {
        awaitedResult = Payloads.EditorReload.REQUEST_ID;
        PacketDistributor.sendToServer(new Payloads.EditorReload());
    }

    private void confirmDiscard() {
        openMenuUnder(discardButton, List.of(new ContextMenu.Item(EditorIcons.CLOSE, EditorGui.text("confirm.discard"), () -> {
            classList.cancelRename();
            cancelCurveEdit();
            document().revertAll();
            structuralChange = true;
            clearSelection();
            properties.hide();
            layoutPanels();
            flash(EditorGui.text("discarded"));
        }), new ContextMenu.Item(EditorIcons.CHECK, EditorGui.text("confirm.keep"), () -> { })));
    }

    @Override
    public void removed() {
        spaceHeld = false;
        pressed = false;
        boxSelecting = false;
        dragImage = null;
        imageHandles.clear();
        cancelCurveEdit();
        EditorState.listen(() -> { });
        EditorState.saveDraft();
    }

    @Override
    public void flash(Component text) {
        message = text;
        messageUntil = Util.getMillis() + MESSAGE_MILLIS;
    }

    @Override
    public void focusWidget(GuiEventListener widget) {
        setFocused(widget);
    }

    @Override
    public void clearFocus() {
        setFocused(null);
    }

    @Override
    public void apply(EditorOperation operation, boolean structural) {
        document().apply(operation);
        if (structural) {
            structuralChange = true;
        }
    }

    @Override
    public void type(EditorOperation.SetField field) {
        document().type(field);
    }

    @Override
    public void pick(Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label, int x,
                     int y, Consumer<String> onPick) {
        openPicker(new PickerPopup(font, title, options, optional, painter, label, picked -> {
            closePicker();
            onPick.accept(picked);
        }), x, y);
    }

    @Override
    public void pickGuided(Component title, List<String> options, IconPreview.Painter painter, Function<String, String> label,
                           PickerPopup.Guide guide, int x, int y, Consumer<String> onPick) {
        openPicker(new PickerPopup(font, title, options, false, painter, label, guide, picked -> {
            closePicker();
            onPick.accept(picked);
        }), x, y);
    }

    private void openPicker(PickerPopup popup, int x, int y) {
        popup.place(x, y, width, height);
        picker = popup;
    }

    @Override
    public void pickIcon(String current, Optional<String> classId, boolean previewOnNode, int x, int y, Consumer<String> onPick) {
        IconPickerPopup popup = new IconPickerPopup(font, document(), current, classId, hovered -> iconPreview = previewOnNode ? hovered : null, picked -> {
            closePicker();
            onPick.accept(picked);
        });
        popup.place(x, y, width, height);
        picker = popup;
    }

    boolean hasPicker() {
        return picker != null;
    }

    EditorPopup picker() {
        return picker;
    }

    ContextMenu menu() {
        return menu;
    }

    private void closePicker() {
        picker = null;
        iconPreview = null;
    }

    private SkillNodeDefinition withIconPreview(SkillNodeDefinition node) {
        return iconPreview != null && node.id().equals(inspectedNode) ? node.withIcon(iconPreview) : node;
    }

    @Override
    public List<LocalIssues.Located> issues() {
        return preview == null ? List.of() : preview.issues(document());
    }

    @Override
    public void selectNode(String nodeId) {
        select(nodeId);
    }

    @Override
    public <T extends AbstractWidget> T add(T widget) {
        return addRenderableWidget(widget);
    }

    @Override
    public void remove(AbstractWidget widget) {
        if (getFocused() == widget) {
            setFocused(null);
        }
        removeWidget(widget);
    }
}
