package mchorse.mclib.commands.config;

import mchorse.mclib.commands.model.CommandSpec;
import mchorse.mclib.config.values.Value;

public class SubCommandConfigPrint extends SubCommandConfigBase
{
    @Override public String getName() { return "print"; }
    @Override public String getDescriptionKey() { return "mclib.commands.mclib.config.print"; }

    @Override protected void configure(CommandSpec.Builder builder)
    {
        builder.argument(configId(false)).executes(context -> {
            String id = context.getString("id");
            Value value = SubCommandConfig.get(id);
            getL10n().info(context.getSource(), "config.print", id, value.toString());
            return 1;
        });
    }
}
