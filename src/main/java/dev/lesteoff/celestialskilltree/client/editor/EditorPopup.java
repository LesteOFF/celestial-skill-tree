package dev.lesteoff.celestialskilltree.client.editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

interface EditorPopup {
    boolean contains(double mouseX, double mouseY);

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick);

    boolean click(double mouseX, double mouseY);

    void scroll(double mouseX, double mouseY, double amount);

    boolean keyPressed(int key, int scanCode, int modifiers);

    boolean charTyped(char typed, int modifiers);
}
