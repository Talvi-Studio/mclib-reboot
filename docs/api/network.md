# Network API developer guide

Forge 1.16.5, Java 8. Package prefix: `mchorse.mclib.network`. Examples use inspected source signatures but have not been independently compiled or run in Minecraft.

## Declare a packet and channel

```java
import io.netty.buffer.ByteBuf;
import mchorse.mclib.network.*;
import net.minecraft.entity.player.ServerPlayerEntity;

public final class ExampleNetwork {
    public static final class PacketSelect extends DeferredMessage {
        private int selection;
        public PacketSelect() {}
        public PacketSelect(int selection) { this.selection = selection; }
        public void fromBytes(ByteBuf buffer) {
            selection = buffer.readInt();
            if (selection < 0 || selection > 100) {
                throw new IllegalArgumentException("Invalid selection");
            }
        }
        public void toBytes(ByteBuf buffer) { buffer.writeInt(selection); }
    }

    public static final class SelectHandler extends ServerMessageHandler<PacketSelect> {
        @Override public void run(ServerPlayerEntity player, PacketSelect message) {
            if (!player.hasPermissions(2)) return;
            // Resolve and validate the actual target on the server before changing it.
        }
    }

    public static final AbstractDispatcher CHANNEL =
        new AbstractDispatcher("example", "main", "1") {
            @Override public void register() {
                register(PacketSelect.class, PacketSelect::new,
                    SelectHandler::new, null, new PacketPolicy(4, 10, 20));
            }
        };
}
```

Call `ExampleNetwork.CHANNEL.register()` once on both peers during common initialization. On the client, send `ExampleNetwork.CHANNEL.sendToServer(new ExampleNetwork.PacketSelect(3));`. This is a transport example, not a complete gameplay operation. The empty constructor must be cheap. The decoder validates structure; the handler validates current permissions and world state. Never trust a client-supplied player identity.

## Dispatcher API

| Signature | Meaning |
|---|---|
| `AbstractDispatcher(String modID)` | Default channel and protocol 5 |
| `AbstractDispatcher(String modID, String channel, String protocol)` | Explicit channel/version |
| `void register()` | Implement registration table |
| `register(Class<T>, Supplier<T>, Supplier<? extends AbstractMessageHandler<T>>, Supplier<? extends AbstractMessageHandler<T>>)` | Register a DeferredMessage, server supplier first, client second |
| Same overload with `PacketPolicy` | Tighten inbound limits |
| `SimpleChannel get()` | Native escape hatch; bypassing wrapper registration can bypass safeguards |
| `sendToServer(IMcLibMessage)` | Client to server |
| `sendTo(IMcLibMessage, ServerPlayerEntity)` | One player |
| `sendToTracked(Entity, IMcLibMessage)` | Tracking players |
| `sendToAll(IMcLibMessage)` | All players |
| `sendToAllAround(IMcLibMessage, PacketDistributor.TargetPoint)` | Nearby players |

Null handler forbids its direction; both null is invalid. Prefer single-direction messages. Both suppliers present allows both play directions. The generic registration bound is `T extends DeferredMessage`. `PacketPolicy(int maxBytes, int rate, int burst)` controls size and per-type rate/burst, subject to shared ceilings. Default is 2097152 bytes, 2000/s and 4000 burst; actual defaults are much tighter through NetworkConfig.

`IMcLibMessage` extends `IByteBufSerializable` (`fromBytes(ByteBuf)`, `toBytes(ByteBuf)`). `DeferredMessage` implements inbound capture internally; do not override the internal lifecycle. `INBTSerializable` is a separate NBT contract, not an unrestricted network codec.

## Handlers and threading

`ServerMessageHandler<T>.run(ServerPlayerEntity,T)` and `ClientMessageHandler<T>.run(ClientPlayerEntity,T)` are convenience entry points. `AbstractMessageHandler<T>` exposes `handleServerMessage` and `handleClientMessage`, returning an optional `IMcLibMessage` reply (null means no reply). A connection-aware client overload is available. Use the convenience handlers unless custom reply behavior is needed. Client handlers must be isolated from dedicated-server class loading; annotations alone are not proof of isolation. Never perform world mutations in `fromBytes`, block a network thread on game-thread work, or assume the sender remains connected while work is queued.

## Typed codecs

`NetworkCodec<T>` defines `void encode(PacketBuffer,T)` and `T decode(PacketBuffer)`. `NetworkCodecs.register(ResourceLocation,Class<T>,NetworkCodec<T>)` returns `Entry<T>`. Register identical schemas on both peers with unique namespaced IDs. Duplicate registration throws. `require(ResourceLocation)` rejects unknown IDs. An entry exposes `id`, `cast(Object)`, `encode(PacketBuffer,Object)` and `decode(PacketBuffer)`; null and wrong runtime types are rejected.

Built-ins: `BOOLEAN`, `INTEGER` (VarInt), `LONG` (VarLong), `FLOAT`, `DOUBLE`, `STRING` (UTF, max 32767 characters), `UUID`, `NBT`, `ITEM`. IDs use the `mclib` namespace. Floating-point semantic validity and domain-specific NBT/item constraints remain the caller's responsibility.

