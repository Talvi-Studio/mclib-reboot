# Command API — McLib Reboot (Forge 1.16.5)

Status: milestone 0008, development API. Java 8, official mappings, Forge 36.2.42, Brigadier 1.0.17. The isolated command suite passes; full Minecraft runtime verification is pending.

## 1. Architecture

Declare immutable command metadata, compile it into native Brigadier nodes once per dispatcher, and execute using resolved typed arguments. McLib does not implement a second command parser. The server remains authoritative; client suggestions are convenience, not authorization. The model lives in `mchorse.mclib.commands.model`.

## 2. Quick start

```java
import mchorse.mclib.commands.model.*;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class ExampleCommands {
    public static void register(RegisterCommandsEvent event) {
        CommandSpec spec = CommandSpec.named("example")
            .permission(2)
            .description("example.commands.root")
            .add(CommandSpec.named("count")
                .argument(Arguments.integer("amount", 1, 100).optional(10))
                .executes(ctx -> {
                    int amount = ctx.getInt("amount");
                    ctx.getSource().sendSuccess(new StringTextComponent("Amount: " + amount), false);
                    return amount;
                }).build())
            .build();
        BrigadierBridge.register(event.getDispatcher(), spec);
    }
}
```

Register `ExampleCommands::register` on `MinecraftForge.EVENT_BUS` from your mod initialization. Do not register on the mod lifecycle bus or guard registration with a process-wide boolean: a new dispatcher needs its own tree. `/example count` uses 10; `/example count 25` uses 25. `/example help`, `/example -h` and `/example:help count` expose generated help. The count leaf has positional arguments, so AUTO disables its local help. Return an integer command result, not a boolean; choose a meaningful result for command consumers.

## 3. CommandSpec

`CommandSpec.named(String)` returns a mutable Builder; `build()` returns immutable structural metadata (callbacks and default objects are not deep-copied).

| Builder method | Contract |
|---|---|
| `alias(String)` | Additional literal, distinct from canonical name and existing aliases |
| `description(String)` | Full translation key; default empty |
| `help(HelpMode)` | Local help policy; default AUTO |
| `requires(Predicate<CommandSource>)` | AND with previous requirements |
| `permission(int)` | AND with source permission level 0–4 |
| `add(CommandSpec)` | Add child declaration |
| `argument(ArgumentSpec<?>)` | Append positional argument |
| `executes(CommandExecutor)` | Set executor |
| `build()` | Validate and freeze declaration |

Literal names use `[a-z0-9_:.\-]+`. A declaration must have an executor or children. Arguments require an executor and cannot coexist with children on the same declaration. Required arguments precede optional arguments; terminal arguments must be last. Duplicate argument names and child names are rejected. Maximum 32 positional arguments and 32 declaration levels. A group without arguments may also have its own executor.

Read access: `getName`, `getAliases`, `getHelpMode`, `getDescription`, `getChildren`, `getArguments`, `getExecutor`, `canUse(CommandSource)`. `canUse` checks only the declaration's own predicate; the bridge combines ancestor predicates. A raw builder defaults to unrestricted access: explicitly declare permissions for privileged operations.

## 4. ArgumentSpec<T> and Arguments

| Factory in Arguments | Resolved type |
|---|---|
| `word(name)` | String, unquoted single word |
| `string(name)` | String, word or quoted phrase |
| `greedyString(name)` | String, remaining input, terminal |
| `integer(name,min,max)` | Integer, inclusive range |
| `decimal(name,min,max)` | Double, finite inclusive range |
| `bool(name)` | Boolean, native Brigadier syntax |
| `player(name)` | ServerPlayerEntity, native single-player selector |
| `entity(name)` | Entity, native single-entity selector |
| `loadedBlockPos(name)` | BlockPos, native loaded position resolver |
| `vec3(name)` | Vector3d, native coordinate resolver |

`ArgumentSpec.of(name, ArgumentType<T>, Class<T>)` uses native parsed values. `ArgumentSpec.resolved(name, ArgumentType<?>, Class<T>, ArgumentResolver<T>)` separates the parsed representation from the resolved result. The functional resolver signature is `T resolve(com.mojang.brigadier.context.CommandContext<CommandSource> context, String name) throws CommandSyntaxException`. Custom native argument types must have a registered Minecraft serializer before command registration; ensure matching client support.

