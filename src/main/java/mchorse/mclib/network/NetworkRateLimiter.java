package mchorse.mclib.network;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Iterator;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.network.NetworkManager;

/** Shared admission control. No game state access from network threads. */
public final class NetworkRateLimiter {
    private static final Map<NetworkManager, State> STATES = new WeakHashMap<>();
    private static final Map<UUID, State> PLAYERS = new HashMap<>();
    private static final int[] queued = new int[2];
    private static final long[] queuedBytes = new long[2];
    private static final AtomicLong rejected = new AtomicLong();
    public enum Reason { SESSION, CAPACITY, QUEUE, RATE, TYPE_RATE, OPERATION, SIZE, DIRECTION, DECODE, HANDLER, OTHER }
    private static final java.util.concurrent.atomic.AtomicLongArray reasons = new java.util.concurrent.atomic.AtomicLongArray(Reason.values().length);
    private static final long[] reported = new long[Reason.values().length];
    private static final int MAX_KEYS = 256;
    private NetworkRateLimiter() {}
    private static final class Bucket {
        double tokens; long last;
        Bucket(int burst, long now) { tokens = burst; last = now; }
        boolean take(int rate, int burst, long now) {
            tokens = Math.min(burst, tokens + Math.max(0L, now-last)*rate/1e9);
            last = now;
            if (tokens < 1) return false;
            tokens -= 1; return true;
        }
    }
    private static final class State {
        final Bucket total;
        final Map<Object,Bucket> types = new HashMap<>();
        final Map<String,Bucket> operations = new HashMap<>();
        int pending; long pendingBytes; long lastSeen;
        NetworkManager active;
        State(long now) { lastSeen=now; total = new Bucket(NetworkConfig.PACKETS_BURST.get(),now); }
    }
    private static State state(NetworkManager connection, long now) {
        return STATES.computeIfAbsent(connection, k -> new State(now));
    }
    public static synchronized Ticket admit(NetworkManager connection, Class<?> type, boolean server, int bytes, UUID playerId) { return admit(connection,type,server,bytes,playerId,PacketPolicy.DEFAULT); }
    public static synchronized Ticket admit(NetworkManager connection, Class<?> type, boolean server, int bytes, UUID playerId, PacketPolicy policy) {
        if (bytes < 0) throw new IllegalArgumentException("Negative payload size");
        int side = server ? 0 : 1;
        long now = System.nanoTime();
        if (connection == null || !connection.isConnected() || (server && playerId == null)) { reject(Reason.SESSION); return null; }
        State s = state(connection,now);
        if (server) {
            State existing = PLAYERS.get(playerId);
            if (existing == null) {
                if (PLAYERS.size() >= NetworkConfig.RETAINED_PLAYERS.get()) { reject(Reason.CAPACITY); return null; }
                existing = s; PLAYERS.put(playerId, existing);
            }
            if (existing.active != null && existing.active != connection && existing.active.isConnected()) { reject(Reason.SESSION); return null; }
            s = existing; s.active = connection; STATES.put(connection,s);
        }
        s.lastSeen = now;
        if (s.pendingBytes + bytes > NetworkConfig.QUEUE_BYTES_CONNECTION.get() || queuedBytes[side] + bytes > NetworkConfig.QUEUE_BYTES_GLOBAL.get()
            || s.pending >= NetworkConfig.QUEUE_CONNECTION.get() || queued[side] >= NetworkConfig.QUEUE_GLOBAL.get()
            ) { reject(Reason.QUEUE); return null; }
        if (!s.total.take(NetworkConfig.PACKETS_RATE.get(),NetworkConfig.PACKETS_BURST.get(),now)) { reject(Reason.RATE); return null; }
        Bucket bucket = s.types.get(type);
        if (bucket == null) {
            if (s.types.size() >= MAX_KEYS) { reject(Reason.CAPACITY); return null; }
            bucket = new Bucket(Math.min(policy.burst,NetworkConfig.TYPE_BURST.get()),now); s.types.put(type,bucket);
        }
        if (!bucket.take(Math.min(policy.rate,NetworkConfig.TYPE_RATE.get()),Math.min(policy.burst,NetworkConfig.TYPE_BURST.get()),now)) { reject(Reason.TYPE_RATE); return null; }
        s.pending++; queued[side]++; s.pendingBytes += bytes; queuedBytes[side] += bytes; return new Ticket(s,side,bytes);
    }
    /** Operation names must be stable, developer-defined identifiers, never user input. */
    public static synchronized boolean allowOperation(NetworkManager connection, String operation, int rate, int burst) {
        if (connection == null || operation == null || operation.length() > 128 || rate < 1 || burst < 1) throw new IllegalArgumentException("Invalid operation limit");
        long now = System.nanoTime(); if (!connection.isConnected()) return false; State s = STATES.get(connection); if (s == null || (s.active != null && s.active != connection)) { reject(Reason.SESSION); return false; } s.lastSeen=now;
        Bucket b = s.operations.get(operation);
        if (b == null) {
            if (s.operations.size() >= MAX_KEYS) { reject(Reason.CAPACITY); return false; }
            b = new Bucket(burst,now); s.operations.put(operation,b);
        }
        boolean allowed = b.take(rate,burst,now); if (!allowed) reject(Reason.OPERATION); return allowed;
    }
    public static synchronized void disconnect(NetworkManager connection) {
        State s = STATES.remove(connection);
        if (s != null && s.active == connection) { s.active=null; s.lastSeen=System.nanoTime(); }
    }
    public static synchronized void cleanup() {
        long now=System.nanoTime();
        long ttl=NetworkConfig.RECONNECT_SECONDS.get()*1000000000L;
        Iterator<State> it=PLAYERS.values().iterator();
        while(it.hasNext()) {
            State s=it.next();
            if(s.active!=null && !s.active.isConnected()) { STATES.remove(s.active); s.active=null; s.lastSeen=now; }
            if(s.active==null && s.pending==0 && now-s.lastSeen>=ttl) it.remove();
        }
    }
    public static synchronized void stopServer() {
        STATES.entrySet().removeIf(e -> PLAYERS.containsValue(e.getValue()));
        PLAYERS.clear();
        // Outstanding tickets retain their accounting until their work completes.
    }
    private static long lastReported;
    public static void reject() { reject(Reason.OTHER); }
    public static void reject(Reason reason) { reasons.incrementAndGet(reason.ordinal()); rejected.incrementAndGet(); }
    public static synchronized void report() {
        long count=rejected.get();
        if(count!=lastReported) {
            mchorse.mclib.McLib.LOGGER.warn("McLib network rejected {} requests since last report; queued server/client: {}/{}; bytes: {}/{}",count-lastReported,queued[0],queued[1],queuedBytes[0],queuedBytes[1]);
            StringBuilder detail = new StringBuilder();
            for (Reason reason : Reason.values()) {
                int i=reason.ordinal(); long value=reasons.get(i), delta=value-reported[i];
                if (delta!=0) detail.append(reason).append('=').append(delta).append(' ');
                reported[i]=value;
            }
            mchorse.mclib.McLib.LOGGER.warn("McLib rejection reasons: {}",detail);
            lastReported=count;
        }
    }
    public static long rejectedCount() { return rejected.get(); }
    public static final class Ticket implements AutoCloseable {
        private final State state; private final int side; private final int bytes; private boolean closed;
        private Ticket(State state,int side,int bytes) { this.state=state; this.side=side; this.bytes=bytes; }
        @Override public void close() { synchronized(NetworkRateLimiter.class) {
            if (!closed) { closed=true; state.pending--; queued[side]--; state.pendingBytes -= bytes; queuedBytes[side] -= bytes; }
        } }
    }
}
