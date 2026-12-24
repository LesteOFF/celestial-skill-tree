package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class LegendaryHud {
    private static final int LEFT_OF_HOTBAR = 91;
    private static final int ROW_HEIGHT = 11;
    private static final int ICON = 10;
    private static final int ICON_GAP = 2;
    private static final int COUNTER_GAP = 6;
    private static final int TEXT_COLOR = 0xFFF3D15C;
    private static final Map<String, Optional<String>> ICONS = new HashMap<>();
    private static Map<String, String> counters = Map.of();
    private static SkillGraphSnapshot iconsOf;

    private LegendaryHud() {
    }

    public static void show(Map<String, String> textBySpecial) {
        counters = textBySpecial;
    }

    public static void clear() {
        counters = Map.of();
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (counters.isEmpty() || minecraft.options.hideGui || !ClientConfig.LEGENDARY_COUNTERS.get()
                || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()) {
            return;
        }
        int x = graphics.guiWidth() / 2 - LEFT_OF_HOTBAR;
        int y = graphics.guiHeight() - minecraft.gui.leftHeight - 1;
        for (Map.Entry<String, String> counter : counters.entrySet()) {
            x = draw(graphics, minecraft, counter.getKey(), counter.getValue(), x, y) + COUNTER_GAP;
        }
        minecraft.gui.leftHeight += ROW_HEIGHT;
    }

    private static int draw(GuiGraphics graphics, Minecraft minecraft, String special, String text, int x, int y) {
        icon(special).ifPresent(icon -> GraphRenderer.drawIcon(graphics, icon, x + ICON / 2.0, y + ICON / 2.0, ICON / 2.0));
        return graphics.drawString(minecraft.font, text, x + ICON + ICON_GAP, y + 1, TEXT_COLOR, true);
    }

    private static Optional<String> icon(String special) {
        SkillGraphSnapshot graph = ClientSkillState.graph().orElse(null);
        if (graph != iconsOf) {
            iconsOf = graph;
            ICONS.clear();
        }
        return graph == null ? Optional.empty() : ICONS.computeIfAbsent(special, kind -> graph.nodes().values().stream()
                .filter(node -> grants(node, kind)).map(SkillNodeDefinition::icon).findFirst());
    }

    private static boolean grants(SkillNodeDefinition node, String special) {
        return node.effects().stream().anyMatch(effect -> effect instanceof SkillEffect.Special(String kind, double amount, double cap, int ticks)
                && kind.equals(special));
    }
}
