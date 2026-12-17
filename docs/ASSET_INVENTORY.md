# PDG Asset Inventory

**Audit Date:** 2026-12-13  
**Source Repository:** `philipo618/PDG`  
**Total 3D Assets Discovered:** 14 `.glb` files (`34,893,288` bytes / `~33.28 MB`)  
**Missing Expected Assets:** 0  
**Duplicate Files:** 0 (all 14 files were relocated from root/temporary import paths into `app/src/main/assets/game/models/<CATEGORY>/` with identical byte sizes verified via `stat`).

---

## Non-Asset Files in Initial Import
- `README.md` (`48` bytes initially) — retained and updated for the Android foundation.

---

## Verified 3D Asset Inventory (Binary glTF 2.0 Inspection)

Every `.glb` file below was inspected directly via its binary glTF header (`glTF` magic `0x46546C67`, container version `2`) and JSON chunk metadata.

| # | Category | Exact Filename | Final Asset Path | Size (Bytes) | glTF Ver | Generator | Scenes / Nodes | Meshes / Mats | Textures / Images (MIME) | Animations / Skins | Approx Verts / Tris | Bounding Box (Min → Max) | Extensions | Inspection Status |
|---|---|---|---|---:|---|---|---:|---:|---|---|---:|---|---|---|
| 1 | `01_CARS` | `mid-engine-supercar.glb` | `app/src/main/assets/game/models/01_CARS/mid-engine-supercar.glb` | 4,001,228 | 2.0 | `glTF-Transform v4.5.1` | 1 / 6 (`Body`, `Wheel_FL`, `Wheel_FR`, `Wheel_RL`, `Wheel_RR`, `Steering_Wheel`) | 4 / 59 | 19 / 19 (`jpeg`, `png`) | None / None | 97,884 / 108,814 | `[-1.073, -0.355, -2.234]` → `[1.073, 1.160, 2.221]` | Used: `KHR_materials_clearcoat` | **Valid (High Poly Hero Car)** — needs LOD plan for low-end devices |
| 2 | `02_CHARACTERS` | `casual-man.glb` | `app/src/main/assets/game/models/02_CHARACTERS/casual-man.glb` | 890,320 | 2.0 | `glTF-Transform v4.5.1` | 1 / 19 (`Hips`, `Spine`, `Chest`, `Neck`, `Head`, limbs) | 1 / 9 | 9 / 9 (`jpeg`) | `Idle`, `Walk`, `Run` / 1 skin (17 joints) | 8,893 / 13,816 | `[-0.651, 0.000, -0.134]` → `[0.670, 1.788, 0.177]` | None | **Valid (Rigged & Animated)** |
| 3 | `03_ROADS` | `road-segment.glb` | `app/src/main/assets/game/models/03_ROADS/road-segment.glb` | 4,017,740 | 2.0 | `Khronos glTF Blender I/O v5.2.39` | 1 / 6 (`asphalt`, `bedding`, `curb`, `paving_slabs`, `road_marking`, root) | 5 / 5 | 9 / 9 (`jpeg`) | None / None | 6,688 / 3,524 | `[-5.000, 0.000, -5.900]` → `[5.000, 0.350, 5.900]` | None | **Valid (Meter-Scale Modular Road)** |
| 4 | `04_INTERSECTIONS` | `road-intersection-4way.glb` | `app/src/main/assets/game/models/04_INTERSECTIONS/road-intersection-4way.glb` | 8,107,204 | 2.0 | `Khronos glTF Blender I/O v5.2.39` | 1 / 6 (`asphalt`, `bedding`, `curb`, `paving_slabs`, `road_marking`, root) | 5 / 5 | 9 / 9 (`jpeg`) | None / None | 10,208 / 6,918 | `[-5.900, 0.000, -5.900]` → `[5.900, 0.350, 5.900]` | None | **Valid (Meter-Scale, Large 8.1MB Textures)** |
| 5 | `05_BUILDINGS` | `small-retail-shop-building.glb` | `app/src/main/assets/game/models/05_BUILDINGS/small-retail-shop-building.glb` | 1,503,576 | 2.0 | `pygltflib@v1.16.5` | 1 / 1 (`Mesh`) | 1 / 1 | 3 / 3 (`jpeg`) | None / None | 14,063 / 19,936 | `[-0.935, -0.551, -0.642]` → `[0.941, 0.558, 0.641]` | None | **Valid (Normalized Bounds)** — requires world scale & Y-offset |
| 6 | `06_TRAFFIC_LIGHTS` | `traffic-light.glb` | `app/src/main/assets/game/models/06_TRAFFIC_LIGHTS/traffic-light.glb` | 1,227,548 | 2.0 | `Khronos glTF Blender I/O v5.2.39` | 1 / 5 (`body`, `lens_green`, `lens_red`, `lens_yellow`, root) | 4 / 4 | 3 / 3 (`jpeg`) | None / None | 9,325 / 8,380 | `[-0.310, 0.000, -0.150]` → `[0.310, 3.502, 0.564]` | None | **Valid (Separate Signal Lens Nodes)** |
| 7 | `07_STREET_LIGHTS` | `street-light.glb` | `app/src/main/assets/game/models/07_STREET_LIGHTS/street-light.glb` | 702,900 | 2.0 | `Khronos glTF Blender I/O v5.2.39` | 1 / 3 (`body`, `led_panel`, root) | 2 / 2 | 5 / 5 (`jpeg`) | None / None | 4,998 / 5,280 | `[-0.200, 0.000, -0.200]` → `[0.200, 8.158, 2.014]` | Used: `KHR_materials_emissive_strength` | **Valid (Meter-Scale Grounded)** |
| 8 | `08_BUS_STOPS` | `bus-stop-shelter.glb` | `app/src/main/assets/game/models/08_BUS_STOPS/bus-stop-shelter.glb` | 1,947,916 | 2.0 | `pygltflib@v1.16.5` | 1 / 1 (`Mesh`) | 1 / 1 | 3 / 3 (`jpeg`) | None / None | 19,232 / 18,890 | `[-0.961, -0.878, -0.585]` → `[0.961, 0.893, 0.579]` | None | **Valid (Normalized Bounds)** — requires scale & Y-offset |
| 9 | `09_TREES` | `palm-tree.glb` | `app/src/main/assets/game/models/09_TREES/palm-tree.glb` | 3,438,356 | 2.0 | `pygltflib@v1.16.5` | 1 / 1 (`Mesh`) | 1 / 1 | 3 / 3 (`jpeg`) | None / None | 30,400 / 19,100 | `[-0.630, -0.959, -0.572]` → `[0.629, 0.945, 0.570]` | None | **Valid (Normalized Bounds)** — requires scale & Y-offset |
| 10 | `10_PUBLIC_TRANSPORT` | `angkot-minivan.glb` | `app/src/main/assets/game/models/10_PUBLIC_TRANSPORT/angkot-minivan.glb` | 1,984,640 | 2.0 | `pygltflib@v1.16.5` | 1 / 1 (`Mesh`) | 1 / 1 | 3 / 3 (`jpeg`) | None / None | 18,744 / 19,966 | `[-0.432, -0.454, -0.952]` → `[0.431, 0.459, 0.953]` | None | **Valid (Normalized)** — Indonesian *Angkot* model; needs Tanzanian *Daladala* livery in Phase 3 |
| 11 | `11_SECOND_VEHICLE` | `black-suv.glb` | `app/src/main/assets/game/models/11_SECOND_VEHICLE/black-suv.glb` | 1,918,232 | 2.0 | `pygltflib@v1.16.5` | 1 / 1 (`Mesh`) | 1 / 1 | 3 / 3 (`jpeg`) | None / None | 17,563 / 19,974 | `[-0.442, -0.416, -0.946]` → `[0.440, 0.418, 0.938]` | None | **Valid (Normalized Bounds)** — requires scale & Y-offset |
| 12 | `12_PEDESTRIANS` | `casual-walker.glb` | `app/src/main/assets/game/models/12_PEDESTRIANS/casual-walker.glb` | 1,789,516 | 2.0 | `tevy.dev` | 1 / 57 (full facial & finger skeleton) | 1 / 1 | 3 / 3 (`image/ktx2`) | `idle`, `look_around`, `walk`, `wave` / 1 skin (55 joints) | 19,731 / 27,997 | Quantized `[-25059, -32767, -6964]` → `[25059, 32767, 6964]` | **Required**: `EXT_meshopt_compression`, `KHR_mesh_quantization`, `KHR_texture_basisu` | **Flagged for Decoder Check** — compressed KTX2 + meshopt; keep runtime fallback |
| 13 | `13_PETROL_STATION` | `petrol-station.glb` | `app/src/main/assets/game/models/13_PETROL_STATION/petrol-station.glb` | 1,861,472 | 2.0 | `pygltflib@v1.16.5` | 1 / 1 (`Mesh`) | 1 / 1 | 3 / 3 (`jpeg`) | None / None | 18,158 / 19,614 | `[-0.948, -0.553, -0.811]` → `[0.950, 0.544, 0.810]` | None | **Valid (Normalized Bounds)** — requires scale & Y-offset |
| 14 | `14_ROAD_SIGNS` | `traffic-sign-set.glb` | `app/src/main/assets/game/models/14_ROAD_SIGNS/traffic-sign-set.glb` | 1,502,640 | 2.0 | `Khronos glTF Blender I/O v5.2.39` | 1 / 11 (`crossing`, `noparking`, `oneway`, `speed30`, `yield` + faces) | 10 / 10 | 20 / 20 (`jpeg`) | None / None | 12,619 / 10,060 | `[-2.821, 0.000, -0.048]` → `[2.700, 2.908, 0.061]` | None | **Valid (Multi-Sign Set)** — verify East African/Tanzanian sign symbols in Phase 3 |

