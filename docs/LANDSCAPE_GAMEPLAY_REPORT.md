# PDG Racing — Landscape-First Gameplay & Responsive UI Report

**Project:** PDG Racing (`philipo618/PDG`, `com.aistudio.pdgracing.xmkqvr`)  
**Scope:** Mandatory landscape orientation enforcement, notch/cutout safe insets, responsive Compose HUD scaling, and localized control ergonomics.

---

## 1. Landscape Enforcement & Launch Experience

1. **Manifest Orientation (`app/src/main/AndroidManifest.xml`):**
   - `MainActivity` locks `android:screenOrientation="sensorLandscape"` and handles configuration flags (`orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode`).
2. **Runtime Window & Cutout Handling (`app/src/main/java/com/example/MainActivity.kt`):**
   - Enforces `requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE` prior to `super.onCreate`.
   - Calls `enableEdgeToEdge()`, configures `WindowCompat.getInsetsController` for immersive sticky system bar hiding during fullscreen play, and sets `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` on API 28+ so driving views fill the entire landscape display without awkward black side pillars.
3. **Dark Launch Theme (`app/src/main/res/values/themes.xml` & `colors.xml`):**
   - Replaced light system launch window coloring with `@color/pdg_launch_bg` so cold startup transitions smoothly into the dark splash and 3D menus without a white flash.

---

## 2. Responsive Landscape HUD (`DrivingHudOverlay.kt`)

- Uses `BoxWithConstraints` (`isCompactHeight`, `isCompactWidth`, `isTablet`) and `safeDrawingPadding()` so controls remain clear of left/right camera cutouts, rounded corners, and gesture navigation bars across `16:9`, `19.5:9`, `20:9`, and tablet landscape aspect ratios.
- **Top Telemetry Strip:**
  - Compact mission badge (title, objective, timer, countdown/race indicators), mini-radar map, vehicle HP bar + `VehicleDamageTier` badge (`PRISTINE` / `SCRATCHED` / `DENTED` / `DAMAGED`), and active `RoadSurfaceType` + `WeatherMode` status pill.
- **Bottom Driving Cluster:**
  - Left thumb cluster: directional steer arrows, virtual steering wheel, or tilt calibration badge according to user `ControlMode`, paired with turn-indicator toggles (`L` / `R`) and headlight toggle (`LOW/HIGH`).
  - Right thumb cluster: `NITRO`, `DRIFT / HANDBRAKE`, `BRAKE / REVERSE`, `THROTTLE`, `EXIT / ENTER CAR` (when stationary within `4.8m`), `CAMERA`, and `RESET` recovery button, all wired with `DisposableEffect` touch resets so no pedal stays stuck across dialog switches or pause events.
- **Bilingual Localization (`StringsL10n.kt`):**
  - Complete English (`en`) and Kiswahili (`sw`) coverage for vehicle customization, weather presets, headlights, repair bay feedback, and vehicle health tiers.

---

## 3. Verification Boundaries

- **Verified in container:** Android Manifest `sensorLandscape` configuration via `aapt2 dump badging`, Jetpack Compose compilation across `MainActivity`, `DrivingScreen`, `DrivingHudOverlay`, `GarageScreen`, `SettingsScreen`, and bilingual `StringsL10n` unit assertions (`PdgCareerAndAssetsUnitTest`).
- **Not verified in container:** Real physical touchscreen ergonomics, display cutout inset measurements, and accelerometer tilt-steering calibration on Android hardware (no emulator or physical device in container).
