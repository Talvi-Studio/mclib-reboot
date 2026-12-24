package mchorse.mclib.commands.model;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.command.CommandSource;
import java.util.Objects;
import java.util.function.Predicate;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.StringReader;

/** Immutable typed positional argument. */
public final class ArgumentSpec<T>
{
    private final String name, description;
    private final ArgumentType<?> type;
    private final Class<T> valueClass;
    private final ArgumentResolver<T> resolver;
    private final Predicate<T> validator;
    private final boolean optional, terminal;
    private final T defaultValue;
    private final SuggestionProvider<CommandSource> suggestions;

    private ArgumentSpec(String name, ArgumentType<?> type, Class<T> valueClass,
        boolean optional, T defaultValue, boolean terminal, SuggestionProvider<CommandSource> suggestions, String description, ArgumentResolver<T> resolver, Predicate<T> validator)
    {
        if (name == null || !name.matches("[a-zA-Z_][a-zA-Z0-9_]*"))
            throw new IllegalArgumentException("Invalid argument name: " + name);
        this.name = name;
        this.resolver = Objects.requireNonNull(resolver);
        this.description = Objects.requireNonNull(description);
        this.type = Objects.requireNonNull(type);
        this.valueClass = Objects.requireNonNull(valueClass);
        this.optional = optional;
        this.defaultValue = defaultValue;
        this.terminal = terminal || (type instanceof StringArgumentType && ((StringArgumentType) type).getType() == StringArgumentType.StringType.GREEDY_PHRASE);
        this.validator = Objects.requireNonNull(validator);
        if (optional && !isValid(defaultValue)) throw new IllegalArgumentException("Invalid default for argument: " + name);
        this.suggestions = suggestions;
    }

    public static <T> ArgumentSpec<T> of(String name, ArgumentType<T> type, Class<T> valueClass)
    { return new ArgumentSpec<>(name, type, valueClass, false, null, false, null, "", (context, key) -> context.getArgument(key, valueClass), value -> true); }
    public ArgumentSpec<T> optional(T value)
    { return new ArgumentSpec<>(name, type, valueClass, true, valueClass.cast(Objects.requireNonNull(value)), terminal, suggestions, description, resolver, validator); }
    public ArgumentSpec<T> terminal()
    { return new ArgumentSpec<>(name, type, valueClass, optional, defaultValue, true, suggestions, description, resolver, validator); }
    public ArgumentSpec<T> suggests(SuggestionProvider<CommandSource> provider)
    { return new ArgumentSpec<>(name, type, valueClass, optional, defaultValue, terminal, Objects.requireNonNull(provider), description, resolver, validator); }
    public ArgumentSpec<T> description(String key)
    { return new ArgumentSpec<>(name, type, valueClass, optional, defaultValue, terminal, suggestions, key, resolver, validator); }
    public static <T> ArgumentSpec<T> resolved(String name, ArgumentType<?> type, Class<T> valueClass, ArgumentResolver<T> resolver)
    { return new ArgumentSpec<>(name, type, valueClass, false, null, false, null, "", resolver, value -> true); }
    public ArgumentSpec<T> validate(Predicate<T> predicate)
    { return new ArgumentSpec<>(name, type, valueClass, optional, defaultValue, terminal, suggestions, description, resolver, validator.and(Objects.requireNonNull(predicate))); }

    public boolean isValid(Object value)
    {
        if (!valueClass.isInstance(value)) return false;
        if (value instanceof Double && !Double.isFinite((Double) value)) return false;
        if (value instanceof Float && !Float.isFinite((Float) value)) return false;
        if (type instanceof IntegerArgumentType && value instanceof Integer)
        {
            IntegerArgumentType range = (IntegerArgumentType) type;
            int n = (Integer) value;
            if (n < range.getMinimum() || n > range.getMaximum()) return false;
        }
        if (type instanceof DoubleArgumentType && value instanceof Double)
        {
            DoubleArgumentType range = (DoubleArgumentType) type;
            double n = (Double) value;
            if (n < range.getMinimum() || n > range.getMaximum()) return false;
        }
        if (type instanceof FloatArgumentType && value instanceof Float)
        {
            FloatArgumentType range = (FloatArgumentType) type;
            float n = (Float) value;
            if (n < range.getMinimum() || n > range.getMaximum()) return false;
        }
        if (type instanceof LongArgumentType && value instanceof Long)
        {
            LongArgumentType range = (LongArgumentType) type;
            long n = (Long) value;
            if (n < range.getMinimum() || n > range.getMaximum()) return false;
        }
        if (type instanceof StringArgumentType && value instanceof String &&
            ((StringArgumentType) type).getType() == StringArgumentType.StringType.SINGLE_WORD)
        {
            StringReader reader = new StringReader((String) value);
            if (reader.readUnquotedString().isEmpty() || reader.canRead()) return false;
        }
        return validator.test(valueClass.cast(value));
    }
    public T resolve(com.mojang.brigadier.context.CommandContext<CommandSource> context)
        throws com.mojang.brigadier.exceptions.CommandSyntaxException
    { return valueClass.cast(Objects.requireNonNull(resolver.resolve(context, name))); }
    public String getDescription() { return description; }
    public String getName() { return name; }
    public ArgumentType<?> getType() { return type; }
    public Class<T> getValueClass() { return valueClass; }
    public boolean isOptional() { return optional; }
    public boolean isTerminal() { return terminal; }
    public T getDefaultValue() { return defaultValue; }
    public SuggestionProvider<CommandSource> getSuggestions() { return suggestions; }
}
