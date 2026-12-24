package mchorse.mclib.commands.model;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.*;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.command.CommandSource;
import java.util.*;
import java.util.function.Predicate;

/** Compiles immutable command specifications into native Brigadier nodes. */
public final class BrigadierBridge
{
    private BrigadierBridge() {}

    public static LiteralCommandNode<CommandSource> register(
        CommandDispatcher<CommandSource> dispatcher, CommandSpec spec)
    {
        Objects.requireNonNull(dispatcher);
        Objects.requireNonNull(spec);
        if (dispatcher.getRoot().getChild(spec.getName()) != null)
            throw new IllegalArgumentException("Command already registered: " + spec.getName());
        long[] budget = {0};
        checkBudget(spec, 1, budget);
        checkHelpBudget(spec, budget);
        checkTypes(spec);
        Set<String> names = new LinkedHashSet<>();
        names.add(spec.getName());
        names.addAll(spec.getAliases());
        String helpName = spec.getName() + ":help";
        if (!names.add(helpName)) throw new IllegalArgumentException("Reserved help root: " + helpName);
        for (String name : names)
            if (dispatcher.getRoot().getChild(name) != null)
                throw new IllegalArgumentException("Command already registered: " + name);
        LiteralArgumentBuilder<CommandSource> main = build(spec, source -> true, "", spec.getName());
        List<LiteralArgumentBuilder<CommandSource>> aliases = new ArrayList<>();
        for (String alias : spec.getAliases()) aliases.add(build(spec, source -> true, "", alias));
        LiteralArgumentBuilder<CommandSource> help = helpTree(spec, source -> true, "/" + spec.getName(), helpName);
        LiteralCommandNode<CommandSource> result = dispatcher.register(main);
        for (LiteralArgumentBuilder<CommandSource> alias : aliases) dispatcher.register(alias);
        dispatcher.register(help);
        return result;
    }

    private static void checkTypes(CommandSpec spec)
    {
        for (ArgumentSpec<?> arg : spec.getArguments())
            if (!net.minecraft.command.arguments.ArgumentTypes.isTypeRegistered(arg.getType()))
                throw new IllegalArgumentException("Unregistered Minecraft argument serializer: "
                    + spec.getName() + "/" + arg.getName() + " (" + arg.getType().getClass().getName() + ")");
        for (CommandSpec child : spec.getChildren()) checkTypes(child);
    }

    private static void checkBudget(CommandSpec spec, long multiplier, long[] total)
    {
        long copies = multiplier * (1L + spec.getAliases().size());
        HelpMode mode = spec.getHelpMode();
        if (mode == HelpMode.AUTO) mode = spec.getArguments().isEmpty() ? HelpMode.BOTH : HelpMode.DISABLED;
        int localHelp = mode == HelpMode.BOTH ? 6 : mode == HelpMode.DISABLED ? 0 : 3;
        if (copies > 4096) throw new IllegalArgumentException("Command tree exceeds registration budget");
        consumeBudget(total, copies * (1L + spec.getArguments().size() + localHelp));
        for (CommandSpec child : spec.getChildren()) checkBudget(child, copies, total);
    }

    private static void checkHelpBudget(CommandSpec spec, long[] total)
    {
        consumeBudget(total, 3);
        for (CommandSpec child : spec.getChildren()) checkHelpBudget(child, total);
    }

    private static void consumeBudget(long[] total, long count)
    {
        if (count > 4096 - total[0])
            throw new IllegalArgumentException("Command tree exceeds registration budget");
        total[0] += count;
    }

    private static LiteralArgumentBuilder<CommandSource> build(CommandSpec spec,
        Predicate<CommandSource> parent, String prefix, String literal)
    {
        Predicate<CommandSource> allowed = parent.and(spec::canUse);
        LiteralArgumentBuilder<CommandSource> root = LiteralArgumentBuilder.literal(literal);
        root.requires(allowed);
        String path = prefix + "/" + literal;
        if (!prefix.isEmpty()) path = prefix + " " + literal;
        Set<String> occupied = new HashSet<>();
        for (CommandSpec child : spec.getChildren())
        {
            if (!occupied.add(child.getName())) throw new IllegalArgumentException("Duplicate literal: " + child.getName());
            root.then(build(child, allowed, path, child.getName()));
            for (String alias : child.getAliases())
            {
                if (!occupied.add(alias)) throw new IllegalArgumentException("Duplicate literal: " + alias);
                root.then(build(child, allowed, path, alias));
            }
        }
        HelpMode mode = spec.getHelpMode();
        if (mode == HelpMode.AUTO) mode = spec.getArguments().isEmpty() ? HelpMode.BOTH : HelpMode.DISABLED;
        for (String alias : new String[] {"help", "-h"})
        {
            if (mode == HelpMode.DISABLED || (mode == HelpMode.SHORT && alias.equals("help")) || (mode == HelpMode.LONG && alias.equals("-h"))) continue;
            if (!occupied.add(alias)) throw new IllegalArgumentException("Reserved help literal: " + alias);
            if (!spec.getArguments().isEmpty()) throw new IllegalArgumentException("Local help conflicts with positional arguments; use independent help");
            root.then(helpLeaf(spec, path, allowed, alias));
        }
        if (spec.getExecutor() != null)
        {
            for (ArgumentSpec<?> arg : spec.getArguments())
                if (arg.isOptional() && !arg.isValid(arg.getDefaultValue()))
                    throw new IllegalArgumentException("Invalid default for argument: " + arg.getName());
            attach(root, spec, allowed, 0);
        }
        return root;
    }

