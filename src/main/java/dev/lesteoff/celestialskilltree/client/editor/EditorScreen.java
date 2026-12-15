package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.LineBatch;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.render.SpriteBatch;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import dev.lesteoff.celestialskilltree.client.screen.NodeState;
import dev.lesteoff.celestialskilltree.client.screen.TooltipPanel;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.EntryTemplates;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.ReadableIds;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.editor.NodeSources;
import dev.lesteoff.celestialskilltree.editor.NodeSources.Source;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class EditorScreen extends Screen implements PropertyPanel.Host, CatalogBrowser.Host {
    enum Tool { MOVE, LINK }

    private static final double FIT_MARGIN = 40;
    private static final double HIT_MARGIN = 2;
    private static final double EDGE_HIT = 4;
    private static final double DRAG_THRESHOLD = 3;
    private static final double GRID = 10;
    private static final long MESSAGE_MILLIS = 4000;
    private static final int PIN_SIZE = 12;
    private static final int APPLY_WIDTH = 96;
    private static final int DISCARD_WIDTH = 84;
    private static final int STATUS_HEIGHT = 18;
    private static final int MIN_ZOOM_STEPS = 1;
    private static final long APPLY_WAIT_MILLIS = 15000;
    private static final int LABELLED_TOOLS_MIN_WIDTH = 560;
    private static final int TOOL_GAP = 2;
    private static final int GROUP_GAP = 8;
    private static final int HINT_HEIGHT = 16;
    private static final int TOOLBAR_RIM = 3;
    private static final int NARROW_SCREEN = 600;
    private static final int SHORT_SCREEN = 300;
    private static final int ACTION_SIZE = 18;
    private static final int EDITED_MARK = 5;
    private static final int EDITED_RIM = 0xFF1A1420;
    private static final String HINT_SEPARATOR = " · ";
    private static final int HINT_PAD = 8;
    private static final int CHIP_PAD = 4;
    private static final int CHIP_FILL_ALPHA = 0x26000000;
    private static final int CHIP_LINE_ALPHA = 0x80000000;

    private record ReportKey(int version, Object issues, Object layout, Object result, Object graph) {
    }

    final Camera camera = new Camera();
    private final CameraGlide glide = new CameraGlide();
    private final SpriteBatch sprites = new SpriteBatch();
    private final PropertyPanel properties = new PropertyPanel(this);
    final CatalogBrowser catalog = new CatalogBrowser(this);
    final ReportPanel report = new ReportPanel(this::followReportLine);
    private final List<IconButton> tools = new ArrayList<>();
    private final GuideCard guide = new GuideCard();
    private int toolWidth = EditorGui.TOOL;
    private int toolsBottom;
    private int freeTop;
    private int freeBottom;
    private int mouseAtX;
    private int mouseAtY;
    private int errorChipLeft;
    private int errorChipRight;
    private ReportKey reportKey;
    private IconButton linkAction;
    private IconButton unpinAction;
    private IconButton deleteAction;
    private SkillGraphSnapshot editedGraph;
    private int editedVersion = -1;
    private Set<String> editedIds = Set.of();
    private SkillGraphSnapshot dragBase;
    private Vec2 dragShownAt;
    private SkillGraphSnapshot dragShown;
    private EditorPreview preview;
    private SkillGraphSnapshot served;
    private Tool tool = Tool.MOVE;
    private String selectedNode;
    private LayoutOverrides.Pair selectedEdge;
    private String linkFrom;
    private String hoverNode;
    private String dragNode;
    private Vec2 dragAt;
    private boolean pressed;
    private boolean moved;
    private double pressX;
    private double pressY;
    private PickerPopup picker;
    private ContextMenu menu;
    private UUID pendingApply;
    private long busyUntil;
    private Component message;
    private long messageUntil;
    boolean cameraPlaced;
    private IconButton applyButton;
    private IconButton discardButton;
    private boolean structuralChange;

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
        camera.setViewport(0, 0, width, height);
        layoutTools();
        layoutPanels();
        properties.rebuild();
    }

    private void layoutTools() {
        tools.forEach(this::removeWidget);
        tools.clear();
        List<String> keys = List.of("tool.move", "tool.link", "tool.add", "tool.delete", "tool.undo", "tool.redo", "tool.catalog", "tool.report");
        int widest = keys.stream().mapToInt(key -> IconButton.labelledWidth(font, EditorGui.text(key))).max().orElse(EditorGui.TOOL);
        toolWidth = width >= LABELLED_TOOLS_MIN_WIDTH ? Math.max(EditorGui.TOOL, widest) : EditorGui.TOOL;
        int x = EditorGui.EDGE;
        int y = EditorGui.EDGE + STATUS_HEIGHT + EditorGui.GAP;
        addTool(x, y, HudSprites.EDITOR_MOVE, keys.get(0), () -> chooseTool(Tool.MOVE));
        addTool(x, y += EditorGui.TOOL + TOOL_GAP, HudSprites.EDITOR_LINK, keys.get(1), () -> chooseTool(Tool.LINK));
        int addY = y + EditorGui.TOOL + GROUP_GAP;
        addTool(x, y += EditorGui.TOOL + GROUP_GAP, HudSprites.EDITOR_ADD, keys.get(2), () -> openAddMenu(x + toolWidth + 4, addY));
        addTool(x, y += EditorGui.TOOL + TOOL_GAP, HudSprites.EDITOR_DELETE, keys.get(3), this::deleteSelection);
        addTool(x, y += EditorGui.TOOL + GROUP_GAP, HudSprites.EDITOR_UNDO, keys.get(4), this::undo);
        addTool(x, y += EditorGui.TOOL + TOOL_GAP, HudSprites.EDITOR_REDO, keys.get(5), this::redo);
        addTool(x, y += EditorGui.TOOL + GROUP_GAP, HudSprites.EDITOR_CATALOG, keys.get(6), this::toggleCatalog);
        addTool(x, y += EditorGui.TOOL + TOOL_GAP, HudSprites.EDITOR_REPORT, keys.get(7), this::toggleReport);
        toolsBottom = y + EditorGui.TOOL;
        linkAction = addRenderableWidget(nodeAction(HudSprites.EDITOR_LINK, "action.link", () -> {
            chooseTool(Tool.LINK);
            linkFrom = selectedNode;
        }));
        unpinAction = addRenderableWidget(nodeAction(EditorIcons.ui("unpin"), "action.unpin", () -> {
            if (selectedNode != null) {
                apply(new EditorOperation.UnpinNode(selectedNode), false);
            }
        }));
        deleteAction = addRenderableWidget(nodeAction(HudSprites.EDITOR_DELETE, "action.delete", this::deleteSelection));
        applyButton = addRenderableWidget(new IconButton(width - EditorGui.EDGE - APPLY_WIDTH, EditorGui.EDGE, APPLY_WIDTH, STATUS_HEIGHT,
                IconButton.Icon.sprite(HudSprites.EDITOR_APPLY), EditorGui.text("apply"), button -> apply()).centered());
        int discardWidth = narrow() ? STATUS_HEIGHT : DISCARD_WIDTH;
        discardButton = addRenderableWidget(new IconButton(width - 2 * EditorGui.EDGE - APPLY_WIDTH - discardWidth, EditorGui.EDGE, discardWidth,
                STATUS_HEIGHT, IconButton.Icon.sprite(HudSprites.EDITOR_DISCARD), EditorGui.text("discard"), button -> confirmDiscard()).centered());
        discardButton.setTooltip(Tooltip.create(EditorGui.text("discard")));
        refreshButtons();
    }

    private IconButton nodeAction(ResourceLocation icon, String key, Runnable action) {
        IconButton button = IconButton.square(ACTION_SIZE, icon, EditorGui.text(key), pressed -> action.run());
        button.setTooltip(Tooltip.create(EditorGui.text(key)));
        button.visible = false;
        return button;
    }

    private void addTool(int x, int y, ResourceLocation icon, String key, Runnable action) {
        IconButton button = new IconButton(x, y, toolWidth, EditorGui.TOOL, IconButton.Icon.sprite(icon), EditorGui.text(key), pressed -> action.run());
        button.setTooltip(Tooltip.create(EditorGui.text(key + ".hint")));
        tools.add(addRenderableWidget(button));
    }

    private void toggleCatalog() {
        catalog.toggle();
        if (narrow() && catalog.isOpen()) {
            clearSelection();
            properties.hide();
        }
        layoutPanels();
    }

    private void toggleReport() {
        report.toggle();
        layoutPanels();
    }

    private int panelsLeft() {
        return EditorGui.EDGE + toolWidth + EditorGui.GAP;
    }

    private int propertiesLeft() {
        return width - EditorGui.EDGE - PropertyPanel.widthFor(width);
    }

    void layoutPanels() {
        int panelTop = EditorGui.EDGE + STATUS_HEIGHT + EditorGui.GAP;
        report.bounds(panelsLeft(), height - EditorGui.EDGE, width - panelsLeft() - EditorGui.EDGE, height < SHORT_SCREEN ? 2 : 5);
        int reportHeight = report.isOpen() ? report.height() + EditorGui.GAP : 0;
        int panelHeight = height - panelTop - EditorGui.EDGE - reportHeight;
        int rightWidth = PropertyPanel.widthFor(width);
        if (narrow()) {
            catalog.bounds(propertiesLeft(), panelTop, rightWidth, panelHeight);
        } else {
            catalog.bounds(panelsLeft(), panelTop, CatalogBrowser.widthFor(width), panelHeight);
        }
        properties.bounds(propertiesLeft(), panelTop, rightWidth, panelHeight);
        guide.place(font, propertiesLeft(), panelTop, rightWidth);
        freeTop = panelTop;
        freeBottom = height - EditorGui.EDGE - reportHeight;
    }

    private boolean narrow() {
        return width < NARROW_SCREEN;
    }

    private int freeLeft() {
        return panelsLeft() + (catalog.isOpen() && !narrow() ? catalog.width() + EditorGui.GAP : 0);
    }

    private void focusOn(Vec2 position) {
        double freeX = (freeLeft() + propertiesLeft() - EditorGui.GAP) / 2.0;
        double freeY = (freeTop + freeBottom) / 2.0;
        glide.to(camera, new Vec2(position.x() + (camera.vcx() - freeX) / camera.zoomValue(),
                position.y() + (camera.vcy() - freeY) / camera.zoomValue()));
    }

    void reloaded() {
        pendingApply = null;
        clearSelection();
        properties.hide();
        preview = null;
        catalog.rebuild();
        flash(EditorGui.text("reloaded"));
    }

    private void onStateChanged() {
        EditorState.lastResult().filter(result -> result.requestId().equals(pendingApply)).ifPresent(result -> {
            flash(result.ok() ? EditorGui.text("applied") : EditorGui.text("apply_failed", result.errors().size()));
            if (!result.ok()) {
                pendingApply = null;
                report.show();
                layoutPanels();
            }
        });
    }

    private boolean busy() {
        return pendingApply != null && Util.getMillis() < busyUntil;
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
            List<SkillNodeDefinition> nodes = graph.nodes().values().stream()
                    .map(node -> node.id().equals(dragNode) ? node.withPosition(dragAt) : node).toList();
            dragShown = new SkillGraphSnapshot(graph.treeId(), nodes, graph.connections(), graph.sectors(),
                    List.copyOf(graph.exclusiveGroups().values()));
            dragBase = graph;
            dragShownAt = dragAt;
        }
        return dragShown;
    }

    @Override
    public void tick() {
        super.tick();
        if (EditorState.document().isEmpty()) {
            onClose();
            return;
        }
        if (structuralChange) {
            structuralChange = false;
            properties.rebuild();
            catalog.rebuild();
        }
        refreshButtons();
        refreshReport();
    }

    private void refreshReport() {
        SkillGraphSnapshot graph = graph();
        if (preview == null || graph == null) {
            return;
        }
        ReportKey key = new ReportKey(document().version(), preview.issues(document()), preview.layoutReport(),
                EditorState.lastResult().orElse(null), graph);
        if (key.equals(reportKey)) {
            return;
        }
        reportKey = key;
        int before = report.height();
        report.lines(ReportLines.of(document(), preview, graph, EditorState.lastResult()));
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
        for (int index = 0; index < tools.size(); index++) {
            tools.get(index).choose((index == 0 && tool == Tool.MOVE) || (index == 1 && tool == Tool.LINK)
                    || (index == 6 && catalog.isOpen()) || (index == 7 && report.isOpen()));
        }
        tools.get(4).active = document().canUndo();
        tools.get(5).active = document().canRedo();
        tools.get(3).active = selectedNode != null || selectedEdge != null;
    }

    private void placeCamera(SkillGraphSnapshot graph) {
        if (cameraPlaced) {
            return;
        }
        camera.fit(graph.minX(), graph.minY(), graph.maxX(), graph.maxY(), FIT_MARGIN);
        cameraPlaced = true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        BackgroundRenderer.render(graphics, width, height, camera.centerX(), camera.centerY(), Util.getMillis() / 1000.0);
        SkillGraphSnapshot graph = shownGraph();
        if (graph == null || EditorState.document().isEmpty()) {
            graphics.drawCenteredString(font, EditorGui.text("waiting"), width / 2, height / 2, Palette.textDim());
            return;
        }
        placeCamera(graph);
        hoverNode = overlayAt(mouseX, mouseY) ? null : nodeAt(graph, mouseX, mouseY);
        GraphRenderer.edges(graphics, graph, camera, id -> NodeState.AVAILABLE, Set.of(), GraphRenderer.Fade.NONE);
        GraphRenderer.portalLinks(graphics, graph, camera, selectedNode, GraphRenderer.Fade.NONE, Util.getMillis() / 1000.0);
        renderSelectedEdge(graphics, graph);
        double time = Util.getMillis() / 1000.0;
        for (SkillNodeDefinition node : graph.nodes().values()) {
            boolean focused = node.id().equals(selectedNode) || node.id().equals(hoverNode);
            GraphRenderer.node(sprites, node, camera, NodeState.AVAILABLE, true, focused, node.id().equals(linkFrom), false, false,
                    GraphRenderer.Ranks.NONE, GraphRenderer.Fade.NONE, time);
        }
        sprites.draw(graphics);
        renderPins(graphics, graph);
        renderEdited(graphics, graph);
        renderLinkBand(graphics, graph, mouseX, mouseY);
        renderPanels(graphics, mouseX, mouseY);
    }

    private void renderEdited(GuiGraphics graphics, SkillGraphSnapshot graph) {
        for (String id : editedNodes(graph)) {
            graph.node(id).ifPresent(node -> {
                double radius = GraphRenderer.screenRadius(node, camera);
                int x = (int) (camera.toScreenX(node.position().x()) - radius * 0.75) - EDITED_MARK / 2;
                int y = (int) (camera.toScreenY(node.position().y()) - radius * 0.75) - EDITED_MARK / 2;
                graphics.fill(x - 1, y - 1, x + EDITED_MARK + 1, y + EDITED_MARK + 1, EDITED_RIM);
                graphics.fill(x, y, x + EDITED_MARK, y + EDITED_MARK, Palette.GOLD);
            });
        }
    }

    private Set<String> editedNodes(SkillGraphSnapshot graph) {
        if (graph != editedGraph || document().version() != editedVersion) {
            editedGraph = graph;
            editedVersion = document().version();
            EditorDocument document = document();
            editedIds = graph.nodes().values().stream().filter(node -> {
                List<Source> sources = NodeSources.of(document, node);
                return !sources.isEmpty() && document.changed(sources.get(sources.size() - 1).path(), sources.get(sources.size() - 1).pointer());
            }).map(SkillNodeDefinition::id).collect(Collectors.toUnmodifiableSet());
        }
        return editedIds;
    }

    private void renderLinkBand(GuiGraphics graphics, SkillGraphSnapshot graph, int mouseX, int mouseY) {
        if (tool != Tool.LINK || linkFrom == null) {
            return;
        }
        graph.node(linkFrom).ifPresent(node -> {
            LineBatch line = new LineBatch(graphics);
            line.segment(camera.toScreenX(node.position().x()), camera.toScreenY(node.position().y()), mouseX, mouseY,
                    GraphRenderer.edgeWidth(camera) + 1f, Palette.GOLD);
            line.draw();
        });
    }

    private void placeNodeActions() {
        SkillGraphSnapshot graph = EditorState.document().isPresent() ? graph() : null;
        Optional<SkillNodeDefinition> node = graph == null || selectedNode == null || pressed ? Optional.empty() : graph.node(selectedNode);
        List<IconButton> shown = new ArrayList<>();
        node.ifPresent(selected -> {
            shown.add(linkAction);
            if (preview != null && preview.pins().containsKey(selected.id())) {
                shown.add(unpinAction);
            }
            if (removalOf(selected).isPresent()) {
                shown.add(deleteAction);
            }
        });
        List.of(linkAction, unpinAction, deleteAction).forEach(button -> button.visible = false);
        if (node.isEmpty()) {
            return;
        }
        SkillNodeDefinition selected = node.get();
        int total = shown.size() * (ACTION_SIZE + 2) - 2;
        int x = (int) camera.toScreenX(selected.position().x()) - total / 2;
        int y = (int) (camera.toScreenY(selected.position().y()) + GraphRenderer.screenRadius(selected, camera)) + 4;
        if (overlayAt(x, y) || overlayAt(x + total, y + ACTION_SIZE) || y + ACTION_SIZE > height || x < 0 || x + total > width) {
            return;
        }
        for (IconButton button : shown) {
            button.setX(x);
            button.setY(y);
            button.visible = true;
            x += ACTION_SIZE + 2;
        }
    }

    private void renderPanels(GuiGraphics graphics, int mouseX, int mouseY) {
        renderStatus(graphics);
        int toolsTop = EditorGui.EDGE + STATUS_HEIGHT + EditorGui.GAP;
        EditorGui.panel(graphics, EditorGui.EDGE - TOOLBAR_RIM, toolsTop - TOOLBAR_RIM, toolWidth + 2 * TOOLBAR_RIM,
                toolsBottom - toolsTop + 2 * TOOLBAR_RIM);
        catalog.render(graphics, mouseX, mouseY);
        if (properties.isOpen()) {
            properties.render(graphics, mouseX, mouseY);
        } else if (!(narrow() && catalog.isOpen())) {
            guide.render(graphics, font);
        }
        report.render(graphics, font, mouseX, mouseY);
        renderHint(graphics);
    }

    private void renderSelectedEdge(GuiGraphics graphics, SkillGraphSnapshot graph) {
        if (selectedEdge == null || !graph.contains(selectedEdge.a()) || !graph.contains(selectedEdge.b())) {
            return;
        }
        Vec2 a = graph.nodes().get(selectedEdge.a()).position();
        Vec2 b = graph.nodes().get(selectedEdge.b()).position();
        LineBatch line = new LineBatch(graphics);
        line.segment(camera.toScreenX(a.x()), camera.toScreenY(a.y()), camera.toScreenX(b.x()), camera.toScreenY(b.y()),
                GraphRenderer.edgeWidth(camera) + 2f, Palette.GOLD);
        line.draw();
    }

    private void renderPins(GuiGraphics graphics, SkillGraphSnapshot graph) {
        if (preview == null) {
            return;
        }
        for (String id : preview.pins().keySet()) {
            graph.node(id).ifPresent(node -> {
                double radius = GraphRenderer.screenRadius(node, camera);
                int x = (int) (camera.toScreenX(node.position().x()) + radius * 0.6);
                int y = (int) (camera.toScreenY(node.position().y()) - radius * 0.6 - PIN_SIZE);
                EditorGui.icon(graphics, HudSprites.EDITOR_PIN, x, y, PIN_SIZE);
            });
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mouseAtX = mouseX;
        mouseAtY = mouseY;
        glide.step(camera);
        placeNodeActions();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderOverlays(graphics, mouseX, mouseY, partialTick);
    }

    private void renderStatus(GuiGraphics graphics) {
        int right = discardButton.getX() - EditorGui.GAP;
        EditorGui.panel(graphics, EditorGui.EDGE, EditorGui.EDGE, right - EditorGui.EDGE, STATUS_HEIGHT);
        Component title = EditorGui.text("status");
        int x = EditorGui.EDGE + 6;
        graphics.drawString(font, title, x, EditorGui.EDGE + 5, Palette.GOLD, true);
        x += font.width(title) + 8;
        int changes = document().changedCount();
        Component state = busy() ? EditorGui.text("applying") : changes > 0 ? EditorGui.text("state.dirty", changes) : EditorGui.text("state.clean");
        x = chip(graphics, x, right, state, changes > 0 || busy() ? Palette.GOLD : Palette.textDim());
        long errors = report.errors();
        errorChipLeft = x;
        errorChipRight = errors > 0 ? chip(graphics, x, right, EditorGui.text("state.errors", errors), EditorGui.ERROR) : x;
    }

    private int chip(GuiGraphics graphics, int x, int right, Component text, int color) {
        int chipWidth = font.width(text) + 2 * CHIP_PAD;
        if (x + chipWidth > right - CHIP_PAD) {
            return x;
        }
        int top = EditorGui.EDGE + 3;
        graphics.fill(x, top, x + chipWidth, EditorGui.EDGE + STATUS_HEIGHT - 3, (color & 0x00FFFFFF) | CHIP_FILL_ALPHA);
        graphics.renderOutline(x, top, chipWidth, STATUS_HEIGHT - 6, (color & 0x00FFFFFF) | CHIP_LINE_ALPHA);
        graphics.drawString(font, text, x + CHIP_PAD, EditorGui.EDGE + 5, color, false);
        return x + chipWidth + CHIP_PAD;
    }

    private void renderHint(GuiGraphics graphics) {
        boolean flashing = message != null && Util.getMillis() < messageUntil;
        Component text = flashing ? message : hint();
        int left = freeLeft();
        int right = propertiesLeft() - EditorGui.GAP;
        String shown = fitted(text.getString(), right - left - 2 * HINT_PAD);
        if (shown.isEmpty()) {
            return;
        }
        int hintWidth = font.width(shown) + 2 * HINT_PAD;
        int x = (left + right - hintWidth) / 2;
        int y = height - EditorGui.EDGE - HINT_HEIGHT - (report.isOpen() ? report.height() + EditorGui.GAP : 0);
        EditorGui.panel(graphics, x, y, hintWidth, HINT_HEIGHT);
        graphics.drawString(font, shown, x + HINT_PAD, y + 4, flashing ? Palette.GOLD : Palette.TEXT, false);
    }

    private String fitted(String text, int room) {
        String shown = text;
        while (font.width(shown) > room && shown.contains(HINT_SEPARATOR)) {
            shown = shown.substring(0, shown.lastIndexOf(HINT_SEPARATOR));
        }
        return font.width(shown) > room ? font.plainSubstrByWidth(shown, Math.max(0, room)) : shown;
    }

    private Component hint() {
        if (busy()) {
            return EditorGui.text("applying");
        }
        if (getFocused() instanceof EditBox) {
            return EditorGui.text("hint.typing");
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
        if (hoverNode != null && picker == null && menu == null && !pressed) {
            renderNodeTooltip(graphics, mouseX, mouseY);
        }
        graphics.pose().popPose();
    }

    private void renderNodeTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        SkillGraphSnapshot graph = graph();
        graph.node(hoverNode).ifPresent(node -> {
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(EditorGui.readable(node.nameKey()).getVisualOrderText());
            lines.add(Component.literal(kindOf(node)).withStyle(style -> style.withColor(Palette.HEADING)).getVisualOrderText());
            if (preview.pins().containsKey(node.id())) {
                lines.add(EditorGui.text("pinned").withStyle(style -> style.withColor(Palette.GOLD)).getVisualOrderText());
            }
            if (editedIds.contains(node.id())) {
                lines.add(EditorGui.text("edited").withStyle(style -> style.withColor(Palette.GOLD)).getVisualOrderText());
            }
            lines.add(EditorGui.text("tooltip.actions").withStyle(style -> style.withColor(Palette.textDim())).getVisualOrderText());
            lines.add(Component.literal(node.id()).withStyle(style -> style.withColor(Palette.textDim())).getVisualOrderText());
            TooltipPanel.render(graphics, font, lines, mouseX, mouseY, propertiesLeft() - EditorGui.GAP);
        });
    }

    private String kindOf(SkillNodeDefinition node) {
        String kind = Labels.value(node.type().name().toLowerCase(Locale.ROOT));
        String home = node.cluster().equals(node.sector()) ? Labels.of(EffectSchema.Kind.CLASS, node.sector(), document())
                : document().entry(Folder.THEMES, node.cluster()).flatMap(theme -> JsonPointer.string(theme, "name"))
                .map(name -> EditorGui.readable(name).getString()).orElseGet(() -> ReadableIds.of(node.cluster()));
        return kind + " · " + home;
    }

    private boolean overlayAt(double mouseX, double mouseY) {
        return (picker != null && picker.contains(mouseX, mouseY)) || (menu != null && menu.contains(mouseX, mouseY))
                || properties.contains(mouseX, mouseY) || (!properties.isOpen() && !(narrow() && catalog.isOpen()) && guide.contains(mouseX, mouseY))
                || catalog.contains(mouseX, mouseY) || report.contains(mouseX, mouseY)
                || (mouseX < EditorGui.EDGE + toolWidth + TOOLBAR_RIM && mouseY < toolsBottom + TOOLBAR_RIM)
                || mouseY < EditorGui.EDGE + STATUS_HEIGHT + 2;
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
        Vec2 a = graph.nodes().get(connection.a()).position();
        Vec2 b = graph.nodes().get(connection.b()).position();
        double ax = camera.toScreenX(a.x());
        double ay = camera.toScreenY(a.y());
        double bx = camera.toScreenX(b.x());
        double by = camera.toScreenY(b.y());
        double length = (bx - ax) * (bx - ax) + (by - ay) * (by - ay);
        double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((mouseX - ax) * (bx - ax) + (mouseY - ay) * (by - ay)) / length));
        return Math.hypot(mouseX - (ax + t * (bx - ax)), mouseY - (ay + t * (by - ay)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (busy()) {
            return true;
        }
        if (picker != null) {
            if (!picker.contains(mouseX, mouseY)) {
                picker = null;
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
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (mouseX >= errorChipLeft && mouseX < errorChipRight && mouseY >= EditorGui.EDGE && mouseY < EditorGui.EDGE + STATUS_HEIGHT) {
            report.show();
            layoutPanels();
            return true;
        }
        if (getFocused() != null) {
            setFocused(null);
            document().endTyping();
        }
        if (catalog.click(mouseX, mouseY) || report.click(mouseX, mouseY) || properties.contains(mouseX, mouseY) || overlayAt(mouseX, mouseY)) {
            return true;
        }
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            openContextMenu(graph, mouseX, mouseY);
            return true;
        }
        pressed = true;
        moved = false;
        pressX = mouseX;
        pressY = mouseY;
        dragNode = tool == Tool.MOVE && button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? nodeAt(graph, mouseX, mouseY) : null;
        return true;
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
        if (dragNode != null) {
            double x = camera.toTreeX(mouseX);
            double y = camera.toTreeY(mouseY);
            dragAt = hasShiftDown() ? new Vec2(Math.round(x / GRID) * GRID, Math.round(y / GRID) * GRID) : new Vec2(Math.round(x), Math.round(y));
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
        if (moved && dragNode != null && dragAt != null) {
            apply(new EditorOperation.PinNode(dragNode, dragAt.x(), dragAt.y()), false);
            select(dragNode);
        } else if (!moved && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            clickTree(mouseX, mouseY);
        }
        dragNode = null;
        dragAt = null;
        return true;
    }

    private void clickTree(double mouseX, double mouseY) {
        SkillGraphSnapshot graph = graph();
        String clicked = nodeAt(graph, mouseX, mouseY);
        if (clicked != null && tool == Tool.LINK) {
            link(clicked);
            return;
        }
        if (clicked != null) {
            select(clicked);
            return;
        }
        Optional<SkillConnection> edge = edgeAt(graph, mouseX, mouseY);
        if (edge.isPresent()) {
            clearSelection();
            selectedEdge = new LayoutOverrides.Pair(edge.get().a(), edge.get().b());
            properties.hide();
            flash(EditorGui.text("edge_selected"));
            return;
        }
        clearSelection();
        showProperties(CatalogBrowser.sourcesOf(Folder.RULES, EditorDocument.NAMESPACE + ":main"));
    }

    private void link(String clicked) {
        if (linkFrom == null || linkFrom.equals(clicked)) {
            linkFrom = clicked;
            return;
        }
        apply(new EditorOperation.AddLink(linkFrom, clicked, "path"), false);
        linkFrom = null;
    }

    void select(String nodeId) {
        clearSelection();
        selectedNode = nodeId;
        graph().node(nodeId).ifPresent(node -> showProperties(NodeSources.of(document(), node)));
    }

    private void showProperties(List<Source> sources) {
        if (narrow() && catalog.isOpen()) {
            catalog.toggle();
            layoutPanels();
        }
        properties.show(sources);
    }

    private void clearSelection() {
        selectedNode = null;
        selectedEdge = null;
        linkFrom = null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (picker != null && picker.contains(mouseX, mouseY)) {
            picker.scroll(scrollY);
        } else if (properties.contains(mouseX, mouseY)) {
            properties.scroll(scrollY);
        } else if (catalog.contains(mouseX, mouseY)) {
            catalog.scroll(scrollY);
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
            return true;
        }
        if (picker != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                picker = null;
                return true;
            }
            return picker.keyPressed(key, scanCode, modifiers);
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (menu != null || linkFrom != null)) {
            menu = null;
            linkFrom = null;
            return true;
        }
        if (getFocused() instanceof EditBox) {
            boolean history = hasControlDown() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y);
            if (key != GLFW.GLFW_KEY_ESCAPE && !history) {
                return super.keyPressed(key, scanCode, modifiers);
            }
            setFocused(null);
            document().endTyping();
            if (!history) {
                return true;
            }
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
        if (key == GLFW.GLFW_KEY_C) {
            toggleCatalog();
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) {
            toggleReport();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        if (busy()) {
            return true;
        }
        return picker != null ? picker.charTyped(typed, modifiers) : super.charTyped(typed, modifiers);
    }

    private void chooseTool(Tool chosen) {
        tool = chosen;
        linkFrom = null;
    }

    private void undo() {
        if (document().undo()) {
            structuralChange = true;
        }
    }

    private void redo() {
        if (document().redo()) {
            structuralChange = true;
        }
    }

    private void deleteSelection() {
        if (selectedEdge != null) {
            apply(new EditorOperation.RemoveLink(selectedEdge.a(), selectedEdge.b()), true);
            selectedEdge = null;
            return;
        }
        if (selectedNode == null) {
            return;
        }
        Optional<EditorOperation> removal = graph().node(selectedNode).flatMap(this::removalOf);
        if (removal.isEmpty()) {
            flash(EditorGui.text("cannot_delete"));
            return;
        }
        apply(removal.get(), true);
        clearSelection();
        properties.hide();
    }

    private Optional<EditorOperation> removalOf(SkillNodeDefinition node) {
        List<Source> sources = NodeSources.of(document(), node);
        if (sources.isEmpty()) {
            return Optional.empty();
        }
        Source source = sources.get(0);
        return switch (source.schema()) {
            case LOOSE -> Optional.of(new EditorOperation.RemoveLooseNode(node.id()));
            case KEYSTONE -> Optional.of(new EditorOperation.RemoveEntry(Folder.KEYSTONES, node.id()));
            case NOTABLE -> Optional.of(new EditorOperation.RemoveNotable(node.cluster(), node.id().substring(node.id().lastIndexOf('/') + 1)));
            default -> Optional.empty();
        };
    }

    void openContextMenu(SkillGraphSnapshot graph, double mouseX, double mouseY) {
        String node = nodeAt(graph, mouseX, mouseY);
        if (node != null) {
            select(node);
            List<ContextMenu.Item> items = new ArrayList<>();
            if (preview.pins().containsKey(node)) {
                items.add(new ContextMenu.Item(EditorIcons.ui("unpin"), EditorGui.text("menu.unpin"), () -> apply(new EditorOperation.UnpinNode(node), false)));
            }
            items.add(new ContextMenu.Item(HudSprites.EDITOR_LINK, EditorGui.text("menu.link_from"), () -> {
                chooseTool(Tool.LINK);
                linkFrom = node;
            }));
            graph.node(node).flatMap(this::removalOf).ifPresent(removal -> items.add(new ContextMenu.Item(HudSprites.EDITOR_DELETE, EditorGui.text("menu.delete"),
                    this::deleteSelection)));
            openMenu(items, mouseX, mouseY);
            return;
        }
        openAddMenu(mouseX, mouseY);
    }

    private void openAddMenu(double mouseX, double mouseY) {
        SkillGraphSnapshot graph = graph();
        if (graph == null) {
            return;
        }
        Vec2 at = new Vec2(camera.toTreeX(mouseX), camera.toTreeY(mouseY));
        String classId = nearestClass(graph, at);
        List<ContextMenu.Item> items = List.of(
                new ContextMenu.Item(EditorIcons.value("notable").orElse(null), EditorGui.text("menu.new_notable"), () -> pickThemeForNotable(classId, (int) mouseX, (int) mouseY)),
                new ContextMenu.Item(EditorIcons.ui("loose"), EditorGui.text("menu.new_loose"), () -> addLooseNode(graph, classId, at)),
                new ContextMenu.Item(EditorIcons.ui("keystone"), EditorGui.text("menu.new_keystone"), () -> addEntry(EntryTemplates.newKeystone(document(), classId))),
                new ContextMenu.Item(EditorIcons.ui("theme"), EditorGui.text("menu.new_theme"), () -> addEntry(EntryTemplates.newTheme(document(), classId))));
        openMenu(items, mouseX, mouseY);
    }

    private void openMenu(List<ContextMenu.Item> items, double mouseX, double mouseY) {
        menu = new ContextMenu(items);
        menu.place(font, (int) mouseX, (int) mouseY, width, height);
    }

    private void pickThemeForNotable(String classId, int x, int y) {
        List<String> themes = document().ids(Folder.THEMES).stream().filter(id -> document().entry(Folder.THEMES, id)
                .flatMap(theme -> JsonPointer.string(theme, "class")).filter(classId::equals).isPresent()).toList();
        if (themes.isEmpty()) {
            flash(EditorGui.text("no_theme"));
            return;
        }
        IconPreview.Painter themeIcons = (graphics, theme, iconX, iconY) -> document().entry(Folder.THEMES, theme)
                .flatMap(json -> JsonPointer.string(json, "icon")).map(icon -> IconPreview.draw(graphics, icon, iconX, iconY, EditorIcons.SIZE))
                .orElse(false);
        pick(EditorGui.text("menu.new_notable"), themes, false, themeIcons, theme -> document().entry(Folder.THEMES, theme)
                .flatMap(json -> JsonPointer.string(json, "name")).map(name -> EditorGui.readable(name).getString())
                .orElseGet(() -> ReadableIds.of(theme)), x, y, theme -> {
            EditorOperation.AddNotable added = EntryTemplates.newNotable(document(), theme);
            apply(added, true);
            String index = Integer.toString(document().entry(Folder.THEMES, theme).orElseThrow().getAsJsonArray("notables").size() - 1);
            showProperties(List.of(new Source(EntrySchema.NOTABLE, Folder.THEMES.path(theme),
                    "/notables/" + index)));
            flash(EditorGui.text("notable_added"));
        });
    }

    private void addLooseNode(SkillGraphSnapshot graph, String classId, Vec2 at) {
        EditorOperation.AddLooseNode added = EntryTemplates.newLooseNode(document(), classId, at, graph.ids());
        String id = added.json().get("id").getAsString();
        apply(added, true);
        nearestNode(graph, at).ifPresent(neighbour -> apply(new EditorOperation.AddLink(neighbour, id, "path"), true));
        select(id);
    }

    private void addEntry(EditorOperation.AddEntry added) {
        apply(added, true);
        Folder folder = added.folder();
        showProperties(CatalogBrowser.sourcesOf(folder, added.id()));
        flash(EditorGui.text("entry_added", added.id()));
    }

    private static String nearestClass(SkillGraphSnapshot graph, Vec2 at) {
        return graph.nodes().values().stream().filter(node -> node.type() == NodeType.ROOT)
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(at))).map(SkillNodeDefinition::sector)
                .orElse(graph.sectors().get(0).id());
    }

    private static Optional<String> nearestNode(SkillGraphSnapshot graph, Vec2 at) {
        return graph.nodes().values().stream().filter(node -> node.type() != NodeType.PORTAL)
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(at))).map(SkillNodeDefinition::id);
    }

    private void followReportLine(ReportPanel.Line line) {
        if (line.target() == null) {
            return;
        }
        SkillGraphSnapshot graph = graph();
        if (graph != null && graph.contains(line.target())) {
            SkillNodeDefinition node = graph.nodes().get(line.target());
            focusOn(node.position());
            select(node.id());
            return;
        }
        Folder.of(line.target()).filter(folder -> folder != Folder.LAYOUT)
                .ifPresent(folder -> showProperties(CatalogBrowser.sourcesOf(folder, Folder.id(line.target()))));
    }

    void apply() {
        if (busy() || !document().isDirty()) {
            return;
        }
        if (preview != null && preview.hasLocalErrors(document())) {
            report.show();
            layoutPanels();
            return;
        }
        byte[] changed = EditorCodec.pack(EditorDocument.toText(document().changedFiles()));
        if (changed.length > EditorCodec.MAX_PACKED_BYTES) {
            flash(Component.translatable(EditorSessions.TOO_BIG));
            return;
        }
        pendingApply = UUID.randomUUID();
        busyUntil = Util.getMillis() + APPLY_WAIT_MILLIS;
        PacketDistributor.sendToServer(new Payloads.EditorApply(pendingApply, EditorState.treeRevision(), changed));
        flash(EditorGui.text("applying", document().changedCount()));
    }

    private void confirmDiscard() {
        menu = new ContextMenu(List.of(new ContextMenu.Item(HudSprites.EDITOR_DISCARD, EditorGui.text("confirm.discard"), () -> {
            document().revertAll();
            structuralChange = true;
            clearSelection();
            properties.hide();
        }), new ContextMenu.Item(HudSprites.EDITOR_APPLY, EditorGui.text("confirm.keep"), () -> { })));
        menu.place(font, discardButton.getX(), discardButton.getY() + discardButton.getHeight() + 2, width, height);
    }

    @Override
    public void removed() {
        EditorState.listen(() -> { });
    }

    private void flash(Component text) {
        message = text;
        messageUntil = Util.getMillis() + MESSAGE_MILLIS;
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
        picker = new PickerPopup(font, title, options, optional, painter, label, picked -> {
            picker = null;
            onPick.accept(picked);
        });
        picker.place(x, y, width, height);
    }

    @Override
    public List<LocalIssues.Located> issues() {
        return preview == null ? List.of() : preview.issues(document());
    }

    @Override
    public void select(List<Source> sources) {
        clearSelection();
        if (sources.isEmpty()) {
            properties.hide();
        } else {
            showProperties(sources);
        }
    }

    @Override
    public void focusClass(String classId) {
        SkillGraphSnapshot graph = graph();
        if (graph != null) {
            graph.node(classId + "/hub").ifPresent(hub -> focusOn(hub.position()));
        }
    }

    @Override
    public String currentClass() {
        SkillGraphSnapshot graph = graph();
        if (graph != null && selectedNode != null && graph.contains(selectedNode)) {
            return graph.nodes().get(selectedNode).sector();
        }
        return document().ids(Folder.CLASSES).stream().findFirst().orElse(EditorDocument.NAMESPACE + ":new_class");
    }

    @Override
    public <T extends AbstractWidget> T add(T widget) {
        return addRenderableWidget(widget);
    }

    @Override
    public void remove(AbstractWidget widget) {
        removeWidget(widget);
    }

}
