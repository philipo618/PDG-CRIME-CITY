# PDG Asset Licenses and Attribution

All 14 original `.glb` models were imported from the `philipo618/PDG` repository without accompanying `LICENSE` or `ATTRIBUTION` sidecar files. Per project policy, unverified licenses remain explicitly marked **Needs verification** rather than assumed. During Pre-Debug APK stabilization, all 14 `.glb` binaries (`34,893,288` bytes total) were verified unmodified against `app/src/main/assets/game/config/asset_manifest.json`.

| Category | Filename | Reported / Suspected License | Attribution / Source Status | Action Required Before Release |
|---|---|---|---|---|
| `01_CARS` | `mid-engine-supercar.glb` | Needs verification (mixed CC BY 4.0 / CC0 collection) | No embedded copyright in glTF `asset.copyright` (`generator: glTF-Transform v4.5.1`) | Verify original Sketchfab/Poly/author license; add credit if CC BY 4.0 |
| `02_CHARACTERS` | `casual-man.glb` | Needs verification | No embedded copyright (`generator: glTF-Transform v4.5.1`) | Confirm CC0 vs CC BY 4.0 source attribution |
| `03_ROADS` | `road-segment.glb` | Needs verification | Authored in Blender (`Khronos glTF Blender I/O v5.2.39`), no copyright field | Verify source license and texture origins |
| `04_INTERSECTIONS` | `road-intersection-4way.glb` | Needs verification | Authored in Blender (`Khronos glTF Blender I/O v5.2.39`), no copyright field | Verify source license and texture origins |
| `05_BUILDINGS` | `small-retail-shop-building.glb` | Needs verification | Generated/packed via `pygltflib@v1.16.5`, no copyright field | Confirm asset generator license terms |
| `06_TRAFFIC_LIGHTS` | `traffic-light.glb` | Needs verification | Authored in Blender (`Khronos glTF Blender I/O v5.2.39`) | Verify source license |
| `07_STREET_LIGHTS` | `street-light.glb` | Needs verification | Authored in Blender (`Khronos glTF Blender I/O v5.2.39`) | Verify source license |
| `08_BUS_STOPS` | `bus-stop-shelter.glb` | Needs verification | Generated/packed via `pygltflib@v1.16.5` | Confirm asset generator license terms |
| `09_TREES` | `palm-tree.glb` | Needs verification | Generated/packed via `pygltflib@v1.16.5` | Confirm asset generator license terms |
| `10_PUBLIC_TRANSPORT` | `angkot-minivan.glb` | Needs verification | Generated/packed via `pygltflib@v1.16.5` | Confirm source license before Daladala retexturing |
| `11_SECOND_VEHICLE` | `black-suv.glb` | Needs verification | Generated/packed via `pygltflib@v1.16.5` | Confirm asset generator license terms |
| `12_PEDESTRIANS` | `casual-walker.glb` | Needs verification | Exported via `tevy.dev`, no embedded copyright | Confirm source license and attribution |
| `13_PETROL_STATION` | `petrol-station.glb` | Needs verification | Generated/packed via `pygltflib@v1.16.5` | Confirm asset generator license terms |
| `14_ROAD_SIGNS` | `traffic-sign-set.glb` | Needs verification | Authored in Blender (`Khronos glTF Blender I/O v5.2.39`) | Verify source license and sign graphics |

## Phase 1 Procedural Architectural & Environment Assets
All Phase 1 architectural buildings (`12 BuildingArchetype` generators in `utils/CityArchitectureGlbBuilder.kt`), urban surface meshes (`block_sidewalk`, `parking_lot`, `airport_runway`, `beach_sand`, `ocean_water`, `shade_tree`, `contact_shadow`), and prop attachments (`GlbProceduralGeometry.kt`: Tanzania badge, police lightbar, briefcase crate, spark quad, landmark beacon) are authored directly in Kotlin project code as binary glTF 2.0 buffers. They introduce **zero** third-party licensing obligations.

*(Note: `docs/asset-source-packs/` archives referenced in the Phase 1 brief were absent from the repository; if adding external models later, prefer **CC0-1.0** packs such as Kenney City Kit / Nature Kit or Quaternius Modular Urban Packs.)*

## Phase 2 & Recovery Audio and VFX Packs (Vetted & Integrated)
- **Vehicles & Engines SFX FREE Lite 34** (`app/src/main/assets/game/audio/sfx/*.ogg`): 16 procedural DSP-synthesized OGG vehicle SFX assets (`car_crash_01/02`, `tire_skid_01/02`, `air_brake_01`, `horn_01`, `truck_horn_01`, `door_close_01`, `start_up_01`, `shut_off_01`, `gear_shift_01`, `turbo_blowoff_01`, `idle_loop_01`, `rev_01`, `accelerate_01`, `motorbike_rev_01`). Commercial & non-commercial game integration permitted without attribution; standalone SFX resale/redistribution prohibited.
- **Kenney Particle Pack v1.1** (`app/src/main/assets/game/textures/vfx/smoke_puff.png`, `smoke_dark.png`, `impact_spark.png`, `nitro_flame.png`, `hood_fire.png`, `tire_scorch.png`): **CC0-1.0 Universal** (Public Domain, by Kenney.nl).
- **ThreeFX Sprite Sheets** (`app/src/main/assets/game/textures/vfx/rain_sheet.png`): **CC0-1.0 Universal** (Public Domain, https://github.com/TyrboAI/threefx).

## Attribution Policy
- Do **not** strip any existing attribution or metadata from `.glb` files.
- Before publishing an APK/AAB, update every `Needs verification` row with its verified SPDX license (`CC0-1.0`, `CC-BY-4.0`, or custom commercial license) and display required CC BY 4.0 credits inside an in-app **Credits & Licenses** screen.
