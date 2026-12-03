package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.classes.Milestones;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

final class AscensionPanel {
    static final int WIDTH = 196;
    private static final int HEADING_HEIGHT = 21;
    private static final int ROW_HEIGHT = 22;
    private static final int BAR_OFFSET = 11;
    private static final int BAR_HEIGHT = 5;
    private static final int TOOLTIP_WIDTH = 200;

    record Standing(int spent, int allocated, int totalNodes) {
        double fractionOf(Milestones.Milestone milestone) {
            double points = milestone.points() == 0 ? 1 : Math.min(1, spent / (double) milestone.points());
            double tree = milestone.fraction() == 0 ? 1 : Math.min(1, completion() / milestone.fraction());
            return Math.min(points, tree);
        }

        double completion() {
            return totalNodes == 0 ? 0 : allocated / (double) totalNodes;
        }
    }

    private int left;
    private int essenceTop;
    private int milestonesTop;

    void layout(int panelLeft, int panelTop) {
        left = panelLeft;
        essenceTop = panelTop;
        milestonesTop = panelTop + TreeHud.ISLAND_HEIGHT + TreeHud.ISLAND_GAP;
    }

    int right() {
        return left + WIDTH;
    }

    void render(GuiGraphics graphics, Font font, ClassProgress progress, List<Milestones.Milestone> milestones, Standing standing,
                int mouseX, int mouseY) {
        renderEssence(graphics, font, progress.essence());
        if (milestones.isEmpty()) {
            return;
        }
        int height = HEADING_HEIGHT + (milestones.size() - 1) * ROW_HEIGHT + BAR_OFFSET + BAR_HEIGHT + TreeHud.CONTENT_LEFT;
        HudSprites.glass(graphics, left, milestonesTop, WIDTH, height);
        long reached = milestones.stream().filter(milestone -> milestone.awardedIn(progress)).count();
        int textTop = milestonesTop + TreeHud.TEXT_TOP;
        graphics.drawString(font, GuiText.of("ascension.milestones"), left + TreeHud.CONTENT_LEFT, textTop, Palette.HEADING, true);
        Component counter = GuiText.of("ascension.milestone_count", reached, milestones.size());
        graphics.drawString(font, counter, right() - TreeHud.CONTENT_LEFT - font.width(counter), textTop, Palette.TEXT_DIM, true);
        Optional<Milestones.Milestone> next = Milestones.next(milestones, progress);
        for (int index = 0; index < milestones.size(); index++) {
            renderRow(graphics, font, milestones.get(index), progress, standing, next, rowTop(index));
        }
        hoveredRow(milestones.size(), mouseX, mouseY).ifPresent(index ->
                TooltipPanel.render(graphics, font, font.split(tooltip(milestones.get(index), standing), TOOLTIP_WIDTH), mouseX, mouseY));
    }

    private void renderEssence(GuiGraphics graphics, Font font, int essence) {
        HudSprites.glass(graphics, left, essenceTop, WIDTH, TreeHud.ISLAND_HEIGHT);
        RenderSystem.enableBlend();
        graphics.blitSprite(HudSprites.POINT, left + TreeHud.CONTENT_LEFT, essenceTop + TreeHud.ICON_TOP, HudSprites.ICON_SIZE,
                HudSprites.ICON_SIZE);
        RenderSystem.disableBlend();
        int textTop = essenceTop + TreeHud.TEXT_TOP;
        graphics.drawString(font, GuiText.of("ascension.essence_label"), left + TreeHud.CONTENT_LEFT + HudSprites.ICON_SIZE + 5,
                textTop, Palette.TEXT, true);
        String value = String.valueOf(essence);
        graphics.drawString(font, value, right() - TreeHud.CONTENT_LEFT - font.width(value), textTop, Palette.GOLD, true);
    }

    private void renderRow(GuiGraphics graphics, Font font, Milestones.Milestone milestone, ClassProgress progress, Standing standing,
                           Optional<Milestones.Milestone> next, int top) {
        boolean done = milestone.awardedIn(progress);
        boolean upcoming = next.filter(milestone::equals).isPresent();
        int textColor = done ? Palette.GAIN : upcoming ? Palette.TEXT : Palette.TEXT_DIM;
        int contentLeft = left + TreeHud.CONTENT_LEFT;
        int contentRight = right() - TreeHud.CONTENT_LEFT;
        graphics.drawString(font, GuiText.of("ascension.milestone_goal", milestone.points(), Math.round(milestone.fraction() * 100)),
                contentLeft, top, textColor, true);
        Component reward = GuiText.of("ascension.milestone_reward", milestone.essence());
        graphics.drawString(font, reward, contentRight - font.width(reward), top, done ? Palette.GAIN : Palette.GOLD, true);
        ProgressBar.drawTrack(graphics, contentLeft, contentRight, top + BAR_OFFSET, done ? 1 : standing.fractionOf(milestone));
    }

    private int rowTop(int index) {
        return milestonesTop + HEADING_HEIGHT + index * ROW_HEIGHT;
    }

    private Optional<Integer> hoveredRow(int rows, int mouseX, int mouseY) {
        if (mouseX < left || mouseX >= right()) {
            return Optional.empty();
        }
        for (int index = 0; index < rows; index++) {
            if (mouseY >= rowTop(index) - 2 && mouseY < rowTop(index) + ROW_HEIGHT - 2) {
                return Optional.of(index);
            }
        }
        return Optional.empty();
    }

    private static Component tooltip(Milestones.Milestone milestone, Standing standing) {
        return GuiText.of("ascension.milestone_tooltip", Math.min(standing.spent(), milestone.points()), milestone.points(),
                Math.round(Math.min(standing.completion(), milestone.fraction()) * 100), Math.round(milestone.fraction() * 100),
                milestone.essence());
    }
}
