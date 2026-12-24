package mchorse.mclib.commands.config;

import mchorse.mclib.McLib;
import mchorse.mclib.commands.model.Arguments;
import mchorse.mclib.commands.model.CommandSpec;
import mchorse.mclib.config.Config;
import mchorse.mclib.config.ConfigUpdateService;
import mchorse.mclib.config.values.*;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

public class SubCommandConfigSet extends SubCommandConfigBase
{
    @Override public String getName() { return "set"; }
    @Override public String getDescriptionKey() { return "mclib.commands.mclib.config.set"; }

    @Override protected void configure(CommandSpec.Builder builder)
    {
        builder.argument(configId(true)).argument(Arguments.greedyString("value")).executes(context -> {
            String id = context.getString("id");
            String input = context.getString("value");
            Value value = SubCommandConfig.get(id);
            Config config = McLib.proxy.configs.modules.get(id.substring(0, id.indexOf('.')));
            if (!(value instanceof GenericBaseValue) || !(value instanceof IServerValue) || config.file == null)
                throw new SimpleCommandExceptionType(getL10n().error("config.invalid_id", id)).create();
            GenericBaseValue<?> live = (GenericBaseValue<?>) value;
            synchronized (config)
            {
                try (ConfigUpdateService.Transaction transaction = ConfigUpdateService.begin(config))
                {
                ConfigUpdateService.Change change = transaction.stage(live);
                GenericBaseValue<?> candidate = change.candidate();
                try
                {
                    if (!((IServerValue) candidate).parseFromCommand(input)) throw new IllegalArgumentException("Invalid value");
                    live.validateNetworkValue(candidate);
                }
                catch (IllegalArgumentException e)
                {
                    throw new SimpleCommandExceptionType(getL10n().error("config.invalid_format", input, id)).create();
                }
                try {
                    transaction.commit();
                } catch (ConfigUpdateService.PersistenceException failure) {
                    McLib.LOGGER.error("Config persistence failed: " + config.id, failure);
                    String key = config.isTransactionQuarantined() ? "config.recovery_required" : "config.save_failed";
                    throw new SimpleCommandExceptionType(getL10n().error(key, id)).create();
                }
                }
            }
            ConfigUpdateService.synchronize(config, context.getServer());
            getL10n().info(context.getSource(), "config.set", id, live.toString());
            return 1;
        });
    }
}
