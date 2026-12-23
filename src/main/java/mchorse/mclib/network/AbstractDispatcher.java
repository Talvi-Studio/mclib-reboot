package mchorse.mclib.network;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/** Original implementation by Ernio (Ernest Sadowski); adapted for Forge 1.16.5. */
public abstract class AbstractDispatcher
{
    public static final String PROTOCOL_VERSION = "5";
    private final SimpleChannel dispatcher;
    private int nextPacketID;

    public AbstractDispatcher(String modID)
    {
        this(modID, "main", PROTOCOL_VERSION);
    }

    public AbstractDispatcher(String modID, String channel, String protocol)
    {
        if (protocol == null || protocol.isEmpty() || NetworkRegistry.ABSENT.equals(protocol) || NetworkRegistry.ACCEPTVANILLA.equals(protocol)) throw new IllegalArgumentException("Invalid protocol");
        this.dispatcher = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(modID, channel), () -> protocol,
            protocol::equals, protocol::equals);
    }

    public SimpleChannel get() { return this.dispatcher; }
    public abstract void register();

    public void sendToTracked(Entity entity, IMcLibMessage message)
    {
        this.dispatcher.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }
    public void sendTo(IMcLibMessage message, ServerPlayerEntity player)
    {
        this.dispatcher.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
    public void sendToAll(IMcLibMessage message)
    {
        this.dispatcher.send(PacketDistributor.ALL.noArg(), message);
    }
    public void sendToAllAround(IMcLibMessage message, PacketDistributor.TargetPoint point)
    {
        this.dispatcher.send(PacketDistributor.NEAR.with(() -> point), message);
    }
    public void sendToServer(IMcLibMessage message)
    {
        this.dispatcher.sendToServer(message);
    }

    /** A null handler means that direction is forbidden. */
    public <T extends DeferredMessage> void register(Class<T> type, Supplier<T> factory,
        Supplier<? extends AbstractMessageHandler<T>> server,
        Supplier<? extends AbstractMessageHandler<T>> client)
    {
        register(type, factory, server, client, PacketPolicy.DEFAULT);
    }

    public <T extends DeferredMessage> void register(Class<T> type, Supplier<T> factory,
        Supplier<? extends AbstractMessageHandler<T>> server,
        Supplier<? extends AbstractMessageHandler<T>> client, PacketPolicy policy)
    {
        java.util.Objects.requireNonNull(policy);
        if (server == null && client == null) throw new IllegalArgumentException("No handler");
        Optional<NetworkDirection> direction = server == null ? Optional.of(NetworkDirection.PLAY_TO_CLIENT)
            : client == null ? Optional.of(NetworkDirection.PLAY_TO_SERVER) : Optional.empty();
        this.dispatcher.registerMessage(this.nextPacketID++, type,
            (message, buffer) -> message.toBytes(buffer), buffer -> {
                if (buffer.readableBytes() > Math.min(policy.maxBytes, Math.max(NetworkConfig.CONFIG_BYTES.get(), NetworkConfig.ANSWER_BYTES.get()) + 1024)) { NetworkRateLimiter.reject(NetworkRateLimiter.Reason.SIZE); throw new io.netty.handler.codec.DecoderException("McLib packet exceeds inbound ceiling"); }
                T message = factory.get();
                message.capture(buffer);
                return message;
            }, (message, contextSupplier) -> {
                NetworkEvent.Context context = contextSupplier.get();
                NetworkDirection actual = context.getDirection();
                boolean serverSide = actual == NetworkDirection.PLAY_TO_SERVER;
                ServerPlayerEntity sender = serverSide ? context.getSender() : null;
                if ((serverSide && server != null && sender != null) || (actual == NetworkDirection.PLAY_TO_CLIENT && client != null))
                {
                    NetworkRateLimiter.Ticket ticket = NetworkRateLimiter.admit(context.getNetworkManager(), type, serverSide, message.inboundSize(), sender == null ? null : sender.getUUID(), policy);
                    if (ticket != null)
                    {
                        try {
                            message.decodeInbound();
                            context.enqueueWork(() -> {
                                try {
                                    IMcLibMessage reply = serverSide
                                        ? (sender.connection != null && sender.getServer() != null && sender.getServer().getPlayerList().getPlayer(sender.getUUID()) == sender && sender.connection.getConnection() == context.getNetworkManager() && context.getNetworkManager().isConnected() ? server.get().handleServerMessage(sender, message) : null)
                                        : client.get().handleClientMessage(message, context.getNetworkManager());
                                    if (reply != null) this.dispatcher.reply(reply, context);
                                } finally { ticket.close(); }
                            }).whenComplete((ignored, failure) -> { ticket.close(); if (failure != null) NetworkRateLimiter.reject(NetworkRateLimiter.Reason.HANDLER); });
                        } catch (RuntimeException e) { ticket.close(); NetworkRateLimiter.reject(NetworkRateLimiter.Reason.DECODE); } catch (Error e) { ticket.close(); throw e; }
                    }
                }
                else { NetworkRateLimiter.reject(NetworkRateLimiter.Reason.DIRECTION); }
                message.discard();
                context.setPacketHandled(true);
            }, direction);
    }
}
