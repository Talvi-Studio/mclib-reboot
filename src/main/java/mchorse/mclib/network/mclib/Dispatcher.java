package mchorse.mclib.network.mclib;

import mchorse.mclib.McLib;
import mchorse.mclib.network.AbstractDispatcher;
import mchorse.mclib.network.PacketPolicy;
import mchorse.mclib.network.mclib.client.ClientHandlerAnswer;
import mchorse.mclib.network.mclib.client.ClientHandlerBoolean;
import mchorse.mclib.network.mclib.client.ClientHandlerConfig;
import mchorse.mclib.network.mclib.client.ClientHandlerConfirm;
import mchorse.mclib.network.mclib.common.PacketAnswer;
import mchorse.mclib.network.mclib.common.PacketBoolean;
import mchorse.mclib.network.mclib.common.PacketConfig;
import mchorse.mclib.network.mclib.common.PacketConfigUpdate;
import mchorse.mclib.network.mclib.common.PacketConfirmRequest;
import mchorse.mclib.network.mclib.common.PacketConfirmResponse;
import mchorse.mclib.network.mclib.common.PacketDropItem;
import mchorse.mclib.network.mclib.common.PacketRequestConfigs;
import mchorse.mclib.network.mclib.common.PacketRequestPermission;
import mchorse.mclib.network.mclib.server.ServerHandlerConfig;
import mchorse.mclib.network.mclib.server.ServerHandlerConfirm;
import mchorse.mclib.network.mclib.server.ServerHandlerDropItem;
import mchorse.mclib.network.mclib.server.ServerHandlerPermissionRequest;
import mchorse.mclib.network.mclib.server.ServerHandlerRequestConfigs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import mchorse.mclib.network.IMcLibMessage;

public class Dispatcher
{
    public static final AbstractDispatcher DISPATCHER = new AbstractDispatcher(McLib.MOD_ID, "main", "6")
    {
        @Override
        public void register()
        {
            register(PacketDropItem.class, PacketDropItem::new, ServerHandlerDropItem::new, null);
            register(PacketRequestConfigs.class, PacketRequestConfigs::new, ServerHandlerRequestConfigs::new, null);
            register(PacketConfig.class, PacketConfig::new, null, ClientHandlerConfig::new);
            register(PacketConfigUpdate.class, PacketConfigUpdate::new, ServerHandlerConfig::new, null);
            register(PacketConfirmRequest.class, PacketConfirmRequest::new, null, ClientHandlerConfirm::new, new PacketPolicy(65536,40,80));
            register(PacketConfirmResponse.class, PacketConfirmResponse::new, ServerHandlerConfirm::new, null, new PacketPolicy(17,40,80));
            register(PacketAnswer.class, PacketAnswer::new, null, ClientHandlerAnswer::new);
            register(PacketBoolean.class, PacketBoolean::new, null, ClientHandlerBoolean::new, new PacketPolicy(5,40,80));
            register(PacketRequestPermission.class, PacketRequestPermission::new, ServerHandlerPermissionRequest::new, null);
        }
    };

    /**
     * Send message to players who are tracking given entity
     */
    public static void sendToTracked(Entity entity, IMcLibMessage message)
    {
        DISPATCHER.sendToTracked(entity, message);
    }

    /**
     * Send message to given player
     */
    public static void sendTo(IMcLibMessage message, ServerPlayerEntity player)
    {
        DISPATCHER.sendTo(message, player);
    }

    /**
     * Send message to the server
     */
    public static void sendToServer(IMcLibMessage message)
    {
        DISPATCHER.sendToServer(message);
    }

    /**
     * Register all the networking messages and message handlers
     */
    public static void register()
    {
        DISPATCHER.register();
    }
}