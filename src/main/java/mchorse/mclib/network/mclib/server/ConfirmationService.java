package mchorse.mclib.network.mclib.server;
import java.util.*;
import java.util.function.*;
import mchorse.mclib.McLib;
import mchorse.mclib.client.gui.utils.keys.IKey;
import mchorse.mclib.network.NetworkConfig;
import mchorse.mclib.network.mclib.Dispatcher;
import mchorse.mclib.network.mclib.common.PacketConfirmRequest;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
public final class ConfirmationService {
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private static final Map<UUID,Integer> COUNTS=new HashMap<>();
    private static long lastCleanup=System.nanoTime();
    private static final class Pending {
        final ServerPlayerEntity player; final Object connection; final long deadline;
        final Predicate<ServerPlayerEntity> allowed; final Consumer<Boolean> callback;
        Pending(ServerPlayerEntity p, Predicate<ServerPlayerEntity> a,Consumer<Boolean> c) {
            player=p; connection=p.connection; allowed=a; callback=c;
            deadline=System.nanoTime()+NetworkConfig.TIMEOUT.get()*1000000000L;
        }
    }
    private static void decrement(Pending x) {
        COUNTS.computeIfPresent(x.player.getUUID(), (id,n)->n<=1?null:n-1);
    }
    private static Pending remove(UUID id) {
        Pending x=PENDING.remove(id); if(x!=null) decrement(x); return x;
    }
    private static void removeMatching(Predicate<Pending> predicate) {
        Iterator<Pending> it=PENDING.values().iterator();
        while(it.hasNext()) { Pending x=it.next(); if(predicate.test(x)) { it.remove(); decrement(x); } }
    }
    private static void checkThread(ServerPlayerEntity p) { if(p.getServer()==null || !p.getServer().isSameThread()) throw new IllegalStateException("Confirmation API requires server thread"); }
    public static Optional<UUID> request(ServerPlayerEntity p,IKey key,Predicate<ServerPlayerEntity> allowed,Consumer<Boolean> callback) {
        Objects.requireNonNull(p); Objects.requireNonNull(key); Objects.requireNonNull(allowed); Objects.requireNonNull(callback); checkThread(p);
        if(p.connection==null || !allowed.test(p)) return Optional.empty();
        if(PENDING.size()>=NetworkConfig.GLOBAL.get()) return Optional.empty();
        int count=COUNTS.getOrDefault(p.getUUID(),0);
        if(count>=NetworkConfig.PER_PLAYER.get()) return Optional.empty();
        UUID id=UUID.randomUUID(); while(PENDING.containsKey(id)) id=UUID.randomUUID();
        PENDING.put(id,new Pending(p,allowed,callback));
        COUNTS.merge(p.getUUID(),1,Integer::sum);
        try { Dispatcher.sendTo(new PacketConfirmRequest(id,key),p); } catch(RuntimeException e) { remove(id); throw e; }
        return Optional.of(id);
    }
    static void respond(ServerPlayerEntity p,UUID id,boolean value) {
        checkThread(p); Pending x=PENDING.get(id);
        if(x==null || x.player!=p || x.connection!=p.connection) return;
        remove(id);
        if(System.nanoTime()-x.deadline>=0) return;
        try { if(x.allowed.test(p)) x.callback.accept(value); } catch(RuntimeException e) { McLib.LOGGER.error("Confirmation callback failed",e); }
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) { if(e.getPlayer() instanceof ServerPlayerEntity) { ServerPlayerEntity p=(ServerPlayerEntity)e.getPlayer(); if(p.connection!=null) mchorse.mclib.network.NetworkRateLimiter.disconnect(p.connection.getConnection()); removeMatching(x->x.player==p); } }
    private long lastReport;
    private boolean warned;
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) { if(e.phase!=TickEvent.Phase.END) return; if(!warned) { warned=true; NetworkConfig.warnElevatedLimits(); } long now=System.nanoTime(); if(now-lastReport>=60000000000L) { lastReport=now; mchorse.mclib.network.NetworkRateLimiter.report(); } if(now-lastCleanup>=NetworkConfig.CLEANUP.get()*1000000L) { lastCleanup=now; mchorse.mclib.network.NetworkRateLimiter.cleanup(); removeMatching(x->now-x.deadline>=0); } }
    @SubscribeEvent public void stop(FMLServerStoppedEvent e) { mchorse.mclib.network.NetworkRateLimiter.stopServer(); PENDING.clear(); COUNTS.clear(); warned=false; lastCleanup=System.nanoTime(); }
}
