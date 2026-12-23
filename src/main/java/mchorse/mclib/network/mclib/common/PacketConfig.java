package mchorse.mclib.network.mclib.common;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketBuffer;
import mchorse.mclib.config.Config;
import mchorse.mclib.network.IMcLibMessage;

public class PacketConfig extends mchorse.mclib.network.DeferredMessage
{
    public Config config;
    public boolean overwrite;
    private byte[] raw;

    public PacketConfig()
    {}

    public PacketConfig(Config config)
    {
        this(config, false);
    }

    public PacketConfig(Config config, boolean overwrite)
    {
        this.config = config;
        this.overwrite = overwrite;
    }

    @Override
    public void fromBytes(ByteBuf buf)
    {
        int size = buf.readableBytes();
        if (size > mchorse.mclib.network.NetworkConfig.CONFIG_BYTES.get()) throw new io.netty.handler.codec.DecoderException("Config payload too large");
        this.raw = new byte[size];
        buf.readBytes(this.raw);
    }

    public void decode() {
        if (this.raw == null) return;
        ByteBuf buf = io.netty.buffer.Unpooled.wrappedBuffer(this.raw);
        this.raw = null;
        try {
        this.config = new Config(new PacketBuffer(buf).readUtf(32767));
        this.config.fromBytes(buf);
        this.overwrite = buf.readBoolean();
        if (buf.isReadable()) throw new io.netty.handler.codec.DecoderException("Trailing config bytes");
        } finally { buf.release(); }
    }

    @Override
    public void toBytes(ByteBuf buf)
    {
        new PacketBuffer(buf).writeUtf(this.config.id, 32767);

        this.config.toBytes(buf);
        buf.writeBoolean(this.overwrite);
    }
}