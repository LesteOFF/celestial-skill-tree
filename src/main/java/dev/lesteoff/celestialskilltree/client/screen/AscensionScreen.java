package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.classes.AscensionTree;
import dev.lesteoff.celestialskilltree.classes.ClassTree;
import dev.lesteoff.celestialskilltree.client.ClientClassState;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.classes.ClassTreeSkin;
import dev.lesteoff.celestialskilltree.client.classes.ClassTreeSkins;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.network.ClassPayloads;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AscensionScreen extends SkyScreen {
    public static final String SKIN_ID = "ascension";
    private static final int MARGIN = TreeHud.EDGE;
    private static final int TOOLTIP_WIDTH = 220;

    private final TreeView view = new TreeView();
    private final AscensionPanel panel = new AscensionPanel();

    public AscensionScreen(Screen parent) {
        super(GuiText.of("ascension.title"), parent, SkyTabs.Tab.ASCENSION);
    }

    @Override
    protected void initContent() {
        panel.layout(MARGIN, areaTop());
        view.layout(panel.right() + MARGIN, areaTop(), width, height, ClientClassState.ascension().map(AscensionTree::graph));
    }

    private int areaTop() {
        return SkyTabs.BOTTOM + MARGIN;
    }

    private static int costOf(AscensionTree tree, SkillNodeDefinition node) {
        return tree.classUnlockedBy(node.id()).flatMap(ClientClassState::tree).map(ClassTree::unlockCost).orElse(node.cost());
    }

    private static NodeState state(AscensionTree tree, ClassProgress progress, Set<String> held, String nodeId) {
        if (held.contains(nodeId)) {
            return NodeState.ALLOCATED;
        }
        return tree.reachable(nodeId, held) && tree.classUnlockedBy(nodeId).isPresent() ? NodeState.AVAILABLE : NodeState.LOCKED;
    }

    private static boolean affordable(AscensionTree tree, ClassProgress progress, SkillNodeDefinition node) {
        return progress.essence() >= costOf(tree, node);
    }

    @Override
    protected void renderScene(GuiGraphics graphics, int mouseX, int mouseY) {
        ClassTreeSkin skin = ClassTreeSkins.of(SKIN_ID);
        skin.renderBackground(graphics, width, height, view.camera(), seconds());
        ClientClassState.ascension().ifPresent(tree -> {
            ClassProgress progress = ClientClassState.progress();
            Set<String> held = tree.held(progress);
            Map<String, NodeState> states = new HashMap<>();
            tree.graph().nodes().keySet().forEach(id -> states.put(id, state(tree, progress, held, id)));
            view.render(graphics, width, height, tree.graph(), states, node -> affordable(tree, progress, node), skin,
                    view.hovered(tree.graph(), mouseX, mouseY).map(SkillNodeDefinition::id), seconds());
        });
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        ClassProgress progress = ClientClassState.progress();
        panel.render(graphics, font, progress, ClientClassState.milestones(), standing(), mouseX, mouseY);
        ClientClassState.ascension().ifPresent(tree -> view.hovered(tree.graph(), mouseX, mouseY).ifPresent(node ->
                TooltipPanel.render(graphics, font, tooltip(tree, progress, node).stream()
                        .flatMap(line -> font.split(line, TOOLTIP_WIDTH).stream()).toList(), mouseX, mouseY)));
    }

    private static AscensionPanel.Standing standing() {
        int totalNodes = ClientSkillState.graph().map(graph -> graph.nodes().size()).orElse(0);
        int spent = ClientSkillState.state().map(PlayerSkillState::activeSpentPoints).orElse(0);
        int allocated = ClientSkillState.state().map(state -> state.allocations().size()).orElse(0);
        return new AscensionPanel.Standing(spent, allocated, totalNodes);
    }

    private List<Component> tooltip(AscensionTree tree, ClassProgress progress, SkillNodeDefinition node) {
        NodeState state = state(tree, progress, tree.held(progress), node.id());
        int cost = costOf(tree, node);
        Component status = switch (state) {
            case ALLOCATED -> GuiText.of("ascension.node_unlocked").withStyle(ChatFormatting.GOLD);
            case AVAILABLE -> affordable(tree, progress, node)
                    ? GuiText.of("ascension.node_buy", cost).withStyle(ChatFormatting.GREEN)
                    : GuiText.of("ascension.node_need", cost).withStyle(ChatFormatting.RED);
            default -> GuiText.of("ascension.node_locked").withStyle(ChatFormatting.DARK_GRAY);
        };
        return List.of(SkillTexts.name(node).withStyle(ChatFormatting.WHITE), SkillTexts.description(node).withStyle(ChatFormatting.GRAY),
                status);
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
            ClientClassState.ascension().ifPresent(tree -> view.hovered(tree.graph(), mouseX, mouseY)
                    .filter(node -> state(tree, ClientClassState.progress(), tree.held(ClientClassState.progress()), node.id()) == NodeState.AVAILABLE)
                    .filter(node -> affordable(tree, ClientClassState.progress(), node))
                    .flatMap(node -> tree.classUnlockedBy(node.id()))
                    .ifPresent(classId -> ClientRequests.send(new ClassPayloads.UnlockClass(classId))));
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
