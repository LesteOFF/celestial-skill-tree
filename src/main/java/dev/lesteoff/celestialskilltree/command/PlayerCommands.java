package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.Attunement;
import dev.lesteoff.celestialskilltree.effects.AttunementEvents;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.RefundService;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.progression.RespecService;
import dev.lesteoff.celestialskilltree.progression.ToggleService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.ToIntFunction;

final class PlayerCommands {
    static final int DEFAULT_AUDIT_LINES = 10;
    private static final DateTimeFormatter EXPORT_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final String EXPORT_HEADER = "name,uuid,bought,granted,spent,available,lifetime_spent,lifetime_refunded,"
            + "ledger,starting_root,sign,skills,discoveries,switched_off";

    private PlayerCommands() {
    }

    static void changed(ServerPlayer player) {
        EffectEngine.refresh(player);
        SkillService.sendState(player);
    }

    static void fail(CommandContext<CommandSourceStack> context, RejectReason reason) {
        context.getSource().sendFailure(Component.translatable(reason.translationKey()));
    }

    static void failFor(CommandContext<CommandSourceStack> context, ServerPlayer player, RejectReason reason) {
        context.getSource().sendFailure(Component.translatable(reason.translationKey()).append(" (").append(player.getDisplayName()).append(")"));
    }

    private static Optional<SkillGraphSnapshot> graph(CommandContext<CommandSourceStack> context) {
        Optional<SkillGraphSnapshot> graph = SkillTreeManager.graph();
        if (graph.isEmpty()) {
            fail(context, RejectReason.TREE_UNAVAILABLE);
        }
        return graph;
    }

    private static String node(CommandContext<CommandSourceStack> context) {
        return ResourceLocationArgument.getId(context, SkillCommands.NODE).toString();
    }

