package mchorse.mclib.commands.model;

import net.minecraft.command.CommandSource;
import java.util.*;

/** Resolved arguments supplied by the adapter, including defaults. */
public final class CommandContext
{
    private final CommandSource source;
    private final com.mojang.brigadier.context.CommandContext<CommandSource> nativeContext;
    private final Map<String, Object> values;

    public CommandContext(CommandSource source, Map<String, Object> values)
    {
        this(source, values, null);
    }
    public CommandContext(CommandSource source, Map<String, Object> values,
        com.mojang.brigadier.context.CommandContext<CommandSource> nativeContext)
    {
        this.source = Objects.requireNonNull(source);
        this.nativeContext = nativeContext;
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }
    public com.mojang.brigadier.context.CommandContext<CommandSource> getNativeContext()
    { return Objects.requireNonNull(nativeContext, "No native context available"); }
    public String getInput() { return getNativeContext().getInput(); }
    public net.minecraft.server.MinecraftServer getServer() { return source.getServer(); }
    public net.minecraft.world.server.ServerWorld getWorld() { return source.getLevel(); }
    public net.minecraft.entity.Entity getExecutorEntity() { return source.getEntity(); }
    public net.minecraft.entity.player.ServerPlayerEntity getPlayer(String name)
    { return get(name, net.minecraft.entity.player.ServerPlayerEntity.class); }
    public CommandSource getSource() { return source; }
    public <T> T get(ArgumentSpec<T> argument)
    { return get(argument.getName(), argument.getValueClass()); }
    public <T> T get(String name, Class<T> type)
    {
        if (!values.containsKey(name)) throw new IllegalArgumentException("Unknown argument: " + name);
        return type.cast(values.get(name));
    }
    public String getString(String name) { return get(name, String.class); }
    public int getInt(String name) { return get(name, Integer.class); }
    public double getDouble(String name) { return get(name, Double.class); }
    public boolean getBoolean(String name) { return get(name, Boolean.class); }
}