```java
NetworkCodecs.Entry<Integer> COUNT = NetworkCodecs.register(
    new ResourceLocation("example", "count"), Integer.class,
    new NetworkCodec<Integer>() {
        public void encode(PacketBuffer b, Integer value) {
            if (value < 0 || value > 1000) throw new IllegalArgumentException();
            b.writeVarInt(value);
        }
        public Integer decode(PacketBuffer b) {
            int value = b.readVarInt();
            if (value < 0 || value > 1000) throw new IllegalArgumentException();
            return value;
        }
    });
```

Imports for this fragment: `mchorse.mclib.network.codec.*`, `net.minecraft.network.PacketBuffer`, `net.minecraft.util.ResourceLocation`. Use bounded counts before allocating collections. Never restore Java ObjectInputStream as a convenience fallback. Codec IDs identify schemas, not Java class names supplied by a peer.

## Request and response API

Implement `IAnswerRequest<T>` on a registered `DeferredMessage`:

```java
NetworkCodecs.Entry<T> getAnswerCodec();
void setCallbackID(int callbackID);
Optional<Integer> getCallbackID();
PacketAnswer<T> getAnswer(T value);
```

`PacketAnswer(int id, NetworkCodecs.Entry<T> codec, T value)` constructs a response. The server can send it through McLib `Dispatcher.sendTo(answer, player)`. `PacketBoolean(int callbackID, boolean value)` is available for boolean results. The generic answer body carries callback ID, codec ID, length and bytes. Do not assume `getValue()` is populated on an inbound generic answer before expected-codec decoding.

On the client thread, use the built-in permission request as an example:

```java
boolean accepted = AbstractClientHandlerAnswer.tryRequestServerAnswer(
    Dispatcher.DISPATCHER,
    new PacketRequestPermission(-1, permission),
    allowed -> { /* update client UI; not an authorization grant */ });
```

Here `permission` is a registered `PermissionCategory`. Import `mchorse.mclib.network.mclib.Dispatcher`, `mchorse.mclib.network.mclib.client.AbstractClientHandlerAnswer` and `mchorse.mclib.network.mclib.common.PacketRequestPermission`. The boolean return indicates request admission locally, not the server's answer. `requestServerAnswer` throws if unavailable; `tryRequestServerAnswer` returns false for missing session, exhausted callback capacity or ID exhaustion. Send exceptions propagate after pending state cleanup. There is no timeout callback in this API. A custom request can use its own dispatcher while returning a registered McLib answer. Do not reuse a request object concurrently.

## Server confirmation API

```java
Optional<UUID> id = ConfirmationService.request(
    player, prompt,
    p -> p.hasPermissions(2),
    confirmed -> {
        if (!confirmed) return;
        // Revalidate target state and perform the authorized operation.
    });
```

`prompt` is an `IKey`; `player` is a `ServerPlayerEntity`. Import `mchorse.mclib.network.mclib.server.ConfirmationService`, `java.util.Optional`, `java.util.UUID`. Call on the server thread. Empty means no confirmation was admitted (authorization, connection or capacity). A false decision is a valid response, not a timeout. Expiry and disconnect silently remove pending actions. Capture stable target identifiers rather than large mutable world objects; revalidate target existence and permissions before applying effects. The predicate runs at request and response time.

## Decode and operation budgets

`DecodeLimits.enter()/exit()` guard recursive structures; call exit in finally after successful enter. `count(ByteBuf,int)` reads a signed int, validates against local and supplied ceilings and charges the cumulative budget. `charge(int)` accounts for additional complexity in an active scope. `ordinal(T[],int)` validates enum/array index. `begin()/end()` delimit independent scopes; do not nest begin inside the dispatcher-managed scope. Custom decoders must explicitly use appropriate limits; the library cannot infer allocation cost.

`NetworkRateLimiter.allowOperation(NetworkManager,String,int,int)` checks a stable semantic operation key against an additional bucket. Use after admission, before expensive work; a false result means skip the operation. `rejectedCount()` exposes cumulative rejections; `report()` logs aggregate changes. The dispatcher owns admission tickets; ordinary handlers should not acquire or close them themselves.

## Built-in packet directions

| Packet | Direction |
|---|---|
| PacketDropItem | C2S |
| PacketRequestConfigs | C2S |
| PacketConfig | S2C |
| PacketConfigUpdate | C2S |
| PacketConfirmRequest | S2C |
| PacketConfirmResponse | C2S |
| PacketAnswer | S2C |
| PacketBoolean | S2C |
| PacketRequestPermission | C2S |

Confirmation request policy: 65536 bytes; response: 17 bytes; boolean answer: 5 bytes. Each uses 40/s and burst 80, subject to global limits. Configuration and permission packets are not generic extension mechanisms. Register mod-specific messages instead.

## Migration from 1.12.2

Replace legacy transport registration with the dispatcher supplier API; extend DeferredMessage; split client/server handlers; replace serialized object answers with typed entries; replace client-controlled confirmation actions with server callbacks; replace schema-bearing client configuration writes with path/value proposals. Keep mod-specific channel versions explicit. Legacy wire compatibility is intentionally not provided. This does not imply that saved map data must be incompatible: transport and persistent formats are separate contracts.

See [architecture](../architecture/network.md) and [security](../security/network.md).
