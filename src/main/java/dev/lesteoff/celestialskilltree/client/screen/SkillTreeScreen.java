package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.TreeKeys;
import dev.lesteoff.celestialskilltree.client.editor.EditorTour;
import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.render.SpriteBatch;
import dev.lesteoff.celestialskilltree.client.render.TreeImageRenderer;
import dev.lesteoff.celestialskilltree.client.sound.TreeSounds;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.effects.BorrowedNodes;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.RefundService;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.progression.ToggleService;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.stream.Collectors;

public final class SkillTreeScreen extends Screen {
    enum Panel {
        NONE, STATS, RESET, DEPENDENTS, REFUND, HELP;

        boolean isModal() {
            return this != NONE && this != STATS;
        }
    }

    private static final double DRAG_THRESHOLD_WINDOW_PX = 4.0;
    private static final double HIT_MARGIN_GUI_PX = 2.0;
    private static final long MESSAGE_MILLIS = 4000;
    private static final int SYNC_RETRY_TICKS = 40;
    private static final int MIN_SEARCH_LENGTH = 2;
    private static final double OPENING_ZOOM = 0.4;
    private static final double FIT_PADDING = 40;
    private static final double HIDDEN_TAB_PRESENCE = 0.5;
    private static final double MIN_FOCUS_DIRECTION_COSINE = 0.5;
    private static final double NEIGHBOUR_FOCUS_BONUS = 15;
    private static final double FOCUS_ZOOM = 1.0;
    private static final double MAX_FRAME_SECONDS = 0.1;
    private static final int ZOOM_LABEL_RISE = 8;
    private static final float STARGAZING_PITCH = -70f;
    private static final int REAL_SKY_TINT = 0x40050C10;
    private static final int MIN_TOOLTIP_WIDTH = 120;
    private static final int MAX_TOOLTIP_WIDTH = 260;
    private static final long STATS_REFRESH_MILLIS = 500;
    private static final Set<String> POINT_BOUGHT_MESSAGES = Set.of(Payloads.TransactionResult.POINT_BOUGHT,
            Payloads.TransactionResult.POINTS_BOUGHT);
    private static final PendingSelection MARKS_IN_THIS_WORLD = new PendingSelection();
    private static final int UNMATCHED_VEIL = 0xB006060A;
    private static final int TOUR_SIDE_GAP = 24;
    private static final int TOUR_CONFIRM_RISE = 130;
    private static final double TOUR_ROOT_MARGIN = 120;

    final Camera camera = new Camera();
    private final SpriteBatch sprites = new SpriteBatch();
    final TreeHud hud = new TreeHud(new TreeHud.Actions() {
        @Override
        public void buy(int count) {
            buyPoints(count);
        }

        @Override
        public void toggleStats() {
            SkillTreeScreen.this.toggleStats();
        }

        @Override
        public void confirm() {
            SkillTreeScreen.this.confirm();
        }

        @Override
        public void cancel() {
            cancelPending();
        }

        @Override
        public void openCommunity() {
            minecraft.setScreen(new CommunityScreen(SkillTreeScreen.this));
        }

        @Override
        public void openClass() {
            minecraft.setScreen(new ClassScreen(SkillTreeScreen.this));
        }

        @Override
        public void openAscension() {
            minecraft.setScreen(new AscensionScreen(SkillTreeScreen.this));
        }

        @Override
        public void openSign() {
            minecraft.setScreen(new BirthSignScreen(SkillTreeScreen.this));
        }

        @Override
        public void showChart() {
            SkillTreeScreen.this.showChart();
        }

        @Override
        public void showHiddenRegion() {
            SkillTreeScreen.this.showHiddenRegion();
        }

        @Override
        public void home() {
            SkillTreeScreen.this.home();
        }

        @Override
        public void fit() {
            SkillTreeScreen.this.fit();
        }

        @Override
        public void toggleHelp() {
            panel = panel == Panel.HELP ? Panel.NONE : Panel.HELP;
        }

        @Override
        public void search(String query) {
            onSearch(query);
        }
    });
    private StatsSheet statsCache;
    private List<Object> statsKey = List.of();
    private long statsAt;
    private List<Component> panelLines = List.of();
    private List<Object> panelKey = List.of();
    final PendingSelection pending = MARKS_IN_THIS_WORLD;
    final Set<String> searchHits = new LinkedHashSet<>();
    private final Map<SkillNodeDefinition, String> searchTexts = new IdentityHashMap<>();
    private final PanelRenderer panelRenderer = new PanelRenderer();
    final StatsSheetRenderer statsRenderer = new StatsSheetRenderer();
    private final long openedAt = Util.getMillis();
    private final OpeningReveal reveal = new OpeningReveal();
    private final ConfirmSparks sparks = new ConfirmSparks();
    private final SkyTransition transition = new SkyTransition();
    private boolean openingSoundPlayed;
    List<String> confirming = List.of();
    NodeStates nodeStates = NodeStates.EMPTY;
    boolean statesDirty = true;
    boolean cameraPlaced;
    private long seenStateRevision = -1;

    Panel panel = Panel.NONE;
    private Panel narratedPanel = Panel.NONE;
    EditorTour tour;
    private String dependentsOf;
    private Set<String> dependents = Set.of();
    private String refundOf;
    private RefundService.Plan refundPlan;

    private String hoverId;
    String focusId;
    private boolean readingByKeyboard;
    private final CameraGlide glide = new CameraGlide();
    private String routeFor;
    private Optional<PathFinder.Route> route = Optional.empty();
    private TooltipCard tooltipCache;
    private List<Object> tooltipKey = List.of();
    private final Map<KeyMapping, Runnable> keyActions = new LinkedHashMap<>();
    private boolean syncRequested;
    private int ticksWaitingForSync;
    private long lastFrameAt = Util.getMillis();

    private boolean pressed;
    private boolean dragging;
    private int pressButton;
    private double pressX;
    private double pressY;

    Component message;
    private long messageUntil;
    private int searchIndex = -1;

    private boolean stargazing;
    private float pitchBeforeStargazing;

    double simulatedMouseX = Double.NaN;
    double simulatedMouseY = Double.NaN;

    public SkillTreeScreen() {
        super(Component.translatable("gui.celestialskilltree.title"));
        bindKeys();
    }

