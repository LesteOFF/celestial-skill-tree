package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.effects.EliteMobs;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.graph.CommunityTier;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.progression.SkyEventSchedule;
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

import java.util.Map;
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
        Optional<Holder<EntityType<?>>> type = BuiltInRegistries.ENTITY_TYPE.getRandomElementOf(ModTags.RITUAL_CONSTELLATED,
                source.getLevel().getRandom());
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
        MinecraftServer server = context.getSource().getServer();
        SkyEvents.force(server, start ? event : SkyEvent.NONE);
        if (!start && SkyEvents.current() == event) {
            context.getSource().sendFailure(Component.translatable("command.celestialskilltree.sky.controlled"));
            return 0;
        }
        String messageKey = "command.celestialskilltree." + event.id() + (start ? ".start" : ".stop");
        String endKey = "command.celestialskilltree.sky.until_"
                + (SkyEventSchedule.endsAtDusk(event, server.overworld().getDayTime()) ? "dusk" : "sunrise");
        context.getSource().sendSuccess(() -> start ? Component.translatable(messageKey).append(" ").append(Component.translatable(endKey))
                : Component.translatable(messageKey), true);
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
        Optional<CommunityTier> star = CommunityProgress.find(CommunityTree.stars(), starId);
        if (star.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("command.celestialskilltree.community.unknown", starId));
            return 0;
        }
        return setStar(context, star.get(), add) ? 1 : 0;
    }

    static int communityResetWarning(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.translatable("command.celestialskilltree.community.reset_warning"));
        return 0;
    }

    static int communityReset(CommandContext<CommandSourceStack> context) {
        CommunityTree.reset(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.community.reset"), true);
        return 1;
    }

    static int communityAll(CommandContext<CommandSourceStack> context, boolean add) {
        int changed = 0;
        for (CommunityTier star : CommunityTree.stars()) {
            if (setStar(context, star, add)) {
                changed++;
            }
        }
        return changed;
    }

    private static boolean setStar(CommandContext<CommandSourceStack> context, CommunityTier star, boolean add) {
        MinecraftServer server = context.getSource().getServer();
        Map<String, Long> progress = CommunityTree.progress(server);
        Component name = Component.translatable(CommunityTier.nameKey(star.id()));
        long xp = LongArgumentType.getLong(context, "xp");
        long total = add ? CommunityProgress.donated(star, progress) + xp : xp;
        boolean rivalLit = CommunityProgress.status(CommunityTree.stars(), progress, star) == CommunityProgress.StarStatus.EXCLUDED;
        if (rivalLit && total >= star.xpRequired()) {
            context.getSource().sendFailure(Component.translatable("command.celestialskilltree.community.excluded", name));
            return false;
        }
        CommunityTree.setStar(server, star.id(), total);
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.community", name, total), true);
        return true;
    }
}
