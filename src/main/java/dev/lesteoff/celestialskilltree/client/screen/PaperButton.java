package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class PaperButton extends Button {
    interface Face {
        void draw(GuiGraphics graphics, PaperButton button, boolean lit);
    }

    private final Face face;

    PaperButton(int left, int top, int width, int height, Component label, Face face, Runnable onPress) {
        super(left, top, width, height, label, button -> onPress.run(), DEFAULT_NARRATION);
        this.face = face;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        face.draw(graphics, this, active && isHoveredOrFocused());
        if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
            graphics.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, PaperStyle.INK);
        }
    }
}