    private static LiteralArgumentBuilder<CommandSource> helpLeaf(CommandSpec spec, String path,
        Predicate<CommandSource> allowed, String literal)
    {
        LiteralArgumentBuilder<CommandSource> node = LiteralArgumentBuilder.literal(literal);
        node.requires(allowed);
        node.executes(c -> CommandHelp.send(spec, path, allowed, c.getSource(), 1));
        LiteralArgumentBuilder<CommandSource> page = LiteralArgumentBuilder.literal("page");
        page.then(RequiredArgumentBuilder.<CommandSource, Integer>argument("number", IntegerArgumentType.integer(1))
            .executes(c -> CommandHelp.send(spec, path, allowed, c.getSource(), IntegerArgumentType.getInteger(c, "number"))));
        node.then(page);
        return node;
    }

    private static LiteralArgumentBuilder<CommandSource> helpTree(CommandSpec spec, Predicate<CommandSource> parent,
        String path, String literal)
    {
        Predicate<CommandSource> allowed = parent.and(spec::canUse);
        LiteralArgumentBuilder<CommandSource> node = helpLeaf(spec, path, allowed, literal);
        for (CommandSpec child : spec.getChildren())
        {
            if (child.getName().equals("page")) throw new IllegalArgumentException("Reserved independent help literal: page");
            node.then(helpTree(child, allowed, path + " " + child.getName(), child.getName()));
        }
        return node;
    }

    private static void attach(ArgumentBuilder<CommandSource, ?> node, CommandSpec spec,
        Predicate<CommandSource> allowed, int index)
    {
        List<ArgumentSpec<?>> args = spec.getArguments();
        if (index == args.size() || args.get(index).isOptional())
            node.executes(context -> execute(spec, allowed, context, index));
        if (index < args.size())
            node.then(argument(args.get(index), spec, allowed, index));
    }

    private static RequiredArgumentBuilder<CommandSource, ?> argument(ArgumentSpec<?> arg,
        CommandSpec spec, Predicate<CommandSource> allowed, int index)
    {
        RequiredArgumentBuilder<CommandSource, ?> node = RequiredArgumentBuilder.argument(arg.getName(), arg.getType());
        node.requires(allowed);
        if (arg.getSuggestions() != null) node.suggests(arg.getSuggestions());
        attach(node, spec, allowed, index + 1);
        return node;
    }

    private static int execute(CommandSpec spec, Predicate<CommandSource> allowed,
        com.mojang.brigadier.context.CommandContext<CommandSource> context, int supplied)
        throws CommandSyntaxException
    {
        try
        {
        if (!allowed.test(context.getSource()))
            throw new SimpleCommandExceptionType(new TranslationTextComponent("mclib.command.error.permission")).create();
        Map<String, Object> values = new LinkedHashMap<>();
        List<ArgumentSpec<?>> args = spec.getArguments();
        for (int i = 0; i < args.size(); i++)
        {
            ArgumentSpec<?> arg = args.get(i);
            Object value = i < supplied ? arg.resolve(context) : arg.getDefaultValue();
            if (!arg.isValid(value))
                throw new SimpleCommandExceptionType(new TranslationTextComponent("mclib.command.error.argument", arg.getName())).create();
            values.put(arg.getName(), value);
        }
        return spec.getExecutor().execute(new CommandContext(context.getSource(), values, context));
        }
        catch (CommandSyntaxException e) { throw e; }
        catch (RuntimeException e)
        {
            org.apache.logging.log4j.LogManager.getLogger("McLib/Commands")
                .error("Unexpected command failure in {}", spec.getName(), e);
            throw new SimpleCommandExceptionType(new TranslationTextComponent("mclib.command.error.internal")).create();
        }
    }

}
