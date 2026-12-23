package mchorse.mclib.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;

/** Incoming packets retain only bounded wire bytes until admission succeeds. */
public abstract class DeferredMessage implements IMcLibMessage {
    private byte[] inbound;
    final void capture(ByteBuf buffer) {
        if (inbound != null) throw new IllegalStateException("Already captured");
        inbound = new byte[buffer.readableBytes()];
        buffer.readBytes(inbound);
    }
    final int inboundSize() { return inbound == null ? 0 : inbound.length; }
    final void discard() { inbound = null; }
    final void decodeInbound() {
        byte[] bytes = inbound;
        inbound = null;
        if (bytes == null) throw new DecoderException("Missing inbound payload");
        ByteBuf buffer = Unpooled.wrappedBuffer(bytes);
        try {
            DecodeLimits.begin();
            try { fromBytes(buffer); } finally { DecodeLimits.end(); }
            if (buffer.isReadable()) throw new DecoderException("Trailing packet bytes");
        } finally { buffer.release(); }
    }
}
