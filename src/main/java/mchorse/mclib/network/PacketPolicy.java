package mchorse.mclib.network;
/** Immutable packet-specific ceilings; local global limits always take precedence. */
public final class PacketPolicy {
    public static final PacketPolicy DEFAULT = new PacketPolicy(2097152,2000,4000);
    public final int maxBytes, rate, burst;
    public PacketPolicy(int maxBytes,int rate,int burst) {
        if(maxBytes<1 || maxBytes>2097152 || rate<1 || rate>2000 || burst<1 || burst>4000) throw new IllegalArgumentException("Invalid packet policy");
        this.maxBytes=maxBytes; this.rate=rate; this.burst=burst;
    }
}
