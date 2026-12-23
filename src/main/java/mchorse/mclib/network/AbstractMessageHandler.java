package mchorse.mclib.network;

import net.minecraft.entity.player.ServerPlayerEntity;

/** Handlers are invoked on the receiving game thread by AbstractDispatcher. */
/** Original implementation by Ernio (Ernest Sadowski); adapted for Forge 1.16.5. */
public abstract class AbstractMessageHandler<T extends IMcLibMessage>
{
    public abstract IMcLibMessage handleClientMessage(T message);
    public IMcLibMessage handleClientMessage(T message, net.minecraft.network.NetworkManager connection) { return handleClientMessage(message); }
    public abstract IMcLibMessage handleServerMessage(ServerPlayerEntity player, T message);
}
