package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.context.CommandContext;
import dev.lesteoff.celestialskilltree.compat.Integrations;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;

final class TreeCommands {
    static final int MAX_LISTED_ERRORS = 10;
    static final int MAX_LISTED_WARNINGS = 5;

    private TreeCommands() {
    }

    static int regenerateWarning(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.translatable("command.celestialskilltree.regenerate_warning"));
        return 0;
    }

    static int regenerate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        GeneratedTree.regenerateFor(source.getServer());
        source.getServer().getPlayerList().getPlayers().forEach(SkillService::resync);
        int nodes = SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0);
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.regenerated", nodes), true);
        return SkillTreeManager.graph().isPresent() ? 1 : 0;
    }

    private static void integrations(CommandSourceStack source) {
        Map<String, Boolean> installed = Integrations.installed();
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.integrations", installed.size()), false);
        installed.forEach((mod, active) -> source.sendSuccess(() -> Component.translatable(
                "command.celestialskilltree.integrations." + (active ? "active" : "disabled"), mod)
                .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.RED), false));
    }

    static int fix(CommandContext<CommandSourceStack> context) {
        int repaired = 0;
        for (ServerPlayer player : context.getSource().getServer().getPlayerList().getPlayers()) {
            if (ModAttachments.state(player).repairBrokenLedger()) {
                PlayerCommands.changed(player);
                repaired++;
            }
        }
        int count = repaired;
        context.getSource().sendSuccess(() -> Component.translatable("command.celestialskilltree.validate.fixed", count), true);
        return count;
    }

    static int validate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ValidationReport report = SkillTreeManager.lastReport();
        List<String> readErrors = SkillTreeManager.readErrors();
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.validate",
                SkillTreeManager.lastResult().name(), SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0),
                SkillTreeManager.revision(), report.errors().size() + readErrors.size(), report.warnings().size()), false);
        readErrors.stream().limit(MAX_LISTED_ERRORS).forEach(error -> source.sendFailure(Component.literal(error)));
        report.errors().stream().limit(MAX_LISTED_ERRORS)
                .forEach(issue -> source.sendFailure(Component.literal(issue.toString())));
        report.warnings().stream().limit(MAX_LISTED_WARNINGS)
                .forEach(issue -> source.sendSuccess(() -> Component.literal(issue.toString()), false));
        integrations(source);
        return report.hasErrors() ? 0 : 1;
    }
}
