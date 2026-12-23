package mchorse.mclib.network.codec;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import java.util.function.BiConsumer;
import java.util.function.Function;
public final class NetworkCodecs {
    private static final Map<ResourceLocation, Entry<?>> REGISTRY = new HashMap<>();
    public static final int MAX_PAYLOAD = 1048576;
    public static final Entry<Boolean> BOOLEAN = builtin("boolean", Boolean.class, (b,v)->b.writeBoolean(v), b->b.readBoolean());
    public static final Entry<Integer> INTEGER = builtin("integer", Integer.class, (b,v)->b.writeVarInt(v), b->b.readVarInt());
    public static final Entry<Long> LONG = builtin("long", Long.class, (b,v)->b.writeVarLong(v), b->b.readVarLong());
    public static final Entry<Float> FLOAT = builtin("float", Float.class, (b,v)->b.writeFloat(v), b->b.readFloat());
    public static final Entry<Double> DOUBLE = builtin("double", Double.class, (b,v)->b.writeDouble(v), b->b.readDouble());
    public static final Entry<String> STRING = builtin("string", String.class, (b,v)->b.writeUtf(v,32767), b->b.readUtf(32767));
    public static final Entry<java.util.UUID> UUID = builtin("uuid", java.util.UUID.class, (b,v)->{b.writeLong(v.getMostSignificantBits()); b.writeLong(v.getLeastSignificantBits());}, b->new java.util.UUID(b.readLong(),b.readLong()));
    public static final Entry<net.minecraft.nbt.CompoundNBT> NBT = builtin("nbt", net.minecraft.nbt.CompoundNBT.class, (b,v)->b.writeNbt(v), b->b.readNbt());
    public static final Entry<net.minecraft.item.ItemStack> ITEM = builtin("item", net.minecraft.item.ItemStack.class, (b,v)->b.writeItem(v), b->b.readItem());
    private NetworkCodecs() {}
    private static <T> Entry<T> builtin(String id, Class<T> type, BiConsumer<PacketBuffer,T> encoder, Function<PacketBuffer,T> decoder) {
        return register(new ResourceLocation("mclib",id),type,new NetworkCodec<T>() {
            public void encode(PacketBuffer b,T v){encoder.accept(b,v);}
            public T decode(PacketBuffer b){return decoder.apply(b);}
        });
    }
    public static synchronized <T> Entry<T> register(ResourceLocation id, Class<T> type, NetworkCodec<T> codec) {
        Objects.requireNonNull(id); Objects.requireNonNull(type); Objects.requireNonNull(codec);
        if(REGISTRY.containsKey(id)) throw new IllegalArgumentException("Duplicate codec: "+id);
        Entry<T> entry = new Entry<>(id,type,codec); REGISTRY.put(id,entry); return entry;
    }
    public static synchronized Entry<?> require(ResourceLocation id) {
        Entry<?> entry=REGISTRY.get(id); if(entry==null) throw new IllegalArgumentException("Unknown codec: "+id); return entry;
    }
    public static final class Entry<T> {
        public final ResourceLocation id;
        private final Class<T> type;
        private final NetworkCodec<T> codec;
        private Entry(ResourceLocation id,Class<T> type,NetworkCodec<T> codec){this.id=id;this.type=type;this.codec=codec;}
        public T cast(Object value){return type.cast(Objects.requireNonNull(value));}
        public void encode(PacketBuffer b,Object value){codec.encode(b,cast(value));}
        public T decode(PacketBuffer b){return cast(codec.decode(b));}
    }
}
