# Network security model and operational limits

## Trust boundary

Clients are untrusted even when authenticated. Servers are also untrusted inputs from the client decoder's perspective. A successful handshake proves protocol agreement, not authorization. A permission response is a UI hint, not a transferable grant. A confirmation response is a decision, not a command. McLib does not provide encryption, authentication independent of Minecraft, or a general DDoS firewall.

| Threat | Implemented mitigation | Residual risk |
|---|---|---|
| Arbitrary object deserialization | Typed registered answer codecs | Unsafe custom codecs |
| Wrong-direction traffic | Forge direction metadata and handler checks | Raw SimpleChannel bypass |
| Oversized messages | Pre-capture size check and bounded payload buffers | Forge transport allocations before McLib |
| Deep or wide structures | Explicit depth, node and collection budgets | Decoders not using budgets; decoded expansion |
| Packet flooding | Total and per-type token buckets | Distributed traffic and expensive admitted work |
| Game-thread backlog | Task and wire-byte tickets | Actual heap and CPU not bounded by wire size |
| Reconnect resets | Retained UUID rate state | New identities and expiry |
| Stale queued work | Connection and live player checks | Application target state can change |
| Callback replay | Session, expected codec, deadline and consumption | Application callback correctness |
| Confirmation forgery | Server-held UUID, player/connection binding and permission recheck | Authorized malicious actions and unsafe callbacks |
| Config schema injection | Server-owned schema, detached validation and transaction | MC-004–007, custom value side effects |

## Default settings

Forge COMMON configuration: `mclib-network.toml`. Each peer enforces its local limits; they are not automatically negotiated. Values below are source defaults, not measured capacity recommendations for every server.

| Key | Default | Allowed range |
|---|---:|---:|
| confirmations.maxConfirmationsPerPlayer | 32 | 1–256 |
| confirmations.maxConfirmationsGlobal | 4096 | 1–16384 |
| confirmations.confirmationTimeoutSeconds | 300 | 1–1800 |
| callbacks.maxPendingCallbacks | 256 | 1–4096 |
| callbacks.requestTimeoutSeconds | 30 | 1–300 |
| maintenance.cleanupIntervalMillis | 1000 | 100–10000 |
| serialization.maxAnswerPayloadBytes | 1048576 | 1024–2097152 |
| serialization.maxConfigBytes | 1048576 | 1024–2097152 |
| serialization.maxTreeDepth | 32 | 4–64 |
| serialization.maxTreeNodes | 4096 | 64–16384 |
| serialization.maxCollectionEntries | 1024 | 16–4096 |
| rateLimiting.packetsPerSecond | 100 | 1–2000 |
| rateLimiting.packetBurst | 200 | 1–4000 |
| rateLimiting.perTypePerSecond | 40 | 1–2000 |
| rateLimiting.perTypeBurst | 80 | 1–4000 |
| rateLimiting.maxQueuedPerConnection | 64 | 1–1024 |
| rateLimiting.maxQueuedGlobal | 512 | 1–8192 |
| rateLimiting.maxQueuedBytesPerConnection | 8388608 | 2097152–67108864 |
| rateLimiting.maxQueuedBytesGlobal | 67108864 | 2097152–268435456 |
| rateLimiting.reconnectRetentionSeconds | 120 | 10–1800 |
| rateLimiting.maxRetainedPlayers | 4096 | 128–16384 |

Queue globals are per logical side. Byte budgets count wire payload, not JVM memory. The limiter also caps tracked packet types and operation keys at 256 each per state. Operation identifiers must be stable developer-defined strings of at most 128 characters. Rate and burst are positive. Packet policies can only tighten shared per-type limits. A full retained-player table rejects new states until cleanup; do not treat it as an unlimited cache.

## Authorization and persistence

Server handlers must authorize every operation using the actual sender. Resolve targets from server-owned state, verify existence, ownership, dimension, range and current permissions as applicable. Built-in config requests and updates require operator authorization; item insertion has its own creative/config/operator condition. Never infer authority from a packet's class or a client-side permission result.

Config update validation rejects unknown paths, duplicate paths, client-only values, invalid lengths, trailing data, nonfinite numeric values, incompatible array sizes and noncanonical encodings as implemented. Transactions use detached candidates and backups; persistence precedes synchronization. Quarantine prevents further saves after failed rollback. Recovery and synchronization retry are not implemented as a general automatic service. The pending 0009 hierarchy defects limit confidence in filtering and copying; do not promise complete isolation until verified.

## Observability

Rejection reasons: SESSION, CAPACITY, QUEUE, RATE, TYPE_RATE, OPERATION, SIZE, DIRECTION, DECODE, HANDLER, OTHER. Counters are aggregate, not a complete security audit trail. Server maintenance reports changed counts approximately every 60 seconds when ticking. Elevated settings generate warnings. Investigate sustained rejection increases together with queue occupancy, CPU, memory, MSPT and legitimate workload. Do not automatically raise limits to silence warnings. Avoid logging secrets or entire untrusted payloads.

## Verification requirements (pending unless separately evidenced)

- Protocol mismatch, absent peer, registration order and direction tests.
- Dedicated server startup without client-only classes being loaded.
- Invalid lengths, truncated/trailing bytes, invalid ordinals, depth and cumulative complexity tests; verify no handler effects on rejection.
- Queue and byte saturation, ticket release on success/failure, reconnect retention and cleanup; measure memory and tick latency.
- Unknown, expired, duplicate, wrong-session and wrong-codec answers; callback exceptions and logout cleanup.
- Confirmation replay, cross-player response, expiry, permission revocation and server shutdown.
- Configuration schema rejection, rollback, persistence failure, quarantine and post-commit synchronization failure; resolve MC-004–007 first.
- Representative Mappet and Blockbuster traffic with Spark/MSPT profiling, including integrated and dedicated servers.

These are acceptance tests to implement or execute, not a list of passed tests. The current full McLib build is still blocked by remaining porting errors. The 22 command regression tests from 0008 do not validate network runtime behavior.

See [architecture](../architecture/network.md) and [API guide](../api/network.md).
