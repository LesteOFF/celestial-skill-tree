package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class HudSprites {
    private static final int GLASS_BACKDROP = 0xF508131B;
    private static final int CARD_BACKDROP = 0xF50D1A1F;
    public static final int ICON_SIZE = 9;
    public static final int TOOL_ICON_SIZE = 16;
    public static final ResourceLocation PANEL = hud("glass_panel");
    public static final ResourceLocation PANEL_HIGHLIGHTED = hud("glass_panel_highlighted");
    public static final ResourceLocation BUTTON = hud("glass_button");
    public static final ResourceLocation BUTTON_HIGHLIGHTED = hud("glass_button_highlighted");
    public static final ResourceLocation BUTTON_DISABLED = hud("glass_button_disabled");
    public static final ResourceLocation BUTTON_PRIMARY = hud("glass_primary");
    public static final ResourceLocation BUTTON_PRIMARY_HIGHLIGHTED = hud("glass_primary_highlighted");
    public static final ResourceLocation BUTTON_BUY = hud("glass_buy");
    public static final ResourceLocation BUTTON_BUY_DISABLED = hud("glass_buy_disabled");
    public static final ResourceLocation BUTTON_BUY_HIGHLIGHTED = hud("glass_buy_highlighted");
    public static final ResourceLocation XP_TRACK = hud("xp_track");
    public static final ResourceLocation XP_FILL = hud("xp_fill");
    public static final ResourceLocation TAB_CHART = hud("glass_tab_chart");
    public static final ResourceLocation TAB_HIDDEN = hud("glass_tab_hidden");
    public static final ResourceLocation TAB_COMMUNITY = hud("glass_tab_community");
    public static final ResourceLocation HOME = icon("home");
    public static final ResourceLocation CLASSES = icon("classes");
    public static final ResourceLocation FIT = icon("fit");
    public static final ResourceLocation STATS = icon("stats");
    public static final ResourceLocation COMMUNITY = icon("community");
    public static final ResourceLocation SIGN = icon("sign");
    public static final ResourceLocation HIDDEN = icon("hidden");
    public static final ResourceLocation CHART = icon("chart");
    public static final ResourceLocation HELP = icon("help");
    public static final ResourceLocation SEARCH = icon("search");
    public static final ResourceLocation POINT = icon("point");
    public static final ResourceLocation TAB_LOCK = icon("tab_lock");
    public static final ResourceLocation RANKING = icon("ranking");
    public static final ResourceLocation EDITOR_MOVE = icon("editor_move");
    public static final ResourceLocation EDITOR_LINK = icon("editor_link");
    public static final ResourceLocation EDITOR_UNDO = icon("editor_undo");
    public static final ResourceLocation EDITOR_REDO = icon("editor_redo");
    public static final ResourceLocation EDITOR_APPLY = icon("editor_apply");
    public static final ResourceLocation EDITOR_DISCARD = icon("editor_discard");
    public static final ResourceLocation EDITOR_PIN = icon("editor_pin");
    public static final ResourceLocation EDITOR_CATALOG = icon("editor_catalog");
    public static final ResourceLocation EDITOR_REPORT = icon("editor_report");
    public static final ResourceLocation EDITOR_ADD = icon("editor_add");
    public static final ResourceLocation EDITOR_DELETE = icon("editor_delete");
    public static final ResourceLocation EDITOR_SEARCH = icon("editor_search");
    public static final ResourceLocation EDITOR_UP = icon("editor_up");
    public static final ResourceLocation EDITOR_DOWN = icon("editor_down");
    public static final ResourceLocation EDITOR_RELOAD = icon("editor_reload");

    private HudSprites() {
    }

    public static void fillPanelBackdrop(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 4 || height <= 4) {
            return;
        }
        graphics.fill(x + 2, y + 1, x + width - 2, y + 2, GLASS_BACKDROP);
        graphics.fill(x + 1, y + 2, x + width - 1, y + height - 2, GLASS_BACKDROP);
        graphics.fill(x + 2, y + height - 2, x + width - 2, y + height - 1, GLASS_BACKDROP);
        graphics.flush();
    }

    public static void fillCardBackdrop(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 4 || height <= 4) {
            return;
        }
        graphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, CARD_BACKDROP);
        graphics.flush();
    }

    static ResourceLocation icon(String name) {
        return hud("icon/" + name);
    }

    private static ResourceLocation hud(String path) {
        return ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "hud/" + path);
    }
}
