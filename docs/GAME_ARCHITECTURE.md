# PDG — Game Architecture

## Module & Package Layout

PDG uses a single-module native Android Gradle project (`:app`) organized by clear separation of concerns under `com.example`:

```
com.example/
├── MainActivity.kt               # Edge-to-edge host & Compose navigation
├── PdgApplication.kt             # Local database, manifest repo & settings store
├── ui/                           # Material 3 foundation screens, theme & HUD components
│   ├── theme/
│   ├── components/
│   └── screens/
├── game/
│   ├── engine/                   # GameEngine lifecycle & frame loop coordinator
│   ├── rendering/                # Google Filament Engine/View/SwapChain & GlbAssetLoader
│   ├── scene/                    # SceneGraphManager (entity transforms, instancing, lights)
│   ├── camera/                   # CameraController (Chase, Wide, Hood, Turntable Orbit)
│   ├── vehicle/                  # VehicleCatalog, VehicleController, wheel/steering rigging
│   ├── physics/                  # ArcadeVehiclePhysics (pure Kotlin, decoupled from Filament)
│   ├── controls/                 # DrivingInputState & multi-touch/slider input mapping
│   ├── missions/                 # MissionCatalog, MissionManager, checkpoint state machine
│   └── world/                    # WorldEnvironmentManager, Tanzanian street layout & zones
├── data/                         # AssetManifestRepository, Room database, DataStore settings
└── utils/                        # Transform math, GLB buffer helpers, resource utilities
```

## Core Architectural Principles

1. **Strict Separation of Rendering and Physics:**
   - `Filament` (`game/rendering/` and `game/scene/`) is purely a visual renderer. It does **not** perform physics or collision detection.
   - `ArcadeVehiclePhysics` (`game/physics/`) operates purely on Kotlin coordinate/velocity math (`x, z, yawDeg, vx, vz`) and updates entity transforms through `SceneGraphManager`.

2. **On-Demand Asynchronous Asset Loading:**
   - `AssetManifestRepository` parses `app/src/main/assets/game/config/asset_manifest.json`.
   - `GlbAssetLoader` reads `.glb` bytes on `Dispatchers.IO` and uploads GPU resources on the render thread only for assets currently needed, preventing out-of-memory spikes on modest Android devices.
   - Repeated static props (`road-segment.glb`, `palm-tree.glb`, `street-light.glb`) are designed to use `AssetLoader.createInstancedAsset` so geometry/textures are shared across instances.

3. **LOD & Modest Hardware Readiness:**
   - `AssetLodTier` metadata in `game/vehicle/` and `game/rendering/` prepares the pipeline for low-poly LOD swaps (especially for the `108.8k`-triangle `mid-engine-supercar.glb` and `8.1 MB` `road-intersection-4way.glb`).
   - Graphics quality tiers (`Balanced` vs. `High Detail`) control anti-aliasing and shadow passes.
