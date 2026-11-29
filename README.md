# Create: Re-Packager Fix

**A server-side fix for the Create Re-Packager duplication exploit.**

When a fragmented package arrives with insufficient ingredients for its crafting order, the Re-Packager still outputs a package containing a full copy of the recipe materials — allowing infinite item duplication. This mod patches `PackageRepackageHelper.repackBasedOnRecipes` via Mixin so packages are only produced when the inventory can actually supply the required items.

## The Vulnerability

Affected: Create 6.0.8 (1.20.1), 6.0.10 (1.21.1), and the Create Fly ports (1.21.11 / 26.2).

**The chain:**

1. Crafting arrangements configured on the **Factory Gauge** are not validated against inventory — recipe materials do not have to match the requested items (the consistency check exists in the Redstone Requester path but is missing in the Factory Gauge path).
2. When the inventory is short, `repackBasedOnRecipes` still generates a package entry with `packagesToCreate == 0`.
3. `PackagerBlockEntity.tick()` copies the package out **before** checking its count (`heldBox = entry.stack.copy()` precedes `count--`), so a count-0 package is emitted as a real one — **an empty inventory produces a package containing a full set of recipe materials out of thin air**, infinitely exploitable through the Factory Gauge's recurring restock requests.

**Upstream status:** reported since Create 6.0.3 (2025-03), still open — [#8082](https://github.com/Creators-of-Create/Create/issues/8082), [#8046](https://github.com/Creators-of-Create/Create/issues/8046), [#8155](https://github.com/Creators-of-Create/Create/issues/8155). Commit [3e662789](https://github.com/Creators-of-Create/Create/commit/3e662789) only fixed the oversized-material variant (`copyWithCount(1)`); the core defect remains unfixed in the upstream dev branch.

## The Fix

A Mixin patch on `repackBasedOnRecipes` using **two-phase validation**:

1. **Check first** — verify all recipe materials are available (NBT-exact match); if any is missing, abort the whole round without consuming anything.
2. **Consume second** — only after everything is confirmed available, deduct the inventory uniformly (no partial consumption, so players never lose invested materials).
3. **Zero-count guard** — when `packagesToCreate == 0` (inventory cannot support even a single craft), no package is generated.

All normal behavior (sufficient stock, multi-recipe orders, etc.) is identical to vanilla.

## Supported Platforms

| Loader | Minecraft | Create | Status |
|---|---|---|---|
| Forge | 1.20.1 | 6.0.8 | ✅ Released |
| NeoForge | 1.21.1 | 6.0.10 | ✅ Released |
| Fabric (Create Fly) | 1.21.11 | 6.0.9 | ✅ Built, pending in-game verification |
| Fabric (Create Fly) | 26.2 | 6.0.9 | 🚧 Project scaffolded, build environment in progress |

Jars are named per platform: `create_re_packager_fix-1.20.1-forge-1.1.0.jar`, `create_re_packager_fix-1.21.1-neoforge-1.1.0.jar`, etc.

## Installation

1. Download the jar matching your platform (see above).
2. Drop it into the server's `mods` folder.
3. Restart the server.

Clients do **not** need to install the mod (`IGNORE_SERVER_VERSION`).

## Configuration

`config/create_re_packager_fix-common.toml`:

- `packageSlots` (default `9`, range `1–256`) — number of item slots a recipe package may hold. Keep it at `9` unless another mod enlarges Create package capacity, in which case set it to that mod's capacity. Every produced package is read back and verified before any ingredients are consumed; if the contents do not round-trip, the craft is skipped instead of voiding items. On 1.20.1 `PackageItem.getContents` restores the handler size from NBT, so a larger value works out of the box; on 1.21.1 `getContents` is hardcoded to 9, so a companion mod overriding it is required.

## Verification

Feed the Re-Packager an anomalous package (empty inventory + a crafting order claiming 64 crafts):

- **Without this mod:** 1 package containing a full set of recipe materials is output (duplication).
- **With this mod:** 0 packages are output (fixed).

All test packages (Forge NBT + NeoForge/Fabric Data Components formats, including normal-output controls and partial-material scenarios) are in [`TEST_PACKAGES.md`](TEST_PACKAGES.md).

## Compatibility

- Works alongside other fix mods (e.g. Create Security Patch).
- Compatible with **Create: Extra Gauges** — factory-gauge recipes wider than 3×3 are packed correctly. Recipes whose pattern (after merging identical ingredients, as Extra Gauges does) still needs more than the 9 package slots are skipped instead of emitting a corrupted package or voiding the surplus ingredients; those materials are returned through the normal repack path.
- Do **not** combine with a pre-patched Create jar (e.g. a manually rebuilt "fix" build) — the patch is idempotent, but running both is unnecessary.
- If a future Create version changes `repackBasedOnRecipes`, the mixin will fail loudly at startup (`defaultRequire = 1`) — update the mod accordingly.

## License

MIT — see [LICENSE](LICENSE).
