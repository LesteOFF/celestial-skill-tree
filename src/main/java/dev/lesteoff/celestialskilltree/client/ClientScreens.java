package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.SoulScreen;
import net.minecraft.client.Minecraft;

public final class ClientScreens {
    private ClientScreens() {
    }

    public static void stargaze() {
        Minecraft.getInstance().setScreen(SkillTreeScreen.underTheRealSky());
    }

    public static void openSouls() {
        Minecraft.getInstance().setScreen(new SoulScreen());
    }

    public static void open(boolean resetMode) {
        Minecraft minecraft = Minecraft.getInstance();
        SkillTreeScreen screen = new SkillTreeScreen();
        minecraft.setScreen(screen);
        if (resetMode) {
            screen.openResetPanel();
        }
    }
}
