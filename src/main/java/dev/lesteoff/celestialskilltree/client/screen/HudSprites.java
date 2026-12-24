package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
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
    public static final ResourceLocation COMMUNITY_STAR = icon("community_star");
    public static final ResourceLocation SIGN = icon("sign");
    public static final ResourceLocation HIDDEN = icon("hidden");
    public static final ResourceLocation CHART = icon("chart");
    public static final ResourceLocation HELP = icon("help");
    public static final ResourceLocation SEARCH = icon("search");
    public static final ResourceLocation POINT = icon("point");
    public static final ResourceLocation TAB_LOCK = icon("tab_lock");
    public static final ResourceLocation RANKING = icon("ranking");
    public static final ResourceLocation SEAL_FRAME = summoner("seal_frame");
    public static final ResourceLocation SEAL_INSIDE = summoner("seal_inside");
    public static final ResourceLocation ALLY = summoner("ally");
    public static final ResourceLocation ATTEMPT_FULL = summoner("attempt_full");
    public static final ResourceLocation ATTEMPT_EMPTY = summoner("attempt_empty");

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

    static void glass(GuiGraphics graphics, int x, int y, int width, int height) {
        fillPanelBackdrop(graphics, x, y, width, height);
        RenderSystem.enableBlend();
        graphics.blitSprite(PANEL, x, y, width, height);
        RenderSystem.disableBlend();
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

    static ResourceLocation summoner(String name) {
        return hud("summoner/" + name);
    }

    private static ResourceLocation hud(String path) {
        return ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "hud/" + path);
    }
}
