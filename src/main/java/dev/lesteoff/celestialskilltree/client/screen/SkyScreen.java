package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.ClientClassState;
import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

abstract class SkyScreen extends Screen {
    private static final float SCENE_DEPTH = -50f;

    protected final Screen parent;
    private final long openedAt = Util.getMillis();
    private final SkyTabs tabs = new SkyTabs();
    private final SkyTabs.Tab tab;
    private long shownRevision = ClientClassState.revision();

    SkyScreen(Component title, Screen parent, SkyTabs.Tab tab) {
        super(title);
        this.parent = parent;
        this.tab = tab;
    }

    static SkyTabs.Actions actionsFrom(Screen treeScreen, SkyTabs.Tab current) {
        return new SkyTabs.Actions() {
            @Override
            public void showChart() {
                backTo(treeScreen, SkillTreeScreen::showChart);
            }

            @Override
            public void showHiddenRegion() {
                backTo(treeScreen, SkillTreeScreen::showHiddenRegion);
            }

            @Override
            public void openCommunity() {
                open(new CommunityScreen(treeScreen), SkyTabs.Tab.COMMUNITY);
            }

            @Override
            public void openClass() {
                open(new ClassScreen(treeScreen), SkyTabs.Tab.CLASS);
            }

            @Override
            public void openAscension() {
                open(new AscensionScreen(treeScreen), SkyTabs.Tab.ASCENSION);
            }

            private void open(Screen screen, SkyTabs.Tab target) {
                if (target != current) {
                    Minecraft.getInstance().setScreen(screen);
                }
            }
        };
    }

    private static void backTo(Screen treeScreen, Consumer<SkillTreeScreen> view) {
        Minecraft.getInstance().setScreen(treeScreen);
        if (treeScreen instanceof SkillTreeScreen tree) {
            view.accept(tree);
        }
    }

    @Override
    protected void init() {
        tabs.layout(width, 0, tab, actionsFrom(parent, tab), this::addRenderableWidget);
        initContent();
    }

    protected abstract void initContent();

    @Override
    public void tick() {
        super.tick();
        if (ClientClassState.revision() != shownRevision) {
            shownRevision = ClientClassState.revision();
            rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, SCENE_DEPTH);
        renderScene(graphics, mouseX, mouseY);
        graphics.flush();
        graphics.pose().popPose();
        tabs.render(graphics);
    }

    protected void renderScene(GuiGraphics graphics, int mouseX, int mouseY) {
        BackgroundRenderer.render(graphics, width, height, 0, 0, seconds());
    }

    protected double seconds() {
        return ClientConfig.REDUCED_MOTION.get() ? 0 : (Util.getMillis() - openedAt) / 1000.0;
    }

    @Override
    public void onClose() {
        SkillTreeScreen.closeFrom(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