    static int inspect(CommandContext<CommandSourceStack> context, int auditLines) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, SkillCommands.PLAYER);
        PlayerSkillState state = ModAttachments.state(player);
        int nextPointCost = ServerConfig.progression().curve().cost(state.purchasedPoints());
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.inspect", player.getDisplayName(),
                state.purchasedPoints(), state.netGrantedPoints(), state.activeSpentPoints(), state.availablePoints(),
                state.allocations().size(), state.startingRoot().orElse("-"), state.stateRevision(),
                state.ledgerHolds() ? "ok" : "BROKEN"), false);
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.inspect.details",
                state.sign().orElse("-"), state.discoveries().size(), state.disabled().size(), state.lifetimeSpent(),
                state.lifetimeRefunded(), nextPointCost, state.audit().size()).withStyle(ChatFormatting.GRAY), false);
        Attunement attunement = AttunementEvents.of(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.inspect.attunement",
                factor(attunement.percentOffense()), factor(attunement.flatOffense()),
                factor(attunement.percentSurvival()), factor(attunement.flatSurvival())).withStyle(ChatFormatting.GRAY), false);
        audit(context, player, auditLines);
        return state.allocations().size();
    }

    private static String factor(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void audit(CommandContext<CommandSourceStack> context, ServerPlayer player, int lines) {
        List<String> audit = ModAttachments.state(player).audit();
        List<String> shown = audit.subList(Math.max(0, audit.size() - lines), audit.size());
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.audit", player.getDisplayName(),
                shown.size(), audit.size()), false);
        shown.forEach(line -> context.getSource().sendSuccess(() -> Component.literal("  " + line).withStyle(ChatFormatting.GRAY), false));
    }

    static int points(CommandContext<CommandSourceStack> context, String amountArgument, boolean add,
                      boolean override) throws CommandSyntaxException {
        int amount = IntegerArgumentType.getInteger(context, amountArgument);
        return points(context, add, override, state -> amount);
    }

    static int pointsToLimit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int limit = ServerConfig.POINT_LIMIT.get();
        return points(context, false, false, state -> state.availablePoints() + Math.max(0, limit - state.totalPoints()));
    }

    private static int points(CommandContext<CommandSourceStack> context, boolean add, boolean override,
                              ToIntFunction<PlayerSkillState> amountFor) throws CommandSyntaxException {
        int limit = ServerConfig.POINT_LIMIT.get();
        String messageKey = override ? "command.celestialskilltree.points.override" : "command.celestialskilltree.points";
        int done = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, SkillCommands.TARGETS)) {
            PlayerSkillState state = ModAttachments.state(player);
            int before = state.availablePoints();
            int amount = amountFor.applyAsInt(state);
            LedgerService.Result result = add ? LedgerService.grant(state, amount, limit, override)
                    : LedgerService.setAvailable(state, amount, limit, override);
            if (!result.ok()) {
                failFor(context, player, result.reason().orElseThrow());
                continue;
            }
            changed(player);
            SkillEvents.post(new SkillEvents.PointsGranted(player, result.available() - before, SkillEvents.GrantSource.COMMAND));
            context.getSource().sendSuccess(() -> Component.translatable(messageKey, player.getDisplayName(), result.available(), limit), true);
            done++;
        }
        return done;
    }

    private interface PlayerAction {
        int apply(SkillGraphSnapshot graph, ServerPlayer player);
    }

    private static int forEachTarget(CommandContext<CommandSourceStack> context, PlayerAction action) throws CommandSyntaxException {
        Optional<SkillGraphSnapshot> graph = graph(context);
        if (graph.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, SkillCommands.TARGETS)) {
            total += action.apply(graph.get(), player);
        }
        return total;
    }

    private static void failOn(CommandContext<CommandSourceStack> context, ServerPlayer player, RejectReason reason, String id) {
        context.getSource().sendFailure(Component.translatable(reason.translationKey())
                .append(" (" + id + ", ").append(player.getDisplayName()).append(")"));
    }

    static int unlockAll(CommandContext<CommandSourceStack> context, boolean grantCost) throws CommandSyntaxException {
        return forEachTarget(context, (graph, player) -> {
            PlayerSkillState state = ModAttachments.state(player);
            List<AllocationService.Accepted> plan = AllocationService.everythingReachable(graph, state);
            int cost = plan.stream().mapToInt(AllocationService.Accepted::cost).sum();
            if (grantCost && cost > 0) {
                LedgerService.grant(state, cost, Integer.MAX_VALUE, true);
                SkillEvents.post(new SkillEvents.PointsGranted(player, cost, SkillEvents.GrantSource.COMMAND));
            }
            AllocationService.BatchResult result = AllocationService.confirmPlan(state, plan);
            if (!result.ok()) {
                failFor(context, player, result.rejection().orElseThrow().reason());
                return 0;
            }
            changed(player);
            SkillEvents.post(new SkillEvents.NodesLearned(player, result.nodeIds()));
            context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.unlock_all",
                    player.getDisplayName(), result.accepted().size(), result.totalCost()), true);
            return result.accepted().size();
        });
    }

    static int unlock(CommandContext<CommandSourceStack> context, boolean grantCost) throws CommandSyntaxException {
        String id = node(context);
        return forEachTarget(context, (graph, player) -> {
            int cost = graph.node(id).map(node -> AllocationService.priceWithFreeStart(graph, ModAttachments.state(player), List.of(), node))
                    .orElse(0);
            return learn(context, graph, player, id, List.of(id), cost, grantCost);
        });
    }

    static int unlockPath(CommandContext<CommandSourceStack> context, boolean grantCost) throws CommandSyntaxException {
        String id = node(context);
        return forEachTarget(context, (graph, player) -> {
            PlayerSkillState state = ModAttachments.state(player);
            Optional<PathFinder.Route> route = PathFinder.route(graph, state, List.of(), id);
            if (route.isEmpty()) {
                failOn(context, player, noRouteReason(graph, state, id), id);
                return 0;
            }
            if (route.get().unresolved().isPresent()) {
                failOn(context, player, route.get().unresolved().get().reason(), id);
                return 0;
            }
            return learn(context, graph, player, id, route.get().newNodes(), route.get().cost(), grantCost);
        });
    }

    private static RejectReason noRouteReason(SkillGraphSnapshot graph, PlayerSkillState state, String id) {
        if (!graph.contains(id)) {
            return RejectReason.UNKNOWN_NODE;
        }
        if (state.isAllocated(id)) {
            return RejectReason.ALREADY_ALLOCATED;
        }
        return state.allocations().isEmpty() ? RejectReason.STARTING_ROOT_REQUIRED : RejectReason.NOT_CONNECTED;
    }

    private static int learn(CommandContext<CommandSourceStack> context, SkillGraphSnapshot graph, ServerPlayer player,
                             String id, List<String> nodes, int cost, boolean grantCost) {
        PlayerSkillState state = ModAttachments.state(player);
        if (grantCost && !grantCostOf(context, player, graph, state, nodes, cost)) {
            return 0;
        }
        AllocationService.BatchResult result = AllocationService.confirm(graph, state, nodes);
        if (!result.ok()) {
            failOn(context, player, result.rejection().orElseThrow().reason(), id);
            return 0;
        }
        changed(player);
        SkillEvents.post(new SkillEvents.NodesLearned(player, result.nodeIds()));
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.unlock", id,
                player.getDisplayName(), result.totalCost()), true);
        return result.accepted().size();
    }

    private static boolean grantCostOf(CommandContext<CommandSourceStack> context, ServerPlayer player, SkillGraphSnapshot graph,
                                       PlayerSkillState state, List<String> nodes, int cost) {
        if (cost <= 0) {
            return true;
        }
        PlayerSkillState trial = state.copy();
        LedgerService.grant(trial, cost, Integer.MAX_VALUE, true);
        AllocationService.BatchResult trialResult = AllocationService.validate(graph, trial, nodes);
        if (!trialResult.ok()) {
            failFor(context, player, trialResult.rejection().orElseThrow().reason());
            return false;
        }
        LedgerService.grant(state, cost, Integer.MAX_VALUE, true);
        SkillEvents.post(new SkillEvents.PointsGranted(player, cost, SkillEvents.GrantSource.COMMAND));
        return true;
    }

    static int unlockRandom(CommandContext<CommandSourceStack> context, int count, boolean grantCost) throws CommandSyntaxException {
        return forEachTarget(context, (graph, player) -> {
            PlayerSkillState state = ModAttachments.state(player);
            List<String> learned = new ArrayList<>();
            int spent = 0;
            for (int pick = 0; pick < count; pick++) {
                List<String> candidates = affordableCandidates(graph, state, grantCost);
                if (candidates.isEmpty()) {
                    break;
                }
                String id = candidates.get(player.getRandom().nextInt(candidates.size()));
                int price = AllocationService.priceWithFreeStart(graph, state, List.of(), graph.nodes().get(id));
                if (grantCost && price > 0) {
                    LedgerService.grant(state, price, Integer.MAX_VALUE, true);
                    SkillEvents.post(new SkillEvents.PointsGranted(player, price, SkillEvents.GrantSource.COMMAND));
                }
                AllocationService.BatchResult result = AllocationService.confirm(graph, state, List.of(id));
                if (!result.ok()) {
                    break;
                }
                learned.addAll(result.nodeIds());
                spent += result.totalCost();
            }
            if (learned.isEmpty()) {
                failFor(context, player, RejectReason.NOT_CONNECTED);
                return 0;
            }
            changed(player);
            SkillEvents.post(new SkillEvents.NodesLearned(player, learned));
            int total = spent;
            context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.unlock_random",
                    learned.size(), player.getDisplayName(), total), true);
            return learned.size();
        });
    }

    private static List<String> affordableCandidates(SkillGraphSnapshot graph, PlayerSkillState state, boolean grantCost) {
        Holdings holdings = Holdings.of(graph, state);
        boolean choosingStart = state.startingRoot().isEmpty();
        return graph.nodes().values().stream()
                .filter(node -> node.mirrorOf().isEmpty() && !holdings.contains(node.id()))
                .filter(node -> choosingStart ? node.isRoot() : AllocationService.rejectionOf(graph, node, holdings).isEmpty())
                .filter(node -> grantCost || AllocationService.priceWithFreeStart(graph, state, List.of(), node) <= state.availablePoints())
                .map(SkillNodeDefinition::id)
                .sorted()
                .toList();
    }

    static int export(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<ServerPlayer> players = source.getServer().getPlayerList().getPlayers();
        Path file = source.getServer().getWorldPath(LevelResource.ROOT).resolve(CelestialSkillTree.MODID)
                .resolve("inspect-" + EXPORT_STAMP.format(LocalDateTime.now()) + ".csv");
        List<String> lines = new ArrayList<>();
        lines.add(EXPORT_HEADER);
        players.forEach(player -> lines.add(exportLine(player)));
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            source.sendFailure(Component.translatable("command.celestialskilltree.inspect.export_failed", exception.getMessage()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.inspect.export", players.size(),
                file.toAbsolutePath().normalize().toString()), false);
        return players.size();
    }

    private static String exportLine(ServerPlayer player) {
        PlayerSkillState state = ModAttachments.state(player);
        return String.join(",", player.getGameProfile().getName(), player.getStringUUID(),
                String.valueOf(state.purchasedPoints()), String.valueOf(state.netGrantedPoints()),
                String.valueOf(state.activeSpentPoints()), String.valueOf(state.availablePoints()),
                String.valueOf(state.lifetimeSpent()), String.valueOf(state.lifetimeRefunded()),
                state.ledgerHolds() ? "ok" : "BROKEN", state.startingRoot().orElse(""), state.sign().orElse(""),
                String.join(";", state.allocations().keySet()), String.join(";", state.discoveries()),
                String.join(";", state.disabled()));
    }

    static int refund(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = node(context);
        return forEachTarget(context, (graph, player) -> {
            RefundService.Plan done = RefundService.apply(graph, ModAttachments.state(player), id, true);
            if (!done.ok()) {
                failOn(context, player, done.reason().orElseThrow(), id);
                return 0;
            }
            changed(player);
            SkillEvents.post(new SkillEvents.NodesRefunded(player, done.removed(), done.refund()));
            context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.refund", id, player.getDisplayName(),
                    done.refund(), done.removed().size()), true);
            return done.refund();
        });
    }

    static int toggle(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = node(context);
        return forEachTarget(context, (graph, player) -> {
            PlayerSkillState state = ModAttachments.state(player);
            Optional<RejectReason> rejected = ToggleService.toggle(graph, state, id);
            if (rejected.isPresent()) {
                failOn(context, player, rejected.get(), id);
                return 0;
            }
            changed(player);
            String messageKey = state.isDisabled(id) ? "command.celestialskilltree.toggle.off" : "command.celestialskilltree.toggle.on";
            context.getSource().sendSuccess(() -> Component.translatable(messageKey, id, player.getDisplayName()), true);
            return 1;
        });
    }

    static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int refunded = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, SkillCommands.TARGETS)) {
            RespecService.Preview done = RespecService.resetAll(ModAttachments.state(player));
            changed(player);
            SkillEvents.post(new SkillEvents.BuildReset(player, done.removed(), done.refund()));
            context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.reset", player.getDisplayName(),
                    done.refund(), done.removed().size()), true);
            refunded += done.refund();
        }
        return refunded;
    }
}
