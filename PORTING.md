# McLib Reboot — porting log

## 0001 — Forge 1.16.5 build baseline

- Upstream: McHorse / McLib, branch `1.12`, commit
  `e3f03025e95cefd974edf3c9864059ab12eac4b9` (upstream version 2.4.3).
- Target: Minecraft 1.16.5, Forge 36.2.42, Java 8, official 1.16.5 mappings.
- Toolchain: Gradle 8.4, ForgeGradle range copied from the tested reference MDK.
  The exact resolved ForgeGradle version should be recorded before pinning it.
- Preserve the mod ID `mclib`, Java packages and original MIT license.
- Temporary version `2.4.3-reboot-alpha.0` denotes a development baseline, not a release.
- All 323 upstream Java source files are untouched.
- Old mcmod.info replaced by mods.toml; pack metadata uses format 6.
- Legacy FMLCorePlugin manifest and launch arguments removed from the build,
  not from the original Java source. They cannot be used as-is on 1.16.5.
- Legacy language tools retained; .lang files and their contents are unchanged.
  JSON localization migration remains pending.
- Original version replacement (%VERSION%) must be migrated when updating McLib.java.
- Original update URL in Java is legacy and will be removed/replaced when porting
  the entrypoint; no new update checker is configured in mods.toml.
- Ctrl+Shift+B runs compileJava with extended error reporting, using
  java.import.gradle.java.home from VS Code settings. Open this repo as a workspace.

### Validation

The reference MDK was successfully built on the developer's Windows machine.
The bootstrap is not a working mod yet. First validate resource processing,
then compile all original sources and retain the error log. Do not use runClient
or publish a JAR until the port is implemented and tested.

### Coremod inventory — pending replacement

| Original transformer | Original purpose | Porting target to investigate |
| --- | --- | --- |
| EntityRendererTransformer | Overlay pre/post hooks, capture camera matrix after camera transform | Forge render events or carefully targeted Mixin |
| SimpleReloadableResourceManagerTransformer | Resolve MultiResourceLocation using RLUtils | Resource manager hook / resource adapter |
| PacketBufferTransformer | Replace legacy payload size constants | Audit target semantics and limits; do not blindly increase vanilla limits |
| CPacketCustomPayloadTransformer | Replace legacy custom payload size constants | Same audit; bounded transport if necessary |

Keep every original feature in the compatibility matrix, including these hooks.
The legacy ASM implementation is not functional under the new build yet.


### Patch 0004 - NBT migration

- Migrated legacy Minecraft 1.12.2 NBT classes to 1.16.5.
- Adapted NBT constructors, factories and serialization methods.
- Preserved existing serialized NBT key names.
- Removed `NBTUtils.readInfiniteTag(ByteBuf)`.
- Reason: unbounded NBT deserialization and no internal callers.
- Preserved all four float-list and vector utility methods.
- Legacy API removal approved by the maintainer on 2026-12-23.
- External consumers must migrate to bounded NBT deserialization.
- External compatibility and runtime serialization tests are pending.

Compiler diagnostics:
- Before: 2020
- After: 1832
- Reduction: 188

## Patch 0005 - Minecraft entity and utility API migration

Date: 2026-12-23

- Migrated legacy Minecraft class references.
- Adapted entity rotation, position and interpolation APIs.
- Updated DummyEntity constructor and equipment handling.
- Migrated operator permission checks.
- Adapted block and entity ray tracing.
- Modified 33 Java source files.
- Reduced compiler diagnostics from 1832 to 1666.
- Total reduction: 827 diagnostics (33.17%).
- No remaining compiler diagnostics in DummyEntity, OpHelper and RayTracing.

Runtime validation pending:
- DummyEntity construction and attributes.
- Equipment slot behavior.
- Operator permission semantics.
- Ray tracing behavior.
- Rendering and interpolation correctness.


## Patch 0006 - Forge infrastructure migration

Date: 2026-12-23

### 0006A - Lifecycle and initialization

- Migrated Forge lifecycle events.
- Migrated proxy initialization and event bus infrastructure.
- Compiler diagnostics: 1666 -> 1595.

### 0006B - Forge events

- Migrated player connection and disconnection events.
- Migrated tick events and configuration synchronization.
- Isolated client-specific event registration.
- Compiler diagnostics: 1595 -> 1578.

