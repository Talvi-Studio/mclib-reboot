package mchorse.mclib.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * This class passes operation from Netty to Minecraft (Client) Thread. Also
 * prevents the server-side message handling method from appearing in client
 * message handler classes.
 *
 * @author Ernio (Ernest Sadowski)
 */
public abstract class ClientMessageHandler<T extends IMcLibMessage> extends AbstractMessageHandler<T>
{
    @OnlyIn(Dist.CLIENT)
    public abstract void run(final ClientPlayerEntity player, final T message);

    @Override
    @OnlyIn(Dist.CLIENT)
    public IMcLibMessage handleClientMessage(final T message)
    {
        ClientPlayerEntity player = Minecraft.getInstance().player;
        if (player != null)
        {
            this.run(player, message);
        }

        return null;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public IMcLibMessage handleClientMessage(T message, net.minecraft.network.NetworkManager connection)
    {
        ClientPlayerEntity player = Minecraft.getInstance().player;
        if (player != null && player.connection.getConnection() == connection) return handleClientMessage(message);
        return null;
    }

    @Override
    public final IMcLibMessage handleServerMessage(final ServerPlayerEntity player, final T message)
    {
        return null;
    }
}