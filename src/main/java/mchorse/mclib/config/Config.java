package mchorse.mclib.config;

import com.google.common.base.Predicates;
import io.netty.buffer.ByteBuf;
import mchorse.mclib.client.gui.utils.keys.IKey;
import mchorse.mclib.config.json.ConfigParser;
import mchorse.mclib.config.values.Value;
import mchorse.mclib.network.IByteBufSerializable;
import mchorse.mclib.network.mclib.Dispatcher;
import mchorse.mclib.network.mclib.common.PacketConfigUpdate;
import mchorse.mclib.utils.JsonUtils;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import java.nio.file.*;
import mchorse.mclib.McLib;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class Config implements IByteBufSerializable
{
    public final String id;
    public final File file;

    public final Map<String, Value> values = new LinkedHashMap<String, Value>();

    private boolean serverSide;
    private boolean networkTransaction;
    private boolean transactionQuarantined;

    public synchronized boolean isTransactionQuarantined() { return transactionQuarantined; }

    synchronized void quarantineTransaction() { transactionQuarantined = true; }

    public Config(String id, File file)
    {
        this.id = id;
        this.file = file;
    }

    public Config(String id)
    {
        this.id = id;
        this.file = null;
    }

    public Config serverSide()
    {
        this.serverSide = true;

        return this;
    }

    public boolean isServerSide()
    {
        return this.serverSide;
    }

    public boolean hasSyncable()
    {
        for (Value value : this.values.values())
        {
            if (value.hasSyncable())
            {
                return true;
            }
        }

        return false;
    }

    /* Translation string related methods */

    @OnlyIn(Dist.CLIENT)
    public String getTitleKey()
    {
        return this.id + ".config.title";
    }

    @OnlyIn(Dist.CLIENT)
    public String getCategoryTitleKey(Value value)
    {
        return this.id + ".config." + value.getPath() + ".title";
    }

    @OnlyIn(Dist.CLIENT)
    public String getCategoryTooltipKey(Value value)
    {
        return this.id + ".config." + value.getPath() + ".tooltip";
    }

    @OnlyIn(Dist.CLIENT)
    public String getValueLabelKey(Value value)
    {
        return this.id + ".config." + value.getPath();
    }

    @OnlyIn(Dist.CLIENT)
    public String getValueCommentKey(Value value)
    {
        return this.id + ".config.comments." + value.getPath();
    }

    /**
     * Get a value from category by their ids
     */
    public Value get(String category, String value)
    {
        Value cat = this.values.get(category);

        if (cat != null)
        {
            return cat.getSubValue(value);
        }

        return null;
    }

    /**
     * Save later in a separate thread
     */
    public synchronized void saveLater()
    {
        if (!this.networkTransaction && !this.transactionQuarantined) ConfigThread.add(this);
    }

    /**
     * Save config to default location
     */
    public void save()
    {
        this.save(this.file);
    }

    /**
     * Save config to given file
     */
    public synchronized boolean save(File file)
    {
        if (this.transactionQuarantined) return false;
        try
        {
            if (file != null)
            {
                this.saveAtomic(file);
            }
            else
            {
                /* If file is null, that means that it was sent from server side */
                Dispatcher.sendToServer(new PacketConfigUpdate(this));
            }

            return true;
        }
        catch (IOException e)
        { McLib.LOGGER.error("Could not save config " + this.id, e); }

        return false;
    }

    public synchronized void beginNetworkTransaction()
    {
        if (this.networkTransaction || this.file == null) throw new IllegalStateException("Invalid config transaction");
        this.networkTransaction = true;
    }

    public synchronized void endNetworkTransaction()
    {
        this.networkTransaction = false;
    }

    private void saveAtomic(File file) throws IOException
    {
        Path target = file.toPath().toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "mclib-", ".tmp");
        try {
            Files.write(temp, this.toJSON().getBytes(StandardCharsets.UTF_8));
            try (java.nio.channels.FileChannel channel = java.nio.channels.FileChannel.open(temp, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    /**
     * Copy all values from given config to this config
     */
    public void copy(Config config)
    {
        for (Map.Entry<String, Value> entry : config.values.entrySet())
        {
            this.values.get(entry.getKey()).copy(entry.getValue());
        }
    }

    public void copyServer(Config config)
    {
        for (Map.Entry<String, Value> entry : config.values.entrySet())
        {
            this.values.get(entry.getKey()).copyServer(entry.getValue());
        }
    }

    /**
     * Convert this config into JSON string
     */
    public String toJSON()
    {
        return JsonUtils.jsonToPretty(ConfigParser.toJson(this));
    }

    public Config filterSyncable()
    {
        return this.filter(Value::isSyncable);
    }

    public Config filterServerSide()
    {
        return this.filter(Predicates.not(Value::isClientSide));
    }

    public Config filter(Predicate<Value> predicate)
    {
        Config config = new Config(this.id);

        for (Value category : this.values.values())
        {
            List<Value> values = category.getSubValues().stream().filter(predicate).collect(Collectors.toList());

            if (!values.isEmpty())
            {
                Value newCategory = new Value(category.id);

                newCategory.setConfig(config);

                for (Value value : values)
                {
                    newCategory.addSubValue(value);
                }

                config.values.put(newCategory.id, newCategory);
            }
        }

        return config;
    }

    @Override
    public void fromBytes(ByteBuf buffer)
    {
        mchorse.mclib.network.DecodeLimits.enter();
        try {

        this.values.clear();

        for (int i = 0, c = mchorse.mclib.network.DecodeLimits.count(buffer, 1024); i < c; i++)
        {
            String key = new PacketBuffer(buffer).readUtf(32767);
            Value category = new Value(key);

            category.setConfig(this);
            category.fromBytes(buffer);
            if (this.values.put(key, category) != null) throw new io.netty.handler.codec.DecoderException("Duplicate category");
        }

        } finally { mchorse.mclib.network.DecodeLimits.exit(); }
    }

    @Override
    public void toBytes(ByteBuf buffer)
    {
        buffer.writeInt(this.values.size());

        for (Map.Entry<String, Value> entry : this.values.entrySet())
        {
            new PacketBuffer(buffer).writeUtf(entry.getKey(), 32767);

            entry.getValue().toBytes(buffer);
        }
    }

    public void resetServerValues()
    {
        for (Value category : this.values.values())
        {
            category.resetServerValues();
        }
    }
}