---

## Key Technical Observations
1. **Two Authoring Conventions:**
   - **Real-world meter scale (`y=0` grounded):** `mid-engine-supercar.glb`, `casual-man.glb`, `road-segment.glb`, `road-intersection-4way.glb`, `traffic-light.glb`, `street-light.glb`, `traffic-sign-set.glb`.
   - **Unit-normalized (`[-1..+1]` centered at origin):** `small-retail-shop-building.glb`, `bus-stop-shelter.glb`, `palm-tree.glb`, `angkot-minivan.glb`, `black-suv.glb`, `petrol-station.glb`. These require explicit transform scale + vertical pivot offset in `WorldEnvironmentManager`.
2. **Decoder Risk on `casual-walker.glb`:** Because `extensionsRequired` lists `EXT_meshopt_compression`, `KHR_mesh_quantization`, and `KHR_texture_basisu` (`image/ktx2`), `GlbAssetLoader` wraps loading in safe error handling so unsupported decoders fail gracefully without crashing the scene.
3. **Geometry & Texture Budget:** `road-intersection-4way.glb` (`8.1 MB`) and `mid-engine-supercar.glb` (`108.8k` triangles, `59` materials) are heavy for budget Android GPUs. All assets are loaded **on demand asynchronously** and instanced rather than preloading all 14 models at startup.

