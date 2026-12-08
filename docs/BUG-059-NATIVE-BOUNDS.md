# BUG-059: native construction corner correction

Housing workstream: [TMM #804](https://github.com/heatwaveqc/Too-Much-Magic-Modpack/issues/804). Independent verification on 2026-12-08. This is a converter and generated-data repair; no addon runtime Java, mixins, entitlement checks, protection checks or selected runtime JAR change.

## Diagnosis

The installed provider is exactly Prefab NeoForge 1.0.9, SHA-512 `f395c56c2c5ebb2b2852570a49e4d0a2a356e0797c69c2cb24e510be9587e06edb5bc978e8e59541e02a5dd5cf5143c9820949133fa4908645233194224f66cf`. The installed 18 compressed house assets exactly matched TMM integration baseline `56a903b5e40ebb43808976ef793f8ac7092f7690`. Reproducing all 18 with the old converter matched their entire decoded payloads.

Inspection of that binary's `Structure.BuildStructure` establishes the inclusive second corner as starting corner, counterclockwise(width - 1), opposite(length - 1), above(height). The old converter selected the opposite horizontal corner. The old geometry test also inverted BOTH horizontal directions, masking the defect.

For an authored NBT size (w,h,l), corrected starting corners are north (w-1,0,0), east (w-1,0,l-1), south (0,0,l-1), west (0,0,0). Entrance anchors, grade offsets, width/length swaps and height h-1 are unchanged. Only clearSpace.startingPosition changes in generated JSON.

## Native oracle and reproducibility

`tools/check_native_catalog.py --catalog PATH --prefab-jar PATH --minecraft-libraries PATH --java-home PATH --output PATH` compiles a small standalone geometry oracle against already-installed libraries. It invokes the actual pinned `PositionOffset.getRelativePosition` and real Minecraft Direction/BlockPos methods. It does not bootstrap Minecraft, open a world, download dependencies or install assets. Java 21 and the already prepared mapped MC 1.21.1 libraries are required. The binary hash is enforced; no alternate-version fallback exists.

The oracle checks every block, recursively nested sub-block and block entity at all four horizontal facings. It records class hashes, asset hashes, per-case bounds/counts and SHA-256 of every transformed coordinate. An independently expressed Python model must agree on every coordinate digest and bound. Nonzero/negative origin (101,80,-203) is intentional. Original assets: 72/72 cases reject. Corrected assets: 72/72 pass. There are 568,149 authored blocks and 2,096 block entities; the current catalog has no sub-block entries. Synthetic unit fixtures exercise recursive sub-blocks and reject out-of-bounds sub-blocks and block entities explicitly.

Run `python -m unittest discover -s tools -p test_convert_structure.py -v` with nbtlib 2.0.4 installed. This includes four authored directions, an asymmetric original-corner regression, sparse/inventory NBT preservation and negative containment fixtures. The converter now fails closed before serialization if any generated coordinate escapes native bounds.

TMM's retained converter mirror regenerates pack-owned assets through its existing catalog pipeline. TMM contains compact original/corrected oracle receipts, an immutable original-payload preservation fixture, all 18 regenerated assets and a cheap standard-library CI guard. The guard allows only the clear starting corner to differ; all other decoded JSON and catalog metadata, including optional mine-shaft configuration, must match the baseline.

## Preview and safety boundary

Exact provider `StructureRenderHandler.rebuildPreviewMeshes` bytecode calls getRelativePosition at offsets 124 (block) and 390 (sub-block), using currentConfiguration.pos, clearSpace.shape.direction and currentConfiguration.houseFacing. Construction uses the same transformation inputs. Consequently authored preview/build coordinates agree offline for identical configuration origin/facing. Correcting only the clear corner leaves authored preview coordinates unchanged. Network packet origin equivalence and visual rendering require gameplay acceptance.

NativeCatalogHouse, HouseConfigurationMixin, NativeMineShaft and all placement/protection/ownership/retry code remain unchanged. Pre-validation failures retain the item; the existing interrupted partial-build consumption safety remains. No game launch, active installation writes, full pack assembly or runtime JAR rebuild was performed for this correction.

## Remaining gameplay acceptance (Type B/C)

Start with Dark Citadel: preview then confirm, check entrance/grade and inventory-bearing blocks; repeat rotated placement. Exercise the other 17 choices and representative foundations/terrain. Test optional mining shafts enabled/disabled. Verify obstruction, existing container/unbreakable and claim/protection rejection retain the item and allow a corrected retry. Verify personal housing entitlement and third-party ownership rejection, client/server preview and construction agreement, multiplayer protections and interrupted-build behavior. Do not mark BUG-059 runtime accepted until these are observed in an authorized build.
