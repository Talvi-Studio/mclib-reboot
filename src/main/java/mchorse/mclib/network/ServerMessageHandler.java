package mchorse.mclib.network;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * This class passes operation from Netty to Minecraft (Server) Thread. This
 * class will prevent the client-side message handling method from appearing in
 * server message handler classes.
 *
 * @author Ernio (Ernest Sadowski)
 */
public abstract class ServerMessageHandler<T extends IMcLibMessage> extends AbstractMessageHandler<T>
{
    public abstract void run(final ServerPlayerEntity player, final T message);

    @Override
    public IMcLibMessage handleServerMessage(final ServerPlayerEntity player, final T message)
    {
        this.run(player, message);

        return null;
    }

    @Override
    public final IMcLibMessage handleClientMessage(final T message)
    {
        return null;
    }

    /**
     * Safe way to get a tile entity on the server without exposing code 
     * to ACG (Arbitrary Chunk Generation) exploit (thanks to Paul Fulham)
     */
    protected TileEntity getTE(ServerPlayerEntity player, BlockPos pos)
    {
        World world = player.getCommandSenderWorld();

        if (world.isLoaded(pos))
        {
            return world.getBlockEntity(pos);
        }

        return null;
    }
}