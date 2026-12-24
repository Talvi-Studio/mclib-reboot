# Network Architecture Reboot

Forge 1.16.5 | Milestone 0007, with configuration integration from 0008

## Purpose and status

McLib provides a shared transport and application-level safety layer for dependent mods. The reboot replaces legacy transport assumptions with explicit message directions, typed answer codecs, bounded admission, session-aware callbacks and server-owned configuration schemas. This is an architectural redesign, not merely a mapping update. Original dispatcher and handler work by Ernio (Ernest Sadowski) remains credited in source.

The implementation has been inspected in the 0008E1 source snapshot and subsequent configuration patches. Full Minecraft integration, dedicated-server loading, adversarial load testing and TPS/MSPT measurements remain pending. The design reduces exposure; it is not a proof of security or a benchmark result.

## Design decisions

| Decision | Reason | Trade-off |
|---|---|---|
| Forge SimpleChannel | Native transport and direction metadata | Both peers must agree on registration and wire format |
| Strict protocol equality | Reject incompatible peers before normal traffic | No transparent legacy interoperability |
| DeferredMessage | Delay expensive application decoding until admission | A bounded wire copy still occurs before admission |
| Typed codec registry | Eliminate arbitrary Java object deserialization for answers | Explicit schemas and codec maintenance |
| Separate confirmation request and response | Client cannot supply a server action or callback | Server retains bounded pending state |
| Shared admission | Bound work across dependent dispatchers | Shared synchronized accounting needs profiling |
| Server-owned config schema | Client proposes values, not authority or schema | Custom values need correct copy and validation contracts |

## Transport and protocol

`AbstractDispatcher` wraps a `SimpleChannel` identified by a namespaced `ResourceLocation`. Both version predicates use exact equality. The one-argument constructor uses channel `main` and protocol `5`; McLib's own `Dispatcher.DISPATCHER` explicitly uses protocol `6`. These are independent channel versions, not interchangeable labels. McLib is required on both peers. External mods should explicitly version their own channels and bump their protocol for incompatible changes. Registration IDs are sequential, so both peers must register the same messages in the same order. Register once during appropriate common initialization, not on every world load.

## Receive pipeline

```mermaid
flowchart TD
 A[Forge frame] --> B[Inbound size ceiling]
 B --> C[Capture bounded wire bytes]
 C --> D[Direction and sender check]
 D --> E[Shared admission and ticket]
 E --> F[Decode under budget]
 F --> G[Enqueue game-thread work]
 G --> H[Recheck connection and session]
 H --> I[Handler authorization and action]
 I --> J[Optional reply and release ticket]
```

The decoder checks size before allocating the captured payload. Its ceiling is the smaller of the packet policy and the larger configured answer/config payload limit plus 1024 bytes. A factory constructs an empty message and captures bytes; it must not perform expensive work. Direction and sender checks precede admission. Admission reserves both a task and its wire-byte cost. `decodeInbound()` invokes `fromBytes` within a thread-local decode scope, rejects trailing bytes and releases the temporary buffer. Decoding is not automatically moved to the game thread: handlers run through `enqueueWork`, while packet decoding must remain safe off-thread. Config updates and answer payloads deliberately defer additional interpretation until the relevant schema or callback is available.

The server rechecks the sender's live player identity and connection before executing queued work. The client handler checks the active connection. A ticket is released on completion or failure; close is idempotent. Rejected messages do not enter normal application handling. Forge-level failures may have different connection consequences from application rejection.

## Resource accounting

Token buckets use monotonic time and limit total traffic per connection and traffic per message class. Packet-specific policies can tighten the per-type limit. The server retains rate state by player UUID across reconnects for a bounded period. Task and wire-byte ceilings apply per connection and globally per logical side. Operation buckets can separately limit expensive semantic actions, even when several packet types reach the same action. Operation keys must be developer-defined, not derived from user input.

This bounds admitted work, not total JVM heap, bandwidth or CPU time. Decoded objects can be larger than wire bytes; custom handlers may still be expensive. The synchronized limiter is intentionally simple and must be profiled before optimization.

## Request/answer lifecycle

A client request declares its expected `NetworkCodecs.Entry<T>`. The client registers a bounded pending callback with connection identity, deadline and monotonically increasing integer ID. The server returns a typed answer. The client checks the ID, connection and codec identifier before decoding the answer body using the locally expected codec. Matching callbacks are removed before execution; expired, unknown or mismatched responses are ignored. Timeout and logout cleanup discard callbacks, rather than invoking them with fabricated results. `PacketBoolean` is a compact specialized answer.

## Confirmation lifecycle

The server creates a random UUID and retains the player, connection, deadline, authorization predicate and callback. It sends a prompt (`PacketConfirmRequest`). The client returns only UUID and decision (`PacketConfirmResponse`, exactly 17 bytes). The server verifies ownership, consumes the pending entry, checks expiry and re-evaluates authorization before invoking the callback. Duplicate responses cannot execute the same pending callback twice. Disconnect, timeout and server shutdown remove pending entries. A confirmation is not permission; it is consent to an already authorized operation.

## Configuration synchronization

`PacketConfig` carries server-to-client configuration data. `PacketConfigUpdate` carries client-to-server module ID, paths and value bytes, not client-defined value types or schema. The server resolves paths against its own configuration, rejects invalid or duplicate paths and client-only values, decodes into detached candidates, validates and checks canonical encoding. The 0008 `ConfigUpdateService` shares transaction logic between commands and packets, persists before synchronization, rolls back on failure and quarantines a configuration if rollback fails. Synchronization failures after persistence are logged rather than reported as an unsuccessful commit. Arbitrary custom setter side effects are not guaranteed reversible.

MC-004 through MC-007 remain open: GUI coupling, filter reparenting, incomplete copy metadata and recursive hierarchy behavior. In particular, server-side filtering must not be treated as a fully verified confidentiality boundary until 0009 resolves these defects. See REBOOT.md.

## Maintenance and future work

Server tick maintenance expires confirmations and retained rate state, warns about elevated limits and periodically reports rejection counts by reason. Client tick/logout maintenance clears stale callbacks. Full lifecycle and dedicated-server tests, malformed-packet tests, saturation tests, reconnect tests and realistic Mappet/Blockbuster workload profiling are required before claiming production robustness. Do not optimize away admission or authorization merely to reduce packet latency.

See [API guide](../api/network.md) and [security model](../security/network.md).
