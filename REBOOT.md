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

No major subsystem rewrites have been completed yet.

## Added

No new functionality documented yet.

## Breaking Changes

- Removed `NBTUtils.readInfiniteTag(ByteBuf)`.
- Changed the public event bus type to `IEventBus`.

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
