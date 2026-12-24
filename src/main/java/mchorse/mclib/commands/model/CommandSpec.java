package mchorse.mclib.commands.model;

import net.minecraft.command.CommandSource;
import java.util.*;
import java.util.function.Predicate;

/** Immutable command metadata. Registration and execution are handled by the adapter. */
public final class CommandSpec
{
    private final String name;
    private final List<String> aliases;
    private final HelpMode helpMode;
    private final String description;
    private final List<CommandSpec> children;
    private final Predicate<CommandSource> requirement;
    private final List<ArgumentSpec<?>> arguments;
    private final CommandExecutor executor;

    private CommandSpec(Builder builder)
    {
        this.name = builder.name;
        this.aliases = Collections.unmodifiableList(new ArrayList<>(builder.aliases));
        this.helpMode = builder.helpMode;
        this.description = builder.description;
        this.children = Collections.unmodifiableList(new ArrayList<>(builder.children.values()));
        this.requirement = builder.requirement;
        this.arguments = Collections.unmodifiableList(new ArrayList<>(builder.arguments.values()));
        this.executor = builder.executor;
    }

    private int depth()
    {
        int depth = 1;
        for (CommandSpec child : children) depth = Math.max(depth, 1 + child.depth());
        return depth;
    }

    public static Builder named(String name) { return new Builder(name); }
    public List<String> getAliases() { return aliases; }
    public HelpMode getHelpMode() { return helpMode; }
    public String getName() { return this.name; }
    public String getDescription() { return this.description; }
    public List<CommandSpec> getChildren() { return this.children; }
    public boolean canUse(CommandSource source) { return this.requirement.test(source); }

    public List<ArgumentSpec<?>> getArguments() { return arguments; }
    public CommandExecutor getExecutor() { return executor; }

    public static final class Builder
    {
        private final String name;
        private String description = "";
        private final Set<String> aliases = new LinkedHashSet<>();
        private HelpMode helpMode = HelpMode.AUTO;
        private final Map<String, CommandSpec> children = new LinkedHashMap<>();
        private final Map<String, ArgumentSpec<?>> arguments = new LinkedHashMap<>();
        private CommandExecutor executor;
        private Predicate<CommandSource> requirement = source -> true;

        private Builder(String name)
        {
            if (name == null || !name.matches("[a-z0-9_:.\\-]+"))
                throw new IllegalArgumentException("Invalid command literal: " + name);
            this.name = name;
        }

        public Builder alias(String alias)
        {
            if (alias == null || !alias.matches("[a-z0-9_:.\\-]+") || alias.equals(name) || !aliases.add(alias))
                throw new IllegalArgumentException("Invalid or duplicate alias: " + alias);
            return this;
        }

        public Builder help(HelpMode mode)
        {
            this.helpMode = Objects.requireNonNull(mode);
            return this;
        }

        public Builder description(String translationKey)
        {
            this.description = Objects.requireNonNull(translationKey);
            return this;
        }

        public Builder requires(Predicate<CommandSource> predicate)
        {
            this.requirement = this.requirement.and(Objects.requireNonNull(predicate));
            return this;
        }

        public Builder permission(int level)
        {
            if (level < 0 || level > 4) throw new IllegalArgumentException("Invalid permission level");
            return this.requires(source -> source.hasPermission(level));
        }

        public Builder add(CommandSpec child)
        {
            Objects.requireNonNull(child);
            if (this.children.putIfAbsent(child.name, child) != null)
                throw new IllegalArgumentException("Duplicate subcommand: " + child.name);
            return this;
        }

        public Builder argument(ArgumentSpec<?> argument)
        {
            Objects.requireNonNull(argument);
            for (ArgumentSpec<?> previous : arguments.values())
            {
                if (previous.isTerminal()) throw new IllegalArgumentException("Argument after terminal argument");
                if (previous.isOptional() && !argument.isOptional())
                    throw new IllegalArgumentException("Required argument after optional argument");
            }
            if (arguments.putIfAbsent(argument.getName(), argument) != null)
                throw new IllegalArgumentException("Duplicate argument: " + argument.getName());
            return this;
        }

        public Builder executes(CommandExecutor executor)
        {
            this.executor = Objects.requireNonNull(executor);
            return this;
        }

        public CommandSpec build()
        {
            if (!arguments.isEmpty() && executor == null)
                throw new IllegalStateException("Arguments require an executor");
            if (!arguments.isEmpty() && !children.isEmpty())
                throw new IllegalStateException("Use separate subcommands for positional arguments");
            if (executor == null && children.isEmpty())
                throw new IllegalStateException("Command requires an executor or subcommands");
            if (arguments.size() > 32) throw new IllegalStateException("Too many positional arguments");
            for (CommandSpec child : children.values())
                if (child.depth() >= 32) throw new IllegalStateException("Command nesting exceeds 32 levels");
            return new CommandSpec(this);
        }
    }
}
