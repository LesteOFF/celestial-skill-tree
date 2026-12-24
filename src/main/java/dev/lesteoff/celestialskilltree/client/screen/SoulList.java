package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class SoulList {
    static final int ROW_HEIGHT = 32;
    private static final int PAD = 5;
    private static final int TEXT_GAP = 6;
    private static final int LINE_GAP = 11;
    private static final int ACTIVE_MARK = 7;
    private static final int HOVER = 0x18FFFFFF;
    private static final int FOCUSED = 0x38BE96FF;
    private static final int FOCUS_EDGE = 0x90BE96FF;

    private int left;
    private int top;
    private int width;
    private int rows;
    private int scroll;
    private List<String> shown = List.of();

    void place(int left, int top, int width, int height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.rows = Math.max(1, height / ROW_HEIGHT);
    }

    void filter(SoulBook book, String query) {
        String needle = query.toLowerCase(Locale.ROOT).trim();
        shown = book.souls().entrySet().stream()
                .filter(entry -> needle.isEmpty() || SoulLook.name(entry.getKey(), entry.getValue()).getString().toLowerCase(Locale.ROOT).contains(needle))
                .map(Map.Entry::getKey).toList();
        scroll = Math.clamp(scroll, 0, Math.max(0, shown.size() - rows));
    }

    void scroll(double amount) {
        scroll = Math.clamp(scroll - (int) Math.signum(amount), 0, Math.max(0, shown.size() - rows));
    }

    Optional<String> at(double mouseX, double mouseY) {
        if (mouseX < left || mouseX >= left + width || mouseY < top) {
            return Optional.empty();
        }
        int index = scroll + (int) ((mouseY - top) / ROW_HEIGHT);
        return (int) ((mouseY - top) / ROW_HEIGHT) < rows && index < shown.size() ? Optional.of(shown.get(index)) : Optional.empty();
    }

    void render(GuiGraphics graphics, Minecraft minecraft, SoulBook book, SoulRules rules, String focused, int mouseX, int mouseY) {
        Optional<String> hovered = at(mouseX, mouseY);
        for (int row = 0; row < rows && scroll + row < shown.size(); row++) {
            String species = shown.get(scroll + row);
            int y = top + row * ROW_HEIGHT;
            if (species.equals(focused)) {
                graphics.fill(left, y, left + width, y + ROW_HEIGHT - 1, FOCUSED);
                graphics.renderOutline(left, y, width, ROW_HEIGHT - 1, FOCUS_EDGE);
            } else if (hovered.filter(species::equals).isPresent()) {
                graphics.fill(left, y, left + width, y + ROW_HEIGHT - 1, HOVER);
            }
            row(graphics, minecraft, species, book.soul(species).orElseThrow(), rules, book.selected().filter(species::equals).isPresent(), y);
        }
    }

    private void row(GuiGraphics graphics, Minecraft minecraft, String species, Soul soul, SoulRules rules, boolean active, int y) {
        Font font = minecraft.font;
        boolean valid = SoulLook.valid(species);
        int sealTop = y + (ROW_HEIGHT - 1 - SoulLook.SEAL) / 2;
        SoulLook.seal(graphics, minecraft, Optional.of(species), ClientSouls.cooldownLeft(species), left + PAD, sealTop);
        int textLeft = left + PAD + SoulLook.SEAL + TEXT_GAP;
        int right = left + width - PAD;
        int nameRight = active ? right - ACTIVE_MARK - PAD : right;
        int nameTop = y + (ROW_HEIGHT - 1 - LINE_GAP - font.lineHeight) / 2 + 1;
        String name = font.plainSubstrByWidth(SoulLook.name(species, soul).getString(), nameRight - textLeft);
        graphics.drawString(font, name, textLeft, nameTop, valid ? Palette.TEXT : Palette.faint(), true);
        graphics.drawString(font, status(species, soul, rules, valid), textLeft, nameTop + LINE_GAP, statusColor(species, soul, valid), true);
        if (active) {
            SummonHud.sprite(graphics, HudSprites.ATTEMPT_FULL, right - ACTIVE_MARK, y + (ROW_HEIGHT - 1 - ACTIVE_MARK) / 2, ACTIVE_MARK,
                    ACTIVE_MARK);
        }
    }

    private static Component status(String species, Soul soul, SoulRules rules, boolean valid) {
        long cooldown = ClientSouls.cooldownSeconds(species);
        if (!valid) {
            return GuiText.of("souls.gone_short");
        }
        if (cooldown > 0) {
            return Component.literal(cooldown + "s");
        }
        return SoulLook.grade(rules, soul);
    }

    private static int statusColor(String species, Soul soul, boolean valid) {
        if (!valid) {
            return Palette.faint();
        }
        if (ClientSouls.cooldownSeconds(species) > 0) {
            return Palette.textDim();
        }
        return soul.awaitingApproval() ? Palette.VIOLET : Palette.GOLD;
    }
}
