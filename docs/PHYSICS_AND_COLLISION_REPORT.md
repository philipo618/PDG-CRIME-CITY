# PDG Racing — Physics & Collision Overhaul Report

**Project:** PDG Racing (`philipo618/PDG`, `com.aistudio.pdgracing.xmkqvr`)  
**Scope:** Deterministic vehicle physics, 2D Separating Axis Theorem (SAT) collision detection, spatial hashing, swept Continuous Collision Detection (CCD), collision response, surface grip modeling, directional damage/repair, perimeter barriers, and camera raycast push-in.

---

## 1. Architecture Overview

| Module | Responsibility | File |
| :--- | :--- | :--- |
| **Collision Primitives & Telemetry** | `CollisionLayer`, `RoadSurfaceType`, `VehicleDamageTier`, `DamageZones`, `ObbShape`, `CylinderShape`, `CapsuleShape`, `CollisionContact` | `app/src/main/java/com/example/game/physics/CollisionTypes.kt` |
| **Spatial Index** | Uniform `12f` cell `SpatialHashGrid` with deduplicated AABB spatial queries | `app/src/main/java/com/example/game/physics/SpatialHashGrid.kt` |
| **2D SAT Narrow Phase & Raycast** | `collideObbVsObb`, `collideObbVsCylinder`, `collideObbVsCapsule`, `raycastSegmentFraction` | `app/src/main/java/com/example/game/physics/CollisionDetector.kt` |
| **Surface Classification** | Road/intersection/shoulder/coastal dirt classification (`ASPHALT`, `WET_ASPHALT`, `GRASS`, `SAND_DIRT`, `CURB_CONCRETE`) | `app/src/main/java/com/example/game/physics/SurfaceMap.kt` |
| **World Colliders & Barriers** | Exact OBB colliders for 6 buildings + 4 bus stops, Cylinder colliders for 24 palms + 16 street lights + 6 traffic lights + 6 traffic signs, plus 36 concrete perimeter barrier OBBs and 4 continuous boundary walls | `app/src/main/java/com/example/game/world/CityWorldLayout.kt` |
| **Vehicle Physics & Solver** | `1/120f` fixed-timestep accumulator, `0.32m` swept CCD substeps, 3-iteration SAT projection, impulse/wall-slide response, mass-weighted car-to-car exchange, directional damage + Petrol Bay repair, on-foot spatial collision | `app/src/main/java/com/example/game/physics/ArcadeVehiclePhysics.kt` |
| **AI & Pedestrian Avoidance** | `SpatialHashGrid` overlap resolution, `> 3.5s` stuck recovery reversal, car-to-car soft separation, pedestrian proximity sidestep (`avoidShiftZ`), pedestrian `CapsuleShape` export | `app/src/main/java/com/example/game/world/TrafficAndPedestrianSim.kt` |
| **Collision-Aware Camera** | Camera raycast push-in against `CityWorldLayout.solidWorldShapes` so the chase cam never clips inside buildings or perimeter walls | `app/src/main/java/com/example/game/camera/CameraController.kt` |

---

## 2. Key Technical Improvements

1. **Fixed-Timestep Accumulator (`FIXED_DT = 1f / 120f`) & Frame Clamping:**
   - Frame deltas are clamped (`<= 0.05f`) and stepped deterministically in `120 Hz` increments, ensuring consistent acceleration, braking, steering, and impact resolution across `30 Hz`, `60 Hz`, and `120 Hz` displays (`PdgCollisionAndOverhaulUnitTest` verifies delta consistency).
2. **Swept Substep Continuous Collision Detection (`CCD`):**
   - Each physics tick splits horizontal displacement `hypot(vx, vz) * dt` into `substeps` capped at `MAX_SUBSTEP_DIST = 0.32f` (up to `12` substeps), eliminating high-speed supercar tunneling through buildings, poles, traffic cars, or concrete perimeter walls.
3. **2D SAT Narrow Phase + SpatialHashGrid Broad Phase:**
   - Replaced coarse `5.5m` / `2.4m` circle approximations with rotated `ObbShape` (buildings, bus stops, barriers, vehicles), `CylinderShape` (palm trunks, street light poles, traffic light poles, sign posts), and `CapsuleShape` (pedestrians), indexed in `CityWorldLayout.staticSpatialGrid`.
4. **Tangential Wall Sliding & Mass-Weighted Vehicle Impacts:**
   - Static impacts apply restitution-damped normal impulse while preserving tangential momentum minus friction, letting cars scrape and slide cleanly along walls instead of dead-stopping.
   - AI traffic and rival collisions transfer momentum proportionally using real vehicle masses (`Apex GT-R8` `1,480 kg`, `Metro Angkot GT` `1,720 kg`, `Obsidian V8 SUV` `2,240 kg`).
5. **Directional Vehicle Damage & Petrol Bay Repair:**
   - High-impulse impacts distribute directional wear across `DamageZones` (`front`, `rear`, `left`, `right`) and overall `health` (`0..100`), shifting `VehicleDamageTier` (`PRISTINE` → `SCRATCHED` → `DENTED` → `DAMAGED`), gently degrading peak engine performance only when heavily damaged, and repairing smoothly (`+24f * dt`) alongside refueling inside Petrol Station bays.
6. **Natural Brake-to-Reverse Dwell:**
   - When braking from forward speed (`> 0.8f m/s`), `reverseEngageDelaySec = 0.45f` brings the car to a smooth stop before shifting into reverse (`0 km/h` from standstill engages reverse immediately).
7. **Surface-Dependent Grip & Rolling Drag:**
   - `SurfaceMap.sample(x, z, weatherMode)` scales tire traction, lateral slip damping, and rolling drag across `ASPHALT`, `WET_ASPHALT` (in `LIGHT_RAIN`), `GRASS` medians, and `SAND_DIRT` coastal shoulders.

---

## 3. Unit Verification Summary

All 9 new unit tests in `app/src/test/java/com/example/PdgCollisionAndOverhaulUnitTest.kt` and all 9 existing gameplay tests in `PdgGameplayUnitTest.kt` passed inside the Linux build container:
- Swept CCD high-speed barrier/building non-tunneling verified.
- 2D SAT `OBB vs OBB` and `OBB vs Cylinder` normal accuracy verified.
- `SpatialHashGrid` coverage across all poles, barriers, buildings, and `raycastSegmentFraction` verified.
- `1/120f` accumulator equivalence across `60 Hz` and `30 Hz` frame cadences verified.
- Mass-weighted car-to-car collision impulse, damage accumulation, and Petrol Bay health repair verified.
- Pedestrian proximity sidestepping and road-surface physics differentiation verified.
