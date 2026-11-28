package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

public final class ConfiguredNotice {
    private static final String CONFIGURED = "configured";
    private static final Component TITLE = Component.translatable("celestialskilltree.configured.title");
    private static final Component MESSAGE = Component.translatable("celestialskilltree.configured.message");
    private static final Component BUTTON = Component.translatable("fml.menu.mods.config");

    private ConfiguredNotice() {
    }

    public static void register() {
        if (isMissing()) {
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory(parent ->
                            new AlertScreen(() -> Minecraft.getInstance().setScreen(parent), TITLE, MESSAGE)));
        }
    }

    public static void style(Button configButton, String selectedModId) {
        boolean warn = isMissing() && CelestialSkillTree.MODID.equals(selectedModId);
        configButton.setMessage(warn ? BUTTON.copy().withStyle(ChatFormatting.RED) : BUTTON);
        configButton.setTooltip(warn ? Tooltip.create(MESSAGE) : null);
    }

    private static boolean isMissing() {
        return !ModList.get().isLoaded(CONFIGURED);
    }
}
