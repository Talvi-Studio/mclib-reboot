package mchorse.mclib.network;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
/** Per-thread, per-tree budget; always released in finally. */
public final class DecodeLimits {
    private static final ThreadLocal<int[]> BUDGET = new ThreadLocal<>();
    private DecodeLimits() {}
    public static void enter() {
        int[] b = BUDGET.get();
        if (b == null) { b = new int[3]; BUDGET.set(b); }
        if (b[0] >= NetworkConfig.TREE_DEPTH.get() || b[1] >= NetworkConfig.TREE_NODES.get()) throw new DecoderException("Tree budget exceeded");
        b[0]++; b[1]++;
    }
    public static void exit() { int[] b = BUDGET.get(); if (--b[0] == 0 && b[2] == 0) BUDGET.remove(); }
    public static void begin() {
        if (BUDGET.get() != null) throw new DecoderException("Nested decode scope");
        int[] b = new int[3]; b[2] = 1; BUDGET.set(b);
    }
    public static void end() { BUDGET.remove(); }
    public static void charge(int n) {
        int[] b = BUDGET.get();
        if (n < 0 || (b != null && n > NetworkConfig.TREE_NODES.get() - b[1])) throw new DecoderException("Decode complexity exceeded");
        if (b != null) b[1] += n;
    }
    public static int count(ByteBuf b, int max) {
        int n = b.readInt(); if (n < 0 || n > Math.min(max, NetworkConfig.COLLECTION.get())) throw new DecoderException("Invalid collection size"); charge(n); return n;
    }
    public static <T> T ordinal(T[] values, int n) {
        if (n < 0 || n >= values.length) throw new DecoderException("Invalid ordinal"); return values[n];
    }
}
