# PDG Racing — High Realism, Customization & Lighting Upgrade Report

**Project:** PDG Racing (`philipo618/PDG`, `com.aistudio.pdgracing.xmkqvr`)  
**Original Asset Integrity:** All 14 original `.glb` binaries remain 100% byte-identical (`sha256sum -c docs/ASSET_SHA256_BASELINE.txt` → 14/14 `OK`).

---

## 1. Vehicle Paint Colors & PBR Finishes

Implemented in `app/src/main/java/com/example/game/vehicle/VehicleCustomization.kt` and `app/src/main/java/com/example/game/rendering/VehicleMaterialStyler.kt`:
- **11 Player Paint Colors:** Racing Red, Metallic Blue, Pearl White, Gloss Black, Silver, Gunmetal Grey, Yellow, Orange, Dark Green, Purple, Bronze.
- **4 Physically Based (PBR) Finishes (`PaintFinish`):**
  - `METALLIC` (`metallic = 0.82`, `roughness = 0.25`, `clearCoat = 0.72`)
  - `GLOSS` (`metallic = 0.16`, `roughness = 0.12`, `clearCoat = 0.96`)
  - `MATTE` (`metallic = 0.10`, `roughness = 0.74`, `clearCoat = 0.0`)
  - `PEARL` (`metallic = 0.54`, `roughness = 0.17`, `clearCoat = 1.0`)
- **Non-Destructive Material Isolation (`VehicleMaterialStyler.isProtectedMaterialName`):**
  - Preserves glass, tires, rubber, wheels, rims, chrome, brake calipers, carbon, grille, exhaust, interior, headlights, and taillights—only repainting eligible chassis/paint material instances via Filament `MaterialInstance` parameter setters.
- **Damage Visual Feedback:**
  - As vehicle `health` drops across `VehicleDamageTier`, `VehicleMaterialStyler` progressively increases paint roughness and subtle wear darkening without replacing meshes.

---

## 2. Dynamic Vehicle & Traffic Lighting

- **Procedural Lamp Pods (`GlbProceduralGeometry.buildLampPodGlb`, `VehicleController`):**
  - Player and vehicle silhouettes mount crisp emissive pods for front headlights, rear brake/taillamps, reverse backup lamps, and left/right amber turn indicators synchronized with HUD toggles and vehicle braking/reversing physics.
  - Rigged supercar materials (`LED_Red`, `LED`, `Projector`, `Reflector`) dynamically modulate emissive luminance when braking or toggling headlights.
- **Live Traffic Signal Lenses (`DrivingWorldScene`):**
  - Intersection `traffic-light.glb` instances dynamically cycle Red / Amber / Green emissive states with `TrafficAndPedestrianSim` intersection phases.
- **AI Traffic Variety (`VehicleCustomizationCatalog.deterministicAiAppearance`):**
  - Each AI Daladala / SUV / Rival vehicle receives deterministic paint color and finish assignments so city traffic looks varied and authentic rather than cloned.

---

## 3. Garage Preview, Room v2→v3 Persistence & Weather/Tire VFX

1. **Garage 3D Live Customization (`GarageShowcaseRenderer.kt`, `GarageScreen.kt`):**
   - Added interactive 11-color swatch strip and 4-finish selector chips that re-tint the rotating 3D Filament showcase vehicle immediately and persist per-vehicle selections via `CareerRepository.setVehicleAppearance`.
2. **Non-Destructive Room Migration v2 → v3 (`PdgDatabase.kt`):**
   - Added `paintColorId` and `paintFinishId` columns to `vehicle_unlocks` with explicit `MIGRATION_2_3` (`ALTER TABLE`) and removed destructive fallback migration so existing player career saves are preserved cleanly.
   - Tested in `PdgCollisionAndOverhaulUnitTest` via SQLite proxy validation of `MIGRATION_2_3`.
3. **Atmospheric Weather (`WeatherMode`, `FilamentEngineHost.kt`, `SettingsScreen.kt`):**
   - Added persisted `CLEAR`, `CLOUDY`, and `LIGHT_RAIN` presets adjusting skybox/sun illumination, fog density, and `SurfaceMap` wet-asphalt friction.
4. **Ring-Buffered Tire & Damage Effects (`TireEffectsPool.kt`):**
   - Zero-allocation ring buffer (`36` skid mark decals + `18` smoke/dust/damage puffs) triggered cleanly during handbrake drifting, off-road sand/grass rooster tails, and heavy impact bursts.
