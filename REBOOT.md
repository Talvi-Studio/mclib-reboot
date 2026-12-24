# McLib Reboot - Architectural Changes

This document tracks intentional architectural and functional
differences between the original McLib and McLib Reboot.

Routine Minecraft API migrations are documented in PORTING.md.

## Principles

- Preserve original functionality where technically reasonable.
- Legacy functionality may only be removed after explicit approval.
- Full backward compatibility is not a project requirement.
- Document the reasoning behind architectural decisions.
- Distinguish implemented changes from planned improvements.

## Removed

### Unbounded NBT deserialization

- Patch: 0004C
- Decision date: 2026-12-23
- Original API: `NBTUtils.readInfiniteTag(ByteBuf)`
- Reason: Unsafe unbounded NBT deserialization.
- Internal consumers: None found during source audit.
- External consumer audit: Pending.
- Removal explicitly approved by the project maintainer.

## Replaced

### Forge initialization lifecycle

- Patch: 0006A
- Replaced legacy Forge lifecycle handlers with modern setup events.
- Replaced legacy proxy injection with DistExecutor.
- Migrated the internal event bus to IEventBus.
- Preserved public proxy and event bus access.
- Runtime validation: Pending.


### Mod ownership and keybind registration

- Patch: 0006C
- Replaced legacy mod ownership detection with Forge ModList.
- Normalized source paths before ownership comparison.
- Ambiguous ownership is no longer resolved by selecting an arbitrary mod.
- Added explicit mod ID registration for keybindings.
- Preserved automatic ownership detection.
- Class inspection no longer triggers class initialization.
- Runtime validation: Pending.
- LWJGL3 input migration: Deferred to patch 0009.

## Reworked

### Networking and configuration architecture rewrite

- Decision and implementation date: **23 December 2026**
- Patches: 0007A–0007D6B
- Minecraft: 1.16.5 / Forge 36.2.42
- McLib main channel protocol: `6`
- Status: implemented; intermediate compiler diagnostics checked. Runtime, integration and security testing remain pending.

This is a major subsystem rewrite rather than a direct migration of the original networking API. McLib Reboot introduces reusable networking, validation and resource-control infrastructure for dependent mods.

#### Original vs. Reboot

| Original McLib | McLib Reboot |
| --- | --- |
| Forge SimpleNetworkWrapper | Forge SimpleChannel with explicit channel protocols |
| Legacy IMessage registration | DeferredMessage and directional handler factories |
| Java object serialization for generic answers | Explicit typed codec registry |
| Confirmation ID and callback | Session-bound, expiring, one-shot confirmation with permission recheck |
| No central packet rate policies | Connection, packet-type and operation rate limits |
| No central queue budgets | Task-count and wire-payload byte budgets |
| Client-supplied configuration structure | Server-authoritative parameter schema and proposed values |
| Ordinary configuration file writes | Atomic network-update persistence with rollback attempt |
| No dedicated network protection configuration | Configurable Forge COMMON network settings |
| Limited rejection diagnostics | Aggregated rejection counters by reason |

#### Channel architecture and public registration API

Each dispatcher can specify its own mod ID, channel name and protocol. The main McLib channel explicitly uses protocol `6`; dependent mods should explicitly choose their own protocol rather than rely on the legacy single-argument constructor.

```java
public MappetDispatcher() {
    super("mappet", "main", "1");
}
```

The public registration API accepts a message class extending `DeferredMessage`, a message factory, server and client handler factories, and optionally a `PacketPolicy`. A null handler forbids that direction. Prefer one direction per message type.

Example from McLib's own dispatcher:

```java
register(PacketConfirmResponse.class, PacketConfirmResponse::new,
    ServerHandlerConfirm::new, null, new PacketPolicy(17, 40, 80));
```

`PacketPolicy(int maxBytes, int rate, int burst)` defines immutable packet-specific ceilings. Global limits remain applicable. The constructor accepts 1–2,097,152 bytes, 1–2,000 packets per second and a burst of 1–4,000.

Incoming messages are initially size-checked and captured as raw bytes. Direction, session and admission limits are checked before full message decoding and game-thread scheduling. Queued server work rechecks the active player and connection. The initial raw-byte copy still occurs before rate admission; this is not a transport-layer firewall.

#### Typed serialization and request lifecycle

