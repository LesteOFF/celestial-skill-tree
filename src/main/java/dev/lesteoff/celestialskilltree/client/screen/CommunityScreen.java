package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.TreeKeys;
import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress.StarStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

public final class CommunityScreen extends Screen {
    private static final double DRAG_THRESHOLD_WINDOW_PX = 4.0;
    private static final double MAX_FRAME_SECONDS = 0.1;
    private static final float SCENE_DEPTH = -50f;
    private static final int ZOOM_LABEL_RISE = 8;
    private static final long MESSAGE_MILLIS = 4000;
    private static final int MESSAGE_GAP = 3;
    private static final int AREA_MARGIN = 8;
    private static final int ICON_TEXT_GAP = 4;

    enum Modal {
        NONE, HELP, PATRONS
    }

    private record Badge(int x, int y, int width, Component text) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + TreeHud.ISLAND_HEIGHT;
        }
    }

    private final Screen parent;
    private final long openedAt = Util.getMillis();
    private final Camera camera = new Camera();
    private final SkyTabs tabs = new SkyTabs();
    private final CommunityConstellation constellation = new CommunityConstellation();
    final CommunitySidebar sidebar = new CommunitySidebar();
    final CommunityDonationBar donationBar = new CommunityDonationBar();
    private final PanelRenderer modalRenderer = new PanelRenderer();
    private Modal modal = Modal.NONE;
    private List<Component> modalLines = List.of();
    private Component message;
    private long messageUntil;
    String selected = "";
    private int areaCenter;
    private boolean cameraPlaced;
    private long lastFrameAt = Util.getMillis();
    private boolean pressed;
    private boolean dragging;
    private int pressButton;
    private double pressX;
    private double pressY;

    public CommunityScreen(Screen parent) {
        super(GuiText.of("community.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientSkillState.setListeners(this::onResult, () -> { });
        keepSelection();
        sidebar.layout(font, width, this::addRenderableWidget, this::fit, () -> openModal(Modal.HELP), () -> openModal(Modal.PATRONS));
        int inner = CommunitySidebar.innerEdge(width);
        int areaLeft = CommunitySidebar.onLeft() ? inner : TreeHud.EDGE;
        int areaRight = CommunitySidebar.onLeft() ? width - TreeHud.EDGE : inner;
        areaCenter = (areaLeft + areaRight) / 2;
        donationBar.layout(font, areaCenter, width, height, this::addRenderableWidget, this::donate);
        boolean barUnderColumn = CommunitySidebar.onLeft() ? donationBar.left() < inner : donationBar.right() > inner;
        sidebar.limitBottom(barUnderColumn ? donationBar.top() - TreeHud.ISLAND_GAP : height - TreeHud.EDGE);
        double centerX = camera.centerX();
        double centerY = camera.centerY();
        camera.setViewport(0, 0, width, height);
        if (cameraPlaced) {
            camera.centerOn(centerX, centerY);
        } else {
            fit();
        }
        tabs.layout(width, 0, SkyTabs.Tab.COMMUNITY, new SkyTabs.Actions() {
            @Override
            public void showChart() {
                backTo(SkillTreeScreen::showChart);
            }

            @Override
            public void showHiddenRegion() {
                backTo(SkillTreeScreen::showHiddenRegion);
            }

            @Override
            public void openCommunity() {
            }
        }, this::addRenderableWidget);
        updateDonationBar();
    }

    private int messageTop() {
        return donationBar.top() - MESSAGE_GAP - font.lineHeight;
    }

    @Override
    public void removed() {
        ClientSkillState.clearListeners();
        super.removed();
    }

    private void backTo(Consumer<SkillTreeScreen> view) {
        minecraft.setScreen(parent);
        if (parent instanceof SkillTreeScreen tree) {
            view.accept(tree);
        }
    }

    @Override
    public void onClose() {
        SkillTreeScreen.closeFrom(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    void donate(int amount) {
        if (ClientSkillState.requestInFlight() || !isOpen(selected)) {
            return;
        }
        ClientSkillState.state().ifPresent(state -> ClientRequests.send(
                new Payloads.DonateXp(ClientRequests.newRequest(), state.stateRevision(), selected, amount)));
    }

    void select(String starId) {
        selected = starId;
        donationBar.disarm();
    }

    void openPatrons() {
        openModal(Modal.PATRONS);
    }

    Modal modal() {
        return modal;
    }

    private void openModal(Modal opened) {
        pressed = false;
        dragging = false;
        modal = opened;
        modalLines = opened == Modal.HELP ? PanelContents.communityHelp()
                : PanelContents.patrons(CommunityConstellation.community(), playerName());
        modalRenderer.reset();
        GuiText.narrate(CommonComponents.joinLines(modalLines));
    }

    private void closeModal() {
        modal = Modal.NONE;
    }

    private String playerName() {
        return minecraft.player == null ? "" : minecraft.player.getGameProfile().getName();
    }

    private static boolean isOpen(String starId) {
        return CommunityConstellation.community().status(starId) == StarStatus.OPEN;
    }

    private void onResult(Payloads.TransactionResult result) {
        message = ClientSkillState.message(result).withStyle(result.ok() ? ChatFormatting.GREEN : ChatFormatting.RED);
        messageUntil = Util.getMillis() + MESSAGE_MILLIS;
        GuiText.narrate(message);
    }

    @Override
    public void tick() {
        super.tick();
        keepSelection();
        updateDonationBar();
    }

    private void updateDonationBar() {
        boolean canDonate = !ClientSkillState.requestInFlight() && ClientSkillState.xpBalance() > 0 && isOpen(selected);
        donationBar.update(targetLabel(), canDonate);
    }

    private Component targetLabel() {
        return selectedStar().map(star -> (Component) GuiText.of("community.target", CommunityConstellation.name(star.id())
                        .withStyle(CommunityConstellation.nameStyle(CommunityConstellation.status(star)))))
                .orElse(GuiText.of("community.no_target").withStyle(ChatFormatting.GRAY));
    }

    private void keepSelection() {
        if (selectedStar().isEmpty()) {
            select(defaultTarget().orElse(""));
        }
    }

    private Optional<Payloads.TierInfo> selectedStar() {
        return ClientSkillState.worldRules().communityTier(selected);
    }

    private static Optional<String> defaultTarget() {
        List<Payloads.TierInfo> stars = CommunityConstellation.stars();
        List<Payloads.TierInfo> open = stars.stream().filter(star -> isOpen(star.id())).toList();
        return open.stream().filter(star -> star.exclusive().isEmpty()).findFirst().or(() -> open.stream().findFirst())
                .or(() -> stars.stream().findFirst()).map(Payloads.TierInfo::id);
    }

    private void fit() {
        if (CommunityConstellation.stars().isEmpty()) {
            return;
        }
        int edge = CommunitySidebar.visibleInnerEdge(width);
        int left = CommunitySidebar.onLeft() ? edge : TreeHud.EDGE;
        int right = CommunitySidebar.onLeft() ? width - TreeHud.EDGE : edge;
        constellation.fit(camera, left + AREA_MARGIN, SkyTabs.BOTTOM, right - AREA_MARGIN, messageTop() - MESSAGE_GAP);
        cameraPlaced = true;
    }

    private void home() {
        selectedStar().or(() -> CommunityConstellation.stars().stream().filter(star -> star.parent().isEmpty()).findFirst())
                .ifPresentOrElse(star -> camera.centerOn(star.x(), star.y()), this::fit);
    }

    private void zoomAround(double screenX, double screenY, double steps) {
        double minZoom = Math.min(ClientConfig.ZOOM_MIN.get(), camera.zoomValue());
        camera.zoomAt(screenX, screenY, Math.pow(ClientConfig.ZOOM_STEP.get(), steps), minZoom, ClientConfig.ZOOM_MAX.get());
    }

    private boolean coversHud(double mouseX, double mouseY) {
        return sidebar.contains(mouseX, mouseY) || donationBar.contains(mouseX, mouseY)
                || tabs.contains(mouseX, mouseY) || litBadge().contains(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean leftButton = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        if (modal != Modal.NONE) {
            if (leftButton && !modalRenderer.click(mouseX, mouseY) && !modalRenderer.contains(mouseX, mouseY)) {
                closeModal();
            }
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button) || leftButton && sidebar.click(mouseX, mouseY) || coversHud(mouseX, mouseY)) {
            return true;
        }
        boolean panButton = leftButton || button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        if (!CommunityConstellation.stars().isEmpty() && camera.inViewport(mouseX, mouseY) && panButton) {
            pressed = true;
            dragging = false;
            pressButton = button;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!pressed || button != pressButton) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        double threshold = DRAG_THRESHOLD_WINDOW_PX / Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
        dragging |= Math.hypot(mouseX - pressX, mouseY - pressY) > threshold;
        if (dragging) {
            camera.pan(dragX, dragY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!pressed || button != pressButton) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        pressed = false;
        if (!dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !coversHud(mouseX, mouseY)) {
            constellation.starAt(mouseX, mouseY, camera).ifPresent(star -> select(star.id()));
        }
        dragging = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (modal != Modal.NONE) {
            modalRenderer.scroll(scrollY);
            return true;
        }
        if (!CommunityConstellation.stars().isEmpty() && !coversHud(mouseX, mouseY) && camera.inViewport(mouseX, mouseY) && scrollY != 0) {
            zoomAround(mouseX, mouseY, scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (modal != Modal.NONE) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE
                    || modal == Modal.HELP && TreeKeys.matches(TreeKeys.HELP, keyCode, scanCode)
                    || TreeKeys.matches(ClientSetup.OPEN_KEY, keyCode, scanCode)) {
                closeModal();
            } else if (CommonInputs.selected(keyCode)) {
                modalRenderer.activateSelected();
            }
            return true;
        }
        if (TreeKeys.matches(TreeKeys.HOME, keyCode, scanCode)) {
            home();
            return true;
        }
        if (TreeKeys.matches(TreeKeys.FIT, keyCode, scanCode)) {
            fit();
            return true;
        }
        if (TreeKeys.matches(TreeKeys.ZOOM_IN, keyCode, scanCode)) {
            zoomAround(camera.vcx(), camera.vcy(), 1);
            return true;
        }
        if (TreeKeys.matches(TreeKeys.ZOOM_OUT, keyCode, scanCode)) {
            zoomAround(camera.vcx(), camera.vcy(), -1);
            return true;
        }
        if (TreeKeys.matches(TreeKeys.HELP, keyCode, scanCode)) {
            openModal(Modal.HELP);
            return true;
        }
        if (TreeKeys.matches(ClientSetup.OPEN_KEY, keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (isPanKey(keyCode, scanCode)) {
            return true;
        }
        return moveSelection(keyCode, scanCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean moveSelection(int keyCode, int scanCode) {
        int right = pressed(TreeKeys.FOCUS_RIGHT, keyCode, scanCode) - pressed(TreeKeys.FOCUS_LEFT, keyCode, scanCode);
        int down = pressed(TreeKeys.FOCUS_DOWN, keyCode, scanCode) - pressed(TreeKeys.FOCUS_UP, keyCode, scanCode);
        if (right == 0 && down == 0) {
            return false;
        }
        selectedStar().flatMap(current -> starTowards(current, right, down)).ifPresent(star -> {
            select(star.id());
            home();
            GuiText.narrate(CommunityConstellation.name(star.id()).append(". ").append(statusText(star)));
        });
        return true;
    }

    private static int pressed(KeyMapping mapping, int keyCode, int scanCode) {
        return TreeKeys.matches(mapping, keyCode, scanCode) ? 1 : 0;
    }

    private static Optional<Payloads.TierInfo> starTowards(Payloads.TierInfo current, int right, int down) {
        ToDoubleFunction<Payloads.TierInfo> score = star ->
                SkillTreeScreen.focusScore(star.x() - current.x(), star.y() - current.y(), right, down);
        return CommunityConstellation.stars().stream().filter(star -> score.applyAsDouble(star) < Double.MAX_VALUE)
                .min(Comparator.comparingDouble(score));
    }

    private static MutableComponent statusText(Payloads.TierInfo star) {
        return GuiText.of("community.status." + CommunityConstellation.status(star).name().toLowerCase(Locale.ROOT));
    }

    private static boolean isPanKey(int keyCode, int scanCode) {
        return TreeKeys.matches(TreeKeys.PAN_UP, keyCode, scanCode) || TreeKeys.matches(TreeKeys.PAN_LEFT, keyCode, scanCode)
                || TreeKeys.matches(TreeKeys.PAN_DOWN, keyCode, scanCode) || TreeKeys.matches(TreeKeys.PAN_RIGHT, keyCode, scanCode);
    }

    private void panWithHeldKeys() {
        long now = Util.getMillis();
        double seconds = Math.min(MAX_FRAME_SECONDS, (now - lastFrameAt) / 1000.0);
        lastFrameAt = now;
        if (minecraft == null || modal != Modal.NONE || CommunityConstellation.stars().isEmpty()) {
            return;
        }
        long window = minecraft.getWindow().getWindow();
        double distance = ClientConfig.PAN_SPEED.get() * seconds;
        int right = held(TreeKeys.PAN_RIGHT, window) - held(TreeKeys.PAN_LEFT, window);
        int down = held(TreeKeys.PAN_DOWN, window) - held(TreeKeys.PAN_UP, window);
        if (right != 0 || down != 0) {
            camera.pan(-right * distance, -down * distance);
        }
    }

    private static int held(KeyMapping mapping, long window) {
        return TreeKeys.held(mapping, window) ? 1 : 0;
    }

    private double seconds() {
        return ClientConfig.REDUCED_MOTION.get() ? 0 : (Util.getMillis() - openedAt) / 1000.0;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!cameraPlaced) {
            fit();
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, SCENE_DEPTH);
        BackgroundRenderer.render(graphics, width, height, camera.centerX(), camera.centerY(), seconds());
        if (!CommunityConstellation.stars().isEmpty()) {
            graphics.enableScissor((int) camera.left(), (int) camera.top(), (int) camera.right(), (int) camera.bottom());
            constellation.render(graphics, font, camera, selected, seconds());
            graphics.flush();
            graphics.disableScissor();
        } else {
            graphics.flush();
        }
        graphics.pose().popPose();
        tabs.render(graphics);
        if (CommunityConstellation.stars().isEmpty()) {
            return;
        }
        sidebar.render(graphics, selectedStar());
        donationBar.renderPanel(graphics);
        Badge badge = litBadge();
        HudSprites.fillPanelBackdrop(graphics, badge.x(), badge.y(), badge.width(), TreeHud.ISLAND_HEIGHT);
        RenderSystem.enableBlend();
        graphics.blitSprite(HudSprites.PANEL, badge.x(), badge.y(), badge.width(), TreeHud.ISLAND_HEIGHT);
        graphics.blitSprite(HudSprites.COMMUNITY_STAR, badge.x()+ TreeHud.CONTENT_LEFT, badge.y() + TreeHud.ICON_TOP, HudSprites.ICON_SIZE,
                HudSprites.ICON_SIZE);
        RenderSystem.disableBlend();
    }

    private Badge litBadge() {
        Payloads.Community community = CommunityConstellation.community();
        Component text = GuiText.of("community.lit_count", community.litCount(), CommunityConstellation.stars().size());
        int badgeWidth = 2 * TreeHud.CONTENT_LEFT + HudSprites.ICON_SIZE + ICON_TEXT_GAP + font.width(text);
        return new Badge(TreeHud.EDGE, TreeHud.EDGE, badgeWidth, text);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        panWithHeldKeys();
        boolean blocked = modal != Modal.NONE;
        super.render(graphics, blocked ? -1 : mouseX, blocked ? -1 : mouseY, partialTick);
        if (CommunityConstellation.stars().isEmpty()) {
            graphics.drawCenteredString(font, GuiText.of("community.none"), width / 2, height / 2, Palette.TEXT);
            return;
        }
        donationBar.renderText(graphics);
        drawZoomLabel(graphics);
        Badge badge = litBadge();
        graphics.drawString(font, badge.text(), badge.x() + TreeHud.CONTENT_LEFT + HudSprites.ICON_SIZE + ICON_TEXT_GAP,
                badge.y() + TreeHud.TEXT_TOP, Palette.GOLD, true);
        drawMessage(graphics);
        if (blocked) {
            PanelRenderer.View view = new PanelRenderer.View(modalLines,
                    List.of(new PanelRenderer.Action(GuiText.of("close"), this::closeModal, false)));
            modalRenderer.render(graphics, font, view, width, height, left -> SkyTabs.BOTTOM, mouseX, mouseY);
        } else if (!dragging && !coversHud(mouseX, mouseY)) {
            constellation.starAt(mouseX, mouseY, camera).ifPresent(star -> drawStarTooltip(graphics, star, mouseX, mouseY));
        }
    }

    private void drawZoomLabel(GuiGraphics graphics) {
        Component zoom = GuiText.of("zoom", String.format(GuiText.locale(), "%.2f×", camera.zoomValue()));
        int zoomX = width - font.width(zoom) - TreeHud.EDGE;
        if (zoomX > donationBar.right() + TreeHud.ISLAND_GAP) {
            graphics.drawString(font, zoom, zoomX, height - TreeHud.EDGE - ZOOM_LABEL_RISE, Palette.textDim(), true);
        }
    }

    private void drawMessage(GuiGraphics graphics) {
        boolean showMessage = message != null && Util.getMillis() < messageUntil;
        Component line = showMessage ? message : GuiText.of("community.irreversible").withStyle(ChatFormatting.RED);
        graphics.drawCenteredString(font, line, areaCenter, messageTop(), Palette.TEXT);
    }

    private void drawStarTooltip(GuiGraphics graphics, Payloads.TierInfo star, int mouseX, int mouseY) {
        StarStatus status = CommunityConstellation.status(star);
        List<FormattedCharSequence> lines = List.of(
                CommunityConstellation.name(star.id()).withStyle(ChatFormatting.GOLD).getVisualOrderText(),
                statusText(star).withStyle(CommunityConstellation.nameStyle(status)).getVisualOrderText());
        TooltipPanel.render(graphics, font, lines, mouseX, mouseY);
    }
}