### 0006C - Mod ownership

- Migrated mod discovery and metadata access.
- Reworked keybind ownership resolution.
- Added explicit mod ID registration.
- Compiler diagnostics: 1578 -> 1563.

### Results

- Diagnostics eliminated in patch 0006: 103.
- Total diagnostics eliminated: 930 of 2493.
- Overall diagnostic reduction: 37.30%.
- Full compilation: Pending.
- Runtime validation: Pending.
- No intentional feature removals.


## 0007 - Networking and Configuration Architecture

**Date:** 23 December 2026

**Status:** Implementation completed at the current porting stage.
Runtime and integration validation pending.

**Target:** Minecraft 1.16.5 / Forge 36.2.42

### Objective

Replace the legacy Minecraft 1.12.2 networking infrastructure
with a modern, extensible and resource-controlled architecture.

This stage includes substantial subsystem redesign beyond
the requirements of a direct Forge API migration.

See REBOOT.md for architectural comparisons, public API examples,
configuration parameters and compatibility changes.

### Patch history

#### 0007A - Forge Networking Migration

- Replaced SimpleNetworkWrapper with SimpleChannel.
- Migrated message registration and dispatch.
- Introduced explicit protocol compatibility checks.
- Migrated packet handlers to NetworkEvent.Context.
- Introduced game-thread scheduling.
- Preserved existing packet functionality where applicable.

#### 0007B - Packet Serialization Migration

- Migrated packet serialization to PacketBuffer.
- Updated string, NBT and ItemStack serialization.
- Introduced validation of serialized enum values.

#### 0007B2 - Typed Serialization

- Removed Java Object Serialization from network answers.
- Removed legacy arbitrary object serialization helpers.
- Introduced NetworkCodec and NetworkCodecs.
- Added built-in codecs and custom codec registration.
- Introduced namespaced codec identifiers.
- Updated IAnswerRequest to declare its expected answer codec.
- Introduced bounded answer payloads.
- Corrected nullable permission response handling.

#### 0007C - Network Handler Migration

- Migrated client screen access.
- Migrated server and player access.
- Updated inventory and sound handling.
- Added defensive checks for missing configuration and empty items.
- Deferred GUI hierarchy compatibility errors to the GUI port.

#### 0007D1 - Secure Confirmation Architecture

- Replaced the bidirectional PacketConfirm.
- Introduced PacketConfirmRequest and PacketConfirmResponse.
- Introduced ConfirmationService.
- Bound confirmations to player identity and network session.
- Introduced UUID-based confirmation identifiers.
- Added one-shot execution and expiration.
- Added permission revalidation before execution.
- Added logout and server shutdown cleanup.
- Introduced configurable confirmation limits.
- Added bounded confirmation text decoding.

#### 0007D2 - Request Lifecycle and Network Limits

- Reworked pending client answer management.
- Introduced bounded callback registration.
- Added request expiration and session validation.
- Added callback cleanup on disconnect.
- Introduced tryRequestServerAnswer.
- Added configurable answer payload limits.
- Introduced per-player confirmation accounting.

#### 0007D3 - Safe Codec Execution

- Deferred generic answer decoding until callback validation.
- Added expected codec verification.
- Added strict Boolean decoding.
- Added trailing-data validation.
- Added network connection verification before client handling.
- Prevented unsolicited answers from invoking custom answer codecs.

#### 0007D4 - Network Rate Limiting

- Introduced NetworkRateLimiter.
- Implemented token-bucket rate limiting.
- Added connection-wide and packet-type limits.
- Introduced public operation-specific rate limiting.
- Added per-connection and global queue limits.
- Introduced queue admission tickets.
- Added ticket release on completion and failure.
- Added active connection checks before server-side execution.

#### 0007D5A - Network Security and Serialization

- Introduced bounded configuration and permission decoding.
- Added collection, recursion and node limits.
- Added enum and numeric value validation.
- Deferred expensive configuration decoding until authorization.
- Separated configuration snapshots from update requests.
- Introduced server-side schema validation.
- Migrated remaining affected legacy Forge serialization helpers.
- Corrected additional ItemStack and permission API incompatibilities.

#### 0007D5B - Resource and Session Management