Generic answers no longer use `ObjectInputStream` or `ObjectOutputStream`. `NetworkCodecs` associates a namespaced `ResourceLocation` with a Java type and a `NetworkCodec<T>` implementation.

```java
NetworkCodecs.Entry<Integer> codec = NetworkCodecs.register(
    new ResourceLocation("example", "custom_integer"), Integer.class,
    new NetworkCodec<Integer>() {
        public void encode(PacketBuffer buffer, Integer value) {
            buffer.writeVarInt(value);
        }
        public Integer decode(PacketBuffer buffer) {
            return buffer.readVarInt();
        }
    });
```

Built-in entries: `BOOLEAN`, `INTEGER`, `LONG`, `FLOAT`, `DOUBLE`, `STRING`, `UUID`, `NBT`, `ITEM`. Strings use bounded UTF encoding. Custom codecs must enforce their own allocation and semantic constraints, avoid blocking work and avoid world or file access during serialization.

`IAnswerRequest<T>` declares its expected answer codec. Generic answers carry a callback ID, codec identifier and bounded payload. The callback and expected codec are checked before the custom answer decoder executes. The compact Boolean answer retains a specialized wire representation.

```java
boolean accepted = AbstractClientHandlerAnswer.tryRequestServerAnswer(
    dispatcher, request, answer -> consumeAnswer(answer));
```

The request and callback must agree on their type. A false return indicates local admission failure. Pending callbacks are bounded, session-bound and expire; they are removed on completion or logout. The older void request method throws on local rejection. Expiration does not currently provide a dedicated timeout callback.

#### Secure confirmations

The former bidirectional `PacketConfirm` is replaced by `PacketConfirmRequest` (server to client) and `PacketConfirmResponse` (client to server). The response contains a UUID and a strict Boolean, not client-supplied UI text.

```java
Optional<UUID> pending = ConfirmationService.request(
    player, confirmationMessage,
    sender -> sender.hasPermissions(2),
    confirmed -> {
        if (confirmed) performAction();
    });
```

Here `confirmationMessage` is an `IKey`; the example assumes server-thread execution. An empty result means the request was not admitted. Confirmation state is bound to the original player and connection, removed before execution, expired automatically and cleared on logout or server stop. The permission predicate is checked again before the callback. Applications must include action-specific authorization in that predicate.

#### Network admission and resource management

The central limiter uses token buckets for connection and packet-type rates, queue count and byte budgets, and retained server player state keyed by UUID. Reconnect retention reduces simple rate-limit resets; it is not a permanent identity or distributed abuse-prevention system.

Dependent mods can also limit expensive operations:

```java
if (!NetworkRateLimiter.allowOperation(
        player.connection.getConnection(),
        "mappet:script_execution", 5, 10)) {
    return;
}
```

This API requires an already admitted connection. Use stable operation identifiers, not attacker-controlled or per-request keys. A rejection is not an automatic ban. Queue tickets are released after processing or failure. Byte budgets measure retained wire data, not total JVM heap consumption.

`DecodeLimits` provides shared complexity accounting for supported decoders, including bounded collection and tree processing. Custom decoders must participate explicitly where applicable; the budget does not automatically measure arbitrary Java allocations or CPU work.

#### Server-authoritative configuration

Configuration snapshots and update requests use separate packet types and directions. Clients propose parameter paths and encoded values; the server resolves its own schema and rejects unknown or duplicate paths, invalid types, client-only values and invalid bounds. The entire proposed update is validated before application.

A new extension point on `GenericBaseValue` allows custom value types to define semantic constraints:

```java
@Override
public void validateNetworkValue(GenericBaseValue<?> candidate) {
    super.validateNetworkValue(candidate);
    // Reject values that violate this type's server-side constraints.
}
```

Built-in validation covers numeric ranges, finite floating-point values, array lengths and supported integer modes. Custom value types must preserve schema metadata when copied and implement additional constraints. Re-encoding checks supplement rather than replace semantic validation.

Network updates use temporary-file persistence and atomic replacement, with an attempted rollback on failure. Synchronization follows successful persistence. Unsupported atomic moves cause the update to fail rather than silently fall back to a non-atomic replacement. This does not establish full transaction isolation for arbitrary third-party mutations or guarantee crash durability on every filesystem.

#### Administration and network configuration

`NetworkConfig` registers `mclib-network.toml` as a Forge COMMON configuration. Each peer enforces its local limits; clients cannot override the server's admission policy. The following is a representative TOML rendering of the declared defaults (not a runtime-generated file):

