package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.effects.EliteMobs;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.graph.CommunityTier;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import dev.lesteoff.celestialskilltree.server.CommunityTree;
import dev.lesteoff.celestialskilltree.server.SkyEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;

import java.util.List;
import java.util.Optional;

final class WorldCommands {
    private WorldCommands() {
    }

    static int star(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        boolean fell = FallingStar.spawnNear(player).isPresent();
        context.getSource().sendSuccess(() -> Component.translatable(fell ? "command.celestialskilltree.star"
                : "command.celestialskilltree.star.unloaded", player.getDisplayName()), true);
        return fell ? 1 : 0;
    }

    static int constellate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Optional<Holder<EntityType<?>>> type = BuiltInRegistries.ENTITY_TYPE.getTag(ModTags.RITUAL_CONSTELLATED)
                .flatMap(tagged -> tagged.getRandomElement(source.getLevel().getRandom()));
        Entity summoned = type.map(Holder::value)
                .map(chosen -> chosen.spawn(source.getLevel(), BlockPos.containing(source.getPosition()), MobSpawnType.COMMAND))
                .orElse(null);
        if (summoned instanceof Monster monster && EliteMobs.constellate(monster)) {
            source.sendSuccess(() -> Component.translatable("command.celestialskilltree.constellate", monster.getDisplayName()), true);
            return 1;
        }
        if (summoned != null) {
            summoned.discard();
        }
        source.sendFailure(Component.translatable("command.celestialskilltree.constellate.failed"));
        return 0;
    }

    static int skyEvent(CommandContext<CommandSourceStack> context, SkyEvent event, boolean start) {
        SkyEvents.force(context.getSource().getServer(), start ? event : SkyEvent.NONE);
        String messageKey = "command.celestialskilltree." + event.id() + (start ? ".start" : ".stop");
        context.getSource().sendSuccess(() -> Component.translatable(messageKey), true);
        return 1;
    }

    static int stopSky(CommandContext<CommandSourceStack> context) {
        SkyEvent running = SkyEvents.current();
        if (running == SkyEvent.NONE) {
            context.getSource().sendFailure(Component.translatable("command.celestialskilltree.sky.none"));
            return 0;
        }
        return skyEvent(context, running, false);
    }

    static int community(CommandContext<CommandSourceStack> context, boolean add) {
        String starId = ResourceLocationArgument.getId(context, "star").toString();
        if (CommunityProgress.find(CommunityTree.stars(), starId).isEmpty()) {
            context.getSource().sendFailure(Component.translatable("command.celestialskilltree.community.unknown", starId));
            return 0;
        }
        setStar(context, starId, add);
        return 1;
    }

    static int communityAll(CommandContext<CommandSourceStack> context, boolean add) {
        List<CommunityTier> stars = CommunityTree.stars();
        stars.forEach(star -> setStar(context, star.id(), add));
        return stars.size();
    }

    private static void setStar(CommandContext<CommandSourceStack> context, String starId, boolean add) {
        MinecraftServer server = context.getSource().getServer();
        long xp = LongArgumentType.getLong(context, "xp");
        long total = add ? CommunityTree.progress(server).getOrDefault(starId, 0L) + xp : xp;
        CommunityTree.setStar(server, starId, total);
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.community",
                Component.translatable(CommunityTier.nameKey(starId)), total), true);
    }
}
