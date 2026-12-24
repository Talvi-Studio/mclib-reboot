package mchorse.mclib.commands.config;

import mchorse.mclib.McLib;
import mchorse.mclib.commands.McCommandBase;
import mchorse.mclib.commands.model.ArgumentSpec;
import mchorse.mclib.commands.model.Arguments;
import mchorse.mclib.commands.utils.L10n;
import mchorse.mclib.config.Config;
import mchorse.mclib.config.values.Value;
import mchorse.mclib.config.values.GenericBaseValue;
import mchorse.mclib.config.values.IServerValue;
import java.util.Locale;

public abstract class SubCommandConfigBase extends McCommandBase
{
    @Override public L10n getL10n() { return McLib.l10n; }

    private static final int MAX_SUGGESTIONS = 100;
    private static final int MAX_VISITS = 4096;

    protected ArgumentSpec<String> configId(boolean writable)
    {
        return Arguments.word("id").suggests((context, builder) -> {
            if (!context.getSource().hasPermission(4)) return builder.buildFuture();
            String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
            int[] budget = {MAX_VISITS, MAX_SUGGESTIONS};
            int depth = mchorse.mclib.network.NetworkConfig.TREE_DEPTH.get();
            for (Config config : McLib.proxy.configs.modules.values())
            {
                if (budget[0]-- <= 0 || budget[1] <= 0) break;
                if (!SubCommandConfig.validSegment(config.id) || writable && config.file == null) continue;
                if (!matchesBranch(config.id, prefix)) continue;
                for (Value category : config.values.values())
                {
                    if (budget[0] <= 0 || budget[1] <= 0) break;
                    suggest(category, config.id, prefix, writable, 1, depth, budget, builder);
                }
            }
            return builder.buildFuture();
        });
    }

    private static boolean matchesBranch(String path, String prefix)
    {
        String lower = path.toLowerCase(Locale.ROOT);
        return lower.startsWith(prefix) || prefix.startsWith(lower + ".");
    }

    private static void suggest(Value value, String parent, String prefix, boolean writable,
        int depth, int maxDepth, int[] budget, com.mojang.brigadier.suggestion.SuggestionsBuilder builder)
    {
        if (budget[0]-- <= 0 || budget[1] <= 0 || depth > maxDepth) return;
        if (!SubCommandConfig.validSegment(value.id) || value.isClientSide()) return;
        String path = parent + "." + value.id;
        if (!matchesBranch(path, prefix)) return;
        if (depth >= 2 && path.toLowerCase(Locale.ROOT).startsWith(prefix)
            && (!writable || value instanceof IServerValue && value instanceof GenericBaseValue))
        {
            builder.suggest(path);
            budget[1]--;
        }
        if (depth >= maxDepth) return;
        for (Value child : value.getSubValues())
        {
            if (budget[0] <= 0 || budget[1] <= 0) break;
            suggest(child, path, prefix, writable, depth + 1, maxDepth, budget, builder);
        }
    }
}
