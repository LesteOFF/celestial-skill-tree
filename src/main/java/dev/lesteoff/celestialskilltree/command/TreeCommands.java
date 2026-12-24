package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.context.CommandContext;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Integrations;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.Stream;

final class TreeCommands {
    static final int MAX_LISTED_ERRORS = 10;
    static final int MAX_LISTED_WARNINGS = 5;
    private static final String REPORT_FILE = "validate.txt";

    private TreeCommands() {
    }

    static int regenerateWarning(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.translatable("command.celestialskilltree.regenerate_warning"));
        return 0;
    }

    static int regenerate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (refusedByDefaultTree(source)) {
            return 0;
        }
        GeneratedTree.regenerateFor(source.getServer());
        source.getServer().getPlayerList().getPlayers().forEach(SkillService::resync);
        int nodes = SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0);
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.regenerated", nodes), true);
        return SkillTreeManager.graph().isPresent() ? 1 : 0;
    }

    static int legendariesWarning(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.translatable("command.celestialskilltree.legendaries_warning"));
        return 0;
    }

    static int addLegendaries(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (refusedByDefaultTree(source)) {
            return 0;
        }
        WorldSkillData.of(source.getServer()).setTreeExtras(true);
        GeneratedTree.generateFor(source.getServer());
        source.getServer().getPlayerList().getPlayers().forEach(SkillService::resync);
        int nodes = SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0);
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.legendaries_added", nodes), true);
        return SkillTreeManager.graph().isPresent() ? 1 : 0;
    }

    static int useDefaultWarning(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!GeneratedTree.defaultTreeExists()) {
            source.sendFailure(Component.translatable("command.celestialskilltree.tree_use_default_missing"));
            return 0;
        }
        source.sendFailure(Component.translatable("command.celestialskilltree.tree_use_default_warning"));
        return 0;
    }

    static int useDefault(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!GeneratedTree.defaultTreeExists()) {
            source.sendFailure(Component.translatable("command.celestialskilltree.tree_use_default_missing"));
            return 0;
        }
        ValidationReport report = GeneratedTree.switchToDefault(source.getServer());
        if (report.hasErrors()) {
            source.sendFailure(Component.translatable("command.celestialskilltree.tree_use_default_broken"));
            report.errors().stream().limit(MAX_LISTED_ERRORS).forEach(issue -> source.sendFailure(Component.literal(issue.toString())));
            return 0;
        }
        int nodes = SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0);
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.tree_use_default", nodes), true);
        return 1;
    }

    static int resetWarning(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.translatable("command.celestialskilltree.tree_reset_warning"));
        return 0;
    }

    static int reset(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!deleteTreeFolder(source)) {
            return 0;
        }
        GeneratedTree.generateFor(source.getServer());
        source.getServer().getPlayerList().getPlayers().forEach(SkillService::resync);
        int nodes = SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0);
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.tree_reset", nodes), true);
        return SkillTreeManager.graph().isPresent() ? 1 : 0;
    }

    private static boolean deleteTreeFolder(CommandSourceStack source) {
        Path folder = TreeFolder.folder();
        if (!Files.exists(folder)) {
            return true;
        }
        try {
            TreeFolder.backUp(folder).ifPresent(backup -> source.sendSuccess(() ->
                    Component.translatable("command.celestialskilltree.tree_reset.backup", copyable(backup)), true));
            deleteRecursively(folder);
            return true;
        } catch (IOException failure) {
            source.sendFailure(Component.literal(failure.getMessage() == null ? failure.toString() : failure.getMessage()));
            return false;
        }
    }

    private static void deleteRecursively(Path folder) throws IOException {
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static Component copyable(Path path) {
        return ComponentUtils.copyOnClickText(path.toAbsolutePath().normalize().toString());
    }

    static int showLimits(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        WorldSkillData data = WorldSkillData.of(source.getServer());
        TreeLimits limits = GeneratedTree.limits(source.getServer());
        Component size = limit(limits.skillsPerSector(), data.treeSize(), "size");
        Component rings = limit(limits.rings(), data.treeRings(), "rings");
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.tree_limits", size, rings, largestSector()), false);
        sizeWarnings(source);
        return 1;
    }

    private static Component limit(OptionalInt value, int world, String kind) {
        if (value.isEmpty()) {
            return Component.translatable("command.celestialskilltree.tree_limits.none");
        }
        String origin = world == WorldSkillData.NO_LIMIT ? "config" : "world";
        return Component.translatable("command.celestialskilltree.tree_limits." + kind + "." + origin, value.getAsInt());
    }

    static int setSize(CommandContext<CommandSourceStack> context, int size) {
        if (refusedByDefaultTree(context.getSource())) {
            return 0;
        }
        WorldSkillData.of(context.getSource().getServer()).setTreeSize(size);
        return redraw(context.getSource());
    }

    static int setRings(CommandContext<CommandSourceStack> context, int rings) {
        if (refusedByDefaultTree(context.getSource())) {
            return 0;
        }
        WorldSkillData.of(context.getSource().getServer()).setTreeRings(rings);
        return redraw(context.getSource());
    }

    private static boolean refusedByDefaultTree(CommandSourceStack source) {
        if (!GeneratedTree.usesDefault(source.getServer())) {
            return false;
        }
        String shown = TreeFolder.folder().toAbsolutePath().normalize().toString();
        source.sendFailure(Component.translatable("command.celestialskilltree.tree_file", shown));
        return true;
    }

    private static int redraw(CommandSourceStack source) {
        GeneratedTree.generateFor(source.getServer());
        source.getServer().getPlayerList().getPlayers().forEach(SkillService::resync);
        source.sendSuccess(() -> Component.translatable("command.celestialskilltree.tree_limits.changed", largestSector()), true);
        sizeWarnings(source);
        return SkillTreeManager.graph().isPresent() ? 1 : 0;
    }

    private static long largestSector() {
        return SkillTreeManager.graph().map(graph -> graph.sectors().stream()
                .filter(sector -> sector.root() != null && graph.contains(sector.root()))
                .mapToLong(sector -> graph.nodes().values().stream()
                        .filter(node -> node.sector().equals(sector.id()) && node.type() != NodeType.PORTAL).count())
                .max().orElse(0)).orElse(0L);
    }

    private static void sizeWarnings(CommandSourceStack source) {
        SkillTreeManager.lastReport().warnings().stream().filter(issue -> issue.source().equals(TreeGenerator.SIZE_SOURCE))
                .forEach(issue -> source.sendSuccess(() -> Component.literal(issue.message()).withStyle(ChatFormatting.YELLOW), false));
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
        writeFullReport(source, readErrors, report);
        integrations(source);
        return report.hasErrors() || !readErrors.isEmpty() ? 0 : 1;
    }

    private static void writeFullReport(CommandSourceStack source, List<String> readErrors, ValidationReport report) {
        List<String> lines = Stream.of(readErrors.stream(), report.errors().stream().map(ValidationReport.Issue::toString),
                report.warnings().stream().map(ValidationReport.Issue::toString)).flatMap(Function.identity()).toList();
        if (lines.isEmpty()) {
            return;
        }
        Path file = source.getServer().getWorldPath(LevelResource.ROOT).resolve(CelestialSkillTree.MODID).resolve(REPORT_FILE);
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines);
            source.sendSuccess(() -> Component.translatable("command.celestialskilltree.validate.file", lines.size(), copyable(file)), false);
        } catch (IOException failure) {
            source.sendFailure(Component.translatable("command.celestialskilltree.validate.file_failed", failure.toString()));
        }
    }
}
