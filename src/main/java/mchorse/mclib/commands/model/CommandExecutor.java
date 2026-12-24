package mchorse.mclib.commands.model;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

@FunctionalInterface
public interface CommandExecutor
{
    int execute(CommandContext context) throws CommandSyntaxException;
}