    private void bindKeys() {
        keyActions.put(TreeKeys.UNDO, () -> travelPending(pending.undo()));
        keyActions.put(TreeKeys.REDO, () -> travelPending(pending.redo()));
        keyActions.put(TreeKeys.SEARCH, this::focusSearch);
        keyActions.put(TreeKeys.CONFIRM, this::confirm);
        keyActions.put(TreeKeys.MARK, this::toggleFocused);
        keyActions.put(TreeKeys.TOGGLE, () -> sendToggle(focusId));
        keyActions.put(TreeKeys.BUY, hud::buy);
        keyActions.put(TreeKeys.STATS, this::toggleStats);
        keyActions.put(TreeKeys.HOME, this::home);
        keyActions.put(TreeKeys.FIT, this::fit);
        keyActions.put(TreeKeys.NEXT_HIT, () -> stepSearchHit(hasShiftDown() ? -1 : 1));
        keyActions.put(TreeKeys.HELP, () -> panel = Panel.HELP);
        keyActions.put(TreeKeys.ZOOM_IN, () -> zoomAround(camera.vcx(), camera.vcy(), 1));
        keyActions.put(TreeKeys.ZOOM_OUT, () -> zoomAround(camera.vcx(), camera.vcy(), -1));
        keyActions.put(TreeKeys.FOCUS_UP, () -> moveFocus(0, -1));
        keyActions.put(TreeKeys.FOCUS_LEFT, () -> moveFocus(-1, 0));
        keyActions.put(TreeKeys.FOCUS_DOWN, () -> moveFocus(0, 1));
        keyActions.put(TreeKeys.FOCUS_RIGHT, () -> moveFocus(1, 0));
        List.of(TreeKeys.PAN_UP, TreeKeys.PAN_LEFT, TreeKeys.PAN_DOWN, TreeKeys.PAN_RIGHT).forEach(pan -> keyActions.put(pan, () -> { }));
        keyActions.put(ClientSetup.OPEN_KEY, this::closeTopmost);
    }

    public static void leaveWorld() {
        MARKS_IN_THIS_WORLD.leaveWorld();
    }

    private void toggleStats() {
        panel = panel == Panel.STATS ? Panel.NONE : Panel.STATS;
    }

    public static SkillTreeScreen underTheRealSky() {
        SkillTreeScreen screen = new SkillTreeScreen();
        LocalPlayer stargazer = Minecraft.getInstance().player;
        screen.stargazing = true;
        screen.pitchBeforeStargazing = stargazer == null ? 0 : stargazer.getXRot();
        if (stargazer != null) {
            stargazer.setXRot(STARGAZING_PITCH);
        }
        return screen;
    }

    private static MutableComponent text(String key, Object... arguments) {
        return GuiText.of(key, arguments);
    }

    private static MutableComponent error(RejectReason reason) {
        return Component.translatable(reason.translationKey()).withStyle(ChatFormatting.RED);
    }

    static SkillGraphSnapshot graph() {
        return ClientSkillState.graph().orElseThrow();
    }

    static PlayerSkillState playerState() {
        return ClientSkillState.state().orElseThrow();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        ClientSkillState.setListeners(this::onResult, () -> statesDirty = true);
        statesDirty = true;
        requestSyncOnce();
        playOpeningSoundOnce();
        lookAtTheSky();
        hud.layout(font, width, height, this::addRenderableWidget);
        double centerX = camera.centerX();
        double centerY = camera.centerY();
        camera.setViewport(0, 0, width, height);
        if (cameraPlaced) {
            camera.centerOn(centerX, centerY);
        }
        hud.update(pending, nodeStates);
    }

    @Override
    protected void setInitialFocus() {
    }

    private void requestSyncOnce() {
        if (!syncRequested) {
            syncRequested = true;
            requestSync();
        }
    }

    private void requestSync() {
        ClientRequests.send(new Payloads.RequestSync(ClientSkillState.graph().map(SkillGraphSnapshot::fingerprint).orElse("")));
    }

    private void retrySyncWhileLoading() {
        if (ClientSkillState.ready()) {
            ticksWaitingForSync = 0;
        } else if (++ticksWaitingForSync >= SYNC_RETRY_TICKS) {
            ticksWaitingForSync = 0;
            requestSync();
        }
    }

    private void lookAtTheSky() {
        if (stargazing && minecraft != null && minecraft.player != null) {
            minecraft.player.setXRot(STARGAZING_PITCH);
        }
    }

    private void playOpeningSoundOnce() {
        if (!openingSoundPlayed) {
            openingSoundPlayed = true;
            TreeSounds.opened();
        }
    }

    @Override
    public void onClose() {
        if (!pending.isEmpty() && minecraft != null && minecraft.player != null) {
            minecraft.player.displayClientMessage(text("marks_kept", pending.request().size()).withStyle(ChatFormatting.AQUA), true);
        }
        super.onClose();
    }

    @Override
    public void removed() {
        ClientSkillState.clearListeners();
        dropMarksBeingConfirmed();
        if (stargazing && minecraft != null && minecraft.player != null) {
            minecraft.player.setXRot(pitchBeforeStargazing);
        }
        super.removed();
    }

    private void dropMarksBeingConfirmed() {
        if (ClientSkillState.requestInFlight()) {
            pending.confirmed(confirming);
            confirming = List.of();
        }
    }

    public String viewedSectorKey() {
        return ClientSkillState.graph().flatMap(graph -> graph.nodes().values().stream()
                .filter(node -> !HandTreeAssembler.NO_CLASS.equals(node.sector()))
                .min(Comparator.comparingDouble(this::distanceToCameraCenter))
                .flatMap(nearest -> graph.sectors().stream()
                        .filter(sector -> !HandTreeAssembler.NO_CLASS.equals(sector.id()))
                        .filter(sector -> sector.id().equals(nearest.sector()))
                        .findFirst()))
                .map(Sector::nameKey).orElse("");
    }

    private double distanceToCameraCenter(SkillNodeDefinition node) {
        return Math.hypot(node.position().x() - camera.centerX(), node.position().y() - camera.centerY());
    }

    private void placeCamera() {
        if (cameraPlaced || !ClientSkillState.ready()) {
            return;
        }
        cameraPlaced = true;
        Optional<SkillNodeDefinition> startView = ClientSkillState.graph()
                .flatMap(graph -> graph.startView().flatMap(graph::node));
        if (startView.isPresent()) {
            fit();
            camera.zoom = Math.max(camera.zoomValue(), OPENING_ZOOM);
            centerOn(startView.get());
            return;
        }
        if (playerState().startingRoot().isPresent()) {
            camera.zoom = OPENING_ZOOM;
            home();
        } else {
            fit();
            camera.zoom = Math.max(camera.zoomValue(), OPENING_ZOOM);
        }
    }

