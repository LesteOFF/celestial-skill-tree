package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.EditorQa;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

final class BridgeQa {
    static final long MULTIPLAYER_SEED = 8_472_931L;
    static final int LAN_PORT = 25566;
    private static final double NORMAL_ZOOM = 0.45;
    private static final double CLOSE_ZOOM = 1.25;
    private static final double PORTAL_ZOOM = 1.1;
    private static final int SETTLE_TICKS = 15;
    private static final int REVEAL_TICKS = 55;
    private static final int COMMAND_TICKS = 200;
    private static final int SERVER_ANSWER_TICKS = 400;
    private static final int WORLD_LOAD_TICKS = 2400;
    private static final int PEER_WAIT_TICKS = 6000;
    private static final int RETRY_TICKS = 40;
    private static final int MOST_EXPENSIVE_SKILL = 10;
    private static final int MARGIN_POINTS = 30;
    private static final String READY_FILE = "bridges-ready";
    private static final String GUEST_DONE_FILE = "bridges-guest-done";

    private record Crossing(String rootA, String fromEnd, String toEnd, List<String> toFromEnd, List<String> detour) {
    }

    private final QaScript script;
    private Crossing crossing;
    private String initialFingerprint;
    private Set<String> initialBridges = Set.of();
    private Set<String> initialPortals = Set.of();
    private List<String> activeConfirm = List.of();
    private List<String> activeDetour = List.of();
    private int pointsBeforePurchase;
    private int pointsBeforeRefund;
    private final AtomicReference<Payloads.TransactionResult> directRejection = new AtomicReference<>();
    private final AtomicBoolean reloadDone = new AtomicBoolean();
    private final AtomicReference<Throwable> reloadError = new AtomicReference<>();
    private Boolean previousRefundsEnabled;
    private Boolean previousOrbForRefund;

    private BridgeQa(QaScript script) {
        this.script = script;
    }

    static void addInWorldSteps(QaScript script) {
        new BridgeQa(script).addSingleplayerScenario();
    }

    static void addHostSteps(QaScript script) {
        new BridgeQa(script).addLanHostScenario();
    }

    static void addGuestSteps(QaScript script, Runnable connectStep) {
        new BridgeQa(script).addLanGuestScenario(connectStep);
    }

    private static Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    private static SkillGraphSnapshot graph() {
        return ClientSkillState.graph().orElseThrow();
    }

    private static PlayerSkillState state() {
        return ClientSkillState.state().orElseThrow();
    }

    private static SkillTreeScreen openTreeScreen() {
        VisualQa.hideTutorial();
        if (!(minecraft().screen instanceof SkillTreeScreen)) {
            minecraft().setScreen(new SkillTreeScreen());
        }
        return (SkillTreeScreen) minecraft().screen;
    }

    private static String endpointKey(SkillConnection connection) {
        return connection.a().compareTo(connection.b()) < 0
                ? connection.a() + "|" + connection.b()
                : connection.b() + "|" + connection.a();
    }

