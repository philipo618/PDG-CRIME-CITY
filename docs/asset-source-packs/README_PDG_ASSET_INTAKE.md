# PDG Curated Asset Intake — 2026-12-17

These are curated source assets for evaluation and integration, not yet runtime-ready PDG assets.
Do not overwrite the existing 14 GLB models or edit the live manifest until import and render tests pass.

## Pack A — Roads and Animations
- Kenney City Kit Roads: 67 GLB modular road pieces + CC0 license.
- Quaternius Universal Animation Library 2: `UAL2_Standard.glb`, `UAL2_Standard_RM.glb`, mannequin reference + license.
- Intended use: expand road geometry and evaluate humanoid locomotion/interaction animation retargeting.
- Important: animation GLBs contain a universal rig. Compatibility with PDG's existing character skeleton is NOT yet verified. Prefer no-root-motion clips for code-driven locomotion unless root motion is deliberately handled.

## Pack B — Male Character
- Quaternius Universal Base Characters: one male full-body glTF model with exact BIN and texture dependencies + CC0 license.
- Intended use: candidate alternate pedestrian/player model.
- Important: this is glTF + external dependencies, not a single GLB. The source glTF referenced two texture filenames that were absent in the archive; this pack maps those two URIs to the corresponding supplied normal maps. Verify import/render and skeleton before integration.

## Downtown City MegaKit
Not included in these two small packs. Eight representative modular building/street candidates reference a shared texture set requiring about 68.6 MB uncompressed dependencies. Recommended candidates:
- `Building_Large_2`
- `Building_Medium_2_001`
- `Building_Small_1`
- `Street_2Lane`
- `Street_4WayIntersection`
- `Prop_ACUnit`
- `Prop_Bollard`
- `Sidewalk_Straight_3m`

This pack should be optimized/converted and tested as a separate asset-import task, not bulk-imported.

## Existing PDG baseline
- Preserve all 14 existing GLB files byte-identically.
- Keep source packs separate from `app/src/main/assets/game/models/` until conversion, decoder, scale, collision, and render validation pass.
