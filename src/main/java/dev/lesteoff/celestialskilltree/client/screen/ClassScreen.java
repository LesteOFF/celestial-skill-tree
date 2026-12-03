package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.classes.ClassRules;
import dev.lesteoff.celestialskilltree.classes.ClassTree;
import dev.lesteoff.celestialskilltree.client.ClientClassState;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.classes.ClassTreeSkin;
import dev.lesteoff.celestialskilltree.client.classes.ClassTreeSkins;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.network.ClassPayloads;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ClassScreen extends SkyScreen {
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_WIDTH = 140;
    private static final int MARGIN = TreeHud.EDGE;

    private final TreeView view = new TreeView();

    public ClassScreen(Screen parent) {
        super(GuiText.of("class.title"), parent, SkyTabs.Tab.CLASS);
    }

    @Override
    protected void initContent() {
        view.layout(0, areaTop(), width, height, ClientClassState.activeTree().map(ClassTree::graph));
        ClassProgress progress = ClientClassState.progress();
        int y = height - MARGIN - BUTTON_HEIGHT;
        for (String classId : progress.unlocked()) {
            Optional<ClassTree> tree = ClientClassState.tree(classId);
            if (tree.isPresent() && !progress.isActive(classId)) {
                addRenderableWidget(activateButton(tree.get(), y));
                y -= BUTTON_HEIGHT;
            }
        }
        ClientClassState.activeTree().ifPresent(tree -> addRenderableWidget(deactivateButton(tree)));
    }

    private Button activateButton(ClassTree tree, int y) {
        return Button.builder(GuiText.of("ascension.activate", Component.translatable(tree.name())),
                pressed -> ClientRequests.send(new ClassPayloads.ActivateClass(tree.id())))
                .bounds(MARGIN, y, BUTTON_WIDTH, BUTTON_HEIGHT).build();
    }

    private Button deactivateButton(ClassTree tree) {
        return Button.builder(GuiText.of("class.deactivate"), pressed -> ClientRequests.send(new ClassPayloads.DeactivateClass(tree.id())))
                .bounds(MARGIN, areaTop() + 2 * (font.lineHeight + 2), BUTTON_WIDTH / 2, BUTTON_HEIGHT).build();
    }

    private int areaTop() {
        return SkyTabs.BOTTOM + MARGIN;
    }

    private static NodeState state(ClassProgress progress, ClassTree tree, String nodeId) {
        if (ClassRules.held(progress, tree).contains(nodeId)) {
            return NodeState.ALLOCATED;
        }
        return ClassRules.canBuy(progress, tree, nodeId) ? NodeState.AVAILABLE : NodeState.LOCKED;
    }

    @Override
    protected void renderScene(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<ClassTree> active = ClientClassState.activeTree();
        ClassTreeSkin skin = active.map(tree -> ClassTreeSkins.of(tree.id())).orElse(ClassTreeSkin.DEFAULT);
        skin.renderBackground(graphics, width, height, view.camera(), seconds());
        active.ifPresent(tree -> {
            ClassProgress progress = ClientClassState.progress();
            Map<String, NodeState> states = new HashMap<>();
            tree.nodeIds().forEach(id -> states.put(id, state(progress, tree, id)));
            int points = progress.points(tree.id());
            view.render(graphics, width, height, tree.graph(), states, node -> points >= node.cost(), skin,
                    view.hovered(tree.graph(), mouseX, mouseY).map(SkillNodeDefinition::id), seconds());
        });
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Optional<ClassTree> active = ClientClassState.activeTree();
        if (active.isEmpty()) {
            graphics.drawCenteredString(font, GuiText.of("class.none_active"), width / 2, height / 2, 0xFFFFFF);
            return;
        }
        ClassTree tree = active.get();
        ClassProgress progress = ClientClassState.progress();
        graphics.drawString(font, Component.translatable(tree.name()), MARGIN, areaTop(), Palette.VIOLET, true);
        graphics.drawString(font, GuiText.of("class.points", progress.points(tree.id())), MARGIN,
                areaTop() + font.lineHeight + 2, Palette.GOLD, true);
        view.hovered(tree.graph(), mouseX, mouseY).ifPresent(node -> graphics.renderComponentTooltip(font,
                List.of(SkillTexts.name(node).withStyle(ChatFormatting.WHITE), SkillTexts.description(node).withStyle(ChatFormatting.GRAY),
                        statusLine(state(progress, tree, node.id()), node.cost())), mouseX, mouseY));
    }

    static Component statusLine(NodeState state, int cost) {
        return switch (state) {
            case ALLOCATED -> GuiText.of("class.owned").withStyle(ChatFormatting.GOLD);
            case AVAILABLE -> GuiText.of("class.buy", cost).withStyle(ChatFormatting.GREEN);
            default -> GuiText.of("class.locked", cost).withStyle(ChatFormatting.DARK_GRAY);
        };
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        view.scroll(mouseX, mouseY, scrollY);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!super.mouseClicked(mouseX, mouseY, button)) {
            view.press(mouseX, mouseY);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return view.drag(mouseX, mouseY, dragX, dragY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (view.releaseIsClick(button)) {
            ClientClassState.activeTree().ifPresent(tree -> view.hovered(tree.graph(), mouseX, mouseY)
                    .filter(node -> state(ClientClassState.progress(), tree, node.id()) == NodeState.AVAILABLE)
                    .ifPresent(node -> ClientRequests.send(new ClassPayloads.BuyClassNode(tree.id(), node.id()))));
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
