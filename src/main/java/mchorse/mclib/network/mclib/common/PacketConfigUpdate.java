package mchorse.mclib.network.mclib.common;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import mchorse.mclib.config.Config;
import mchorse.mclib.config.values.*;
import mchorse.mclib.network.*;
import net.minecraft.network.PacketBuffer;
import java.util.*;

/** Client proposes paths and value bytes only; no client schema is transmitted. */
public final class PacketConfigUpdate extends DeferredMessage {
    private Config config;
    private byte[] raw;
    public PacketConfigUpdate() {}
    public PacketConfigUpdate(Config config) { this.config = Objects.requireNonNull(config); }
    @Override public void fromBytes(ByteBuf buf) {
        int size=buf.readableBytes();
        if(size>NetworkConfig.CONFIG_BYTES.get()) throw new DecoderException("Config update too large");
        raw=new byte[size]; buf.readBytes(raw);
    }
    private static final class Entry {
        final List<String> path; final GenericBaseValue<?> value;
        Entry(List<String> path, GenericBaseValue<?> value) { this.path=path; this.value=value; }
    }
    private static void collect(Value v,List<String> parent,List<Entry> entries) {
        if(v.isClientSide()) return;
        List<String> path=new ArrayList<>(parent); path.add(v.id);
        if(path.size()>NetworkConfig.TREE_DEPTH.get()) throw new IllegalArgumentException("Config path too deep");
        if(v instanceof GenericBaseValue) {
            if(entries.size()>=NetworkConfig.TREE_NODES.get()) throw new IllegalArgumentException("Too many config values");
            entries.add(new Entry(path,(GenericBaseValue<?>)v));
        }
        for(Value child:v.getSubValues()) collect(child,path,entries);
    }
    @Override public void toBytes(ByteBuf buf) {
        List<Entry> entries=new ArrayList<>();
        for(Value v:config.values.values()) collect(v,Collections.emptyList(),entries);
        int max=NetworkConfig.CONFIG_BYTES.get();
        ByteBuf body=Unpooled.buffer(256,max);
        try {
            PacketBuffer p=new PacketBuffer(body); p.writeUtf(config.id,256); p.writeVarInt(entries.size());
            for(Entry e:entries) {
                p.writeVarInt(e.path.size()); for(String id:e.path) p.writeUtf(id,256);
                ByteBuf value=Unpooled.buffer(64,max);
                try { e.value.valueToBytes(value); p.writeVarInt(value.readableBytes()); body.writeBytes(value); }
                finally { value.release(); }
            }
            buf.writeBytes(body);
        } finally { body.release(); }
    }
    /** Decode against detached copies of the server's own values before mutating any live value. */
    public Config apply(Map<String,Config> modules) {
        if(raw==null) throw new DecoderException("Missing config update");
        ByteBuf body=Unpooled.wrappedBuffer(raw); raw=null;
        try {
            PacketBuffer p=new PacketBuffer(body); Config target=modules.get(p.readUtf(256));
            if(target==null) throw new DecoderException("Unknown config");
            synchronized (target) {
            target.beginNetworkTransaction();
            try {
            DecodeLimits.begin();
            try {
            int count=p.readVarInt();
            if(count<0 || count>NetworkConfig.TREE_NODES.get()) throw new DecoderException("Invalid update count");
            Set<List<String>> seen=new HashSet<>();
            List<GenericBaseValue<?>> live=new ArrayList<>(), staged=new ArrayList<>(), originals=new ArrayList<>();
            for(int i=0;i<count;i++) {
                int depth=p.readVarInt();
                if(depth<1 || depth>NetworkConfig.TREE_DEPTH.get()) throw new DecoderException("Invalid path depth");
                DecodeLimits.charge(depth);
                List<String> path=new ArrayList<>(); for(int j=0;j<depth;j++) path.add(p.readUtf(256));
                if(!seen.add(path)) throw new DecoderException("Duplicate path");
                Value v=target.values.get(path.get(0));
                for(int j=1;j<depth && v!=null;j++) v=v.getSubValue(path.get(j));
                if(!(v instanceof GenericBaseValue) || v.isClientSide()) throw new DecoderException("Invalid config path");
                GenericBaseValue<?> original=(GenericBaseValue<?>)v;
                GenericBaseValue<?> copy=original.copy();
                GenericBaseValue<?> backup=original.copy();
                if(copy==original || backup==original || copy==backup || copy.getClass()!=original.getClass() || backup.getClass()!=original.getClass()) throw new DecoderException("Invalid config copy contract");
                copy.setConfig(null); backup.setConfig(null); copy.removeAllSubValues(); backup.removeAllSubValues();
                int len=p.readVarInt(); if(len<0 || len>body.readableBytes()) throw new DecoderException("Invalid value length");
                byte[] bytes=new byte[len]; body.readBytes(bytes);
                ByteBuf input=Unpooled.wrappedBuffer(bytes), canonical=Unpooled.buffer(64,NetworkConfig.CONFIG_BYTES.get());
                try {
                    copy.valueFromBytes(input);
                    if(input.isReadable()) throw new DecoderException("Trailing value bytes");
                    Object val=copy.getValue();
                    if(val instanceof Double && !Double.isFinite((Double)val) || val instanceof Float && !Float.isFinite((Float)val)) throw new DecoderException("Nonfinite value");
                    if(val instanceof Object[] && original.getValue() instanceof Object[] && ((Object[])val).length!=((Object[])original.getValue()).length) throw new DecoderException("Invalid array size");
                    original.validateNetworkValue(copy);
                    copy.valueToBytes(canonical);
                    if(canonical.readableBytes()!=len) throw new DecoderException("Noncanonical value");
                    for(int j=0;j<len;j++) if(canonical.readByte()!=bytes[j]) throw new DecoderException("Value outside server schema or noncanonical");
                } finally { input.release(); canonical.release(); }
                live.add(original); staged.add(copy); originals.add(backup);
            }
            if(body.isReadable()) throw new DecoderException("Trailing config update bytes");
            int applied=0;
            try {
                for(;applied<live.size();applied++) live.get(applied).copy(staged.get(applied));
                if (!target.save(target.file)) throw new IllegalStateException("Config persistence failed");
            }
            catch(RuntimeException failure) {
                for(int j=Math.min(applied,live.size()-1);j>=0;j--) try { live.get(j).copy(originals.get(j)); } catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
            return target;
            } finally { DecodeLimits.end(); }
            } finally { target.endNetworkTransaction(); }
            }
        } finally { body.release(); }
    }
}
