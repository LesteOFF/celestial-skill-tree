package dev.lesteoff.celestialskilltree.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import net.minecraft.commands.CommandSourceStack;

public final class EditorCommands {
    private EditorCommands() {
    }

    static int toggle(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return EditorSessions.toggle(context.getSource().getPlayerOrException()) ? 1 : 0;
    }
}
