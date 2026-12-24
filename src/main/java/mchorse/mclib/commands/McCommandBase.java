package mchorse.mclib.commands;

import mchorse.mclib.commands.model.CommandSpec;
import mchorse.mclib.commands.utils.L10n;

/** Declarative command base. Parsing and execution belong to Brigadier. */
public abstract class McCommandBase
{
    public abstract String getName();
    public abstract L10n getL10n();
    public abstract String getDescriptionKey();

    /** Override explicitly for commands requiring a different permission level. */
    protected int getPermissionLevel()
    {
        return 4;
    }

    protected abstract void configure(CommandSpec.Builder builder);

    public final CommandSpec toSpec()
    {
        CommandSpec.Builder builder = CommandSpec.named(this.getName())
            .description(this.getDescriptionKey())
            .permission(this.getPermissionLevel());
        this.configure(builder);
        return builder.build();
    }
}
