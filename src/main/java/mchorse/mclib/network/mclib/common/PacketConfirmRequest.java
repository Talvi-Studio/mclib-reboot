package mchorse.mclib.network.mclib.common;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.UUID;
import mchorse.mclib.client.gui.utils.keys.IKey;
import mchorse.mclib.client.gui.utils.keys.KeyParser;
import mchorse.mclib.network.IMcLibMessage;
public final class PacketConfirmRequest extends mchorse.mclib.network.DeferredMessage {
    public UUID id;
    public IKey langKey;
    public PacketConfirmRequest() {}
    public PacketConfirmRequest(UUID id,IKey key) { this.id=id; this.langKey=key; }
    public void fromBytes(ByteBuf b) {
        if(b.readableBytes()>65536) throw new DecoderException("Confirmation too large");
        id=new UUID(b.readLong(),b.readLong());
        langKey=KeyParser.keyFromBytes(b);
        if(b.isReadable()) throw new DecoderException("Trailing confirmation data");
    }
    public void toBytes(ByteBuf b) { int start=b.writerIndex(); b.writeLong(id.getMostSignificantBits()); b.writeLong(id.getLeastSignificantBits()); KeyParser.keyToBytes(b,langKey); if(b.writerIndex()-start>65536) throw new IllegalArgumentException("Confirmation too large"); }
}
