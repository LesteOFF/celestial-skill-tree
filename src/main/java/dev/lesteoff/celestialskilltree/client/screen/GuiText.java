package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.text.NumberFormat;
import java.util.Locale;

public final class GuiText {
    private static final String ELLIPSIS = "…";

    private GuiText() {
    }

    public static MutableComponent of(String key, Object... arguments) {
        return Component.translatable("gui." + CelestialSkillTree.MODID + "." + key, arguments);
    }

    public static Locale locale() {
        String code = Minecraft.getInstance().getLanguageManager().getSelected();
        return Locale.forLanguageTag(code.replace('_', '-'));
    }

    public static String number(long amount) {
        return NumberFormat.getIntegerInstance(locale()).format(amount);
    }

    static String fitted(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width(ELLIPSIS)) + ELLIPSIS;
    }
}
