package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.screen.TooltipCard.Marker;
import dev.lesteoff.celestialskilltree.client.screen.TooltipCard.Row;
import dev.lesteoff.celestialskilltree.effects.AttributeAliases;
import dev.lesteoff.celestialskilltree.effects.BorrowedNodes;
import dev.lesteoff.celestialskilltree.generation.StarDraw;
import dev.lesteoff.celestialskilltree.graph.ExclusiveGroup;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.progression.StarOfWorld;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SkillTooltips {
    private static final double WHOLE_NUMBER_TOLERANCE = 1e-6;
    private static final int NAMES_SHOWN = 3;
    private static final Pattern ZERO_AMOUNT = Pattern.compile("[+-]?0%?(?![.\\d])");

    private record Subject(SkillGraphSnapshot graph, PlayerSkillState state, Collection<String> pending,
                           SkillNodeDefinition node) {
        boolean holds(String term) {
            if (!term.startsWith("#")) {
                String original = graph.canonical(term);
                return state.isAllocated(original) || graph.canonical(pending).contains(original);
            }
            String tag = term.substring(1);
            return Stream.concat(state.allocations().keySet().stream(), pending.stream())
                    .anyMatch(id -> graph.node(id).filter(held -> held.tags().contains(tag)).isPresent());
        }

        Component termLabel(String term) {
            if (term.startsWith("#")) {
                return GuiText.of("any_tagged", term.substring(1));
            }
            return graph.node(term).<Component>map(required -> SkillTexts.name(required))
                    .orElse(GuiText.of("unknown_skill", readable(term)));
        }

        String sectorKey() {
            if (HandTreeAssembler.NO_CLASS.equals(node.sector())) {
                return "";
            }
            return graph.sectors().stream().filter(sector -> sector.id().equals(node.sector())).map(Sector::nameKey)
                    .findFirst().orElse(node.sector());
        }

        int cost() {
            return AllocationService.priceWithFreeStart(graph, state, pending, node);
        }

        int sectorPoints() {
            return AllocationService.holdingsAfter(graph, state, AllocationService.expand(graph, state, pending)).pointsIn(node.sector());
        }

        List<SkillNodeDefinition> amplifiedNeighbours() {
            return graph.amplifiedNeighbours(node.id()).stream().flatMap(id -> graph.node(id).stream()).toList();
        }

        Optional<SkillNodeDefinition> blackHoleNextTo() {
            return graph.neighbours(node.id()).stream().filter(neighbour -> graph.amplifies(neighbour, node.id()) && holds(neighbour))
                    .flatMap(id -> graph.node(id).stream()).findFirst();
        }
    }

    private SkillTooltips() {
    }

    public static TooltipCard build(SkillGraphSnapshot graph, PlayerSkillState state, Collection<String> pending,
                                    SkillNodeDefinition shown, NodeState nodeState, int pendingCost,
                                    Optional<PathFinder.Route> route, boolean detailed) {
        SkillNodeDefinition node = graph.node(graph.canonical(shown.id())).orElse(shown);
        Subject subject = new Subject(graph, state, pending.stream().map(graph::canonical).toList(), node);
        return new TooltipCard(TooltipCard.Icon.node(GraphRenderer.frameTex(node.frame()), node.icon()),
                titleOf(node).withStyle(nameColor(node), ChatFormatting.BOLD), subtitle(subject), badge(subject),
                List.of(whatItDoes(subject, detailed), specialRules(subject), status(subject, nodeState, pendingCost, route)),
                node.type() == NodeType.LEGENDARY);
    }

    private static MutableComponent titleOf(SkillNodeDefinition node) {
        if (node.type() == NodeType.STAR) {
            String custom = ClientSkillState.worldRules().star().displayName();
            if (!custom.isEmpty()) {
                return Component.literal(custom);
            }
        }
        return SkillTexts.name(node);
    }

    private static ChatFormatting nameColor(SkillNodeDefinition node) {
        return switch (node.type()) {
            case KEYSTONE -> ChatFormatting.GOLD;
            case NOTABLE -> node.traits().amplifiesNeighbours() ? ChatFormatting.DARK_PURPLE : ChatFormatting.LIGHT_PURPLE;
            case ROOT, STAR, LEGENDARY -> ChatFormatting.AQUA;
            case MINOR -> ChatFormatting.WHITE;
            case MAJOR -> ChatFormatting.YELLOW;
            case PORTAL -> ChatFormatting.DARK_AQUA;
        };
    }

    private static Component subtitle(Subject subject) {
        String type = subject.node().traits().amplifiesNeighbours() ? "type.black_hole" : "type." + subject.node().type().serializedName();
        if (HandTreeAssembler.NO_CLASS.equals(subject.node().sector())) {
            return GuiText.of(type).withStyle(ChatFormatting.GRAY);
        }
        MutableComponent typeName = GuiText.of(type);
        if (subject.node().type() == NodeType.LEGENDARY) {
            typeName.withStyle(ChatFormatting.AQUA);
        }
        return Component.translatable(subject.sectorKey()).append(" · ").append(typeName).withStyle(ChatFormatting.GRAY);
    }

    private static Component badge(Subject subject) {
        SkillNodeDefinition node = subject.node();
        boolean owned = subject.state().isAllocated(node.id());
        int cost = owned ? subject.state().allocations().get(node.id()).paidCost() : subject.cost();
        return GuiText.of("cost", cost).withStyle(ChatFormatting.YELLOW);
    }

    private static List<Row> whatItDoes(Subject subject, boolean detailed) {
        SkillNodeDefinition node = subject.node();
        List<Row> rows = new ArrayList<>();
        boolean written = !node.descriptionKey().isEmpty();
        if (node.isRoot()) {
            subject.graph().sectors().stream().filter(sector -> sector.root().equals(node.id()))
                    .flatMap(sector -> sector.specialization().stream()).findFirst().ifPresent(profile -> {
                        rows.add(Row.plain(GuiText.of("specialization", Component.translatable(profile.nameKey()))
                                .withStyle(ChatFormatting.AQUA)));
                        rows.add(Row.plain(Component.translatable(profile.descriptionKey()).withStyle(ChatFormatting.GRAY)));
                    });
        }
        if (written) {
            rows.add(Row.plain(Component.translatable(node.descriptionKey()).withStyle(ChatFormatting.WHITE)));
        }
        if (node.type() == NodeType.STAR) {
            rows.addAll(starRows(subject, detailed));
            return rows;
        }
        List<SkillTexts.EffectLine> effects = SkillTexts.effectLines(node);
        if (!written || detailed) {
            effects.forEach(line -> rows.add(effectRow(line)));
        } else if (!effects.isEmpty()) {
            rows.add(Row.plain(GuiText.of("hold_shift").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
        }
        if (raisesTreeCriticals(node)) {
            rows.add(Row.plain(GuiText.of("jump_criticals").withStyle(ChatFormatting.GRAY)));
        }
        if (node.ranked()) {
            rows.add(Row.of(Marker.RANK, rankLine(subject).withStyle(ChatFormatting.YELLOW)));
        }
        return rows;
    }

    private static boolean raisesTreeCriticals(SkillNodeDefinition node) {
        String criticalDamage = ModAttributes.CRIT_DAMAGE.getId().toString();
        return AttributeAliases.active(criticalDamage).isEmpty() && node.effects().stream()
                .anyMatch(effect -> effect instanceof SkillEffect.Attribute attribute && attribute.attribute().equals(criticalDamage));
    }

    private static List<Row> starRows(Subject subject, boolean detailed) {
        Payloads.StarInfo star = ClientSkillState.worldRules().star();
        List<SkillTexts.EffectLine> lines = StarOfWorld.effects(subject.graph(), subject.state(), new StarDraw(star.bonuses()), star.sectorShare())
                .stream().map(SkillTexts::effectLine).toList();
        int initial = Math.min(star.bonuses().size(), lines.size());
        List<Row> rows = new ArrayList<>(lines.subList(0, initial).stream().map(SkillTooltips::effectRow).toList());
        List<SkillTexts.EffectLine> copied = lines.subList(initial, lines.size()).stream().filter(line -> !showsZero(line)).toList();
        if (copied.isEmpty()) {
            return rows;
        }
        if (detailed) {
            copied.forEach(line -> rows.add(effectRow(line)));
        } else {
            rows.add(Row.plain(GuiText.of("star_copied", copied.size()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
        }
        return rows;
    }

    private static boolean showsZero(SkillTexts.EffectLine line) {
        return ZERO_AMOUNT.matcher(line.text().getString()).lookingAt();
    }

    private static Row effectRow(SkillTexts.EffectLine line) {
        return switch (line.tone()) {
            case GAIN -> Row.of(Marker.GAIN, line.text().withStyle(ChatFormatting.GREEN));
            case COST -> Row.of(Marker.COST, line.text().withStyle(ChatFormatting.RED));
            case NEUTRAL -> Row.of(Marker.EFFECT, line.text().withStyle(ChatFormatting.GOLD));
        };
    }

    private static MutableComponent rankLine(Subject subject) {
        SkillNodeDefinition node = subject.node();
        int rank = subject.state().rank(node.id()) + lentRanks(node);
        int marked = Collections.frequency(subject.pending(), node.id());
        return marked > 0 ? GuiText.of("rank_pending", rank, node.maxRank(), marked) : GuiText.of("rank", rank, node.maxRank());
    }

    private static int lentRanks(SkillNodeDefinition node) {
        Player player = Minecraft.getInstance().player;
        return player != null && BorrowedNodes.lentTo(player).contains(node.id()) ? 1 : 0;
    }

    private static List<Row> specialRules(Subject subject) {
        SkillNodeDefinition node = subject.node();
        List<Row> rows = new ArrayList<>();
        subject.graph().portalDestination(node.id()).flatMap(subject.graph()::node).ifPresent(destination -> rows.add(
                Row.of(Marker.PORTAL, GuiText.of("portal_destination", SkillTexts.name(destination)).withStyle(ChatFormatting.AQUA))));
        if (node.traits().amplifiesNeighbours()) {
            addBlackHole(rows, subject);
        } else if (subject.state().isAllocated(node.id())) {
            subject.blackHoleNextTo().ifPresent(blackHole -> rows.add(Row.of(Marker.BLACK_HOLE, GuiText.of("black_hole.boosted_by",
                    multiplier(blackHole), SkillTexts.name(blackHole)).withStyle(ChatFormatting.LIGHT_PURPLE))));
        }
        subject.graph().groupOf(node.id()).ifPresent(group -> rows.add(Row.of(Marker.PAIR, exclusiveChoice(subject, group))));
        addRequirements(rows, subject);
        return rows;
    }

    private static void addBlackHole(List<Row> rows, Subject subject) {
        rows.add(Row.of(Marker.BLACK_HOLE, GuiText.of("amplifier", multiplier(subject.node())).withStyle(ChatFormatting.LIGHT_PURPLE)));
        if (!subject.holds(subject.node().id())) {
            return;
        }
        List<SkillNodeDefinition> boosted = subject.amplifiedNeighbours().stream().filter(neighbour -> subject.holds(neighbour.id())).toList();
        List<SkillNodeDefinition> sealed = subject.amplifiedNeighbours().stream().filter(neighbour -> !subject.holds(neighbour.id())).toList();
        if (!boosted.isEmpty()) {
            rows.add(Row.of(Marker.GAIN, GuiText.of("black_hole.boosts", names(boosted)).withStyle(ChatFormatting.LIGHT_PURPLE)));
        }
        if (!sealed.isEmpty()) {
            rows.add(Row.of(Marker.SEALED, GuiText.of("black_hole.seals", names(sealed)).withStyle(ChatFormatting.DARK_PURPLE)));
        }
    }

    private static String multiplier(SkillNodeDefinition blackHole) {
        return BigDecimal.valueOf(blackHole.traits().neighbourMultiplier()).stripTrailingZeros().toPlainString();
    }

    private static Component names(List<SkillNodeDefinition> nodes) {
        MutableComponent joined = Component.empty();
        nodes.stream().limit(NAMES_SHOWN).forEach(node -> joined.append(joined.getSiblings().isEmpty() ? Component.empty()
                : Component.literal(", ")).append(SkillTexts.name(node)));
        if (nodes.size() > NAMES_SHOWN) {
            joined.append(GuiText.of("and_more", nodes.size() - NAMES_SHOWN));
        }
        return joined;
    }

    private static Component exclusiveChoice(Subject subject, ExclusiveGroup group) {
        MutableComponent others = Component.empty();
        group.members().stream().filter(member -> !member.equals(subject.node().id())).forEach(member -> {
            boolean taken = subject.holds(member);
            others.append(others.getSiblings().isEmpty() ? Component.empty() : Component.literal(" / "))
                    .append(SkillTexts.name(subject.graph().nodes().get(member)).withStyle(taken ? ChatFormatting.RED : ChatFormatting.WHITE));
        });
        return GuiText.of("exclusive", others).withStyle(ChatFormatting.GOLD);
    }

    private static void addRequirements(List<Row> rows, Subject subject) {
        SkillNodeDefinition node = subject.node();
        for (String term : node.requirements().allOf()) {
            rows.add(Row.of(Marker.REQUIREMENT, GuiText.of("requires_all", subject.termLabel(term)).withStyle(metColor(subject.holds(term)))));
        }
        List<String> anyOf = node.requirements().anyOf();
        if (!anyOf.isEmpty()) {
            MutableComponent line = GuiText.of("requires_any");
            for (int i = 0; i < anyOf.size(); i++) {
                line.append(i == 0 ? " " : " / ").append(subject.termLabel(anyOf.get(i)));
            }
            rows.add(Row.of(Marker.REQUIREMENT, line.withStyle(metColor(anyOf.stream().anyMatch(subject::holds)))));
        }
        int minimumSectorPoints = node.requirements().minimumSectorPoints();
        if (minimumSectorPoints > 0) {
            int spent = subject.sectorPoints();
            rows.add(Row.of(Marker.REQUIREMENT, GuiText.of("requires_sector_points", minimumSectorPoints,
                    Component.translatable(subject.sectorKey()), spent).withStyle(metColor(spent >= minimumSectorPoints))));
        }
    }

    private static ChatFormatting metColor(boolean met) {
        return met ? ChatFormatting.DARK_GREEN : ChatFormatting.RED;
    }

    private static List<Row> status(Subject subject, NodeState nodeState, int pendingCost, Optional<PathFinder.Route> route) {
        List<Row> rows = new ArrayList<>();
        switch (nodeState) {
            case ALLOCATED -> addAllocatedStatus(rows, subject);
            case PENDING -> rows.add(Row.of(Marker.CHECK, GuiText.of("status.pending").withStyle(ChatFormatting.AQUA)));
            case AVAILABLE -> rows.add(availableStatus(subject, pendingCost));
            case CONFLICTING -> rows.add(Row.of(Marker.PAIR, GuiText.of("status.conflict").withStyle(ChatFormatting.RED)));
            case SEALED -> rows.add(Row.of(Marker.SEALED, sealedStatus(subject)));
            case HIDDEN -> {
            }
            case LOCKED -> addLockedStatus(rows, subject, route);
        }
        return rows;
    }

    private static Component sealedStatus(Subject subject) {
        return subject.blackHoleNextTo()
                .<Component>map(blackHole -> GuiText.of("status.sealed_by", SkillTexts.name(blackHole)))
                .orElse(GuiText.of("status.consumed")).copy().withStyle(ChatFormatting.DARK_PURPLE);
    }

    private static void addAllocatedStatus(List<Row> rows, Subject subject) {
        boolean disabled = subject.state().isDisabled(subject.node().id());
        rows.add(disabled ? Row.of(Marker.LOCK, GuiText.of("status.disabled").withStyle(ChatFormatting.RED))
                : Row.of(Marker.CHECK, GuiText.of("status.allocated").withStyle(ChatFormatting.GREEN)));
        if (subject.node().traits().toggleable()) {
            rows.add(Row.of(Marker.CLICK, GuiText.of(disabled ? "status.toggle_on" : "status.toggle_off").withStyle(ChatFormatting.YELLOW)));
        }
        boolean canRankUp = AllocationService.canRankUp(subject.graph(), subject.state(), subject.node().id());
        if (subject.node().ranked()) {
            rows.add(rankStatus(subject, canRankUp));
        }
        if (ClientSkillState.economy().nodeRefundsEnabled()) {
            boolean startingRoot = subject.state().startingRoot().filter(subject.node().id()::equals).isPresent();
            String refund = startingRoot ? "status.root_reset_only" : canRankUp ? "status.refundable_shift" : "status.refundable";
            rows.add(Row.of(Marker.CLICK, GuiText.of(refund).withStyle(ChatFormatting.GRAY)));
        }
    }

    private static Row rankStatus(Subject subject, boolean canRankUp) {
        String id = subject.node().id();
        int marked = Collections.frequency(subject.pending(), id);
        if (!canRankUp) {
            return Row.of(Marker.RANK, GuiText.of("status.max_rank").withStyle(ChatFormatting.GOLD));
        }
        if (marked >= AllocationService.rankRoom(subject.graph(), subject.state(), id)) {
            return Row.of(Marker.CLICK, GuiText.of("status.rank_pending_full").withStyle(ChatFormatting.AQUA));
        }
        if (marked > 0) {
            return Row.of(Marker.CLICK, GuiText.of("status.rank_pending", marked).withStyle(ChatFormatting.AQUA));
        }
        return Row.of(Marker.CLICK, GuiText.of("status.rank_up", subject.state().rank(id) + 1, subject.node().cost())
                .withStyle(ChatFormatting.YELLOW));
    }

    private static Row availableStatus(Subject subject, int pendingCost) {
        int pointsLeft = subject.state().availablePoints() - pendingCost;
        int cost = subject.cost();
        return pointsLeft < cost
                ? Row.of(Marker.LOCK, GuiText.of("status.unaffordable", cost, Math.max(0, pointsLeft)).withStyle(ChatFormatting.RED))
                : Row.of(Marker.CLICK, GuiText.of("status.available").withStyle(ChatFormatting.YELLOW));
    }

    private static void addLockedStatus(List<Row> rows, Subject subject, Optional<PathFinder.Route> route) {
        Component reason = AllocationService.eligibility(subject.graph(), subject.state(), subject.pending(), subject.node().id())
                .map(why -> lockReason(subject, why.reason()))
                .orElse(GuiText.of("status.locked"));
        rows.add(Row.of(Marker.LOCK, reason.copy().withStyle(ChatFormatting.RED)));
        route.ifPresent(found -> rows.add(routeHint(found)));
    }

    private static Component lockReason(Subject subject, RejectReason reason) {
        if (reason == RejectReason.STAR_LOCKED && subject.node().type() == NodeType.STAR) {
            List<String> held = Stream.concat(subject.state().allocations().keySet().stream(), subject.pending().stream()).toList();
            return GuiText.of("star_requires_sectors",
                    StarOfWorld.ownedLegendarySectors(subject.graph(), held),
                    StarOfWorld.requiredSectors(subject.graph()));
        }
        if (reason != RejectReason.REQUIREMENT_UNMET) {
            return Component.translatable(reason.translationKey());
        }
        SkillNodeDefinition node = subject.node();
        Optional<String> missing = node.requirements().allOf().stream().filter(term -> !subject.holds(term)).findFirst();
        if (missing.isPresent()) {
            return GuiText.of("missing_skill", subject.termLabel(missing.get()));
        }
        List<String> anyOf = node.requirements().anyOf();
        if (!anyOf.isEmpty() && anyOf.stream().noneMatch(subject::holds)) {
            return GuiText.of("missing_any");
        }
        int minimumSectorPoints = node.requirements().minimumSectorPoints();
        if (minimumSectorPoints > 0) {
            return GuiText.of("missing_sector_points", minimumSectorPoints, Component.translatable(subject.sectorKey()),
                    subject.sectorPoints());
        }
        return Component.translatable(reason.translationKey());
    }

    private static Row routeHint(PathFinder.Route route) {
        if (route.valid()) {
            return Row.of(Marker.CLICK, GuiText.of("route.hint", route.cost(), route.newNodes().size()).withStyle(ChatFormatting.YELLOW));
        }
        Component problem = Component.translatable(route.unresolved().orElseThrow().reason().translationKey());
        return Row.of(Marker.LOCK, GuiText.of("route.unresolved", problem).withStyle(ChatFormatting.DARK_RED));
    }

    private static String readable(String nodeId) {
        return nodeId.substring(nodeId.indexOf(':') + 1).replace('_', ' ');
    }

    static String format(double value, boolean percent) {
        if (percent) {
            return String.format(GuiText.locale(), "%.1f%%", value * 100);
        }
        boolean whole = Math.abs(value - Math.rint(value)) < WHOLE_NUMBER_TOLERANCE;
        return String.format(GuiText.locale(), whole ? "%.0f" : "%.2f", value);
    }
}
