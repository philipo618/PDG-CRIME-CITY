# PDG Racing — Pre-Debug Stabilization Audit

**Audit Date:** 2026-12-13  
**Target Branch / Deliverable:** `main` → Verified Downloadable Debug APK (`app/build/outputs/apk/debug/app-debug.apk`)

---

## 1. Initial Repository State Observed Before Stabilization

### Build & Gradle Configuration
- **AGP:** `9.1.1` (built-in Kotlin `2.2.21`), **Gradle Wrapper:** `9.3.1` (`gradle-wrapper.jar` and `gradle-wrapper.properties` present, HTTPS URL).
- **KSP:** `2.3.6`, **JDK:** `21`, **Compose BOM:** `2025.05.00`, **Room:** `2.7.1`, **Filament:** `1.68.4`.
- **Android SDK (`ANDROID_SDK_ROOT`):** Platforms `android-36`, `android-36.1`; Build Tools `36.0.0`.
- **GitHub Actions:** No `.github/` or `.github/workflows/` directory existed.
- **Git Repository Check:** Workspace has no `.git` metadata inside the container (`fatal: not a git repository`).
- **Signing Configuration (`app/build.gradle.kts`):** `debugConfig` and `release` both point to `${rootDir}/debug.keystore`. Both `debug.keystore` and `debug.keystore.base64` exist in the AI Studio workspace root, though `.gitignore` or fresh GitHub clones may lack `debug.keystore` unless handled in CI.

### Baseline Verification Results (Pre-Fix)
- **`./gradlew :app:lintDebug`:** **FAILED** with **1 error and 39 warnings**:
  - **Error:** `app/src/main/res/drawable/ic_launcher_background.xml:2: Error: Unexpected text found in drawable file: "#0D1321" [ExtraText]` (`<color>` tag with inline text inside `res/drawable/` instead of `<shape>`).
  - **Code Warnings:** `DefaultLocale` in `MissionsScreen.kt:297` and `SettingsScreen.kt:237`; `ModifierParameter` in `DrivingHudOverlay.kt:755`; `UnusedResources` (`R.string.pdg_tagline`) in `strings.xml:4`.
- **`./gradlew :app:testDebugUnitTest`:** 9/9 JVM unit tests pass (`PdgGameplayUnitTest` + `PdgCareerAndAssetsUnitTest`).
- **Assets:** All 14 `.glb` assets (`34,893,288` bytes total) and `game/config/asset_manifest.json` exist and are intact.

### Source Code & Backlog Issues Identified
1. **`GlbAssetLoader.kt` Resource Leak Risk on Failed Load:** If `assetLoader.createAsset()` succeeds (e.g. `casual-walker.glb`) and `resourceLoader.loadResources(asset)` fails on `KHR_texture_basisu` / `EXT_meshopt_compression`, the partially created `FilamentAsset` is not explicitly destroyed via `assetLoader.destroyAsset(asset)`.
2. **`DrivingWorldScene.kt` Missing Repeated-Failure Guard:** Failed paths should be tracked so fallback assets are loaded once rather than retried.
3. **Single-Mesh Vehicles (`angkot-minivan.glb` & `black-suv.glb`):** Single static mesh (`Mesh`) includes baked wheels; separate procedural wheel meshes cannot replace the baked geometry without modifying the `.glb` binary, or if added externally they risk overlapping/z-fighting baked tires unless calibrated cleanly. Needs geometry measurement and safe visual handling + truthful documentation.
4. **Daladala Localization (`angkot-minivan.glb`):** Currently rendered plain without Tanzanian *Daladala* stripe/destination visual accents. Needs non-destructive visual livery accents (e.g., procedural Tanzanian coastal route stripe/signage attachment or clear livery material accent without altering the `.glb` binary).
5. **Road Layout & Signage (`CityWorldLayout.kt` & `traffic-sign-set.glb`):** `traffic-sign-set.glb` contains all 5 signs combined in one mesh (`[-2.82..+2.70]` wide). Needs explicit inspection/placement and truthful documentation of left-hand traffic positioning and combined-mesh sign limitations.
6. **Application Lifecycle & Crash Risks:**
   - `GameEngine.release()` / `DrivingScreen` disposal and `AudioTrack` / `TiltSteeringSensor` / `SurfaceView` callbacks need verification so rapid back-navigation or surface destruction cannot render after surface detachment or leak sensors/audio.
   - `DrivingScreen.kt` checks `onFreeRoamCommit` on `onDispose`, and `GameEngine` uses `Choreographer.FrameCallback` — verify `onPause`/`onResume`/surface-detach ordering.
7. **Asset Licensing (`docs/ASSET_LICENSES.md`):** All 14 assets currently require verified source URLs/SPDX statuses before store distribution.
