# PDG Racing — Performance & Optimization Architecture Report

**Target Architecture:** Landscape Native Android (`minSdk = 26`, `compileSdk = 36`, Google Filament `1.68.4`).  
**Important Note:** Because this server container provides no GPU emulator or physical Android device, **runtime FPS, frame-time percentiles, and VRAM footprints remain architectural design targets and have not yet been benchmarked on physical hardware**.

---

## 1. CPU Physics, Collision & Allocation Optimization

### Spatial Hashing & Deterministic Broad Phase (`SpatialHashGrid`)
- Static world geometry (6 buildings, 4 bus stops, 24 palm trunks, 16 street light poles, 6 traffic light poles, 6 traffic signs, 36 perimeter barriers, and 4 continuous boundary walls) is pre-indexed once into a uniform `12m × 12m` `SpatialHashGrid`.
- Both `ArcadeVehiclePhysics` substeps, `TrafficAndPedestrianSim` overlap resolution, and `CameraController` obstruction raycasts query only overlapping spatial buckets instead of scanning every prop on every substep.

### Fixed-Timestep & Swept Substep Caps
- Physics runs at `1/120f` with delta clamped at `50 ms` (`0.05f`) and CCD substeps bounded at `MAX_SUBSTEP_DIST = 0.32f` (hard-capped at `12` substeps/tick), preventing spiral-of-death CPU spikes during GC pauses or background stalls.

### Ring-Buffered VFX Pool (`TireEffectsPool`)
- Tire skid marks (`36` quad instances) and tire smoke / coastal dust / impact puffs (`18` ellipsoid instances) are pre-allocated and recycled in-place via ring buffers with transform scaling/toggling—eliminating runtime `.glb` buffer allocations or `AssetLoader` churn during intense drifts or crashes.

---

## 2. 3D Asset & GPU Optimization Strategies Implemented

### Geometry & Texture Instancing (`GlbAssetLoader.createInstancedAsset`)
- Modular urban props, signs, street lights, traffic lights, palm trees, buildings, and concrete perimeter barriers are uploaded once per `.glb` / procedural template and rendered via Filament instances with immediate CPU source release (`asset.releaseSourceData()`).

### Non-Destructive Material & Lamp Attachment Sharing
- Vehicle paint and PBR finish tuning (`VehicleMaterialStyler`) mutates `FilamentAsset` material instances in-place without duplicating meshes or textures.
- Procedural lamp pods and `WheelPoseCalculator` wheel discs reuse tiny `< 4 KB` binary glTF templates cached on load.

### Scalable Graphics Tiers & Weather Presets (`FilamentEngineHost`)
- `LOW` disables shadows, anti-aliasing, and dithering, enables dynamic resolution (`0.70f..0.85f`), and omits optional roadside props/signs.
- `MEDIUM` enables `1024` PCF shadows and `FXAA` with dynamic resolution (`0.85f..1.0f`).
- `HIGH` enables `2048` PCF shadows, `FXAA`, and `TEMPORAL` dithering at native resolution.
- `WeatherMode` (`CLEAR`, `CLOUDY`, `LIGHT_RAIN`) updates skybox/sun light energy and Filament fog parameters cleanly in-place.

### Memory, Concurrency & UI Isolation
- Choreographer duplicate-callback guards in `GameEngine`, `GarageShowcaseRenderer`, and `AssetInspectorRenderer`.
- `GameEngine` runs simulation/camera at vsync while throttling Compose `StateFlow` HUD emissions to ~20 Hz (`50 ms`), plus `Modifier.safeDrawingPadding()` and `BoxWithConstraints` avoiding redundant layout passes.

---

## 3. Recommended Next Benchmarking Steps on Physical Hardware
1. Profile `DrivingScreen` on a mid-tier Mali/Adreno Android device (`adb shell dumpsys gfxinfo`) across `LOW`, `MEDIUM`, and `HIGH` presets, especially under `LIGHT_RAIN` + drift `TireEffectsPool` activity.
2. Verify `mid-engine-supercar.glb` (`108,814` triangles) frame times when player, traffic, and rival vehicles share the screen.
3. Evaluate offline Blender LOD1 decimation for `mid-engine-supercar.glb` if entry-level GPUs dip below 30 FPS on `MEDIUM`.
