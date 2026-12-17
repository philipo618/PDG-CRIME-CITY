# PDG — Technical Decisions & Compatibility Log

## 1. Native Android Stack (AGP 9.1.1 + Built-in Kotlin + Jetpack Compose)
- **Decision:** Single-module Gradle Kotlin DSL project targeting `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`, JDK 21, AGP `9.1.1`, and Gradle `9.3.1`.
- **Rationale:** AGP 9.1.x includes built-in Kotlin support (`org.jetbrains.kotlin.android` intentionally omitted), while `kotlin-compose` and `kotlin-serialization` align with Kotlin `2.2.21`.

## 2. Google Filament `1.68.4` & Runtime Material Instancing
- **Decision:** Standardized on **Google Filament `1.68.4`** (`filament-android`, `filament-utils-android`, `gltfio-android`). `1.81.2` was avoided because it requires `compileSdk >= 37`.
- **Material & Customization Choice (`VehicleMaterialStyler`):** Instead of recompiling offline `.filamat` shaders or altering original `.glb` binaries, `VehicleMaterialStyler` inspects loaded `FilamentAsset.materialInstances` and non-destructively updates `baseColorFactor`, `metallicFactor`, `roughnessFactor`, `clearCoatFactor`, and `emissiveFactor` only on non-protected body materials (`!isProtectedMaterialName`), preserving tires, glass, rims, chrome, headlights, and interior parts.

## 3. Physics & Collision Architecture (`1/120f` Fixed Step + 2D SAT + Swept CCD)
- **Decision:** Replaced heuristic circle collisions with rotated 2D Separating Axis Theorem (`ObbShape`, `CylinderShape`, `CapsuleShape`), pre-indexed inside `SpatialHashGrid` (`12m` cells), driven by a deterministic `1/120f` accumulator and swept substeps (`<= 0.32m`).
- **Brake-to-Reverse Dwell (`0.45s`):** Braking from forward motion (`> 0.8 m/s`) pauses smoothly at `0 km/h` for `0.45s` before engaging Reverse, avoiding jarring instant snap-reverse while keeping standstill reversing immediate.
- **Concrete Perimeter Containment:** Built procedural `concrete barrier` glTF segments (`CityWorldLayout.perimeterBarriers`) matched to continuous boundary `ObbShape` colliders at `±54m`, eliminating abrupt void drop-offs or boundary tunneling.

## 4. Non-Destructive Room Migration v2 → v3 (`PdgDatabase`)
- **Decision:** Replaced destructive schema fallback with explicit `MIGRATION_2_3` adding `paintColorId` and `paintFinishId` columns to `vehicle_unlocks` so player career progress, credits, and upgrades survive upgrades intact.

## 5. Offline-Safe Unit Testing Strategy
- **Finding:** `RobolectricTestRunner` attempts HTTP fetches of `android-all-instrumented` at test runtime if absent from cache, failing inside air-gapped containers.
- **Decision:** Keep all unit tests pure-JVM JUnit4 (`PdgGameplayUnitTest`, `PdgCareerAndAssetsUnitTest`, `PdgCollisionAndOverhaulUnitTest`), using a dynamic `SupportSQLiteDatabase` `Proxy` to verify exact `MIGRATION_2_3` `ALTER TABLE` execution without external Maven downloads.

## 6. GitHub Actions CI/CD Stabilization (`.github/workflows/android-debug.yml`)
- **Decision:** Upgraded to `android-actions/setup-android@v4` requesting only `platforms;android-36`, `build-tools;36.0.0`, and `platform-tools` (eliminating the removed `tools` package failure from run `49165484654`), plus Node 24-ready `checkout@v7`, `setup-java@v5`, `setup-gradle@v6`, and `upload-artifact@v6`.
- **Signing Preservation:** Preserved `debugConfig` and `debug.keystore` / `debug.keystore.base64` untouched in `app/build.gradle.kts` and repo root.
