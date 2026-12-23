package mchorse.mclib.network.mclib.client;

import mchorse.mclib.McLib;
import mchorse.mclib.network.AbstractDispatcher;
import mchorse.mclib.network.ClientMessageHandler;
import mchorse.mclib.network.NetworkConfig;
import mchorse.mclib.network.codec.NetworkCodecs;
import mchorse.mclib.network.mclib.Dispatcher;
import mchorse.mclib.network.mclib.common.IAnswerRequest;
import mchorse.mclib.network.mclib.common.PacketAnswer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggedOutEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import java.util.*;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = McLib.MOD_ID, value = Dist.CLIENT)
public abstract class AbstractClientHandlerAnswer<T extends PacketAnswer> extends ClientMessageHandler<T> {
    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static long nextId;
    private static long lastCleanup = System.nanoTime();
    private static final class Pending {
        final Object connection;
        final long deadline;
        final NetworkCodecs.Entry<?> codec;
        final Consumer<Object> callback;
        Pending(Object connection, NetworkCodecs.Entry<?> codec, Consumer<Object> callback) {
            this.connection=connection; this.codec=codec; this.callback=callback;
            this.deadline=System.nanoTime()+NetworkConfig.REQUEST_TIMEOUT.get()*1000000000L;
        }
    }
    @Override @OnlyIn(Dist.CLIENT)
    public void run(ClientPlayerEntity player, PacketAnswer message) {
        int id=message.getCallbackID(); Pending p=PENDING.get(id);
        if(p==null || p.connection!=player.connection || !p.codec.id.equals(message.getWireCodec())) return;
        PENDING.remove(id);
        if(System.nanoTime()-p.deadline>=0) return;
        Object value;
        try { value = message.decodeExpected(p.codec); }
        catch (RuntimeException e) { McLib.LOGGER.warn("Invalid answer payload", e); return; }
        try { p.callback.accept(value); }
        catch(RuntimeException e) { McLib.LOGGER.error("Answer callback failed",e); }
    }
    @SubscribeEvent @OnlyIn(Dist.CLIENT)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END) return;
        long now=System.nanoTime();
        if(now-lastCleanup<NetworkConfig.CLEANUP.get()*1000000L) return;
        lastCleanup=now;
        ClientPlayerEntity player=Minecraft.getInstance().player;
        PENDING.values().removeIf(p->player==null || p.connection!=player.connection || now-p.deadline>=0);
    }
    @SubscribeEvent @OnlyIn(Dist.CLIENT)
    public static void onLogout(LoggedOutEvent event) { PENDING.clear(); }
    @OnlyIn(Dist.CLIENT)
    public static <V> boolean tryRequestServerAnswer(AbstractDispatcher dispatcher,IAnswerRequest<V> request,Consumer<V> callback) {
        Objects.requireNonNull(dispatcher); Objects.requireNonNull(request); Objects.requireNonNull(callback);
        Minecraft mc=Minecraft.getInstance();
        if(!mc.isSameThread()) throw new IllegalStateException("Answer API requires client thread");
        if(mc.player==null || mc.player.connection==null || PENDING.size()>=NetworkConfig.CALLBACKS.get() || nextId>Integer.MAX_VALUE) return false;
        NetworkCodecs.Entry<V> codec=Objects.requireNonNull(request.getAnswerCodec());
        int id=(int)nextId++;
        Pending p=new Pending(mc.player.connection,codec,obj->callback.accept(codec.cast(obj)));
        request.setCallbackID(id); PENDING.put(id,p);
        try { dispatcher.sendToServer(request); }
        catch(RuntimeException e) { PENDING.remove(id); throw e; }
        return true;
    }
    @OnlyIn(Dist.CLIENT)
    public static <V> void requestServerAnswer(AbstractDispatcher dispatcher,IAnswerRequest<V> request,Consumer<V> callback) {
        if(!tryRequestServerAnswer(dispatcher,request,callback)) throw new IllegalStateException("Answer request unavailable or limit reached");
    }
    public static <V> void sendAnswerTo(ServerPlayerEntity receiver,PacketAnswer<V> answer) { Dispatcher.sendTo(answer,receiver); }
}