    void centerOn(SkillNodeDefinition node) {
        glide.stop();
        camera.centerOn(node.position().x(), node.position().y());
    }

    private void home() {
        glide.stop();
        ClientSkillState.graph().ifPresent(graph -> ClientSkillState.state().flatMap(PlayerSkillState::startingRoot)
                .flatMap(graph::node).ifPresentOrElse(this::centerOn, () -> camera.centerOn(0, 0)));
    }

    void fit() {
        ClientSkillState.graph().flatMap(TreeRegion::main).ifPresent(this::fit);
    }

    void fit(TreeRegion region) {
        glide.stop();
        camera.fit(region.minX(), region.minY(), region.maxX(), region.maxY(), FIT_PADDING);
    }

    void showChart() {
        if (hiddenPresence() > 0) {
            transition.start(this::fit);
        }
    }

    void showHiddenRegion() {
        ClientSkillState.graph().flatMap(TreeRegion::hidden).ifPresent(region -> transition.start(() -> fit(region)));
    }

    private double hiddenPresence() {
        return ClientSkillState.graph().flatMap(TreeRegion::hidden)
                .map(region -> region.presenceAt(camera.centerX(), camera.centerY())).orElse(0.0);
    }

    void refreshStatesIfDirty() {
        if (statesDirty) {
            refreshStates();
        }
    }

    private void refreshStates() {
        if (ClientSkillState.graph().isEmpty() || ClientSkillState.state().isEmpty()) {
            return;
        }
        SkillGraphSnapshot graph = graph();
        PlayerSkillState state = playerState();
        dropOutdatedPending(graph, state);
        nodeStates = NodeStates.compute(graph, state, pending.request());
        if (panel == Panel.REFUND) {
            refundPlan = RefundService.plan(graph, state, refundOf, ClientSkillState.economy().nodeRefundsEnabled());
            if (!refundPlan.ok()) {
                panel = Panel.NONE;
            }
        }
        refreshSearchHits();
        statesDirty = false;
        tooltipCache = null;
        routeFor = null;
        hud.update(pending, nodeStates);
    }

    private void refreshSearchHits() {
        if (hud.search() == null) {
            return;
        }
        int kept = searchIndex;
        onSearch(hud.search().getValue());
        searchIndex = Math.min(kept, searchHits.size() - 1);
    }

    private void dropOutdatedPending(SkillGraphSnapshot graph, PlayerSkillState state) {
        if (pending.loseMarksOfAnotherTree(ClientSkillState.graphRevision())) {
            flash(text("pending_invalidated"));
        }
        if (state.stateRevision() != seenStateRevision) {
            seenStateRevision = state.stateRevision();
            pending.retainValid(graph, state);
        }
    }

    private boolean affordable(SkillNodeDefinition node, PlayerSkillState state) {
        return state.availablePoints() - nodeStates.pendingCost() >= AllocationService.priceWithFreeStart(graph(), state, pending.nodes(), node);
    }

    private void flash(Component text) {
        message = text;
        messageUntil = Util.getMillis() + MESSAGE_MILLIS;
        GuiText.narrate(text);
    }