All configuration methods return a **new** ArgumentSpec: `optional(T)` (non-null default), `terminal()`, `suggests(SuggestionProvider<CommandSource>)`, `description(String)`, `validate(Predicate<T>)`. Validators compose with AND. Defaults are checked when configured and at registration; supplied and default values are validated before executor invocation. Numeric finite/range and single-word checks are built in. Keep validators and resolvers free of mutation; defaults may be reused and are not cloned.

```java
ArgumentSpec<Integer> even = Arguments.integer("amount", 2, 100)
    .validate(n -> n % 2 == 0).optional(10);
ArgumentSpec<String> mode = Arguments.word("mode")
    .suggests((ctx, builder) -> {
        for (String value : new String[] {"start", "stop"}) {
            if (value.startsWith(builder.getRemaining())) builder.suggest(value);
        }
        return builder.buildFuture();
    }).validate(s -> s.equals("start") || s.equals("stop"));
```

Suggestions are not validation. Filter sensitive suggestions by permission and bound expensive searches. Read access: `getName`, `getDescription`, `getType`, `getValueClass`, `isOptional`, `isTerminal`, `getDefaultValue`, `getSuggestions`; `isValid(Object)` checks the contract; `resolve(nativeContext)` resolves the named argument. Argument names match `[a-zA-Z_][a-zA-Z0-9_]*`.

## 5. CommandContext and execution

`CommandExecutor` is a functional interface returning int and allowing CommandSyntaxException. The context contains resolved arguments including defaults in an unmodifiable map internally. It does not deep-copy entities or mutable argument objects.

| Method | Result |
|---|---|
| `get(ArgumentSpec<T>)` | Typed lookup |
| `get(String, Class<T>)` | Typed lookup by name |
| `getString`, `getInt`, `getDouble`, `getBoolean` | Convenience getters by name |
| `getPlayer(String)` | Resolved player argument, not necessarily sender |
| `getSource()` | CommandSource |
| `getServer()` | MinecraftServer |
| `getWorld()` | ServerWorld |
| `getExecutorEntity()` | Source entity, possibly null |
| `getNativeContext()` | Native Brigadier context |
| `getInput()` | Native input string |

Unknown names and incompatible types fail rather than silently returning defaults. Manually constructed contexts using the two-argument constructor lack native context; native access then fails. Do not assume every source is a player: console, functions and command blocks need appropriate handling. Recheck operation-specific authorization in the executor where necessary.

Expected failures should throw a CommandSyntaxException, e.g. `new SimpleCommandExceptionType(new TranslationTextComponent("example.error.denied")).create()`. Native syntax exceptions are preserved; unexpected RuntimeExceptions in execution are logged under McLib/Commands and replaced with a generic localized error. This is not a general exception boundary for every external callback or registration failure.

## 6. Help and registration

| HelpMode | Local literals |
|---|---|
| AUTO | help and -h when no positional arguments; neither otherwise |
| BOTH | help and -h |
| SHORT | -h |
| LONG | help |
| DISABLED | Neither |

Explicit local help with positional arguments is rejected to avoid ambiguous parsing. Independent `/root:help [canonical child path]` remains available in all modes. Append `page N` to select a page; ten content lines per page. The independent tree uses canonical child names, not aliases; `page` is reserved as a canonical child name. Help filters children by requirements and displays syntax, descriptions, types, defaults and integer/double ranges. Local help also supports `page N`.

`BrigadierBridge.register(CommandDispatcher<CommandSource>, CommandSpec)` returns the canonical LiteralCommandNode. It prechecks existing roots, alias conflicts, reserved help roots, registered argument types and the per-registration 4096-node budget before installing the prepared trees. Aliases duplicate native subtrees and consume budget; local help consumes three nodes per literal and independent help consumes three per declaration. The budget is not a global dispatcher limit. Declaration conflicts are rejected before insertion; this is not a general transactional guarantee for arbitrary external dispatcher modifications.

`CommandHelp` is an implementation helper, not the primary extension point. Use metadata and HelpMode instead of calling internal rendering methods. For grammar not supported by the declarative model, use native Brigadier directly and manage its own permissions/help/conflicts.

## 7. Class-based declarations

