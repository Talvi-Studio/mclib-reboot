package mchorse.mclib.network.mclib.common;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.UUID;
import mchorse.mclib.network.IMcLibMessage;
public final class PacketConfirmResponse extends mchorse.mclib.network.DeferredMessage {
    public UUID id; public boolean confirmed;
    public PacketConfirmResponse() {}
    public PacketConfirmResponse(UUID id,boolean confirmed) { this.id=id; this.confirmed=confirmed; }
    public void fromBytes(ByteBuf b) { if(b.readableBytes()!=17) throw new DecoderException("Invalid confirmation response length"); id=new UUID(b.readLong(),b.readLong()); int v=b.readUnsignedByte(); if(v>1) throw new DecoderException("Invalid confirmation result"); confirmed=v==1; }
    public void toBytes(ByteBuf b) { b.writeLong(id.getMostSignificantBits()); b.writeLong(id.getLeastSignificantBits()); b.writeBoolean(confirmed); }
}
