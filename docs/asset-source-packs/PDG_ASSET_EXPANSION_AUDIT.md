# PDG Asset Expansion — Intake Audit
Date: 2026-12-17
Repository reviewed: https://github.com/philipo618/PDG (branch main)

## Current repository baseline
- Android native project: Kotlin / Jetpack Compose / Google Filament.
- Runtime assets: `app/src/main/assets/game/models/`.
- Manifest: `app/src/main/assets/game/config/asset_manifest.json`.
- Baseline inventory: 14 GLB files, 34,893,288 bytes.
- Original binary SHA-256 baseline is recorded in `docs/ASSET_SHA256_BASELINE.txt`.
- The `public/assets/aistudio/` directory is not the runtime asset location.

## Uploaded archive inspection
| Archive | Files | Uncompressed size | Findings |
|---|---:|---:|---|
| Kenney City Kit Roads 1.1 | 743 | 7,593,460 B | 67 GLB exports, many duplicate FBX/OBJ/DAE/STL exports, 337 PNG previews; CC0 |
| Universal Base Characters Standard | 112 | 132,571,039 B | Two full-body GLTF character exports with BIN + textures, FBX exports, hairstyle glTFs; CC0 |
| Universal Animation Library 2 Standard | 13 | 72,807,306 B | Two UAL2 GLBs (root motion and no-root-motion), mannequin model, FBX/Blend/reference files; CC0 |
| Downtown City MegaKit Standard | 691 | 254,214,161 B | 153 glTF + BIN models, 306 FBX exports, shared texture sets, HDRs; CC0 |

Counts and byte totals refer to archive entries, not unique runtime assets.

## Selected additions packaged
### Pack A
- 67 Kenney road GLBs and license.
- UAL2 standard and root-motion GLBs, mannequin reference and license.
- ZIP integrity test passed.
### Pack B
- One male full-body Quaternius glTF, its BIN, seven referenced textures and license.
- The source glTF contained two texture URIs that did not match actual filenames in the ZIP. The pack corrects those two URI references to the matching supplied normal maps. This is a packaging correction, not a change to geometry or rig.
- ZIP integrity test passed.

## Downtown selection not packaged
Eight selected city models require approximately 68.6 MB of uncompressed model + shared texture dependencies. Avoid bulk importing all 153 models. Convert/optimize a small selected set first, then inspect PBR materials, UVs, scale, collision proxies, and Filament render.

## Compatibility risks
- PDG's current documented asset path and manifest are GLB-oriented. Kenney GLBs and UAL2 GLBs are candidates, but still require Filament loader and GPU render validation.
- Character Pack B is glTF with external dependencies; it must be converted to GLB or the runtime loader must support external glTF resources. Do not add it directly to the existing manifest yet.
- UAL2 animations use a universal humanoid rig. Retargeting to PDG's `casual-man.glb` or pedestrian rig is not yet verified.
- Preserve the original 14 model hashes and baseline file paths.

## Licensing
Official publisher pages identify all four packs as CC0 1.0 / free for commercial and personal use:
- Kenney City Kit Roads.
- Quaternius Universal Base Characters.
- Quaternius Universal Animation Library 2.
- Quaternius Downtown City MegaKit.
Keep each license file alongside its assets for traceability.

## GitHub write status
A GitHub branch-creation attempt for `assets/curated-expansion` was rejected with HTTP 403 `Resource not accessible by integration`. No repository changes were made. The curated ZIPs are prepared locally for manual upload through GitHub browser or a separately authenticated Git workflow. No claim is made that assets have been pushed.