- Introduced DeferredMessage.
- Separated raw packet capture from full message decoding.
- Added admission checks before full decoding.
- Added per-connection and global wire-payload byte budgets.
- Added retained player rate-limit state keyed by UUID.
- Introduced reconnect retention and bounded retained state.
- Added explicit server-side session cleanup.
- Added active player verification before queued execution.
- Corrected PacketRequestPermission inheritance in the B1 hotfix.

#### 0007D5C - Network API and Diagnostics

- Introduced PacketPolicy.
- Added packet-specific payload, rate and burst ceilings.
- Introduced independently versioned network channels.
- Added aggregated rejection diagnostics.
- Added warnings for elevated network configuration limits.
- Updated mod compatibility handling.

#### 0007D5D - Server-Authoritative Configuration

- Replaced client-supplied configuration schemas with update proposals.
- Introduced parameter-path-based updates.
- Resolved parameter types using the server-owned schema.
- Added unknown and duplicate parameter rejection.
- Added validation of client-only values and server-side constraints.
- Added validation of complete update batches before application.
- Updated the McLib main channel protocol to version 6.

#### 0007D6A - Configuration Integrity

- Introduced validateNetworkValue as a public validation extension point.
- Added explicit semantic validation of network configuration values.
- Preserved integer mode metadata during value copying.
- Added temporary-file persistence and atomic replacement.
- Introduced rollback attempts on persistence failure.
- Coordinated network updates with deferred configuration saving.
- Restricted synchronization to successfully persisted updates.

#### 0007D6B - Final Network Hardening

- Introduced shared decoding complexity accounting.
- Unified operation admission with established session state.
- Added centralized network error classification.
- Added rejection counters grouped by reason.
- Separated release compatibility from protocol compatibility.
- Updated the display compatibility marker to mclib-network-6.
- Preserved protocol version 6.

### Compilation results

Full compiler diagnostics were collected using:

- Gradle 8.4
- Forge 36.2.42
- Official Minecraft 1.16.5 mappings
- Java 21.0.9 Gradle runtime
- Java 8 compilation toolchain
- Extended javac diagnostic limits

| Checkpoint | Compiler errors |
| --- | ---: |
| Original porting baseline | 2493 |
| Before 0007 | 1563 |
| 0007A | 1479 |
| 0007B | 1474 |
| 0007B2 | 1474 |
| 0007C | 1469 |
| 0007D1 | 1462 |
| 0007D2 | 1462 |
| 0007D3 | 1462 |
| 0007D4 | 1462 |
| 0007D5A Part 1 | 1440 |
| 0007D5A Part 2 | 1434 |
| 0007D5B1 | 1435 |
| 0007D5B1 Hotfix | 1434 |
| 0007D5B2 | 1434 |
| 0007D5C | 1434 |
| 0007D5D | 1434 |
| 0007D6A | 1434 |
| 0007D6B | 1434 |

Stage reduction: 129 compiler diagnostics (8.25%).

Total reduction from original baseline:
1059 compiler diagnostics (42.48%).

The complete project does not compile yet.
Unchanged diagnostic counts do not establish runtime correctness.

### Remaining network-related compiler diagnostics

Three known diagnostics remain in client network handlers:

- ClientHandlerConfig: two incompatible GUI type conversions.
- ClientHandlerConfirm: GuiConfirmationScreen is not yet a Screen.

These diagnostics depend on the legacy GUI hierarchy and are
deferred to stage 0010.

### Compatibility decisions

Approved by the maintainer on 23 December 2026:

- McLib Reboot is required on both client and server.
- Original McLib wire compatibility is not preserved.
- Arbitrary Java Object Serialization is removed from networking.
- Typed codecs replace arbitrary serialized Java objects.
- Network limits are configurable within validated ranges.
- Security-critical validation is not optional.
- Dependent mods may define independent channel protocols.
- The legacy vanilla packet-size modification remains unchanged
  pending the dedicated ASM audit in stage 0012.

Public API changes require migration and integration checks
for dependent mods.

### Current limitations

- Initial raw packet capture occurs before rate admission.
- Queue byte budgets measure wire data rather than total heap usage.
- Custom codecs must enforce their own allocation and complexity limits.
- Reconnect retention is bounded and is not permanent abuse prevention.
- Atomic configuration replacement does not guarantee complete
  transaction isolation or filesystem crash durability.
