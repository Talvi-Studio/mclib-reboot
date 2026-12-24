package mchorse.mclib.commands.model;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.CommandSource;

@FunctionalInterface
public interface ArgumentResolver<T>
{
    T resolve(CommandContext<CommandSource> context, String name) throws CommandSyntaxException;
}
