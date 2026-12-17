# PDG Crime City — Testing & Build Verification Report

**Verification Environment:** Linux build container (`JDK 21.0.13.1`, `AGP 9.1.1`, `Gradle 9.3.1`, `Kotlin 2.2.21`, `KSP 2.3.6`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`).  
**Hardware Limitation:** No Android emulator, ADB bridge, GPU `SurfaceView`, or audio output hardware exists in this build container. Live Filament 3D rendering, PBR lighting, HUD touch ergonomics, and `AudioTrack` playback were NOT executed on physical Android hardware.

---

## 1. Automated Build, Test, Lint & APK Verification Results

| Check | Command | Outcome | Details |
| :--- | :--- | :--- | :--- |
| **JVM Unit Test Suite** | `./gradlew --no-daemon --console=plain :app:testDebugUnitTest` | **PASSED (29 / 29)** | `PdgGameplayUnitTest` (`9`), `PdgCareerAndAssetsUnitTest` (`5`), `PdgCollisionAndOverhaulUnitTest` (`6`), `PdgCrimeCityUnitTest` (`9`) — `0` skipped, `0` failures, `0` errors |
| **Android Debug Lint** | `./gradlew --no-daemon --console=plain :app:lintDebug` | **PASSED (0 Errors)** | `0` errors, `38` warnings (`NewerVersionAvailable`, `OldTargetApi`, `MonochromeLauncherIcon`, `IconLocation`; `0` Kotlin/Compose errors) |
| **Debug APK Assembly** | `./gradlew --no-daemon --console=plain :app:assembleDebug` | **PASSED** | Built `app/build/outputs/apk/debug/app-debug.apk` (`86,831,511` bytes, SHA-256 `8b53a1ad7ed74781518d0de205013bad34045355b447ad0fa95cbdfe5e550bdf`) |
| **GLB Baseline Integrity** | `sha256sum -c docs/ASSET_SHA256_BASELINE.txt` | **PASSED (14 / 14)** | All 14 original `.glb` binaries byte-identical |
| **ZIP Archive Integrity** | `unzip -tq app/build/outputs/apk/debug/app-debug.apk` | **PASSED** | No errors detected in compressed archive |
| **APK Signature Check** | `apksigner verify --verbose --print-certs` | **PASSED** | Verified via APK Signature Scheme v2 (`CN=Android Debug, O=Android, C=US`, SHA-256 `f4f07044aac5291b79ba2b6238c9e25cb32761c554c1327b969b34e2bcc131bb`) |
| **APK Manifest / Badging** | `aapt2 dump badging` | **PASSED** | Confirmed `com.aistudio.pdgracing.xmkqvr`, `minSdkVersion:'26'`, `targetSdkVersion:'36'`, label `PDG Crime City` |

---

## 2. Automated Unit Test Coverage Summary

### `PdgGameplayUnitTest` (9 tests)
- Physics acceleration, braking, reversing, and upgrades; nitro & drift accumulation; petrol bay refuel and road reset; classic mission checkpoints/drift/timeout; AI traffic bounds & yield; procedural wheel poses; on-foot enter/exit proximity & speed gates; input clamping; left-hand inner road loop & signage prefixes.

### `PdgCareerAndAssetsUnitTest` (5 tests)
- Disk presence & glTF2 headers for all 14 `.glb` assets; Room repository unlocks/upgrades/payouts; procedural `.glb` geometry builders; EN/SW localization strings; default settings & mission chain consistency.

### `PdgCollisionAndOverhaulUnitTest` (6 tests)
- SAT collision detection (`OBB` vs `OBB`/`Cylinder`/`Capsule`); 5×5 `SpatialHashGrid` queries; `SurfaceMap` differentiation (`ASPHALT`, `WET_ASPHALT`, `SAND_DIRT`, `GRASS`); high-speed impact damage escalation; 11×4 customization catalog validation; non-destructive `MIGRATION_2_3` and `MIGRATION_3_4` SQL execution.

### `PdgCrimeCityUnitTest` (9 tests)
- 20 sequential Story Missions across 4 Chapters alongside 5 classic Side Missions; `CareerRepository` sequential story unlocking, perk upgrades, decision flags, and `startNewGame()` reset; `MissionManager` NPC dialogue, branching decisions, and police evade steps; `PolicePursuitManager` wanted star escalation, 3-unit cap, and stealth evasion clearing; 5×5 world mapping across all 8 districts and 13 POIs; on-foot 360° joystick movement, jump gravity, sprint stamina, and crouch stealth; Crime City procedural `.glb` headers (badge, lightbar, crate, spark, landmark beacon); **all 12 architectural archetypes (3 variants each) + 7 environment/contact-shadow `.glb` binary glTF 2.0 validation; spatial verification that all 88 city buildings + bus shelters stay clear of road lanes, POIs, and every mission/story checkpoint.**

---

## 3. Offline Container Note (`RobolectricTestRunner`)

- Inside the offline sandbox, `RobolectricTestRunner` attempts to fetch `android-all-instrumented` jars over HTTP and fails without network access. `PdgCollisionAndOverhaulUnitTest` validates `MIGRATION_2_3` and `MIGRATION_3_4` against a pure-JVM `SupportSQLiteDatabase` `Proxy` so schema verification runs deterministically offline and in CI.
- Live Android UI, Filament GPU rendering (skybox, fog, SSAO, bloom, architectural skyline, HUD pedals/minimap/speedometer), and audio verification require running `app-debug.apk` on a physical device or Android Studio emulator.
