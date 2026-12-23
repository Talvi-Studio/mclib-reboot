package mchorse.mclib.network.mclib.server;

import mchorse.mclib.McLib;
import mchorse.mclib.config.Config;
import mchorse.mclib.config.ConfigManager;
import mchorse.mclib.network.ServerMessageHandler;
import mchorse.mclib.network.mclib.common.PacketConfigUpdate;
import mchorse.mclib.utils.OpHelper;
import net.minecraft.entity.player.ServerPlayerEntity;

public class ServerHandlerConfig extends ServerMessageHandler<PacketConfigUpdate>
{
    @Override
    public void run(ServerPlayerEntity player, PacketConfigUpdate message)
    {
        if (!OpHelper.isPlayerOp(player))
        {
            return;
        }

        Config present = message.apply(McLib.proxy.configs.modules);
        if (present.hasSyncable()) {
            ConfigManager.synchronizeConfig(present.filterSyncable(), player.getServer(), null);
        }
    }
}