---

## Phase 1 Asset Source Pack Audit & Architectural Expansion

### Missing External Source Archives (`docs/asset-source-packs/`)
- Checked `/docs/` for external architectural/environment archives (`docs/asset-source-packs/`, `PDG_Pack_C1_Buildings.zip`, `PDG_Pack_C2_Roads_and_Props.zip`, Downtown City MegaKit, and Kenney source ZIPs): **none are present in the repository**.
- Only the 14 original `.glb` binaries inside `app/src/main/assets/game/models/` exist in the workspace (verified `14/14 OK` against `docs/ASSET_SHA256_BASELINE.txt`).

### Phase 1 Procedural Architectural & Urban glTF 2.0 Assets (`CityArchitectureGlbBuilder.kt`)
To replace empty city blocks without guessing unbundled binaries or introducing licensing risk, **12 multi-material architectural `.glb` archetypes** (across 3 palette/tint variants each, `72` instanced placements + `16` original `small-retail-shop-building.glb` / `petrol-station.glb` = **88 buildings total**) and **7 urban surface/environment `.glb` assets** are generated natively in binary glTF 2.0 and rendered via Filament instancing (`createInstancedAsset`):

| Category | Archetype / Asset ID | Count in World | Key Materials & Features |
| :--- | :--- | ---: | :--- |
| Skyscrapers | `arch_skyscraper_glass` | 6 | Lobby podium, entrance canopy, dual-tier curtain glass (`arch_window_glass`), roof helipad & red warning beacon (`arch_beacon_red`) |
| High-Rise Towers | `arch_highrise_tower` | 4 | Stepped commercial facade, recessed window bays, rooftop mechanical penthouse |
| Mid-Rise Offices | `arch_office_midrise` | 6 | Ground colonnade, banded office glass, cornice parapet |
| Apartment Blocks | `arch_apartment_block` | 7 | Multi-story residential balconies, warm facade trims, illuminated window strips |
| Residential Houses | `arch_residential_house` | 10 | Suburban Masaki / Hills villas with pitched roofs, porches, and lit windows |
| Shopping Malls | `arch_shopping_mall` | 3 | Wide commercial hall, backlit marquee signage (`arch_signage`), skylight atrium |
| Supermarkets | `arch_supermarket` | 5 | Corner retail storefront, entrance canopy, illuminated shopfront glass |
| Hotels | `arch_hotel_tower` | 8 | Coastal / Airport hospitality towers with canopy entry, penthouse lounge, rooftop beacons |
| Port Warehouses | `arch_warehouse_port` | 10 | Industrial corrugated bays, loading docks, clerestory windows |
| Restaurants / Bistros | `arch_restaurant_bistro` | 6 | Ground-level coastal/Old Town eateries with patio canopy and warm signage |
| Commercial Plazas | `arch_commercial_plaza` | 4 | Mixed-use midtown commercial buildings with street-level storefronts |
| Parking Garages | `arch_parking_garage` | 3 | Multi-deck open concrete slabs, interior core, illuminated glass stair tower, blue `P` signage |
| Urban Surfaces & Props | `block_sidewalk`, `parking_lot`, `airport_runway`, `beach_sand`, `ocean_water`, `shade_tree`, `contact_shadow` | 56+ | Raised `29.4m` block sidewalk plinths, striped asphalt lots, Airport runway tarmac, Indian Ocean beachfront & water, shade trees, vehicle/character contact shadow decals |

### Recommended External Source Packs (Phase 2 Upgrade)
When ready to swap procedural buildings for high-detail baked architectural models, place clean `.glb` exports under `app/src/main/assets/game/models/` from:
- **Kenney City Kit (Commercial, Suburban, Industrial)** — `CC0-1.0` public domain
- **Kenney Nature Kit** — `CC0-1.0` public domain
- **Quaternius Modular Urban & Streets Packs** — `CC0-1.0` public domain