```toml
[confirmations]
maxConfirmationsPerPlayer = 32
maxConfirmationsGlobal = 4096
confirmationTimeoutSeconds = 300

[callbacks]
maxPendingCallbacks = 256
requestTimeoutSeconds = 30

[serialization]
maxAnswerPayloadBytes = 1048576
maxConfigBytes = 1048576
maxTreeDepth = 32
maxTreeNodes = 4096
maxCollectionEntries = 1024

[rateLimiting]
packetsPerSecond = 100
packetBurst = 200
perTypePerSecond = 40
perTypeBurst = 80
maxQueuedPerConnection = 64
maxQueuedGlobal = 512
maxQueuedBytesPerConnection = 8388608
maxQueuedBytesGlobal = 67108864
reconnectRetentionSeconds = 120
maxRetainedPlayers = 4096

[maintenance]
cleanupIntervalMillis = 1000
```

| Setting | Default | Allowed range |
| --- | ---: | ---: |
| `confirmations.maxConfirmationsPerPlayer` | 32 | 1–256 |
| `confirmations.maxConfirmationsGlobal` | 4,096 | 1–16,384 |
| `confirmations.confirmationTimeoutSeconds` | 300 | 1–1,800 |
| `maintenance.cleanupIntervalMillis` | 1,000 | 100–10,000 |
| `callbacks.maxPendingCallbacks` | 256 | 1–4,096 |
| `callbacks.requestTimeoutSeconds` | 30 | 1–300 |
| `serialization.maxAnswerPayloadBytes` | 1,048,576 | 1,024–2,097,152 |
| `rateLimiting.packetsPerSecond` | 100 | 1–2,000 |
| `rateLimiting.packetBurst` | 200 | 1–4,000 |
| `rateLimiting.perTypePerSecond` | 40 | 1–2,000 |
| `rateLimiting.perTypeBurst` | 80 | 1–4,000 |
| `rateLimiting.maxQueuedPerConnection` | 64 | 1–1,024 |
| `rateLimiting.maxQueuedGlobal` | 512 | 1–8,192 |
| `serialization.maxConfigBytes` | 1,048,576 | 1,024–2,097,152 |
| `serialization.maxTreeDepth` | 32 | 4–64 |
| `serialization.maxTreeNodes` | 4,096 | 64–16,384 |
| `serialization.maxCollectionEntries` | 1,024 | 16–4,096 |
| `rateLimiting.maxQueuedBytesPerConnection` | 8,388,608 | 2,097,152–67,108,864 |
| `rateLimiting.maxQueuedBytesGlobal` | 67,108,864 | 2,097,152–268,435,456 |
| `rateLimiting.reconnectRetentionSeconds` | 120 | 10–1,800 |
| `rateLimiting.maxRetainedPlayers` | 4,096 | 128–16,384 |

Increasing rate, burst, queue or serialization limits increases potential CPU and memory pressure. Longer request lifetimes retain callbacks longer; shorter reconnect retention weakens resistance to reconnect resets. Increasing cleanup intervals delays reclamation. Allowed maxima are not recommended operating values. Elevated limits or shortened retention trigger a warning during server operation. Live reload behavior and production defaults still require testing.

#### Diagnostics and compatibility

Rejections are aggregated by reason: `SESSION`, `CAPACITY`, `QUEUE`, `RATE`, `TYPE_RATE`, `OPERATION`, `SIZE`, `DIRECTION`, `DECODE`, `HANDLER`, `OTHER`. `NetworkRateLimiter.rejectedCount()` exposes the total. Periodic logging reports changes rather than logging every rejected packet. Some causes share a category; malformed packets rejected by Forge before McLib admission may follow Forge's own error handling.

The main channel requires protocol `6` on both peers. The display compatibility marker is currently `mclib-network-6`, independent of the release version. Keeping that marker synchronized with the channel protocol remains a maintenance requirement.

#### Validation and deferred work

- Compiler diagnostics: 1,563 before stage 0007; 1,434 after stage 0007D6B. Three remaining network diagnostics depend on the unported GUI hierarchy.
- Full client and dedicated-server launch, malformed-input tests, permission and reconnect tests, codec integration, configuration rollback and concurrent-write tests remain pending.
- Audit dependent mods for removed or changed public interfaces before integration.
- Profile synchronization, queue allocation, decoding and persistence costs after functional stabilization; optimize TPS/MSPT based on measurements.
- Legacy vanilla packet-size ASM modification remains unchanged pending the 0012 audit.
- Complete developer and administrator reference documentation after implementation stabilizes.

