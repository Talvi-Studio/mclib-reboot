package mchorse.mclib.network.mclib.common;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import mchorse.mclib.network.IMcLibMessage;
import mchorse.mclib.network.NetworkConfig;
import mchorse.mclib.network.codec.NetworkCodecs;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
public class PacketAnswer<T> extends mchorse.mclib.network.DeferredMessage {
    protected int callBackID;
    protected T answer;
    protected NetworkCodecs.Entry<?> codec;
    protected ResourceLocation wireCodec;
    protected byte[] encodedAnswer;
    public ResourceLocation getWireCodec() { return wireCodec; }
    public Object decodeExpected(NetworkCodecs.Entry<?> expected) {
        if (encodedAnswer == null || !expected.id.equals(wireCodec)) throw new IllegalArgumentException("Unexpected answer codec");
        byte[] bytes = encodedAnswer; encodedAnswer = null;
        PacketBuffer payload = new PacketBuffer(Unpooled.wrappedBuffer(bytes));
        try {
            Object value = expected.decode(payload);
            if (payload.isReadable()) throw new IllegalArgumentException("Trailing answer data");
            return value;
        } finally { payload.release(); }
    }
    public PacketAnswer() {}
    public PacketAnswer(int id, NetworkCodecs.Entry<T> codec,T value){this.callBackID=id;this.codec=codec;this.answer=codec.cast(value);}
    public int getCallbackID(){return callBackID;}
    public T getValue(){return answer;}
    public NetworkCodecs.Entry<?> getCodec(){return codec;}
    @Override @SuppressWarnings("unchecked") public void fromBytes(ByteBuf buf){
        PacketBuffer b=new PacketBuffer(buf); callBackID=b.readInt();
        wireCodec=new ResourceLocation(b.readUtf(256));
        int size=b.readVarInt();
        if(size<0 || size>NetworkConfig.ANSWER_BYTES.get() || size!=b.readableBytes()) throw new IllegalArgumentException("Invalid answer length");
        encodedAnswer=new byte[size];
        b.readBytes(encodedAnswer);
    }
    @Override public void toBytes(ByteBuf buf){
        PacketBuffer b=new PacketBuffer(buf);
        PacketBuffer payload=new PacketBuffer(Unpooled.buffer(256,NetworkConfig.ANSWER_BYTES.get()));
        try {codec.encode(payload,answer); b.writeInt(callBackID); b.writeUtf(codec.id.toString(),256); b.writeVarInt(payload.readableBytes()); b.writeBytes(payload);}
        finally {payload.release();}
    }
}
