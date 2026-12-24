package mchorse.mclib.commands;

import mchorse.mclib.commands.model.CommandSpec;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Composes child declarations without parsing or dispatching arguments. */
public abstract class SubCommandBase extends McCommandBase
{
    private final Map<String, McCommandBase> subcommands = new LinkedHashMap<>();

    protected final void add(McCommandBase child)
    {
        Objects.requireNonNull(child, "child");
        if (child == this || child instanceof SubCommandBase && ((SubCommandBase) child).contains(this))
            throw new IllegalArgumentException("Cyclic command declaration");
        if (this.subcommands.putIfAbsent(child.getName(), child) != null)
            throw new IllegalArgumentException("Duplicate subcommand: " + child.getName());
    }

    private boolean contains(McCommandBase target)
    {
        for (McCommandBase child : this.subcommands.values())
            if (child == target || child instanceof SubCommandBase && ((SubCommandBase) child).contains(target))
                return true;
        return false;
    }

    @Override
    protected final void configure(CommandSpec.Builder builder)
    {
        this.configureGroup(builder);
        for (McCommandBase child : this.subcommands.values())
            builder.add(child.toSpec());
    }

    protected void configureGroup(CommandSpec.Builder builder)
    {}
}