## Added

The networking rewrite above introduces the typed codec registry, confirmation service, packet policies, network admission and diagnostics APIs, network configuration and server-side validation contract.

## Breaking Changes

- Removed `NBTUtils.readInfiniteTag(ByteBuf)`.
- Changed the public event bus type to `IEventBus`.
- Removed arbitrary Java object serialization from network answers, including the legacy `ByteBufUtils.readObject` and `writeObject` helpers. Maintainer approved on 2026-12-23; external consumers require migration.
- Replaced `PacketConfirm` with directional confirmation packets and a session-bound service.
- Changed packet registration to `DeferredMessage` and handler factories; typed answer requests now declare their codec.
- Replaced client-supplied configuration schemas with server-authoritative update requests.
- McLib Reboot is required on both client and server; incompatible channel protocols are rejected. Maintainer approved on 2026-12-23.
- Original McLib wire compatibility is not preserved. Public API compatibility for dependent mods must be checked during integration.

## Planned Architectural Changes

These changes are proposals, not implemented functionality.

### Rendering subsystem

- Modernize the rendering architecture.
- Separate rendering interfaces from backend implementations.
- Evaluate optional Nucleus integration.
- Preserve a rendering backend independent of Nucleus.

### Legacy coremod infrastructure

- Audit existing ASM transformations.
- Evaluate modern alternatives.
- Remove obsolete transformations only after explicit approval.

## Documentation Policy

Every intentional removal, replacement, major rewrite or addition
must document:

- Affected subsystem and original behavior.
- Description of the change.
- Technical justification.
- Compatibility impact.
- Patch or commit reference.
- Validation status.
- Maintainer approval for removed functionality.

## Bug Fixes

### Legacy command value parsing defects

**Discovered:** 23 December 2026

**Stage:** 0008A - Command Architecture Audit

**Origin:** Original McLib implementation for Minecraft 1.12.2.

**Status:** Confirmed by source inspection; fixes pending.

#### MC-001 - Invalid Boolean input silently accepted

Affected component: ValueBoolean.parseFromCommand.

Original behavior:

- Unrecognized Boolean input is converted to false.
- Invalid input is reported as successfully parsed.
- An existing configuration value may be unintentionally overwritten.

Required correction:

- Accept only explicitly supported Boolean representations.
- Preserve support for true, false, 1 and 0.
- Reject unrecognized input without modifying the current value.
- Return an accurate parsing result.
- Provide an appropriate localized error message.

#### MC-002 - Double parsing always reports failure

Affected component: ValueDouble.parseFromCommand.

Original behavior:

- Valid numeric input may successfully modify the value.
- The method always returns false, including after successful parsing.
- The caller may report an error despite the value being changed.
- Expected configuration synchronization may be skipped.

Required correction:

- Return success only after successful validation and application.
- Reject malformed and non-finite numeric values.
- Enforce applicable server-side numeric constraints.
- Preserve the previous value when validation fails.
- Integrate with the shared configuration update mechanism.

Both defects originate in the legacy implementation and are
independent of the Minecraft version migration.

Regression tests are required before marking these issues as fixed.


### MC-003 - ValueFloat reports failure after successful modification

- **Discovered:** 2026-12-24
- **Origin:** Legacy McLib
- **Affected class:** `ValueFloat`
- **Affected method:** `parseFromCommand(String)`
- **Severity:** Medium
- **Status:** Confirmed, fix pending
- **Target patch:** 0008C3

#### Description

The method returns `false` even after successfully parsing
and modifying a floating-point configuration value.

This defect is analogous to MC-002 in `ValueDouble`.

#### Potential impact

- Incorrect command failure messages.
- Configuration values modified despite reported failure.
- Persistence and synchronization operations potentially skipped.
- Inconsistent configuration state between memory, disk and clients.

#### Planned resolution

- Return an accurate operation result.
- Reject invalid, non-finite and out-of-range values.
- Validate input before modifying the active configuration.
- Preserve the previous value when validation fails.
- Integrate command-based updates with server-side configuration
  validation, persistence and synchronization.

#### Validation

Confirmed through source code inspection.
Runtime impact and regression tests remain pending.

