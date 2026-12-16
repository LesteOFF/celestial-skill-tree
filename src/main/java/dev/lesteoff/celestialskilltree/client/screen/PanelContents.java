package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.TreeKeys;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.RefundService;
import dev.lesteoff.celestialskilltree.progression.RespecService;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

final class PanelContents {
    private static final int MAX_LISTED_NODES = 10;
    private static final List<String> MOUSE_CONTROLS = List.of("click", "shift_click", "right_click", "drag", "scroll");
    private static final List<String> COMMUNITY_HELP = List.of("donate", "branches", "rivals", "basins", "patrons");
    private static final String NODE_SWATCH = "■";
    private static final String EDGE_SWATCH = "▬";
    private static final Component BLANK_LINE = Component.literal(" ");
    private static final List<Legend> LEGEND = List.of(
            new Legend(NODE_SWATCH, Palette.ALLOCATED, "allocated"),
            new Legend(NODE_SWATCH, Palette.PENDING, "pending"),
            new Legend(NODE_SWATCH, Palette.GOLD, "available"),
            new Legend(NODE_SWATCH, Palette.TEXT_DIM, "locked"),
            new Legend(NODE_SWATCH, Palette.FAINT, "conflicting"),
            new Legend(NODE_SWATCH, Palette.FAINT, "sealed"),
            new Legend(EDGE_SWATCH, Palette.ALLOCATED, "edge_owned"),
            new Legend(EDGE_SWATCH, Palette.BRONZE, "edge_open"),
            new Legend(EDGE_SWATCH, Palette.GOLD, "edge_route"),
            new Legend(EDGE_SWATCH, Palette.TEXT, "edge_unlocks"));

    private record Legend(String swatch, int color, String key) {
        Component line() {
            return Component.literal(swatch).withStyle(style -> style.withColor(color & 0xFFFFFF))
                    .append(Component.literal(" ").append(GuiText.of("legend." + key)).withStyle(ChatFormatting.WHITE));
        }
    }

    private PanelContents() {
    }

    static List<Component> help() {
        List<Component> lines = new ArrayList<>();
        lines.add(GuiText.of("help.title").withStyle(ChatFormatting.BOLD));
        MOUSE_CONTROLS.forEach(control -> lines.add(GuiText.of("help." + control)));
        lines.add(BLANK_LINE);
        lines.add(GuiText.of("legend.title").withStyle(ChatFormatting.BOLD));
        LEGEND.forEach(entry -> lines.add(entry.line()));
        lines.add(GuiText.of("legend.frames").withStyle(ChatFormatting.GRAY));
        lines.add(BLANK_LINE);
        lines.add(GuiText.of("help.keys").withStyle(ChatFormatting.BOLD));
        TreeKeys.ALL.forEach(mapping -> lines.add(keyLine(mapping)));
        lines.add(keyLine(ClientSetup.OPEN_KEY).append(GuiText.of("help.closes").withStyle(ChatFormatting.GRAY)));
        return lines;
    }

    static List<Component> communityHelp() {
        List<Component> lines = new ArrayList<>();
        lines.add(GuiText.of("community.title").withStyle(ChatFormatting.BOLD));
        COMMUNITY_HELP.forEach(line -> lines.add(GuiText.of("community.help." + line)));
        return lines;
    }

