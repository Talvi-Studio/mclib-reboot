package mchorse.mclib.commands.model;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.command.CommandSource;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import java.util.function.Predicate;
import java.util.*;
import net.minecraft.util.text.ITextComponent;

/** Permission-filtered help derived from command metadata. */
public final class CommandHelp
{
    private CommandHelp() {}

    public static String syntax(CommandSpec spec, String path)
    {
        StringBuilder result = new StringBuilder(path);
        for (ArgumentSpec<?> arg : spec.getArguments())
            result.append(' ').append(arg.isOptional() ? '[' : '<')
                .append(arg.getName()).append(arg.isOptional() ? ']' : '>');
        return result.toString();
    }

    static int send(CommandSpec spec, String path, Predicate<CommandSource> allowed,
        CommandSource source, int page) throws CommandSyntaxException
    {
        if (!allowed.test(source))
            throw new SimpleCommandExceptionType(new TranslationTextComponent("mclib.command.error.permission")).create();
        List<ITextComponent> lines = new ArrayList<>();
        lines.add(new StringTextComponent(spec.getExecutor() == null ? path + " (command group)" : syntax(spec, path)));
        if (!spec.getDescription().isEmpty())
            lines.add(new TranslationTextComponent(spec.getDescription()));
        for (ArgumentSpec<?> arg : spec.getArguments())
        {
            String detail = arg.getName() + ": " + arg.getValueClass().getSimpleName();
            if (arg.getType() instanceof IntegerArgumentType)
            {
                IntegerArgumentType range = (IntegerArgumentType) arg.getType();
                detail += " (" + range.getMinimum() + ".." + range.getMaximum() + ")";
            }
            else if (arg.getType() instanceof DoubleArgumentType)
            {
                DoubleArgumentType range = (DoubleArgumentType) arg.getType();
                detail += " (" + range.getMinimum() + ".." + range.getMaximum() + ")";
            }
            if (arg.isOptional()) detail += " = " + String.valueOf(arg.getDefaultValue());
            lines.add(new StringTextComponent(detail));
            if (!arg.getDescription().isEmpty())
                lines.add(new TranslationTextComponent(arg.getDescription()));
        }
        int visible = 0;
        for (CommandSpec child : spec.getChildren())
        {
            if (!child.canUse(source)) continue;
            lines.add(new StringTextComponent(child.getExecutor() == null ? path + " " + child.getName() + " (command group)" : syntax(child, path + " " + child.getName())));
            if (!child.getDescription().isEmpty())
                lines.add(new TranslationTextComponent(child.getDescription()));
            visible++;
        }
        int pages = Math.max(1, (lines.size() + 9) / 10);
        if (page < 1 || page > pages)
            throw new SimpleCommandExceptionType(new TranslationTextComponent("mclib.command.error.page", page)).create();
        source.sendSuccess(new TranslationTextComponent("mclib.command.help.page", page, pages), false);
        for (int i = (page - 1) * 10; i < Math.min(page * 10, lines.size()); i++)
            source.sendSuccess(lines.get(i), false);
        return Math.max(1, visible);
    }
}
