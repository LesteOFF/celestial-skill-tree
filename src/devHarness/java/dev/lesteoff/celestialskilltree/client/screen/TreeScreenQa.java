package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Collection;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleSupplier;
import java.util.stream.Stream;

public final class TreeScreenQa {
    private static final int TIMED_CALLS = 101;

    private TreeScreenQa() {
    }

    public static void setup(SkillTreeScreen screen, Collection<String> pendingIds, boolean stats, boolean reset) {
        screen.pending.clear();
        screen.pending.addAll(pendingIds);
        screen.panel = stats ? SkillTreeScreen.Panel.STATS : reset ? SkillTreeScreen.Panel.RESET : SkillTreeScreen.Panel.NONE;
        screen.statesDirty = true;
    }

    public static void hover(SkillTreeScreen screen, String nodeId) {
        ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).ifPresent(node -> {
            screen.camera.centerOn(node.position().x(), node.position().y());
            screen.simulatedMouseX = screen.camera.toScreenX(node.position().x());
            screen.simulatedMouseY = screen.camera.toScreenY(node.position().y());
        });
    }

    public static List<String> callTimes(SkillTreeScreen screen) {
        SkillGraphSnapshot graph = ClientSkillState.graph().orElseThrow();
        long curves = graph.connections().stream().filter(connection -> connection.points().size() == 2).count();
        return List.of(graph.nodes().size() + " skills, " + graph.connections().size() + " links, " + curves + " curved",
                callTime("one letter in the search box", () -> screen.onSearch("damage")),
                callTime("sector in view", screen::viewedSectorKey),
                callTime("farthest skill", () -> screen.revealMaxDistance(graph, new Vec2(0, 0))));
    }

    private static String callTime(String name, Runnable call) {
        List<Long> nanos = new ArrayList<>();
        for (int i = 0; i < TIMED_CALLS; i++) {
            long start = System.nanoTime();
            call.run();
            nanos.add(System.nanoTime() - start);
        }
        long first = nanos.getFirst();
        nanos.sort(null);
        return String.format("%-34s %8.3f ms median, %8.3f ms the first time", name, nanos.get(TIMED_CALLS / 2) / 1e6, first / 1e6);
    }

    public static void hoverNothing(SkillTreeScreen screen) {
        screen.simulatedMouseX = -screen.width;
        screen.simulatedMouseY = -screen.height;
    }

    public static void hoverAt(SkillTreeScreen screen, String nodeId, double widthFraction, double heightFraction) {
        ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).ifPresent(node -> {
            double screenX = screen.width * widthFraction;
            double screenY = screen.height * heightFraction;
            screen.camera.centerOn(node.position().x() - (screenX - screen.camera.vcx()) / screen.camera.zoomValue(),
                    node.position().y() - (screenY - screen.camera.vcy()) / screen.camera.zoomValue());
            screen.simulatedMouseX = screenX;
            screen.simulatedMouseY = screenY;
        });
    }

    public static void openSign(SkillTreeScreen screen) {
        Minecraft.getInstance().setScreen(new BirthSignScreen(screen));
    }

    public static void openSignHovering(SkillTreeScreen screen, String signId) {
        BirthSignScreen chart = new BirthSignScreen(screen);
        chart.simulatedHover = signId;
        Minecraft.getInstance().setScreen(chart);
    }

    public static void showHelp(SkillTreeScreen screen) {
        screen.panel = SkillTreeScreen.Panel.HELP;
        requireReusedText(screen);
    }

    private static void requireReusedText(SkillTreeScreen screen) {
        if (screen.panel.isModal() && screen.panelLines() != screen.panelLines()) {
            throw new IllegalStateException("the text of panel " + screen.panel + " is written again on every frame");
        }
    }

    public static void openClassList(SkillTreeScreen screen) {
        if (!screen.hud.classList().isOpen()) {
            screen.hud.classList().toggle();
        }
        hoverNothing(screen);
    }

    public static boolean pickSecondClass(SkillTreeScreen screen) {
        ClassList list = screen.hud.classList();
        double x = list.centerX();
        double y = list.rowCenterY(1);
        screen.simulatedMouseX = x;
        screen.simulatedMouseY = y;
        return screen.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    public static boolean rightClickPicksAClass(SkillTreeScreen screen) {
        ClassList list = screen.hud.classList();
        String before = screen.focusId;
        screen.mouseClicked(list.centerX(), list.rowCenterY(1), GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        return !Objects.equals(before, screen.focusId);
    }

    public static void undo(SkillTreeScreen screen) {
        screen.travelPending(screen.pending.undo());
    }

    public static boolean clickingASealedSkillExplainsWhy(SkillTreeScreen screen) {
        screen.refreshStatesIfDirty();
        screen.message = null;
        ClientSkillState.graph().flatMap(graph -> graph.ids().stream().filter(id -> screen.nodeStates.of(id) == NodeState.SEALED).findFirst())
                .ifPresent(id -> clickNode(screen, id));
        return screen.message != null;
    }

    public static boolean revealPlaysOnce() {
        double[] seconds = {0};
        paceReveal(100, () -> seconds[0]);
        try {
            OpeningReveal reveal = new OpeningReveal();
            boolean plays = reveal.fade(0, 0, 100) != GraphRenderer.Fade.NONE;
            seconds[0] = 100;
            return plays && reveal.fade(0, 0, 100) == GraphRenderer.Fade.NONE && reveal.fade(0, 0, 1_000_000) == GraphRenderer.Fade.NONE;
        } finally {
            restoreReveal();
        }
    }

    public static boolean clickingTheRankingTitleOpensTheFullList(CommunityScreen community) {
        double x = community.sidebar.ranking.x() + 1;
        double y = community.sidebar.ranking.y() + 1;
        community.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        boolean ignoresRight = !patronsOpen(community);
        community.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        return ignoresRight && patronsOpen(community) && CommunitySidebar.rankingOpen();
    }

    public static boolean onlyTheLeftButtonClosesTheList(CommunityScreen community) {
        community.mouseClicked(0, 0, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        boolean stays = patronsOpen(community);
        community.mouseClicked(0, 0, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        return stays && !patronsOpen(community);
    }

    public static void showStats(SkillTreeScreen screen) {
        screen.panel = SkillTreeScreen.Panel.STATS;
    }

    public static String pending(SkillTreeScreen screen) {
        screen.refreshStatesIfDirty();
        return screen.pending.nodes().size() + " node(s), " + screen.nodeStates.pendingCost() + " point(s)";
    }

    public static List<String> pendingNodes(SkillTreeScreen screen) {
        screen.refreshStatesIfDirty();
        return List.copyOf(screen.pending.nodes());
    }

    public static void clickNode(SkillTreeScreen screen, String nodeId) {
        zoom(screen, 1.2, nodeId);
        screen.refreshStatesIfDirty();
        ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).ifPresent(node -> {
            double x = screen.camera.toScreenX(node.position().x());
            double y = screen.camera.toScreenY(node.position().y());
            screen.simulatedMouseX = x;
            screen.simulatedMouseY = y;
            screen.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
            screen.mouseReleased(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
    }

    public static List<Integer> statsPoints(SkillTreeScreen screen) {
        screen.refreshStatesIfDirty();
        StatsSheet.Points points = screen.statsSheet().points();
        return List.of(points.total(), points.spent(), points.free(), points.pending());
    }

    public static int pointsLeftAfterSelection(SkillTreeScreen screen) {
        screen.refreshStatesIfDirty();
        return SkillTreeScreen.playerState().availablePoints() - screen.nodeStates.pendingCost();
    }

    public static List<String> statsEffectNames(SkillTreeScreen screen) {
        screen.refreshStatesIfDirty();
        StatsSheet sheet = screen.statsSheet();
        return Stream.concat(sheet.effects().stream(), sheet.triggers().stream()).map(effect -> effect.name().getString()).toList();
    }

    public static boolean dragStatsScrollbarToEnd(SkillTreeScreen screen) {
        StatsSheetRenderer stats = screen.statsRenderer;
        double x = stats.scrollbarX();
        screen.mouseClicked(x, stats.scrollbarY(0), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen.mouseDragged(x, stats.scrollbarY(1), GLFW.GLFW_MOUSE_BUTTON_LEFT, 0, 0);
        screen.mouseReleased(x, stats.scrollbarY(1), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        return stats.scrolledToEnd();
    }

    public static void confirm(SkillTreeScreen screen) {
        screen.confirm();
    }

    public static void playPurchase(SkillTreeScreen screen, String nodeId) {
        screen.confirming = List.of(nodeId);
        screen.celebrateAllocation();
    }

    public static void reset(SkillTreeScreen screen) {
        screen.sendReset();
    }

    public static void fit(SkillTreeScreen screen) {
        screen.cameraPlaced = true;
        screen.fit();
    }

    public static void paceReveal(double pixelsPerSecond, DoubleSupplier seconds) {
        OpeningReveal.pace = new OpeningReveal.Pace(pixelsPerSecond, seconds);
    }

    public static void restoreReveal() {
        OpeningReveal.pace = OpeningReveal.GAME;
    }

    public static double revealGrowSeconds() {
        return OpeningReveal.GROW_SECONDS;
    }

    public static double revealRadius(SkillTreeScreen screen) {
        return ClientSkillState.graph()
                .map(graph -> screen.revealMaxDistance(graph, new Vec2(screen.camera.vcx(), screen.camera.vcy())))
                .orElse(0.0);
    }

    public static View framing(SkillTreeScreen screen, double minX, double minY, double maxX, double maxY) {
        double width = Math.max(1.0, maxX - minX);
        double height = Math.max(1.0, maxY - minY);
        double zoom = Math.min(0.55, Math.min(screen.width / width, screen.height / height));
        return new View(zoom, (minX + maxX) / 2, (minY + maxY) / 2);
    }

    public record View(double zoom, double x, double y) {
        public View towards(View target, double progress) {
            return new View(zoom * Math.pow(target.zoom / zoom, progress), x + (target.x - x) * progress, y + (target.y - y) * progress);
        }
    }

    public static View view(SkillTreeScreen screen) {
        return new View(screen.camera.zoom, screen.camera.centerX(), screen.camera.centerY());
    }

    public static void show(SkillTreeScreen screen, View view) {
        screen.cameraPlaced = true;
        screen.camera.zoom = view.zoom();
        screen.camera.centerOn(view.x(), view.y());
    }

    public static Vec2 pixelOf(SkillTreeScreen screen, Vec2 treePosition, int frameWidth) {
        double pixelsPerUnit = (double) frameWidth / screen.width;
        return new Vec2(screen.camera.toScreenX(treePosition.x()) * pixelsPerUnit,
                screen.camera.toScreenY(treePosition.y()) * pixelsPerUnit);
    }

    public static void scaleZoom(SkillTreeScreen screen, double factor) {
        screen.camera.zoom *= factor;
    }

    public static View framing(SkillTreeScreen screen, List<String> nodeIds, double padding) {
        DoubleSummaryStatistics across = new DoubleSummaryStatistics();
        DoubleSummaryStatistics down = new DoubleSummaryStatistics();
        ClientSkillState.graph().ifPresent(graph -> nodeIds.forEach(nodeId -> graph
                .node(nodeId.contains(":") ? nodeId : CelestialSkillTree.MODID + ":" + nodeId)
                .ifPresent(node -> {
                    across.accept(node.position().x());
                    down.accept(node.position().y());
                })));
        if (across.getCount() == 0) {
            return view(screen);
        }
        double zoom = Math.min(screen.width / (across.getMax() - across.getMin() + padding),
                screen.height / (down.getMax() - down.getMin() + padding));
        return new View(zoom, (across.getMin() + across.getMax()) / 2, (down.getMin() + down.getMax()) / 2);
    }

    public static void zoom(SkillTreeScreen screen, double zoom, String centerNode) {
        screen.cameraPlaced = true;
        screen.camera.zoom = zoom;
        String nodeId = centerNode.contains(":") ? centerNode : CelestialSkillTree.MODID + ":" + centerNode;
        ClientSkillState.graph().flatMap(graph -> graph.node(nodeId)).ifPresent(screen::centerOn);
    }

    public static void donate(CommunityScreen community, int amount) {
        community.donate(amount);
    }

    public static void toggleCommunityPanels() {
        CommunitySidebar.toggleStar();
        CommunitySidebar.toggleRanking();
    }

    public static boolean communityPanelsOpen() {
        return CommunitySidebar.starOpen() && CommunitySidebar.rankingOpen();
    }

    public static boolean patronsOpen(Screen screen) {
        return screen instanceof CommunityScreen community && community.modal() == CommunityScreen.Modal.PATRONS;
    }

    public static boolean askToRemoveWithDependents(SkillTreeScreen screen, String nodeId, String dependentId) {
        setup(screen, List.of(nodeId, dependentId), false, false);
        screen.refreshStatesIfDirty();
        screen.toggle(nodeId, false);
        return screen.panel == SkillTreeScreen.Panel.DEPENDENTS;
    }

    public static boolean asksAboutDependents(SkillTreeScreen screen) {
        return screen.panel == SkillTreeScreen.Panel.DEPENDENTS;
    }

    public static void hoverFirstClass(SkillTreeScreen screen) {
        openClassList(screen);
        screen.simulatedMouseX = screen.hud.classList().centerX();
        screen.simulatedMouseY = screen.hud.classList().rowCenterY(0);
    }

    public static boolean isHoveringClassList(SkillTreeScreen screen) {
        return screen.hud.classList().contains(screen.simulatedMouseX, screen.simulatedMouseY);
    }

    public static String selectedStar(CommunityScreen community) {
        return community.selected;
    }

    public static boolean switchingStarDisarmsDonateAll(CommunityScreen community, String otherStar) {
        String before = community.selected;
        community.donationBar.disarm();
        community.donationBar.donateAll();
        boolean armed = community.donationBar.armed();
        community.select(otherStar);
        boolean disarmed = !community.donationBar.armed();
        community.select(before);
        return armed && disarmed;
    }

    public static void search(SkillTreeScreen screen, String query) {
        screen.hud.search().setValue(query);
    }

    public static void focusConfirm(SkillTreeScreen screen) {
        focusButton(screen, GuiText.of("confirm_count", pendingNodes(screen).size()));
    }

    public static void focusBuy(SkillTreeScreen screen) {
        focusButton(screen, GuiText.of("buy_points"));
    }

    public static boolean statsOpen(SkillTreeScreen screen) {
        return screen.panel == SkillTreeScreen.Panel.STATS;
    }

    public static List<String> hits(SkillTreeScreen screen, String query) {
        screen.onSearch(query);
        return List.copyOf(screen.searchHits);
    }

    private static void focusButton(SkillTreeScreen screen, Component label) {
        hoverNothing(screen);
        Minecraft.getInstance().setLastInputType(InputType.KEYBOARD_TAB);
        screen.setFocused(screen.children().stream().filter(SkillButton.class::isInstance).map(SkillButton.class::cast)
                .filter(button -> button.getMessage().equals(label)).findFirst().orElseThrow());
    }

    public static void focus(SkillTreeScreen screen, String nodeId) {
        screen.focusId = nodeId;
    }

    public static String focused(SkillTreeScreen screen) {
        return screen.focusId;
    }

    public static boolean searchHasFocus(SkillTreeScreen screen) {
        return screen.hud.search().isFocused() || screen.getFocused() == screen.hud.search();
    }
}
