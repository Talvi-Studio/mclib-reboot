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