- Callback expiration does not expose a dedicated timeout callback.
- The display compatibility marker must remain synchronized
  with the main channel protocol.
- Network configuration live reload behavior requires validation.
- Recommended network limits are preliminary.

### Deferred validation

After successful compilation and initial Minecraft launch:

- Client and dedicated-server startup.
- Channel registration and protocol compatibility.
- Connection rejection for missing or incompatible McLib versions.
- Packet direction enforcement.
- Malformed and oversized packet rejection.
- Codec registration and expected-type validation.
- Callback expiration and disconnect cleanup.
- Confirmation ownership, replay prevention and permission rechecks.
- Queue saturation and ticket release.
- Reconnect rate-limit retention.
- Configuration authorization and schema validation.
- Atomic persistence and rollback failure scenarios.
- Concurrent configuration mutation.
- Integration with dependent mods.
- Network configuration generation and limit validation.
- Sustained multiplayer load testing.

### Performance follow-up

The current stage prioritizes architectural correctness,
bounded resource consumption and extensibility.

Dedicated TPS and MSPT optimization is deferred until functional
stabilization and representative profiling.

Future profiling targets include:

- Rate limiter synchronization and contention.
- Network buffer allocation and garbage collection.
- Session cleanup and retained state.
- Packet decoding and game-thread scheduling.
- Configuration validation and persistence.
- High-frequency operations in dependent mods.

No measured TPS or MSPT improvement is claimed at this stage.

### Documentation follow-up

Complete developer and administrator documentation will be
prepared after implementation stabilizes.

Documentation must cover public APIs, migration examples,
configuration defaults, allowed ranges, security contracts,
integration requirements and operational risks.

### Next stage

0008 - Brigadier Command Architecture Migration.



## 0008 - Command Architecture Reboot (final audit, 2026-12-24)

- 0008A: audited legacy command classes, permissions, parsing and help; recorded MC-001–002.
- 0008B1–B5D: introduced CommandSpec, ArgumentSpec, Arguments, CommandContext, CommandExecutor, ArgumentResolver, BrigadierBridge, CommandHelp and HelpMode; added native resolvers, validation, help modes, aliases, serializer checks and safe exception handling.
- 0008B6: isolated command regression harness; 17 checks passed after CommandSource fixture correction.
- 0008C1: migrated L10n to native text components and eight JSON locales.
- 0008C2: migrated command bases and configuration commands; removed /cheats; added bounded numeric parsing.
- 0008C3: corrected boolean, float and double parsing (MC-001–003); prepared 38 configuration checks.
- 0008C4: shared command/network configuration transaction service.
- 0008D: Forge RegisterCommandsEvent registration for each dispatcher.
- 0008E1–E2: audit and hardening: one-shot transactions, rollback quarantine, post-persistence synchronization handling, nested configuration paths, bounded suggestions, complete registration budget and localized persistence errors.
- 0008E3: five additional command budget tests; configuration tests blocked by main compilation and GUI coupling. MC-004–007 documented in commit 7f8fe90 and deferred to 0009.
- 0008E4B: final audit: no searched legacy command symbols in command package; registration inspected; eight JSON locales parsed; /cheats source and localization keys absent; tracked diff check clean apart from line-ending warnings. Forced command regression rebuild: 22 passed, 0 failed, exit 0, 14 seconds. Full compileJava: 1350 errors, exit 1, 13 seconds; zero matching diagnostics in commands, McLib.java and ConfigUpdateService.java. Baseline 1434, reduction 84. Overall baseline 2493, reduction 1143 (45.85%).
- 0008E4C: developer API reference and architectural design record. See docs/api/commands.md.

Remaining gates: staged diff review and milestone commit; 38 configuration checks BLOCKED (zero executed); live Minecraft and dedicated server integration, reload and localization rendering pending. Full build is not successful. The milestone concerns command architecture, not release readiness.


## Network documentation follow-up

Added architecture, API and security guides for milestone 0007 and the configuration integration from 0008. References are based on the 0008E1 source audit and subsequent transaction patches. No Java changes; examples have not been independently compiled. Full network integration and load tests remain pending.