    private static Set<String> nonPortalBridgeKeys(SkillGraphSnapshot snapshot) {
        return snapshot.connections().stream()
                .filter(conn -> conn.bridge() && !conn.isPortal())
                .map(BridgeQa::endpointKey)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> portalKeys(SkillGraphSnapshot snapshot) {
        return snapshot.connections().stream()
                .filter(SkillConnection::isPortal)
                .map(BridgeQa::endpointKey)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean connected(SkillGraphSnapshot snapshot, String a, String b) {
        return snapshot.neighbours(a).contains(b);
    }

    private static int costOf(SkillGraphSnapshot snapshot, PlayerSkillState baseState, List<String> nodes) {
        PlayerSkillState wealthy = baseState.copy();
        LedgerService.grant(wealthy, nodes.size() * MOST_EXPENSIVE_SKILL, Integer.MAX_VALUE, true);
        return AllocationService.confirm(snapshot, wealthy, nodes).totalCost();
    }

    private void addSingleplayerScenario() {
        addEnableNodeRefundsStep();
        script.then("verify live v1 bridges and pick removed crossing", this::inspectServerAndPickCrossing);
        addBorderScreenshots("bridges_border");
        addReachFromEndSteps();
        addDirectRejectionAndDetourCycle("initial", true);
        addPortalCheck("bridges_portal");
        addReloadSteps();
        addDirectRejectionAndDetourCycle("after_reload", false);
        addSingleplayerReconnectSteps();
        addEnableNodeRefundsStep();
        addDirectRejectionAndDetourCycle("after_reconnect", false);
        addEditorConversionSteps();
    }

    private void addLanHostScenario() {
        InWorldQa world = new InWorldQa(script);
        script.then("clear previous LAN bridge markers", BridgeQa::clearHostMarkers);
        world.enterWorld(WorldPresets.FLAT, MULTIPLAYER_SEED);
        addEnableNodeRefundsStep();
        script.then("verify host v1 bridges and pick removed crossing", this::inspectServerAndPickCrossing);
        addBorderScreenshots("bridges_host");
        script.step("open LAN server on port " + LAN_PORT, () -> {
            IntegratedServer server = minecraft().getSingleplayerServer();
            server.setUsesAuthentication(false);
            boolean published = server.publishServer(GameType.SURVIVAL, true, LAN_PORT);
            script.expect("LAN server published on port " + LAN_PORT, published);
            writeHostReadyMarker();
        }, () -> Files.isRegularFile(hostFile(READY_FILE)), COMMAND_TICKS);
        script.waitFor("wait for second client Beta to connect",
                () -> minecraft().getSingleplayerServer().getPlayerCount() >= 2, PEER_WAIT_TICKS);
        script.waitFor("wait for second client Beta to finish bridge checks",
                () -> Files.isRegularFile(hostFile(GUEST_DONE_FILE)), PEER_WAIT_TICKS);
        addReloadSteps();
        script.then("verify host fingerprint unchanged after guest session and reload", () -> {
            script.expect("host fingerprint unchanged", initialFingerprint, graph().fingerprint());
            script.expect("host non-portal bridges unchanged", initialBridges, nonPortalBridgeKeys(graph()));
        });
        script.pause("let host screenshots reach disk", 2 * SETTLE_TICKS);
    }

    private void addLanGuestScenario(Runnable addConnectStep) {
        script.then("prepare guest window", InWorldQa::prepareWindow);
        script.waitFor("wait for host bridges-ready marker", () -> Files.isRegularFile(guestPeerFile(READY_FILE)), PEER_WAIT_TICKS);
        addConnectStep.run();
        script.then("verify guest received identical v1 bridge mask from host", this::verifyGuestMatchesHost);
        addBorderScreenshots("bridges_guest");
        addReachFromEndSteps();
        addDirectRejectionAndDetourCycle("guest_initial", false);
        addPortalCheck("bridges_guest_portal");
        script.step("guest disconnects from LAN host", () -> {
            minecraft().level.disconnect();
            minecraft().disconnect(new TitleScreen());
        }, () -> minecraft().level == null && minecraft().getConnection() == null, SERVER_ANSWER_TICKS);
        addConnectStep.run();
        script.then("verify guest bridge mask unchanged after reconnect", () -> {
            script.expect("guest fingerprint unchanged after reconnect", initialFingerprint, graph().fingerprint());
            script.expect("guest non-portal bridges unchanged after reconnect", initialBridges, nonPortalBridgeKeys(graph()));
            script.expect("guest missing bridge still absent after reconnect", !connected(graph(), crossing.fromEnd(), crossing.toEnd()));
        });
        addDirectRejectionAndDetourCycle("guest_after_reconnect", false);
        script.then("signal host that guest completed bridge checks", this::writeGuestDoneMarker);
        script.pause("let guest screenshots reach disk", 2 * SETTLE_TICKS);
    }

    private void inspectServerAndPickCrossing() {
        MinecraftServer server = minecraft().getSingleplayerServer();
        WorldSkillData data = WorldSkillData.of(server);
        SkillGraphSnapshot live = graph();
        script.expect("live world persisted bridge version v1", WorldSkillData.PAIRED_BRIDGES, data.bridgeVersion());

        Catalog catalog = SeedTrees.loaded(server);
        long seed = server.getWorldData().worldGenOptions().seed();
        SkillGraphSnapshot full = TreeGenerator.generate(SkillTreeManager.TREE_ID, catalog, seed, data.treeDraw().draw(),
                GeneratedTree.limits(server), TreeLayout.SEEDED, new TreeExtras(data.treeExtras(), data.treeExtras(),
                        data.treeSpecializations(), false)).graph().orElseThrow();

        Set<String> fullBridges = nonPortalBridgeKeys(full);
        Set<String> liveBridges = nonPortalBridgeKeys(live);
        Set<String> fullPortals = portalKeys(full);
        Set<String> livePortals = portalKeys(live);

        script.note("BRIDGES_LIVE seed=" + seed + " fingerprint=" + live.fingerprint()
                + " bridges=" + fullBridges.size() + "->" + liveBridges.size()
                + " portals=" + fullPortals.size() + "->" + livePortals.size());
        script.expect("procedural bridges removed half of border links", liveBridges.size() < fullBridges.size());
        script.expect("all live bridges come from full shape", fullBridges.containsAll(liveBridges));
        script.expect("all portals preserved identically", fullPortals, livePortals);

        List<SkillConnection> removed = full.connections().stream()
                .filter(conn -> conn.bridge() && !conn.isPortal() && !liveBridges.contains(endpointKey(conn)))
                .toList();
        crossing = findTestableCrossing(live, removed).orElseThrow(() -> new IllegalStateException("no testable removed bridge"));
        initialFingerprint = live.fingerprint();
        initialBridges = liveBridges;
        initialPortals = livePortals;

        script.expect("removed bridge absent in client graph", !connected(live, crossing.fromEnd(), crossing.toEnd()));
        script.expect("detour has multiple steps", crossing.detour().size() > 1);
        script.note("BRIDGES_CROSSING root=" + crossing.rootA() + " from=" + crossing.fromEnd()
                + " to=" + crossing.toEnd() + " detourSteps=" + crossing.detour().size());
    }

    private static Optional<Crossing> findTestableCrossing(SkillGraphSnapshot live, List<SkillConnection> removed) {
        for (SkillConnection bridge : removed) {
            Optional<Crossing> forward = tryCrossing(live, bridge.a(), bridge.b());
            if (forward.isPresent()) {
                return forward;
            }
            Optional<Crossing> reverse = tryCrossing(live, bridge.b(), bridge.a());
            if (reverse.isPresent()) {
                return reverse;
            }
        }
        return Optional.empty();
    }

    private static Optional<Crossing> tryCrossing(SkillGraphSnapshot live, String fromEnd, String toEnd) {
        if (!live.contains(fromEnd) || !live.contains(toEnd) || connected(live, fromEnd, toEnd)) {
            return Optional.empty();
        }
        String sectorA = live.nodes().get(fromEnd).sector();
        String sectorB = live.nodes().get(toEnd).sector();
        String rootA = sectorA + "/hub";
        if (!live.contains(rootA)) {
            return Optional.empty();
        }
        PlayerSkillState sim = new PlayerSkillState();
        LedgerService.grant(sim, 2000, 5000, true);
        if (!AllocationService.confirm(live, sim, List.of(rootA)).ok()) {
            return Optional.empty();
        }
        List<String> toFromEnd = new ArrayList<>();
        toFromEnd.add(rootA);
        if (!fromEnd.equals(rootA)) {
            Optional<PathFinder.Route> routeToFrom = PathFinder.route(live, sim, List.of(), fromEnd).filter(PathFinder.Route::valid);
            if (routeToFrom.isEmpty()) {
                return Optional.empty();
            }
            boolean enteredB = routeToFrom.get().newNodes().stream()
                    .anyMatch(id -> live.nodes().get(id).sector().equals(sectorB));
            if (enteredB || !AllocationService.confirm(live, sim, routeToFrom.get().newNodes()).ok()) {
                return Optional.empty();
            }
            toFromEnd.addAll(routeToFrom.get().newNodes());
        }
        Optional<PathFinder.Route> detour = PathFinder.route(live, sim, List.of(), toEnd).filter(PathFinder.Route::valid);
        if (detour.isEmpty() || detour.get().newNodes().size() <= 1) {
            return Optional.empty();
        }
        return Optional.of(new Crossing(rootA, fromEnd, toEnd, List.copyOf(toFromEnd), detour.get().newNodes()));
    }

    private void addBorderScreenshots(String prefix) {
        script.step("frame missing bridge at normal zoom", () -> {
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.setup(screen, List.of(), false, false);
            TreeScreenQa.framePair(screen, crossing.fromEnd(), crossing.toEnd(), NORMAL_ZOOM);
            TreeScreenQa.hoverNothing(screen);
        }, () -> script.ticks() >= REVEAL_TICKS, 2 * REVEAL_TICKS);
        script.then("capture " + prefix + "_normal", () -> script.capture(prefix + "_normal.png"));

        script.step("frame missing bridge at close zoom", () -> {
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.framePair(screen, crossing.fromEnd(), crossing.toEnd(), CLOSE_ZOOM);
            TreeScreenQa.hoverNothing(screen);
        }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture " + prefix + "_close", () -> script.capture(prefix + "_close.png"));
    }

    private void addReachFromEndSteps() {
        int[] neededPoints = new int[1];
        script.step("grant points to reach missing bridge and detour", () -> {
            int pathCost = costOf(graph(), state(), crossing.toFromEnd());
            PlayerSkillState afterFrom = state().copy();
            LedgerService.grant(afterFrom, pathCost + 500, Integer.MAX_VALUE, true);
            AllocationService.confirm(graph(), afterFrom, crossing.toFromEnd());
            int detourCost = costOf(graph(), afterFrom, crossing.detour());
            neededPoints[0] = pathCost + detourCost + MARGIN_POINTS;
            int missing = Math.max(0, neededPoints[0] - state().availablePoints());
            if (missing > 0) {
                InWorldQa.command("celestialskilltree player @s points add " + missing);
            }
        }, () -> state().availablePoints() >= neededPoints[0], COMMAND_TICKS);

        script.step("learn route up to missing bridge endpoint", () -> {
            activeConfirm = crossing.toFromEnd();
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.setup(screen, activeConfirm, false, false);
            TreeScreenQa.confirm(screen);
        }, () -> confirmed(activeConfirm), SERVER_ANSWER_TICKS);

        script.then("check positioned right beside missing bridge", () -> {
            script.expect("fromEnd is allocated", state().isAllocated(crossing.fromEnd()));
            script.expect("toEnd across missing bridge is not allocated", !state().isAllocated(crossing.toEnd()));
            script.expect("ledger holds after reaching fromEnd", state().ledgerHolds());
        });
    }

    private boolean confirmed(List<String> nodes) {
        if (nodes.stream().allMatch(state()::isAllocated)) {
            return true;
        }
        if (!ClientSkillState.requestInFlight() && script.ticks() % RETRY_TICKS == 0) {
            SkillTreeScreen screen = openTreeScreen();
            List<String> missing = nodes.stream().filter(id -> !state().isAllocated(id)).toList();
            TreeScreenQa.setup(screen, missing, false, false);
            TreeScreenQa.confirm(screen);
        }
        return false;
    }

    private void addDirectRejectionAndDetourCycle(String label, boolean captureShots) {
        script.step("verify direct click across missing bridge is rejected (" + label + ")", () -> {
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.setup(screen, List.of(), false, false);
            String stateBefore = TreeScreenQa.nodeState(screen, crossing.toEnd());
            script.expect(label + ": toEnd is LOCKED across missing bridge", "LOCKED", stateBefore);
            TreeScreenQa.clickNode(screen, crossing.toEnd());
            script.expect(label + ": direct click does not mark toEnd pending",
                    !TreeScreenQa.pendingNodes(screen).contains(crossing.toEnd()));
        }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);

        script.step("verify server rejects direct purchase packet across missing bridge (" + label + ")", () -> {
            directRejection.set(null);
            UUID requestId = UUID.randomUUID();
            ClientSkillState.setListeners(result -> {
                if (result.requestId().equals(requestId)) {
                    directRejection.set(result);
                }
            }, () -> { });
            ClientSkillState.markInFlight(requestId);
            PacketDistributor.sendToServer(new Payloads.ConfirmAllocation(requestId, state().stateRevision(),
                    ClientSkillState.graphRevision(), List.of(crossing.toEnd())));
        }, () -> directRejection.get() != null, SERVER_ANSWER_TICKS);

        script.then("check server rejection result (" + label + ")", () -> {
            ClientSkillState.clearListeners();
            Payloads.TransactionResult result = directRejection.get();
            script.expect(label + ": server refused direct purchase across missing bridge", result != null && !result.ok());
            script.expect(label + ": toEnd remains unallocated", !state().isAllocated(crossing.toEnd()));
        });

        if (captureShots) {
            script.step("hover toEnd to preview suggested detour (" + label + ")", () -> {
                SkillTreeScreen screen = openTreeScreen();
                TreeScreenQa.setup(screen, List.of(), false, false);
                TreeScreenQa.zoom(screen, NORMAL_ZOOM, crossing.toEnd());
                TreeScreenQa.hover(screen, crossing.toEnd());
            }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
            script.then("capture bridges_detour_hover", () -> script.capture("bridges_detour_hover.png"));
        }

        script.step("select suggested detour route in UI (" + label + ")", () -> {
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.setup(screen, List.of(), false, false);
            TreeScreenQa.addSuggestedRoute(screen, crossing.toEnd());
            activeDetour = TreeScreenQa.pendingNodes(screen);
            script.expect(label + ": suggested route reaches toEnd", activeDetour.contains(crossing.toEnd()));
            script.expect(label + ": suggested route takes multi-step detour", activeDetour.size() > 1);
            TreeScreenQa.show(screen, TreeScreenQa.framing(screen, activeDetour, 120.0));
            TreeScreenQa.hoverNothing(screen);
        }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);

        if (captureShots) {
            script.then("capture bridges_detour_selected", () -> script.capture("bridges_detour_selected.png"));
        }

        script.step("buy suggested detour route (" + label + ")", () -> {
            pointsBeforePurchase = state().availablePoints();
            activeConfirm = activeDetour;
            TreeScreenQa.confirm(openTreeScreen());
        }, () -> confirmed(activeConfirm), SERVER_ANSWER_TICKS);

        script.then("check detour purchase (" + label + ")", () -> {
            int spent = pointsBeforePurchase - state().availablePoints();
            script.expect(label + ": toEnd allocated via detour", state().isAllocated(crossing.toEnd()));
            script.expect(label + ": detour cost spent > 1 point", spent > 1);
            script.expect(label + ": ledger holds after detour buy", state().ledgerHolds());
            script.note("BRIDGES_BUY " + label + " target=" + crossing.toEnd() + " steps=" + activeDetour.size() + " spent=" + spent);
        });

        if (captureShots) {
            script.step("settle detour bought visuals", () -> {
                SkillTreeScreen screen = openTreeScreen();
                TreeScreenQa.setup(screen, List.of(), false, false);
                TreeScreenQa.show(screen, TreeScreenQa.framing(screen, activeDetour, 120.0));
                TreeScreenQa.hoverNothing(screen);
            }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
            script.then("capture bridges_detour_bought", () -> script.capture("bridges_detour_bought.png"));
        }

        script.step("refund target node via UI (" + label + ")", () -> {
            pointsBeforeRefund = state().availablePoints();
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.refund(screen, crossing.toEnd());
            TreeScreenQa.confirmRefund(screen);
        }, () -> !state().isAllocated(crossing.toEnd()), SERVER_ANSWER_TICKS);

        script.then("check target refund (" + label + ")", () -> {
            script.expect(label + ": points increased after refunding toEnd", state().availablePoints() > pointsBeforeRefund);
            script.expect(label + ": ledger holds after target refund", state().ledgerHolds());
        });

        script.step("refund detour branch back to fromEnd (" + label + ")", () -> {
            String detourEntry = activeDetour.getFirst();
            if (state().isAllocated(detourEntry)) {
                SkillTreeScreen screen = openTreeScreen();
                TreeScreenQa.refund(screen, detourEntry);
                TreeScreenQa.confirmRefund(screen);
            }
        }, () -> activeDetour.stream().noneMatch(state()::isAllocated), SERVER_ANSWER_TICKS);

        script.then("check clean reset back to fromEnd (" + label + ")", () -> {
            script.expect(label + ": fromEnd still allocated", state().isAllocated(crossing.fromEnd()));
            script.expect(label + ": all detour nodes refunded", activeDetour.stream().noneMatch(state()::isAllocated));
            script.expect(label + ": full detour cost restored", pointsBeforePurchase, state().availablePoints());
            script.expect(label + ": ledger holds after detour refund", state().ledgerHolds());
        });
    }

    private void addEnableNodeRefundsStep() {
        script.step("enable single-skill refunds for QA verification", () -> {
            if (previousRefundsEnabled == null) {
                previousRefundsEnabled = ServerConfig.ALLOW_NODE_REFUNDS.get();
                previousOrbForRefund = ServerConfig.ORB_REQUIRED_FOR_NODE_REFUND.get();
                script.whenFinished(this::restoreRefundConfig);
            }
            MinecraftServer server = minecraft().getSingleplayerServer();
            server.execute(() -> {
                ServerConfig.ALLOW_NODE_REFUNDS.set(true);
                ServerConfig.ORB_REQUIRED_FOR_NODE_REFUND.set(false);
                server.getPlayerList().getPlayers().forEach(SkillService::resync);
            });
        }, () -> ClientSkillState.economy().nodeRefundsEnabled() && !ClientSkillState.economy().orbRequiredForNodeRefund(), COMMAND_TICKS);
    }

    private void restoreRefundConfig() {
        if (previousRefundsEnabled != null) {
            ServerConfig.ALLOW_NODE_REFUNDS.set(previousRefundsEnabled);
            ServerConfig.ORB_REQUIRED_FOR_NODE_REFUND.set(previousOrbForRefund);
        }
    }

    private void addPortalCheck(String shotName) {
        String[] endpoints = new String[2];
        script.step("verify existing portal keeps both endpoints", () -> {
            SkillGraphSnapshot live = graph();
            SkillConnection portal = live.connections().stream()
                    .filter(SkillConnection::isPortal)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("no portal in graph"));
            endpoints[0] = portal.a();
            endpoints[1] = portal.b();
            script.expect("portal endpoint A exists", live.contains(portal.a()));
            script.expect("portal endpoint B exists", live.contains(portal.b()));
            script.expect("portal A resolves to B", Optional.of(portal.b()), live.portalDestination(portal.a()));
            script.expect("portal B resolves to A", Optional.of(portal.a()), live.portalDestination(portal.b()));
            SkillTreeScreen screen = openTreeScreen();
            TreeScreenQa.setup(screen, List.of(), false, false);
            TreeScreenQa.zoom(screen, PORTAL_ZOOM, portal.a());
            TreeScreenQa.hover(screen, portal.a());
        }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture " + shotName, () -> script.capture(shotName + ".png"));
    }

    private void addReloadSteps() {
        script.step("reload resources on live server", () -> {
            minecraft().setScreen(null);
            reloadDone.set(false);
            reloadError.set(null);
            MinecraftServer server = minecraft().getSingleplayerServer();
            server.execute(() -> TreeFolder.reload(server).whenComplete((ignored, error) -> {
                reloadError.set(error);
                reloadDone.set(true);
            }));
        }, () -> reloadDone.get() && InWorldQa.joined(), WORLD_LOAD_TICKS);

        script.step("resync client after reload", () -> {
            script.expect("resource reload completed without errors", reloadError.get() == null);
            PacketDistributor.sendToServer(new Payloads.RequestSync(""));
        }, () -> InWorldQa.joined() && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);

        script.then("verify bridge mask unchanged after resource reload", () -> {
            SkillGraphSnapshot after = graph();
            script.expect("fingerprint unchanged after reload", initialFingerprint, after.fingerprint());
            script.expect("non-portal bridges unchanged after reload", initialBridges, nonPortalBridgeKeys(after));
            script.expect("portals unchanged after reload", initialPortals, portalKeys(after));
            script.expect("missing bridge still absent after reload", !connected(after, crossing.fromEnd(), crossing.toEnd()));
        });
    }

    private void addSingleplayerReconnectSteps() {
        script.step("disconnect from singleplayer world", () -> {
            minecraft().setScreen(null);
            minecraft().level.disconnect();
            minecraft().disconnect(new TitleScreen());
        }, () -> minecraft().level == null && minecraft().getConnection() == null
                && minecraft().getSingleplayerServer() == null, WORLD_LOAD_TICKS);

        script.step("reconnect to saved singleplayer world", () -> {
            ClientSkillState.reset();
            minecraft().createWorldOpenFlows().openWorld(InWorldQa.WORLD, () -> minecraft().setScreen(new TitleScreen()));
        }, InWorldQa::joined, WORLD_LOAD_TICKS);

        script.then("verify bridge version and mask preserved after reconnect", () -> {
            WorldSkillData data = WorldSkillData.of(minecraft().getSingleplayerServer());
            SkillGraphSnapshot after = graph();
            script.expect("bridge version stays v1 after reconnect", WorldSkillData.PAIRED_BRIDGES, data.bridgeVersion());
            script.expect("fingerprint unchanged after reconnect", initialFingerprint, after.fingerprint());
            script.expect("non-portal bridges unchanged after reconnect", initialBridges, nonPortalBridgeKeys(after));
            script.expect("portals unchanged after reconnect", initialPortals, portalKeys(after));
            script.expect("missing bridge still absent after reconnect", !connected(after, crossing.fromEnd(), crossing.toEnd()));
            script.expect("fromEnd allocation persisted across reconnect", state().isAllocated(crossing.fromEnd()));
        });
    }

    private void addEditorConversionSteps() {
        script.step("open editor start choice", () -> {
            minecraft().setScreen(null);
            InWorldQa.command(CelestialSkillTree.MODID + " editor");
        }, EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);

        script.step("convert current v1 procedural tree to manual editor tree", EditorQa::chooseFromCurrent,
                EditorQa::isOpen, WORLD_LOAD_TICKS);

        script.then("verify editor preview preserves v1 bridge mask", () -> {
            SkillGraphSnapshot editorGraph = EditorQa.currentGraph();
            script.expect("editor keeps exact non-portal bridges", initialBridges, nonPortalBridgeKeys(editorGraph));
            script.expect("editor keeps missing bridge absent", !connected(editorGraph, crossing.fromEnd(), crossing.toEnd()));
            script.expect("editor keeps all portals", initialPortals, portalKeys(editorGraph));
        });

        script.step("apply converted manual tree", EditorQa::apply,
                () -> GeneratedTree.defaultTreeExists() && EditorQa.clean(), WORLD_LOAD_TICKS);

        script.step("settle editor converted view", () -> EditorQa.lookAt(crossing.fromEnd()),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture bridges_editor_converted", () -> script.capture("bridges_editor_converted.png"));

        script.then("verify applied manual tree preserves bridges and portals", () -> {
            SkillGraphSnapshot liveManual = graph();
            script.expect("manual tree keeps exact non-portal bridges", initialBridges, nonPortalBridgeKeys(liveManual));
            script.expect("manual tree keeps missing bridge absent", !connected(liveManual, crossing.fromEnd(), crossing.toEnd()));
            script.expect("manual tree keeps all portals", initialPortals, portalKeys(liveManual));
        });

        script.step("reset temporary manual tree back to procedural", () -> {
            minecraft().setScreen(null);
            InWorldQa.command(CelestialSkillTree.MODID + " editor");
            InWorldQa.command(CelestialSkillTree.MODID + " tree reset confirm");
        }, () -> !GeneratedTree.defaultTreeExists() && !EditorQa.isOpen(), WORLD_LOAD_TICKS);
    }

    private static Path hostFile(String name) {
        return minecraft().gameDirectory.toPath().resolve(name);
    }

    private static Path guestPeerFile(String name) {
        return minecraft().gameDirectory.toPath().toAbsolutePath().normalize().resolveSibling("alpha").resolve(name);
    }

    private static void clearHostMarkers() {
        try {
            Files.deleteIfExists(hostFile(READY_FILE));
            Files.deleteIfExists(hostFile(GUEST_DONE_FILE));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void writeHostReadyMarker() {
        List<String> lines = List.of(
                "fingerprint=" + initialFingerprint,
                "bridges=" + initialBridges.size(),
                "portals=" + initialPortals.size(),
                "from=" + crossing.fromEnd(),
                "to=" + crossing.toEnd());
        try {
            Files.write(hostFile(READY_FILE), lines, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void writeGuestDoneMarker() {
        try {
            Files.writeString(guestPeerFile(GUEST_DONE_FILE), "done\n", StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void verifyGuestMatchesHost() {
        Map<String, String> marker = new TreeMap<>();
        try {
            for (String line : Files.readAllLines(guestPeerFile(READY_FILE), StandardCharsets.UTF_8)) {
                int split = line.indexOf('=');
                if (split > 0) {
                    marker.put(line.substring(0, split), line.substring(split + 1));
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        SkillGraphSnapshot live = graph();
        String hostFingerprint = marker.get("fingerprint");
        int hostBridges = Integer.parseInt(marker.get("bridges"));
        int hostPortals = Integer.parseInt(marker.get("portals"));
        String fromEnd = marker.get("from");
        String toEnd = marker.get("to");

        initialFingerprint = live.fingerprint();
        initialBridges = nonPortalBridgeKeys(live);
        initialPortals = portalKeys(live);

        script.note("BRIDGES_GUEST fingerprint=" + initialFingerprint + " bridges=" + initialBridges.size()
                + " portals=" + initialPortals.size());
        script.expect("guest fingerprint matches host", hostFingerprint, initialFingerprint);
        script.expect("guest non-portal bridge count matches host", hostBridges, initialBridges.size());
        script.expect("guest portal count matches host", hostPortals, initialPortals.size());
        script.expect("guest sees missing bridge absent", !connected(live, fromEnd, toEnd));

        crossing = tryCrossing(live, fromEnd, toEnd)
                .orElseThrow(() -> new IllegalStateException("guest cannot plan detour from " + fromEnd + " to " + toEnd));
    }
}
