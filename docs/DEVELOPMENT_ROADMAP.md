# PDG — Development Roadmap

## Phase 1 — Repository Audit, Asset Organization & Native Foundation (Current)
- Audit all 14 imported `.glb` assets and record verified binary metadata (`docs/ASSET_INVENTORY.md`).
- Organize assets into `app/src/main/assets/game/models/01_CARS` … `14_ROAD_SIGNS` with `asset_manifest.json`.
- Establish native Kotlin + Jetpack Compose + Material 3 + Google Filament project structure and compile cleanly.
- Provide lightweight Foundation Hub & single-asset 3D inspection viewport without preloading all models simultaneously.

## Phase 2 — Core Driving Prototype (Landscape)
- Mount a minimal modular test corridor (`road-segment.glb` + `road-intersection-4way.glb`) and `mid-engine-supercar.glb`.
- Connect `ArcadeVehiclePhysics`, `VehicleController` (spinning wheels + steering wheel node animation), and `CameraController`.
- Validate 60fps performance and responsive landscape touch controls on mid-range hardware.

## Phase 3 — Tanzanian Urban Environment Adaptation
- Configure **left-hand driving** lane rules matching Tanzanian traffic regulations.
- Recolor/retexture `angkot-minivan.glb` into recognizable Tanzanian **Daladala** transit livery with regional route stripes.
- Adapt `traffic-sign-set.glb`, `small-retail-shop-building.glb`, and `petrol-station.glb` signage/branding for Dar es Salaam / Arusha-inspired street flavor.
- Add LOD / texture downscaling pass for `road-intersection-4way.glb` (`8.1 MB`) and `mid-engine-supercar.glb` (`108k` tris).

## Phase 4 — Missions, Traffic & Fuel Systems
- Implement sequential checkpoint races, Daladala commuter pickups at `bus-stop-shelter.glb`, and retail courier runs.
- Add signal-aware AI traffic (`black-suv.glb`, `angkot-minivan.glb`) synchronized with `traffic-light.glb` lens states (`lens_red`, `lens_yellow`, `lens_green`).
- Integrate fuel depletion and `petrol-station.glb` refuel bays.

## Phase 5 — Character Interaction & Release Polish
- Integrate `casual-man.glb` (`Idle`, `Walk`, `Run`) for exiting and entering vehicles at missions/garages.
- Resolve `casual-walker.glb` decoder compatibility or swap to standard glTF compression, finalize asset license attributions, and optimize APK size.