    static List<Component> patrons(Payloads.Community community, String ownName) {
        List<Component> lines = new ArrayList<>();
        lines.add(GuiText.of("community.patrons_title", community.patronCount()).withStyle(ChatFormatting.BOLD));
        List<Payloads.Patron> ranking = community.ranking();
        if (ranking.isEmpty() && community.anonymousXp() == 0) {
            lines.add(GuiText.of("community.no_patrons").withStyle(ChatFormatting.GRAY));
        }
        for (int i = 0; i < ranking.size(); i++) {
            lines.add(patronLine(i, ranking.get(i), ownName));
        }
        if (community.patronCount() > ranking.size()) {
            lines.add(GuiText.of("community.and_more", community.patronCount() - ranking.size()).withStyle(ChatFormatting.GRAY));
        }
        if (community.anonymousXp() > 0) {
            lines.add(GuiText.of("community.patron_line", GuiText.of("community.anonymous"), GuiText.number(community.anonymousXp()))
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static Component patronLine(int index, Payloads.Patron patron, String ownName) {
        String key = index == 0 ? "community.top_patron_line" : "community.patron_rank_line";
        ChatFormatting style = patron.name().equals(ownName) ? ChatFormatting.GREEN : index == 0 ? ChatFormatting.GOLD : ChatFormatting.WHITE;
        return GuiText.of(key, index + 1, patron.name(), GuiText.number(patron.xp())).withStyle(style);
    }

    private static MutableComponent keyLine(KeyMapping mapping) {
        return Component.empty().append(mapping.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.YELLOW))
                .append("  ").append(Component.translatable(mapping.getName()));
    }

    static List<Component> reset(SkillGraphSnapshot graph, PlayerSkillState state, Payloads.Economy economy) {
        RespecService.Preview preview = RespecService.preview(state);
        List<Component> lines = new ArrayList<>();
        lines.add(GuiText.of("reset.title").withStyle(ChatFormatting.BOLD));
        lines.add(GuiText.of("reset.refund", preview.refund(), preview.removed().size()));
        lines.add(GuiText.of("reset.keeps").withStyle(ChatFormatting.GRAY));
        listNodes(lines, preview.removed(), id -> nodeName(graph, id));
        if (economy.orbRequired()) {
            lines.add(GuiText.of("reset.orb").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        addEclipseNote(lines);
        return lines;
    }

    static List<Component> refund(SkillGraphSnapshot graph, PlayerSkillState state, RefundService.Plan plan,
                                  Payloads.Economy economy) {
        List<Component> lines = new ArrayList<>();
        lines.add(GuiText.of("refund.title", nodeName(graph, plan.target())).withStyle(ChatFormatting.BOLD));
        lines.add(GuiText.of("refund.body", plan.refund(), plan.removed().size()));
        if (plan.chained()) {
            lines.add(GuiText.of("refund.chain").withStyle(ChatFormatting.RED));
        }
        listNodes(lines, plan.removed(), id -> nodeName(graph, id).append(" (" + paidCost(state, id) + ")"));
        lines.add(GuiText.of("refund.keeps").withStyle(ChatFormatting.GRAY));
        if (economy.orbRequiredForNodeRefund()) {
            lines.add(GuiText.of("refund.orb").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        addEclipseNote(lines);
        return lines;
    }

    static List<Component> discard(int pendingCount, int pendingCost) {
        return List.of(GuiText.of("discard.title").withStyle(ChatFormatting.BOLD),
                GuiText.of("discard.body", pendingCount, pendingCost));
    }

    static List<Component> dependents(SkillGraphSnapshot graph, String removedId, Collection<String> dependents) {
        List<Component> lines = new ArrayList<>();
        lines.add(GuiText.of("dependents.title", nodeName(graph, removedId)).withStyle(ChatFormatting.BOLD));
        dependents.stream().limit(MAX_LISTED_NODES).forEach(id -> lines.add(listed(nodeName(graph, id))));
        int released = dependents.stream().mapToInt(id -> graph.nodes().get(id).cost()).sum() + graph.nodes().get(removedId).cost();
        lines.add(GuiText.of("dependents.cost", dependents.size() + 1, released));
        return lines;
    }

    private static void addEclipseNote(List<Component> lines) {
        if (ClientSkillState.worldRules().skyEvent() == SkyEvent.ECLIPSE) {
            lines.add(GuiText.of("eclipse.no_orb").withStyle(ChatFormatting.DARK_PURPLE));
        }
    }

    private static void listNodes(List<Component> lines, List<String> ids, Function<String, MutableComponent> label) {
        ids.stream().limit(MAX_LISTED_NODES).forEach(id -> lines.add(listed(label.apply(id))));
        if (ids.size() > MAX_LISTED_NODES) {
            lines.add(GuiText.of("reset.more", ids.size() - MAX_LISTED_NODES).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component listed(MutableComponent label) {
        return Component.literal(" - ").append(label).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent nodeName(SkillGraphSnapshot graph, String id) {
        return Component.translatable(graph.node(id).map(SkillNodeDefinition::nameKey).orElse(id));
    }

    private static int paidCost(PlayerSkillState state, String id) {
        return Optional.ofNullable(state.allocations().get(id)).map(Allocation::paidCost).orElse(0);
    }
}
