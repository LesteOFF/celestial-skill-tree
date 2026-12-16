package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.SkillButton;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;

import java.util.ArrayList;
import java.util.List;

public final class StartChoiceScreen extends Screen {
    public enum Mode { CHOOSE_START, CONFIRM_SWITCH }

    private static final int MAX_PANEL_WIDTH = 320;
    private static final int PAD = 14;
    private static final int TITLE_GAP = 8;
    private static final int LINE_GAP = 2;
    private static final int BODY_GAP = 14;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 6;

    private final Mode mode;
    private final List<SkillButton> actionButtons = new ArrayList<>();
    private List<FormattedCharSequence> bodyLines = List.of();
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private boolean waiting;

    private StartChoiceScreen(Mode mode) {
        super(titleFor(mode));
        this.mode = mode;
    }

    public static StartChoiceScreen chooseStart() {
        return new StartChoiceScreen(Mode.CHOOSE_START);
    }

    public static StartChoiceScreen confirmSwitch() {
        return new StartChoiceScreen(Mode.CONFIRM_SWITCH);
    }

    private static Component titleFor(Mode mode) {
        return EditorGui.text(mode == Mode.CHOOSE_START ? "start.title" : "switch.title");
    }

    private static Component bodyFor(Mode mode) {
        return EditorGui.text(mode == Mode.CHOOSE_START ? "start.body" : "switch.body");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        font = EditorFonts.font();
        clearWidgets();
        actionButtons.clear();
        panelWidth = Math.min(MAX_PANEL_WIDTH, Math.max(180, width - 2 * EditorGui.EDGE));
        bodyLines = font.split(bodyFor(mode), panelWidth - 2 * PAD);
        int bodyHeight = bodyLines.size() * (font.lineHeight + LINE_GAP) - (bodyLines.isEmpty() ? 0 : LINE_GAP);
        int buttonCount = mode == Mode.CHOOSE_START ? 3 : 2;
        int buttonsHeight = buttonCount * BUTTON_HEIGHT + (buttonCount - 1) * BUTTON_GAP;
        panelHeight = 2 * PAD + font.lineHeight + TITLE_GAP + bodyHeight + BODY_GAP + buttonsHeight;
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;

        int buttonWidth = panelWidth - 2 * PAD;
        int buttonX = panelLeft + PAD;
        int buttonY = panelTop + PAD + font.lineHeight + TITLE_GAP + bodyHeight + BODY_GAP;
        if (mode == Mode.CHOOSE_START) {
            actionButtons.add(addRenderableWidget(new SkillButton(buttonX, buttonY, buttonWidth, BUTTON_HEIGHT,
                    EditorGui.text("start.from_current"), pressed -> chooseFromCurrent(), SkillButton.PRIMARY)));
            buttonY += BUTTON_HEIGHT + BUTTON_GAP;
            actionButtons.add(addRenderableWidget(new SkillButton(buttonX, buttonY, buttonWidth, BUTTON_HEIGHT,
                    EditorGui.text("start.from_scratch"), pressed -> chooseFromScratch(), SkillButton.PLAIN)));
            buttonY += BUTTON_HEIGHT + BUTTON_GAP;
        } else {
            actionButtons.add(addRenderableWidget(new SkillButton(buttonX, buttonY, buttonWidth, BUTTON_HEIGHT,
                    EditorGui.text("switch.confirm"), pressed -> acceptSwitch(), SkillButton.PRIMARY)));
            buttonY += BUTTON_HEIGHT + BUTTON_GAP;
        }
        addRenderableWidget(new SkillButton(buttonX, buttonY, buttonWidth, BUTTON_HEIGHT,
                EditorGui.text("start.cancel"), pressed -> cancel(), SkillButton.PLAIN));
        refreshWaiting();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        BackgroundRenderer.render(graphics, width, height, 0, 0, Util.getMillis() / 1000.0);
        EditorGui.popup(graphics, panelLeft, panelTop, panelWidth, panelHeight);
        int textX = panelLeft + PAD;
        int textY = panelTop + PAD;
        graphics.drawString(font, title, textX, textY, Palette.GOLD, false);
        textY += font.lineHeight + TITLE_GAP;
        for (FormattedCharSequence line : bodyLines) {
            graphics.drawString(font, line, textX, textY, Palette.TEXT, false);
            textY += font.lineHeight + LINE_GAP;
        }
    }

    @Override
    public void onClose() {
        cancel();
    }

    Mode mode() {
        return mode;
    }

    void chooseFromCurrent() {
        if (waiting) {
            return;
        }
        waiting = true;
        refreshWaiting();
        NetworkSetup.sendToServer(new Payloads.EditorStart(false));
    }

    void chooseFromScratch() {
        if (waiting) {
            return;
        }
        waiting = true;
        refreshWaiting();
        NetworkSetup.sendToServer(new Payloads.EditorStart(true));
    }

    void acceptSwitch() {
        if (waiting) {
            return;
        }
        waiting = true;
        refreshWaiting();
        NetworkSetup.sendToServer(new Payloads.EditorSwitchAccepted());
    }

    private void refreshWaiting() {
        for (SkillButton button : actionButtons) {
            button.active = !waiting;
        }
    }

    private void cancel() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(null);
        if (minecraft.player != null && minecraft.player.connection != null) {
            minecraft.player.connection.sendCommand("celestialskilltree editor");
        }
    }
}
