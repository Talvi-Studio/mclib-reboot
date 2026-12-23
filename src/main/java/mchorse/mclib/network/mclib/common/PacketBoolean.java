package mchorse.mclib.network.mclib.common;

import io.netty.buffer.ByteBuf;
import mchorse.mclib.network.codec.NetworkCodecs;

public class PacketBoolean extends PacketAnswer<Boolean>
{
    public PacketBoolean()
    { }

    public PacketBoolean(int callbackID, boolean value)
    {
        super(callbackID, NetworkCodecs.BOOLEAN, value);
    }

    @Override
    public void fromBytes(ByteBuf buf)
    {
        if (buf.readableBytes() != 5) throw new IllegalArgumentException("Invalid boolean answer length");
        this.callBackID = buf.readInt();
        this.wireCodec = NetworkCodecs.BOOLEAN.id;
        this.encodedAnswer = new byte[] {buf.readByte()};
        if (encodedAnswer[0] != 0 && encodedAnswer[0] != 1) throw new IllegalArgumentException("Invalid boolean answer");
    }

    @Override
    public void toBytes(ByteBuf buf)
    {
        buf.writeInt(this.callBackID);
        buf.writeBoolean(this.getValue());
    }
}
