package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

final class ClassList {
    static final int WIDTH = 160;
    private static final int LEFT = TreeHud.EDGE + TreeHud.TOP_HEIGHT + TreeHud.ISLAND_GAP;
    private static final int TOP = TreeHud.DOCK_TOP;
    private static final int ROW_HEIGHT = 24;
    private static final int PAD = 4;
    private static final int ROW_INSET = 2;
    private static final int ICON_RADIUS = 8;
    private static final int ICON_GAP = 5;
    private static final int NAME_TOP = 4;
    private static final int BAR_TOP = 15;
    private static final int COUNT_TOP = 13;
    private static final int COUNT_GAP = 4;
    private static final int HOVER_FILL = 0x1FFFFFFF;
    private static final int TOOLTIP_WIDTH = 200;

    record Row(String rootId, Vec2 position, String icon, Component name, int learned, int total) {
        double fraction() {
            return total == 0 ? 0 : learned / (double) total;
        }

        boolean complete() {
            return total > 0 && learned == total;
        }
    }

    private boolean open;
    private List<Row> rows = List.of();
    private SkillGraphSnapshot rowsGraph;
    private long rowsRevision = -1;
    private int bottom = TOP;
    private int firstRow;
    private int visibleRows;

    void toggle() {
        open = !open;
        firstRow = 0;
    }

    boolean isOpen() {
        return open;
    }

    int rowCenterY(int index) {
        return TOP + PAD + index * ROW_HEIGHT + ROW_HEIGHT / 2;
    }

    int centerX() {
        return LEFT + WIDTH / 2;
    }

    boolean contains(double mouseX, double mouseY) {
        return open && mouseX >= LEFT && mouseX < LEFT + WIDTH && mouseY >= TOP && mouseY < bottom;
    }

    Optional<Row> rowAt(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) {
            return Optional.empty();
        }
        int index = firstRow + (int) Math.floor((mouseY - TOP - PAD) / ROW_HEIGHT);
        boolean shown = mouseY >= TOP + PAD && index >= firstRow && index < Math.min(rows.size(), firstRow + visibleRows);
        return shown ? Optional.of(rows.get(index)) : Optional.empty();
    }

    void scroll(double amount) {
        firstRow = Mth.clamp(firstRow - (int) Math.signum(amount), 0, Math.max(0, rows.size() - visibleRows));
    }

    void render(GuiGraphics graphics, Font font, SkillGraphSnapshot graph, PlayerSkillState state, int maxBottom, int mouseX, int mouseY) {
        if (!open) {
            bottom = TOP;
            return;
        }
        refresh(graph, state);
        visibleRows = Math.max(1, Math.min(rows.size(), (maxBottom - TOP - 2 * PAD) / ROW_HEIGHT));
        firstRow = Mth.clamp(firstRow, 0, Math.max(0, rows.size() - visibleRows));
        bottom = TOP + 2 * PAD + visibleRows * ROW_HEIGHT;
        HudSprites.fillPanelBackdrop(graphics, LEFT, TOP, WIDTH, bottom - TOP);
        RenderSystem.enableBlend();
        GuiSprites.blit(graphics, HudSprites.PANEL, LEFT, TOP, WIDTH, bottom - TOP);
        RenderSystem.disableBlend();
        Optional<Row> hovered = rowAt(mouseX, mouseY);
        for (int i = 0; i < visibleRows && firstRow + i < rows.size(); i++) {
            Row row = rows.get(firstRow + i);
            drawRow(graphics, font, row, TOP + PAD + i * ROW_HEIGHT, hovered.filter(row::equals).isPresent());
        }
        hovered.ifPresent(row -> TooltipPanel.render(graphics, font, tooltip(font, row), LEFT + WIDTH, mouseY));
    }

    private void drawRow(GuiGraphics graphics, Font font, Row row, int y, boolean hovered) {
        if (hovered) {
            graphics.fill(LEFT + ROW_INSET, y, LEFT + WIDTH - ROW_INSET, y + ROW_HEIGHT, HOVER_FILL);
        }
        GraphRenderer.drawIcon(graphics, row.icon(), LEFT + PAD + ICON_RADIUS, y + ROW_HEIGHT / 2.0, ICON_RADIUS);
        int textX = LEFT + PAD + 2 * ICON_RADIUS + ICON_GAP;
        int right = LEFT + WIDTH - PAD - ROW_INSET;
        String count = row.learned() + "/" + row.total();
        int countX = right - font.width(count);
        graphics.drawString(font, GuiText.fitted(font, row.name().getString(), right - textX), textX, y + NAME_TOP, Palette.TEXT, true);
        graphics.drawString(font, count, countX, y + COUNT_TOP, row.complete() ? Palette.ALLOCATED : Palette.textDim(), true);
        ProgressBar.drawTrack(graphics, textX, countX - COUNT_GAP, y + BAR_TOP, row.fraction());
    }

    private static List<FormattedCharSequence> tooltip(Font font, Row row) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(row.name().copy().withStyle(ChatFormatting.BOLD).getVisualOrderText());
        lines.addAll(font.split(GuiText.of("classes.learned", row.learned(), row.total()).withStyle(ChatFormatting.GRAY), TOOLTIP_WIDTH));
        lines.addAll(font.split(GuiText.of("classes.go").withStyle(ChatFormatting.YELLOW), TOOLTIP_WIDTH));
        return lines;
    }

    private void refresh(SkillGraphSnapshot graph, PlayerSkillState state) {
        if (graph == rowsGraph && state.stateRevision() == rowsRevision) {
            return;
        }
        rowsGraph = graph;
        rowsRevision = state.stateRevision();
        String ownRoot = state.startingRoot().orElse("");
        rows = graph.sectors().stream()
                .flatMap(sector -> rowOf(graph, state, sector).stream())
                .sorted(Comparator.comparing(row -> !row.rootId().equals(ownRoot)))
                .toList();
    }

    private static Optional<Row> rowOf(SkillGraphSnapshot graph, PlayerSkillState state, Sector sector) {
        return graph.node(sector.root()).filter(root -> !TreeRegion.isHidden(root)).map(root -> {
            List<SkillNodeDefinition> skills = graph.nodes().values().stream()
                    .filter(node -> node.sector().equals(sector.id()) && counts(node)).toList();
            int learned = (int) skills.stream().filter(node -> state.isAllocated(node.id())).count();
            return new Row(root.id(), root.position(), root.icon(), Component.translatable(sector.nameKey()), learned, skills.size());
        });
    }

    private static boolean counts(SkillNodeDefinition node) {
        return node.type() != NodeType.PORTAL && node.mirrorOf().isEmpty() && !TreeRegion.isHidden(node);
    }
}
