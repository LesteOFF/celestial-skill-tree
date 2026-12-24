package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.SkillSign;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SignService;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModCriteria;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class Milestones {
    public static final String FIRST_SKILL = "first_skill";
    public static final String KEYSTONE = "keystone";
    public static final String MANY_SKILLS = "many_skills";
    public static final String ECLIPSE = "eclipse";
    public static final String DONATION = "donation";
    public static final String LEGENDARY = "legendary";
    public static final String STAR_OF_WORLD = "star_of_world";
    public static final String TWO_SECTORS = "two_sectors";
    public static final String COMMUNITY_COMPLETE = "community_complete";
    private static final int MANY_SKILLS_COUNT = 50;

    private Milestones() {
    }

    public static void reach(ServerPlayer player, String milestone) {
        ModCriteria.MILESTONE.get().trigger(player, milestone);
    }

    @SubscribeEvent
    public static void onLearned(SkillEvents.NodesLearned event) {
        checkBuild(event.getPlayer());
        announceSignGrowth(event.getPlayer(), event.getNodes().size());
    }

    private static void announceSignGrowth(ServerPlayer player, int justLearned) {
        PlayerSkillState state = ModAttachments.state(player);
        int learned = state.allocations().size();
        int level = SignService.level(learned);
        if (level > SignService.level(learned - justLearned)) {
            state.sign().ifPresent(signId -> player.sendSystemMessage(Component.translatable("message.celestialskilltree.sign_grew",
                    Component.translatable(SkillSign.nameKey(signId)), level).withStyle(ChatFormatting.GOLD)));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        checkBuild(player);
        checkCommunity(player);
        if (SkyEvents.current() == SkyEvent.ECLIPSE && player.level().dimension() == Level.OVERWORLD) {
            reach(player, ECLIPSE);
        }
    }

    @SubscribeEvent
    public static void onSkyEventChanged(SkillEvents.SkyEventChanged event) {
        if (event.getNow() == SkyEvent.ECLIPSE) {
            event.getServer().overworld().players().forEach(player -> reach(player, ECLIPSE));
        }
    }

    static void checkCommunity(ServerPlayer player) {
        if (CommunityTree.isComplete(player.server)) {
            reach(player, COMMUNITY_COMPLETE);
        }
    }

    private static void checkBuild(ServerPlayer player) {
        Set<String> learned = ModAttachments.state(player).allocations().keySet();
        if (!learned.isEmpty()) {
            reach(player, FIRST_SKILL);
        }
        if (learned.size() >= MANY_SKILLS_COUNT) {
            reach(player, MANY_SKILLS);
        }
        if (learned.contains(TreeAssembler.STAR_OF_WORLD_ID)) {
            reach(player, STAR_OF_WORLD);
        }
        SkillTreeManager.graph().ifPresent(graph -> checkNodes(player, graph, learned));
    }

    private static void checkNodes(ServerPlayer player, SkillGraphSnapshot graph, Set<String> learned) {
        if (graph.anyKeystone(learned)) {
            reach(player, KEYSTONE);
        }
        List<SkillNodeDefinition> nodes = learned.stream().flatMap(id -> graph.node(id).stream()).toList();
        if (nodes.stream().anyMatch(node -> node.type() == NodeType.LEGENDARY && !node.id().equals(TreeAssembler.STAR_OF_WORLD_ID))) {
            reach(player, LEGENDARY);
        }
        Set<String> hubSectors = graph.sectors().stream().filter(sector -> !sector.isRootless()).map(Sector::id).collect(Collectors.toSet());
        if (nodes.stream().map(SkillNodeDefinition::sector).filter(hubSectors::contains).distinct().count() > 1) {
            reach(player, TWO_SECTORS);
        }
    }
}
