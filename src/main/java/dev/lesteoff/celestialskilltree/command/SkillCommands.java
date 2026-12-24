package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.generation.TreeRules;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.DiscoveryService;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class SkillCommands {
    static final String PLAYER = "player";
    static final String TARGETS = "targets";
    static final String NODE = "node_id";
    private static final String SHORT_ALIAS = "celestial";
    private static final int ADMIN_PERMISSION = 2;
    private static final int OWNER_PERMISSION = 3;
    private static final int MAX_GRANT = 10_000;
    private static final int MAX_AVAILABLE = 100_000;
    private static final int MAX_AUDIT_LINES = 100;
    private static final int MAX_RANDOM_UNLOCKS = 200;
    private static final long MAX_COMMUNITY_XP = 1_000_000_000L;
    private static final SuggestionProvider<CommandSourceStack> NODES = (context, builder) -> SharedSuggestionProvider.suggest(
            SkillTreeManager.graph().map(graph -> graph.ids().stream().toList()).orElse(List.of()), builder);
    private static final SuggestionProvider<CommandSourceStack> DISCOVERY_KEYS = (context, builder) -> SharedSuggestionProvider.suggest(
            SkillTreeManager.graph().map(graph -> DiscoveryService.keys(graph).stream().sorted().toList()).orElse(List.of()), builder);
    private static final SuggestionProvider<CommandSourceStack> SIGNS = (context, builder) -> SharedSuggestionProvider.suggestResource(
            SkillTreeManager.sortedSignIds().stream().map(ResourceLocation::parse), builder);
    private static final SuggestionProvider<CommandSourceStack> COMMUNITY_STARS = (context, builder) -> SharedSuggestionProvider.suggestResource(
            SkillTreeManager.communityTiers().stream().map(star -> ResourceLocation.parse(star.id())), builder);

    private SkillCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralCommandNode<CommandSourceStack> root = event.getDispatcher().register(Commands.literal(CelestialSkillTree.MODID)
                .then(Commands.literal("open").executes(SkillCommands::open))
                .then(admin("validate").executes(TreeCommands::validate)
                        .then(owner("fix").executes(TreeCommands::fix)))
                .then(admin("inspect")
                        .then(Commands.literal("export").executes(PlayerCommands::export))
                        .then(player().executes(context -> PlayerCommands.inspect(context, PlayerCommands.DEFAULT_AUDIT_LINES))
                                .then(Commands.argument("lines", IntegerArgumentType.integer(1, MAX_AUDIT_LINES))
                                        .executes(context -> PlayerCommands.inspect(context, IntegerArgumentType.getInteger(context, "lines"))))))
                .then(owner("player").then(targets()
                        .then(Commands.literal("points")
                                .then(Commands.literal("add").then(pointsArgument("amount", -MAX_GRANT, MAX_GRANT, true)))
                                .then(Commands.literal("set")
                                        .then(Commands.literal("max").executes(PlayerCommands::pointsToLimit))
                                        .then(pointsArgument("available_amount", 0, MAX_AVAILABLE, false))))
                        .then(Commands.literal("node")
                                .then(Commands.literal("unlock")
                                        .then(Commands.literal("all")
                                                .executes(context -> PlayerCommands.unlockAll(context, false))
                                                .then(Commands.literal("grant_cost").executes(context -> PlayerCommands.unlockAll(context, true))))
                                        .then(Commands.literal("random").then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_RANDOM_UNLOCKS))
                                                .executes(context -> PlayerCommands.unlockRandom(context, IntegerArgumentType.getInteger(context, "count"), false))
                                                .then(Commands.literal("grant_cost").executes(context ->
                                                        PlayerCommands.unlockRandom(context, IntegerArgumentType.getInteger(context, "count"), true)))))
                                        .then(node()
                                                .executes(context -> PlayerCommands.unlock(context, false))
                                                .then(Commands.literal("grant_cost").executes(context -> PlayerCommands.unlock(context, true)))
                                                .then(Commands.literal("path")
                                                        .executes(context -> PlayerCommands.unlockPath(context, false))
                                                        .then(Commands.literal("grant_cost").executes(context -> PlayerCommands.unlockPath(context, true))))))
                                .then(Commands.literal("refund").then(node().executes(PlayerCommands::refund)))
                                .then(Commands.literal("toggle").then(node().executes(PlayerCommands::toggle))))
                        .then(Commands.literal("reset").executes(PlayerCommands::reset)
                                .then(Commands.literal("cooldowns").executes(CharacterCommands::clearCooldowns))
                                .then(Commands.literal("discoveries").executes(CharacterCommands::forget))
                                .then(Commands.literal("all").executes(CharacterCommands::resetAll)))
                        .then(Commands.literal("reveal")
                                .then(Commands.literal("all").executes(CharacterCommands::revealAll))
                                .then(Commands.argument("key", ResourceLocationArgument.id())
                                        .suggests(DISCOVERY_KEYS).executes(CharacterCommands::reveal)))
                        .then(Commands.literal("sign")
                                .then(Commands.literal("set")
                                        .then(Commands.literal("random").executes(CharacterCommands::randomSign))
                                        .then(Commands.argument("sign", ResourceLocationArgument.id())
                                                .suggests(SIGNS).executes(CharacterCommands::setSign)))
                                .then(Commands.literal("reroll").executes(CharacterCommands::rerollSign))
                                .then(Commands.literal("extra").then(Commands.argument("granted", BoolArgumentType.bool())
                                        .executes(CharacterCommands::extraSign))))))
                .then(admin("world")
                        .then(Commands.literal("eclipse").executes(context -> WorldCommands.skyEvent(context, SkyEvent.ECLIPSE, true)))
                        .then(Commands.literal("shower").executes(context -> WorldCommands.skyEvent(context, SkyEvent.STAR_SHOWER, true)))
                        .then(Commands.literal("stop").executes(WorldCommands::stopSky))
                        .then(Commands.literal("star").then(player().executes(WorldCommands::star)))
                        .then(Commands.literal("constellated").executes(WorldCommands::constellate))
                        .then(owner("community")
                                .then(communityXp("set", false))
                                .then(communityXp("add", true))
                                .then(Commands.literal("reset").executes(WorldCommands::communityResetWarning)
                                        .then(Commands.literal("confirm").executes(WorldCommands::communityReset)))))
                .then(owner("tree")
                        .then(Commands.literal("size").executes(TreeCommands::showLimits)
                                .then(Commands.literal("reset").executes(context -> TreeCommands.setSize(context, WorldSkillData.NO_LIMIT)))
                                .then(Commands.argument("skills", IntegerArgumentType.integer(TreeRules.MIN_NODES_PER_CLASS, TreeRules.MAX_NODES_PER_CLASS))
                                        .executes(context -> TreeCommands.setSize(context, IntegerArgumentType.getInteger(context, "skills")))))
                        .then(Commands.literal("rings").executes(TreeCommands::showLimits)
                                .then(Commands.literal("reset").executes(context -> TreeCommands.setRings(context, WorldSkillData.NO_LIMIT)))
                                .then(Commands.argument("orbits", IntegerArgumentType.integer(TreeLimits.MIN_RINGS, TreeLimits.MAX_RINGS))
                                        .executes(context -> TreeCommands.setRings(context, IntegerArgumentType.getInteger(context, "orbits")))))
                        .then(Commands.literal("use_default").executes(TreeCommands::useDefaultWarning)
                                .then(Commands.literal("confirm").executes(TreeCommands::useDefault)))
                        .then(Commands.literal("reset").executes(TreeCommands::resetWarning)
                                .then(Commands.literal("confirm").executes(TreeCommands::reset))))
                .then(owner("editor").executes(EditorCommands::toggle))
                .then(owner("regenerate").executes(TreeCommands::regenerateWarning)
                        .then(Commands.literal("confirm").executes(TreeCommands::regenerate)))
                .then(owner("legendaries").executes(TreeCommands::legendariesWarning)
                        .then(Commands.literal("confirm").executes(TreeCommands::addLegendaries))));
        event.getDispatcher().register(Commands.literal(SHORT_ALIAS).redirect(root));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(ADMIN_PERMISSION));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> owner(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(OWNER_PERMISSION));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, EntitySelector> player() {
        return Commands.argument(PLAYER, EntityArgument.player());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, EntitySelector> targets() {
        return Commands.argument(TARGETS, EntityArgument.players());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> node() {
        return Commands.argument(NODE, ResourceLocationArgument.id()).suggests(NODES);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> communityXp(String name, boolean add) {
        return Commands.literal(name)
                .then(Commands.literal("all").then(xp().executes(context -> WorldCommands.communityAll(context, add))))
                .then(Commands.argument("star", ResourceLocationArgument.id()).suggests(COMMUNITY_STARS)
                        .then(xp().executes(context -> WorldCommands.community(context, add))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Long> xp() {
        return Commands.argument("xp", LongArgumentType.longArg(0, MAX_COMMUNITY_XP));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> pointsArgument(String name, int min, int max,
                                                                                    boolean add) {
        return Commands.argument(name, IntegerArgumentType.integer(min, max))
                .executes(context -> PlayerCommands.points(context, name, add, false))
                .then(Commands.argument("override_limit", BoolArgumentType.bool())
                        .executes(context -> PlayerCommands.points(context, name, add, BoolArgumentType.getBool(context, "override_limit"))));
    }

    private static int open(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        PacketDistributor.sendToPlayer(context.getSource().getPlayerOrException(), new Payloads.OpenScreen(false));
        return 1;
    }
}
