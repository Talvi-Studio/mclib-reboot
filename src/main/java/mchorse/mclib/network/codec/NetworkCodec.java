package mchorse.mclib.network.codec;
import net.minecraft.network.PacketBuffer;
public interface NetworkCodec<T> {
    void encode(PacketBuffer buffer, T value);
    T decode(PacketBuffer buffer);
}