`mchorse.mclib.commands.McCommandBase` requires `getName()`, `getDescriptionKey()`, `getL10n()` and protected `configure(CommandSpec.Builder)`. Override protected `getPermissionLevel()` to change its default of 4. `toSpec()` is final and builds the declaration.

```java
import mchorse.mclib.commands.McCommandBase;
import mchorse.mclib.commands.model.*;
import mchorse.mclib.commands.utils.L10n;

public final class Ping extends McCommandBase {
    private static final L10n TEXT = new L10n("example");
    public String getName() { return "ping"; }
    public String getDescriptionKey() { return "example.commands.ping"; }
    public L10n getL10n() { return TEXT; }
    protected int getPermissionLevel() { return 0; }
    protected void configure(CommandSpec.Builder builder) {
        builder.executes(ctx -> {
            TEXT.success(ctx.getSource(), "ping");
            return 1;
        });
    }
}
```

`SubCommandBase` extends McCommandBase. Add child objects using protected final `add(McCommandBase)` (typically in constructor); duplicate names and cycles are rejected. Its final `configure` calls protected `configureGroup(builder)` and then adds child specs. Override configureGroup for group metadata or a group executor, not configure. Register `new Ping().toSpec()` via the bridge. Parent permission remains effective even if a child declares a lower level.

## 8. Localization

Use `assets/<modid>/lang/en_us.json` and corresponding lowercase locale files. Example:

```json
{
  "example.commands.root": "Example commands",
  "example.commands.ping": "Check command availability",
  "example.success.ping": "Pong"
}
```

`L10n(id)` offers `send(source,key,args...)`, `sendColored(source,color,key,args...)` with full keys; `error`, `success`, `info` have source-sending and component-returning overloads and prefix keys with `<id>.error.`, `<id>.success.`, `<id>.info.` respectively. `sendWithMarker` and `messageWithMarker` accept explicit marker and full key. Error sending uses sendFailure; normal messages use sendSuccess. Description keys are full translation keys. Legacy .lang files are retained for now, not the 1.16.5 localization mechanism. Translation completeness and marker rendering still require runtime verification.

## 9. Built-in configuration commands

`/mclib config print <mod.category.option>` and `/mclib config set <mod.category.option> <value>` use server permission level 4. Nested dot paths are supported within configured tree depth; segments must be valid command words and client-only values are excluded. Set accepts writable server values in file-backed configurations; the value input consumes remaining text. Suggestions are bounded to 100 results and 4096 visits, with prefix pruning. Command and network updates share ConfigUpdateService, stage detached candidates, validate server schema, persist and then synchronize. Rollback failure quarantines the configuration; synchronization failure after persistence is logged rather than falsely reporting a failed save. Arbitrary setter side effects are not guaranteed reversible. MC-004–007 and transaction verification remain pending in 0009. Do not treat this as a stable configuration extension API yet.

`/cheats` is removed without replacement.

## 10. Migration from 1.12.2

| Legacy responsibility | Reboot approach |
|---|---|
| CommandBase / ICommandSender | CommandSpec or McCommandBase; CommandSource |
| Manual subcommand dispatch | Builder.add or SubCommandBase.add |
| String-array parsing | Typed ArgumentSpec and context getters |
| Manual tab completion | Native argument suggestions or suggests provider |
| Required permission override | Builder.permission or getPermissionLevel |
| Manual usage/help | Description metadata and generated help |
| Legacy server-start registration | RegisterCommandsEvent on Forge bus |
| Legacy .lang | Lowercase JSON language files |

This is a source-level Java API migration, not binary compatibility. Preserve map-facing command names and semantics where practical; audit custom scripts, selectors and permission assumptions separately. Automatic legacy project conversion is a strategic best-effort goal, not a guarantee of this milestone.

## 11. Verification and limits

Run `gradlew.bat -I mclib-command-tests.gradle commandRegression --rerun-tasks --console=plain --no-daemon`. The isolated suite passed 22/22 on 2026-12-24, including invalid declarations/defaults, semantic validation, native context, aliases/permissions, help collisions/pagination, exception handling and budget boundary/overflow/atomic rejection. The intentional secret-marker exception is logged by the sanitization test. Full compile still reports 1350 errors; no diagnostics in commands, McLib or ConfigUpdateService in the final audit. 38 configuration checks were not executed (BLOCKED). Live server, client, reload, command blocks and functions still need integration verification. Examples above are source-signature checked, not independently compiled or run.