    private void onResult(Payloads.TransactionResult result) {
        if (result.ok() && result.messageKey().equals(Payloads.TransactionResult.ALLOCATED)) {
            pending.confirmed(confirming);
            celebrateAllocation();
        }
        if (!result.ok()) {
            confirming = List.of();
        }
        if (result.ok() && POINT_BOUGHT_MESSAGES.contains(result.messageKey())) {
            TreeSounds.pointBought();
        }
        flash(ClientSkillState.message(result).withStyle(result.ok() ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (result.ok() && (panel == Panel.RESET || panel == Panel.REFUND)) {
            panel = Panel.NONE;
        }
        statesDirty = true;
    }

    void celebrateAllocation() {
        if (!ClientSkillState.ready() || confirming.isEmpty()) {
            return;
        }
        SkillGraphSnapshot graph = graph();
        Set<String> litBefore = new HashSet<>(playerState().allocations().keySet());
        confirming.forEach(litBefore::remove);
        sparks.start(SparkRoutes.of(graph, litBefore, confirming.stream().distinct().toList()));
        TreeSounds.confirmed(confirming.stream().map(graph.nodes()::get)
                .anyMatch(node -> node != null && node.type() == NodeType.KEYSTONE));
        confirming = List.of();
    }

    void buyPoints(int count) {
        ClientSkillState.state().ifPresent(state -> {
            ClientRequests.send(new Payloads.BuyPoint(ClientRequests.newRequest(), state.stateRevision(), count));
            hud.update(pending, nodeStates);
        });
    }

    void confirm() {
        if (pending.isEmpty() || ClientSkillState.requestInFlight() || !ClientSkillState.ready()) {
            return;
        }
        confirming = pending.request();
        ClientRequests.send(new Payloads.ConfirmAllocation(ClientRequests.newRequest(), playerState().stateRevision(), ClientSkillState.graphRevision(),
                confirming));
        hud.update(pending, nodeStates);
    }

    void travelPending(boolean moved) {
        if (moved) {
            if (ClientSkillState.ready()) {
                pending.retainValid(graph(), playerState());
            }
            statesDirty = true;
            TreeSounds.nodeMarked();
        }
    }

    private void cancelPending() {
        pending.clear();
        statesDirty = true;
    }

    public void openResetPanel() {
        panel = Panel.RESET;
    }

    void sendReset() {
        ClientSkillState.state().ifPresent(state -> ClientRequests.send(
                new Payloads.RequestReset(ClientRequests.newRequest(), state.stateRevision(), ClientSkillState.graphRevision())));
    }

    void openRefundPanel(String nodeId) {
        RefundService.Plan plan = RefundService.plan(graph(), playerState(), nodeId, ClientSkillState.economy().nodeRefundsEnabled());
        if (!plan.ok()) {
            flash(error(plan.reason().orElseThrow()));
            return;
        }
        refundOf = nodeId;
        refundPlan = plan;
        panel = Panel.REFUND;
    }

    void sendRefund() {
        if (refundOf == null || ClientSkillState.requestInFlight()) {
            return;
        }
        ClientSkillState.state().ifPresent(state -> ClientRequests.send(new Payloads.RequestRefund(ClientRequests.newRequest(), state.stateRevision(),
                ClientSkillState.graphRevision(), refundOf)));
    }

    private void sendToggle(String nodeId) {
        if (nodeId == null || !ClientSkillState.ready() || ClientSkillState.requestInFlight()) {
            return;
        }
        PlayerSkillState state = playerState();
        Optional<RejectReason> rejection = ToggleService.rejection(graph(), state, nodeId);
        if (rejection.isPresent()) {
            flash(error(rejection.get()));
            return;
        }
        ClientRequests.send(new Payloads.ToggleNode(ClientRequests.newRequest(), state.stateRevision(),
                ClientSkillState.graphRevision(), nodeId));
    }

    void toggle(String clickedId, boolean addRoute) {
        if (!ClientSkillState.ready()) {
            return;
        }
        String nodeId = graph().canonical(clickedId);
        switch (nodeStates.of(nodeId)) {
            case ALLOCATED -> toggleAllocated(nodeId, addRoute);
            case PENDING -> togglePending(nodeId);
            case AVAILABLE -> toggleAvailable(nodeId);
            case CONFLICTING, SEALED, LOCKED -> toggleLocked(nodeId, addRoute);
            case HIDDEN -> {
            }
        }
    }

    private void toggleAllocated(String nodeId, boolean shiftHeld) {
        if (!shiftHeld && AllocationService.canRankUp(graph(), playerState(), nodeId)) {
            toggleRankUp(nodeId);
        } else if (ClientSkillState.economy().nodeRefundsEnabled()) {
            openRefundPanel(nodeId);
        } else {
            flash(text("already_allocated", Component.translatable(graph().nodes().get(nodeId).nameKey())));
        }
    }

    private void toggleRankUp(String nodeId) {
        if (pending.extraRanks(nodeId) >= AllocationService.rankRoom(graph(), playerState(), nodeId)) {
            pending.clearRanks(nodeId);
            statesDirty = true;
        } else {
            addPendingRank(nodeId);
        }
    }

    private void addPendingRank(String nodeId) {
        if (playerState().availablePoints() - nodeStates.pendingCost() >= graph().nodes().get(nodeId).cost()) {
            pending.addRank(nodeId);
            statesDirty = true;
            TreeSounds.nodeMarked();
        } else {
            flash(error(RejectReason.INSUFFICIENT_POINTS));
        }
    }

    private boolean canMarkAnotherRank(String nodeId) {
        return pending.contains(nodeId) && graph().nodes().get(nodeId).ranked()
                && pending.extraRanks(nodeId) < AllocationService.rankRoom(graph(), playerState(), nodeId);
    }

    private void togglePending(String clickedId) {
        if (canMarkAnotherRank(clickedId)) {
            addPendingRank(clickedId);
            return;
        }
        String nodeId = pending.contains(clickedId) ? clickedId : graph().portalDestination(clickedId).orElse(clickedId);
        Set<String> chain = AllocationService.dependentsOfPendingRemoval(graph(), playerState(), pending.nodes(), nodeId);
        if (chain.isEmpty()) {
            pending.remove(nodeId);
            statesDirty = true;
        } else {
            dependentsOf = nodeId;
            dependents = chain;
            panel = Panel.DEPENDENTS;
        }
    }

    private void toggleAvailable(String nodeId) {
        if (affordable(graph().nodes().get(nodeId), playerState())) {
            pending.add(nodeId);
            statesDirty = true;
            TreeSounds.nodeMarked();
        } else {
            flash(error(RejectReason.INSUFFICIENT_POINTS));
        }
    }

    private void toggleLocked(String nodeId, boolean addRoute) {
        if (addRoute) {
            addRouteTo(nodeId);
            return;
        }
        RejectReason why = AllocationService.eligibility(graph(), playerState(), pending.nodes(), nodeId)
                .map(AllocationService.Rejection::reason).orElse(RejectReason.NOT_CONNECTED);
        flash(error(why));
    }

    private void addRouteTo(String nodeId) {
        PlayerSkillState state = playerState();
        Optional<PathFinder.Route> found = PathFinder.route(graph(), state, pending.nodes(), nodeId).filter(PathFinder.Route::valid);
        if (found.isEmpty()) {
            flash(text("route.none").withStyle(ChatFormatting.RED));
            return;
        }
        int cost = found.get().cost();
        int pendingCost = nodeStates.pendingCost();
        if (state.availablePoints() - pendingCost < cost) {
            flash(text("confirm_tooltip_cost", pendingCost + cost, state.availablePoints()).withStyle(ChatFormatting.RED));
            return;
        }
        pending.addAll(found.get().newNodes());
        statesDirty = true;
        TreeSounds.nodeMarked();
        flash(text("route.added", found.get().newNodes().size(), cost));
    }

    void onSearch(String text) {
        searchHits.clear();
        searchIndex = -1;
        String query = GuiText.fold(text.trim());
        boolean byText = query.length() >= MIN_SEARCH_LENGTH;
        SearchFilter filter = hud.filter();
        if (!byText && filter == SearchFilter.ALL) {
            return;
        }
        ClientSkillState.graph().ifPresent(graph -> graph.nodes().values().stream()
                .filter(node -> isVisible(node) && filter.accepts(nodeStates.of(node.id())))
                .filter(node -> !byText || searchTexts.computeIfAbsent(node, unread -> searchableText(graph, unread)).contains(query))
                .forEach(node -> searchHits.add(node.id())));
    }

    private boolean searching() {
        return hud.search() != null && (hud.search().getValue().trim().length() >= MIN_SEARCH_LENGTH || hud.filter() != SearchFilter.ALL);
    }

    private boolean isVisible(SkillNodeDefinition node) {
        return nodeStates.of(node.id()) != NodeState.HIDDEN;
    }

    private static String searchableText(SkillGraphSnapshot graph, SkillNodeDefinition node) {
        return GuiText.fold(SkillTexts.name(node).getString() + " " + SkillTexts.description(node).getString() + " " + sectorName(graph, node)
                + " " + String.join(" ", node.tags()) + " " + effectText(node));
    }

    private static String sectorName(SkillGraphSnapshot graph, SkillNodeDefinition node) {
        if (HandTreeAssembler.NO_CLASS.equals(node.sector())) {
            return "";
        }
        return graph.sectors().stream().filter(sector -> sector.id().equals(node.sector())).findFirst()
                .map(sector -> Component.translatable(sector.nameKey()).getString()).orElse("");
    }

    private static String effectText(SkillNodeDefinition node) {
        return SkillTexts.effectLines(node).stream().map(line -> line.text().getString()).collect(Collectors.joining(" "));
    }

    private void stepSearchHit(int direction) {
        if (searchHits.isEmpty()) {
            return;
        }
        List<String> hits = List.copyOf(searchHits);
        int start = searchIndex < 0 && direction < 0 ? 0 : searchIndex;
        searchIndex = Math.floorMod(start + direction, hits.size());
        if (camera.zoomValue() < FOCUS_ZOOM) {
            camera.zoom = Math.min(FOCUS_ZOOM, ClientConfig.ZOOM_MAX.get());
        }
        focus(hits.get(searchIndex));
    }

    private void focus(String nodeId) {
        focusId = nodeId;
        readingByKeyboard = true;
        ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).ifPresent(node -> {
            centerOn(node);
            narrate(node);
        });
    }

    private void narrate(SkillNodeDefinition node) {
        String stateKey = "state." + nodeStates.of(node.id()).name().toLowerCase(Locale.ROOT);
        GuiText.narrate(SkillTexts.name(node).append(". ").append(text(stateKey)).append(". ").append(SkillTexts.description(node)));
    }

    private void narrateOpenedPanel() {
        if (panel == narratedPanel) {
            return;
        }
        narratedPanel = panel;
        if (panel.isModal() && ClientSkillState.ready()) {
            GuiText.narrate(CommonComponents.joinLines(panelLines()));
        }
    }

    private void moveFocus(double directionX, double directionY) {
        if (ClientSkillState.graph().isEmpty()) {
            return;
        }
        SkillGraphSnapshot graph = graph();
        if (focusId == null || !graph.contains(focusId)) {
            focus(ClientSkillState.state().flatMap(PlayerSkillState::startingRoot).orElse(graph.roots().get(0)));
            return;
        }
        SkillNodeDefinition current = graph.nodes().get(focusId);
        String best = null;
        double bestScore = Double.MAX_VALUE;
        for (SkillNodeDefinition candidate : graph.nodes().values()) {
            double score = isVisible(candidate) ? focusScore(graph, current, candidate, directionX, directionY) : Double.MAX_VALUE;
            if (score < bestScore) {
                bestScore = score;
                best = candidate.id();
            }
        }
        if (best != null) {
            focus(best);
        }
    }

    private static double focusScore(SkillGraphSnapshot graph, SkillNodeDefinition current, SkillNodeDefinition candidate,
                                     double directionX, double directionY) {
        double score = focusScore(candidate.position().x() - current.position().x(), candidate.position().y() - current.position().y(),
                directionX, directionY);
        boolean neighbour = graph.neighbours(current.id()).contains(candidate.id());
        return score < Double.MAX_VALUE && neighbour ? score - NEIGHBOUR_FOCUS_BONUS : score;
    }

    static double focusScore(double offsetX, double offsetY, double directionX, double directionY) {
        double distance = Math.hypot(offsetX, offsetY);
        if (distance < 1e-6) {
            return Double.MAX_VALUE;
        }
        double cosine = (offsetX * directionX + offsetY * directionY) / distance;
        return cosine < MIN_FOCUS_DIRECTION_COSINE ? Double.MAX_VALUE : distance * (2 - cosine);
    }

    private String inspectedNode(double mouseX, double mouseY) {
        if (panel.isModal()) {
            return null;
        }
        if (readingByKeyboard) {
            return ClientSkillState.graph().flatMap(graph -> graph.node(focusId)).filter(this::isVisible)
                    .filter(node -> camera.inViewport(screenX(node), screenY(node))).map(SkillNodeDefinition::id).orElse(null);
        }
        return statsRenderer.contains(mouseX, mouseY) ? null : nodeAt(mouseX, mouseY);
    }

    private double screenX(SkillNodeDefinition node) {
        return camera.toScreenX(node.position().x());
    }

    private double screenY(SkillNodeDefinition node) {
        return camera.toScreenY(node.position().y());
    }

    private String nodeAt(double mouseX, double mouseY) {
        if (ClientSkillState.graph().isEmpty() || !camera.inViewport(mouseX, mouseY) || hud.covers(mouseX, mouseY)) {
            return null;
        }
        String nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (SkillNodeDefinition node : graph().nodes().values()) {
            double distance = Math.hypot(mouseX - camera.toScreenX(node.position().x()),
                    mouseY - camera.toScreenY(node.position().y()));
            double reach = GraphRenderer.screenRadius(node, camera) + HIT_MARGIN_GUI_PX;
            if (isVisible(node) && distance <= reach && distance < nearestDistance) {
                nearestDistance = distance;
                nearest = node.id();
            }
        }
        return nearest;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        readingByKeyboard = false;
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (panel.isModal()) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                panelRenderer.click(mouseX, mouseY);
            }
            return true;
        }
        if (tour != null && tour.click(mouseX, mouseY)) {
            return true;
        }
        boolean extraButton = button > GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        if (extraButton && runBinding(InputConstants.Type.MOUSE.getOrCreate(button))) {
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && statsRenderer.grabScrollbar(mouseX, mouseY)) {
            return true;
        }
        if (hud.search().isFocused()) {
            hud.search().setFocused(false);
            setFocused(null);
        }
        Optional<ClassList.Row> pickedClass = hud.classAt(mouseX, mouseY);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && pickedClass.isPresent()) {
            focusId = pickedClass.get().rootId();
            glide.to(camera, pickedClass.get().position(), Math.max(camera.zoomValue(), OPENING_ZOOM));
            return true;
        }
        if (hud.covers(mouseX, mouseY) || statsRenderer.contains(mouseX, mouseY)) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            sendToggle(nodeAt(mouseX, mouseY));
            return true;
        }
        boolean panButton = button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        if (camera.inViewport(mouseX, mouseY) && panButton) {
            pressed = true;
            dragging = false;
            pressButton = button;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (statsRenderer.dragScrollbar(mouseY)) {
            return true;
        }
        if (!pressed || button != pressButton) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        double threshold = DRAG_THRESHOLD_WINDOW_PX / Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
        dragging |= Math.hypot(mouseX - pressX, mouseY - pressY) > threshold;
        if (dragging) {
            glide.stop();
            camera.pan(dragX, dragY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (statsRenderer.releaseScrollbar()) {
            return true;
        }
        if (!pressed || button != pressButton) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        pressed = false;
        String clicked = dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT ? null : nodeAt(mouseX, mouseY);
        if (clicked != null) {
            focusId = clicked;
            toggle(clicked, hasShiftDown());
        }
        dragging = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (statsRenderer.contains(mouseX, mouseY)) {
            statsRenderer.scroll(scrollY);
            return true;
        }
        if (panelRenderer.contains(mouseX, mouseY)) {
            panelRenderer.scroll(scrollY);
            return true;
        }
        if (hud.scrollClasses(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (camera.inViewport(mouseX, mouseY) && scrollY != 0) {
            zoomAround(mouseX, mouseY, scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void zoomAround(double screenX, double screenY, double steps) {
        glide.stop();
        double minZoom = Math.min(ClientConfig.ZOOM_MIN.get(), camera.zoomValue());
        camera.zoomAt(screenX, screenY, Math.pow(ClientConfig.ZOOM_STEP.get(), steps), minZoom, ClientConfig.ZOOM_MAX.get());
    }

    private static boolean isEnter(int key) {
        return key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && hud.search().isFocused()) {
            hud.search().setFocused(false);
            setFocused(null);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            closeTopmost();
            return true;
        }
        if (hud.search().isFocused()) {
            if (isEnter(key)) {
                stepSearchHit(hasShiftDown() ? -1 : 1);
                return true;
            }
            return key == GLFW.GLFW_KEY_TAB ? super.keyPressed(key, scanCode, modifiers) : hud.search().keyPressed(key, scanCode, modifiers);
        }
        if (panel == Panel.HELP && TreeKeys.matches(TreeKeys.HELP, key, scanCode)) {
            closePanel();
            return true;
        }
        if (panel.isModal()) {
            panelKeyPressed(key);
            return true;
        }
        if (tour != null && isEnter(key)) {
            tour.next();
            return true;
        }
        boolean goesToWidgets = key == GLFW.GLFW_KEY_TAB && searchHits.isEmpty() || pressesTabbedButton(key);
        return !goesToWidgets && treeKeyPressed(key, scanCode) || super.keyPressed(key, scanCode, modifiers);
    }

    private void panelKeyPressed(int key) {
        if (isEnter(key)) {
            panelRenderer.activateSelected();
        } else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            panelRenderer.select(key == GLFW.GLFW_KEY_LEFT ? -1 : 1).ifPresent(GuiText::narrate);
        }
    }

    private boolean pressesTabbedButton(int key) {
        return CommonInputs.selected(key) && getFocused() instanceof SkillButton && minecraft != null
                && minecraft.getLastInputType() == InputType.KEYBOARD_TAB;
    }

    private void closeTopmost() {
        if (panel != Panel.NONE) {
            panel = Panel.NONE;
        } else if (tour != null) {
            endTour();
        } else {
            onClose();
        }
    }

    static void closeFrom(Screen parent) {
        Minecraft.getInstance().setScreen(parent);
        if (parent instanceof SkillTreeScreen tree) {
            tree.onClose();
        }
    }

    private void startTourOnFirstVisit() {
        boolean firstVisit = tour == null && ClientSkillState.ready() && playerState().allocations().isEmpty()
                && !ClientConfig.TREE_TOUR_SEEN.get();
        if (!firstVisit) {
            return;
        }
        frameStartingPoints();
        IntSupplier besideTheTree = () -> width - EditorTour.WIDTH - TOUR_SIDE_GAP;
        IntSupplier middle = () -> height / 3;
        tour = new EditorTour(List.of(
                new EditorTour.Stop(text("tour.root"), besideTheTree, middle),
                new EditorTour.Stop(text("tour.mark"), besideTheTree, middle),
                new EditorTour.Stop(text("tour.confirm"), () -> (width - EditorTour.WIDTH) / 2, () -> height - TOUR_CONFIRM_RISE)),
                (graphics, left, top, tourWidth, tourHeight) -> graphics.blitSprite(HudSprites.PANEL, left, top, tourWidth, tourHeight),
                this::endTour);
    }

    private void frameStartingPoints() {
        placeCamera();
        TreeRegion.aroundRoots(graph()).ifPresent(region -> {
            double openingZoom = camera.zoom;
            camera.fit(region.minX(), region.minY(), region.maxX(), region.maxY(), TOUR_ROOT_MARGIN);
            camera.zoom = Math.min(openingZoom, camera.zoom);
            camera.pan(-(EditorTour.WIDTH + TOUR_SIDE_GAP) / 2.0, 0);
        });
    }

    private void endTour() {
        tour = null;
        ClientConfig.TREE_TOUR_SEEN.set(true);
        ClientConfig.SPEC.save();
    }

    private boolean treeKeyPressed(int key, int scanCode) {
        if (key == GLFW.GLFW_KEY_KP_ENTER) {
            confirm();
            return true;
        }
        return runBinding(InputConstants.getKey(key, scanCode));
    }

    private boolean runBinding(InputConstants.Key pressedKey) {
        for (Map.Entry<KeyMapping, Runnable> binding : keyActions.entrySet()) {
            if (TreeKeys.matches(binding.getKey(), pressedKey)) {
                binding.getValue().run();
                return true;
            }
        }
        return false;
    }

    private void toggleFocused() {
        if (focusId != null) {
            toggle(focusId, hasShiftDown());
        }
    }

    private void focusSearch() {
        setFocused(hud.search());
        hud.search().setFocused(true);
    }

    private void panWithHeldKeys() {
        long now = Util.getMillis();
        double seconds = Math.min(MAX_FRAME_SECONDS, (now - lastFrameAt) / 1000.0);
        lastFrameAt = now;
        if (minecraft == null || hud.search().isFocused() || panel.isModal()) {
            return;
        }
        long window = minecraft.getWindow().getWindow();
        double distance = ClientConfig.PAN_SPEED.get() * seconds;
        int right = held(TreeKeys.PAN_RIGHT, window) - held(TreeKeys.PAN_LEFT, window);
        int down = held(TreeKeys.PAN_DOWN, window) - held(TreeKeys.PAN_UP, window);
        if (right != 0 || down != 0) {
            glide.stop();
            camera.pan(-right * distance, -down * distance);
        }
    }

    private static int held(KeyMapping mapping, long window) {
        return TreeKeys.held(mapping, window) ? 1 : 0;
    }

    private int effectiveMouseX(int mouseX) {
        return Double.isNaN(simulatedMouseX) ? mouseX : (int) simulatedMouseX;
    }

    private void renderWaitingNotice(GuiGraphics graphics) {
        Component notice = ClientSkillState.treeUnavailable() ? error(RejectReason.TREE_UNAVAILABLE) : text("loading");
        List<FormattedCharSequence> lines = font.split(notice, width * 2 / 3);
        int top = height / 2 - lines.size() * font.lineHeight / 2;
        for (int line = 0; line < lines.size(); line++) {
            graphics.drawCenteredString(font, lines.get(line), width / 2, top + line * font.lineHeight, Palette.TEXT);
        }
    }

    private int effectiveMouseY(int mouseY) {
        return Double.isNaN(simulatedMouseY) ? mouseY : (int) simulatedMouseY;
    }

    private double secondsOpen() {
        return (Util.getMillis() - openedAt) / 1000.0;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        double time = secondsOpen();
        if (stargazing) {
            graphics.fill(0, 0, width, height, REAL_SKY_TINT);
        } else {
            BackgroundRenderer.render(graphics, width, height, camera.centerX(), camera.centerY(), time);
        }
        BackgroundRenderer.veil(graphics, width, height, hiddenPresence());
        refreshStatesIfDirty();
        placeCamera();
        glide.step(camera);
        if (ClientSkillState.graph().isEmpty() || ClientSkillState.state().isEmpty()) {
            renderWaitingNotice(graphics);
            renderIslandsUnlessHidden(graphics);
            return;
        }
        SkillGraphSnapshot graph = graph();
        PlayerSkillState state = playerState();
        hoverId = inspectedNode(effectiveMouseX(mouseX), effectiveMouseY(mouseY));
        Vec2 origin = revealOrigin(graph, state);
        GraphRenderer.Fade fade = reveal.fade(origin.x(), origin.y(), revealMaxDistance(graph, origin));
        graphics.enableScissor((int) camera.left(), (int) camera.top(), (int) camera.right(), (int) camera.bottom());
        TreeImageRenderer.render(graphics, font, graph.images(), camera);
        GraphRenderer.edges(graphics, graph, camera, nodeStates::of, routePreview(graph, state), hoverId, fade);
        GraphRenderer.portalLinks(graphics, graph, camera, focusId, fade, time);
        Set<String> activePortals = activePortals(graph);
        Set<String> favored = graph.sectors().stream().filter(sector -> sector.root().equals(hoverId))
                .flatMap(sector -> sector.specialization().stream()).findFirst()
                .map(profile -> Set.copyOf(profile.nodeIds())).orElse(Set.of());
        int budget = state.availablePoints() - nodeStates.pendingCost();
        boolean freeStart = AllocationService.freeStartOpen(graph, state, pending.nodes());
        Consumer<SkillNodeDefinition> drawNode = node -> {
            boolean highlighted = node.id().equals(focusId) || node.id().equals(hoverId);
            boolean affordable = budget >= (freeStart && node.isRoot() ? 0 : AllocationService.priceOf(graph, node, state::isAllocated));
            GraphRenderer.node(sprites, node, camera, nodeStates.of(node.id()), affordable, highlighted,
                    searchHits.contains(node.id()), activePortals.contains(node.id()), state.isDisabled(graph.canonical(node.id())),
                    ranksOf(graph, node, state),
                    fade, time, favored.contains(node.id()));
        };
        graph.nodes().values().stream().filter(node -> !searchHits.contains(node.id())).forEach(drawNode);
        sprites.draw(graphics);
        if (!searchHits.isEmpty()) {
            graphics.fill(0, 0, width, height, UNMATCHED_VEIL);
            searchHits.stream().flatMap(id -> graph.node(id).stream()).forEach(drawNode);
            sprites.draw(graphics);
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        sparks.render(graphics, camera);
        graphics.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        graphics.disableScissor();
        transition.render(graphics, width, height);
        renderIslandsUnlessHidden(graphics);
    }

    private void renderIslandsUnlessHidden(GuiGraphics graphics) {
        if (!interfaceHidden()) {
            hud.renderIslands(graphics);
        }
    }

    private boolean interfaceHidden() {
        return minecraft != null && minecraft.options.hideGui;
    }

    private GraphRenderer.Ranks ranksOf(SkillGraphSnapshot graph, SkillNodeDefinition shown, PlayerSkillState state) {
        String id = graph.canonical(shown.id());
        SkillNodeDefinition node = graph.node(id).orElse(shown);
        return node.ranked() ? new GraphRenderer.Ranks(state.rank(id), pending.marked(id), node.maxRank())
                : GraphRenderer.Ranks.NONE;
    }

    private Vec2 revealOrigin(SkillGraphSnapshot graph, PlayerSkillState state) {
        return state.startingRoot().flatMap(graph::node)
                .map(hub -> new Vec2(camera.toScreenX(hub.position().x()), camera.toScreenY(hub.position().y())))
                .orElse(new Vec2(camera.vcx(), camera.vcy()));
    }

    double revealMaxDistance(SkillGraphSnapshot graph, Vec2 origin) {
        return graph.nodes().values().stream()
                .filter(node -> !TreeRegion.isHidden(node))
                .mapToDouble(node -> Math.hypot(camera.toScreenX(node.position().x()) - origin.x(),
                        camera.toScreenY(node.position().y()) - origin.y()))
                .max().orElse(0);
    }

    private Set<String> activePortals(SkillGraphSnapshot graph) {
        if (hoverId == null) {
            return Set.of();
        }
        return graph.portalDestination(hoverId).map(twin -> Set.of(hoverId, twin)).orElse(Set.of());
    }

    private Set<String> routePreview(SkillGraphSnapshot graph, PlayerSkillState state) {
        NodeState hovered = hoverId == null ? null : nodeStates.of(hoverId);
        if (hovered != NodeState.AVAILABLE && hovered != NodeState.LOCKED && hovered != NodeState.CONFLICTING
                && hovered != NodeState.SEALED) {
            return Set.of();
        }
        if (!hoverId.equals(routeFor)) {
            routeFor = hoverId;
            route = PathFinder.route(graph, state, pending.nodes(), hoverId);
        }
        if (route.filter(PathFinder.Route::valid).isEmpty()) {
            return Set.of();
        }
        Set<String> preview = new LinkedHashSet<>(route.get().newNodes());
        preview.addAll(state.allocations().keySet());
        preview.addAll(pending.nodes());
        return preview;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int pointerX = effectiveMouseX(mouseX);
        int pointerY = effectiveMouseY(mouseY);
        panWithHeldKeys();
        if (interfaceHidden()) {
            renderBackground(graphics, pointerX, pointerY, partialTick);
            if (panel.isModal()) {
                renderPanel(graphics, pointerX, pointerY);
            }
            return;
        }
        super.render(graphics, pointerX, pointerY, partialTick);
        hud.renderOverlay(graphics, pointerX, pointerY, searchIndex, searchHits.size(), searching());
        Component zoom = text("zoom", String.format(GuiText.locale(), "%.2f×", camera.zoomValue()));
        graphics.drawString(font, zoom, width - font.width(zoom) - TreeHud.EDGE, height - TreeHud.EDGE - ZOOM_LABEL_RISE,
                Palette.textDim(), true);
        if (message != null && Util.getMillis() < messageUntil) {
            graphics.drawCenteredString(font, message, width / 2, hud.messageY(), Palette.TEXT);
        }
        renderPanel(graphics, pointerX, pointerY);
        if (hoverId != null && ClientSkillState.ready()) {
            renderNodeTooltip(graphics, pointerX, pointerY);
        }
        if (tour != null && !panel.isModal()) {
            tour.render(graphics, font, width, height, pointerX, pointerY);
        }
    }

    private void renderNodeTooltip(GuiGraphics graphics, int pointerX, int pointerY) {
        SkillNodeDefinition shown = graph().nodes().get(hoverId);
        int mouseX = readingByKeyboard ? (int) screenX(shown) : pointerX;
        int mouseY = readingByKeyboard ? (int) screenY(shown) : pointerY;
        PlayerSkillState state = playerState();
        boolean detailed = ClientConfig.DETAILED_TOOLTIPS.get() || hasShiftDown();
        List<Object> key = List.of(graph(), hoverId, state.stateRevision(), detailed, lentNodes());
        if (tooltipCache == null || !key.equals(tooltipKey)) {
            tooltipKey = key;
            Optional<PathFinder.Route> hoveredRoute = hoverId.equals(routeFor) ? route : Optional.empty();
            tooltipCache = SkillTooltips.build(graph(), state, pending.request(), shown, nodeStates.of(hoverId),
                    nodeStates.pendingCost(), hoveredRoute, detailed);
        }
        int maxWidth = Math.max(MIN_TOOLTIP_WIDTH, Math.min(MAX_TOOLTIP_WIDTH, width / 2 - 12));
        TooltipPanel.render(graphics, font, tooltipCache, maxWidth, mouseX, mouseY);
    }

    private Set<String> lentNodes() {
        return minecraft == null || minecraft.player == null ? Set.of() : Set.copyOf(BorrowedNodes.lentTo(minecraft.player));
    }

    private void renderPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        panelRenderer.clear();
        statsRenderer.clear();
        if (panel == Panel.NONE || !ClientSkillState.ready()) {
            panelRenderer.reset();
            statsRenderer.resetScroll();
            return;
        }
        if (panel == Panel.REFUND && !refundStillValid() || panel == Panel.DEPENDENTS && !dependentsStillValid()) {
            panel = Panel.NONE;
            return;
        }
        if (panel == Panel.STATS) {
            statsRenderer.render(graphics, font, statsSheet(), width, height, hud::panelTop, mouseX, mouseY);
            return;
        }
        panelRenderer.render(graphics, font, panelView(), width, height, hud::panelTop, mouseX, mouseY);
    }

    private boolean refundStillValid() {
        return refundPlan != null && refundPlan.ok() && refundOf != null && playerState().isAllocated(refundOf)
                && graph().contains(refundOf);
    }

    private boolean dependentsStillValid() {
        return pending.contains(dependentsOf) && graph().contains(dependentsOf) && dependents.stream().allMatch(graph()::contains);
    }

    StatsSheet statsSheet() {
        List<Object> key = List.of(playerState().stateRevision(), pending.request(), nodeStates);
        long now = Util.getMillis();
        if (!key.equals(statsKey) || now - statsAt > STATS_REFRESH_MILLIS) {
            statsCache = StatsPanel.sheet(Minecraft.getInstance().player, playerState(), graph(), pending.request(), nodeStates.pendingCost());
            statsKey = key;
            statsAt = now;
        }
        return statsCache;
    }

    private PanelRenderer.View panelView() {
        List<Component> lines = panelLines();
        return switch (panel) {
            case RESET -> modal(lines, new PanelRenderer.Action(text("reset.confirm"), this::sendResetIfIdle, true));
            case REFUND -> modal(lines, new PanelRenderer.Action(text("refund.confirm"), this::sendRefund, true));
            case DEPENDENTS -> modal(lines, new PanelRenderer.Action(text("dependents.remove"), this::removeDependentChain, true));
            case HELP -> new PanelRenderer.View(lines, List.of(new PanelRenderer.Action(text("close"), this::closePanel, false)));
            case STATS, NONE -> throw new IllegalStateException("no text panel is open");
        };
    }

    List<Component> panelLines() {
        List<Object> key = Arrays.asList(panel, refundOf, dependentsOf, pending.request(), nodeStates, playerState().stateRevision(),
                ClientSkillState.graphRevision(), ClientSkillState.economy(), ClientSkillState.worldRules().skyEvent());
        if (!key.equals(panelKey)) {
            panelLines = writePanelLines();
            panelKey = key;
        }
        return panelLines;
    }

    private List<Component> writePanelLines() {
        Payloads.Economy economy = ClientSkillState.economy();
        return switch (panel) {
            case RESET -> PanelContents.reset(graph(), playerState(), economy);
            case REFUND -> PanelContents.refund(graph(), playerState(), refundPlan, economy);
            case DEPENDENTS -> PanelContents.dependents(graph(), dependentsOf, dependents);
            case HELP -> PanelContents.help();
            case STATS, NONE -> List.of();
        };
    }

    private PanelRenderer.View modal(List<Component> lines, PanelRenderer.Action primary) {
        return new PanelRenderer.View(lines, List.of(primary, new PanelRenderer.Action(text("cancel"), this::closePanel, false)));
    }

    private void closePanel() {
        panel = Panel.NONE;
    }

    private void sendResetIfIdle() {
        if (!ClientSkillState.requestInFlight()) {
            sendReset();
        }
    }

    private void removeDependentChain() {
        Set<String> removed = new HashSet<>(dependents);
        removed.add(dependentsOf);
        pending.removeAll(removed);
        statesDirty = true;
        panel = Panel.NONE;
    }

    @Override
    public void tick() {
        super.tick();
        retrySyncWhileLoading();
        narrateOpenedPanel();
        startTourOnFirstVisit();
        hud.updateIfChanged(pending, nodeStates);
        hud.selectTab(hiddenPresence() > HIDDEN_TAB_PRESENCE ? SkyTabs.Tab.HIDDEN : SkyTabs.Tab.CHART);
    }
}
