# Tyr Prefab — native catalog pilot

**Standalone source:** imported in [PR #3](https://github.com/heatwaveqc/Tyr-Prefab/pull/3); pack instructions below describe historical donor integration. Run `gradle --no-daemon check jar` with Java 21 / Gradle 9.2.1. No installed cutover or release implied.

Owner direction 2026-11-28, TMM #804. Standalone addon module for Minecraft 1.21.1, NeoForge 21.1.265, Java 21, exact Prefab 1.0.9. No TMM or Custom Addon dependency. Initial implementation is a **draft, not compiled or accepted**. Do not install/index until reviewed.

## Content pack contract

Copy the same operator-authored `config/tyr_prefab/houses.json` and native Prefab scanner-exported gzip JSON files to client and server. Restart to reload. Add custom thumbnail textures in a normal resource pack. Example:

```json
{"schema":1,"houses":[{"id":"example:oak_lodge","name":"Oak Lodge","file":"oak_lodge.gz","sha256":"<actual lowercase SHA-256 of gzip bytes>","picture":"example:textures/gui/oak_lodge.png"}]}
```

The ordered list extends the enabled native starter styles; no enum injection, no custom packet type, no replacement placement engine. The original Starter House item is unchanged. Custom authored houses use Prefab's base Structure so their blocks and block entities are retained without stock house-specific automatic furnishings. Native preview, native position/facing serialization, native build result, native item consumption and built-house flag remain authoritative. Optional `preserveOmitted:true` uses the native clearing hook to retain absent voxels (the native preflight still checks the full footprint). The catalog is operator-controlled and the server matches ID + exact digest; only local approved files, not player uploads. One enabled stock style is sufficient; the zero-stock-style configuration is an outstanding UI edge case. Initially rejects entity-spawning structures, invalid/out-of-footprint blocks, oversized assets and unloaded destination chunks.

## Development

`gradle -p compat/tyr-prefab test` (Java 21, Gradle 8.12+). For a local exact binary use `-PprefabJar=/path/to/prefab-neoforge-1.0.9.jar`; build verifies SHA-512. No external JAR committed. The native format and hooks were inspected via javap on the exact 9,191,338-byte Prefab 1.0.9 file, SHA-512 f395c56c2c5ebb2b2852570a49e4d0a2a356e0797c69c2cb24e510be9587e06edb5bc978e8e59541e02a5dd5cf5143c9820949133fa4908645233194224f66cf (see canonical pack pin for exact digest).

## Required next slices

- Compile/test mixin target descriptors against the exact NeoForge environment; verify the UI branch for zero/one/many enabled stock styles and cached selected custom preview, rotation, failure handling, client/server catalog mismatch.
- Convert and audit 18 existing TMM NBT generators to native Prefab data (including origin, shape, air, sub-blocks, block state and tile NBT fidelity); no house redesign. Native scan-export format is the first supported data format, offline vanilla NBT conversion is now implemented; run the candidate workflow below. Decide data-driven optional native shaft support for authored structures while preserving stock behavior; no silently discarded features.
- Validate native FTB Chunks and TreeChop behavior, bounds, strict mode, block-entity inventories, hostile packets, double-submit, held-item selection, partial failure; native stock packet path needs its own authority audit. No new gameplay authorization implied.
- Progression writer replaces 19 per-house rewards with one ordinary native Starter House entitlement only after addon integration/QA; reconcile existing paper rewards without duplicate houses. The addon does not know TMM graduation or quest policy. Retire Custom Addon/LDLib2 only after checking other dependencies and proven parity.
- Integration writer owns Packwiz/index/manifests and runtime inclusion. No assembly, game boot, Prism or release authorized by this PR.

## Offline conversion and TMM reward handoff (2026-11-28)

Owner approved **one native `prefab:item_house`** personal graduation reward, with custom options inside the native selector, instead of the 19-entry quest reward table or paper selection. Starter quest redesign remains owner-controlled; do not edit the quest tree here. The Progression writer must enforce the single grant and migrate legacy claims; do not simply give a second item or enable first-login gifts. #804 / #852.

From module directory: `python -m pip install nbtlib==2.0.4`, `python tools/convert_tmm_catalog.py /new/path`. Builds the exact 18 current house generator outputs (including Inn board overlay), preserves every stored block/state, omitted cells, typed BE payloads, grade offsets, and source donor notices. Emits config and per-house SHA/roundtrip evidence; no install or Packwiz changes. Native gzip format uses Prefab's position offset convention, authored facing and clear bounds. A centered front anchor outside the structure is a new placement convention: confirm site/preview in-game. Unconfirmed entrances marked provisional in anchors. Generic item icon is a placeholder, not a house render. The Foundry-only shaft adapter is implemented in draft source, and the native engine's blockstate updates, BE errors, protection and rotation still require acceptance. Never promote this data to player rewards solely on conversion success.

## Native shaft and protection checkpoint

Optional manifest `mineShaft` includes signed authored-anchor-relative `hatch`, `bottomLadder`, `ladderFacing` and `includeChest`. TMM generator reads the existing Foundry shaft policy and produces metadata for that house only. Native checkbox remains subject to Prefab's server setting. Actual shaft calls native BuildingMethods.PlaceMineShaft below the authored ladder; scoped field redirect suppresses loot chest without mutating global config. One FTB Chunks check per distinct horizontal chunk across the custom house and shaft footprint, including empty land; native break/replacement rules remain in force. Conservative 7x7 shaft/room preflight excludes existing containers, unbreakable blocks, living occupants and unloaded/border-exceeding area. Native item transaction audited: successful build shrinks one held item; stock and custom guard reject missing held item and remote requests. A false native build leaves the item; escaped exceptions after entering the build are conservatively spent, no automatic regrant. Native core internally catches some partial failures; verify actual world before recovery. Stock claim handling outside native replacement remains unchanged. Corrected converter clear corner using exact PositionOffset native facing convention; new geometry tests compare both corners. Still requires fresh CI and live UI/mixin, native block state/BE, TreeChop, shaft and claim QA; no build authorized. User screenshots at placement testing.
