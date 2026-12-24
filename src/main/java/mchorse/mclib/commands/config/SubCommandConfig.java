package mchorse.mclib.commands.config;

import mchorse.mclib.McLib;
import mchorse.mclib.commands.SubCommandBase;
import mchorse.mclib.commands.utils.L10n;
import mchorse.mclib.config.Config;
import mchorse.mclib.config.values.Value;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

public class SubCommandConfig extends SubCommandBase
{
    public static Value get(String id) throws CommandSyntaxException
    {
        if (id != null && id.length() <= 16704)
        {
            String[] parts = id.split("\\.", -1);
            if (parts.length >= 3 && parts.length - 1 <= mchorse.mclib.network.NetworkConfig.TREE_DEPTH.get())
            {
                boolean valid = true;
                for (String part : parts) if (!validSegment(part)) valid = false;
                if (valid)
                {
                    Config config = McLib.proxy.configs.modules.get(parts[0]);
                    Value value = config == null ? null : config.values.get(parts[1]);
                    for (int i = 2; i < parts.length && value != null; i++)
                    {
                        if (value.isClientSide()) { value = null; break; }
                        value = value.getSubValue(parts[i]);
                    }
                    if (value != null && !value.isClientSide()) return value;
                }
            }
        }
        throw new SimpleCommandExceptionType(McLib.l10n.error("config.invalid_id", id)).create();
    }

    static boolean validSegment(String segment)
    {
        return segment != null && !segment.isEmpty() && segment.length() <= 256
            && segment.matches("[A-Za-z0-9_+\\-]+");
    }

    public SubCommandConfig()
    {
        this.add(new SubCommandConfigPrint());
        this.add(new SubCommandConfigSet());
    }

    @Override public String getName() { return "config"; }
    @Override public String getDescriptionKey() { return "mclib.commands.mclib.config.help"; }
    @Override public L10n getL10n() { return McLib.l10n; }
}
