# PDG Crime City — Known Limitations & Pre-Release Backlog

This document tracks remaining technical limitations, unverified hardware areas, and out-of-scope items following the upgrade to **PDG Crime City**.

---

## 1. Container Verification Boundary (No Physical Device / Emulator)
- **Limitation:** The cloud build environment has no Android Emulator, GPU display, or ADB bridge.
- **Impact:** Kotlin compilation, Jetpack Compose UI, Room v4 schema & migrations (`MIGRATION_2_3`, `MIGRATION_3_4`), DataStore preferences (`TimeOfDay`), unit tests (`29/29`), Android Lint (`0` errors, `38` warnings), and Debug APK packaging/signing (`app/build/outputs/apk/debug/app-debug.apk`) all passed locally, **but** live Filament 3D rendering (skybox gradient, fog, SSAO, bloom, 88-building skyline, contact shadows, HUD radar/speedometer/pedals), touch ergonomics, map pinch/drag responsiveness, and `AudioTrack` siren/footstep output have NOT yet been executed on real Android hardware.

## 2. 3D Asset Source Pack Gap & Procedural Architecture Constraints
- **Missing `docs/asset-source-packs/` Archives:** `PDG_Pack_C1_Buildings.zip`, `PDG_Pack_C2_Roads_and_Props.zip`, Downtown City MegaKit, and external Kenney ZIPs were not present in the workspace. To solve city density cleanly without shipping empty lots or unverified binaries, Phase 1 generates 12 multi-material architectural `.glb` archetypes and 7 urban surface/prop meshes procedurally via `CityArchitectureGlbBuilder.kt` (ready to swap for high-poly external CC0 `.glb` packs in Phase 2).
- **Single-Mesh Vehicles (`angkot-minivan.glb` & `black-suv.glb`):** Original `.glb` binaries remain unmodified (`sha256sum -c` `14/14 OK`). Police cruisers reuse `black-suv.glb` tinted Dark Navy/Royal Blue with procedural red/blue roof lightbar attachments (`GlbProceduralGeometry.buildPoliceLightbarGlb()`), rather than bespoke separate squad-car meshes.
- **Character & Combat Representation:** On-foot exploration and enemy/NPC actors reuse rigged `casual-man.glb` (with procedural Tanzania chest emblem, briefcase/crate drops, and `casual-walker.glb` fallback) rather than separate handheld weapon meshes or mocap combat animations. Action/Melee strikes resolve proximity takedowns, crate pickups, and NPC interactions cleanly within the simulation loop.
- **Compressed Pedestrian (`casual-walker.glb`):** Declares `EXT_meshopt_compression`, `KHR_mesh_quantization`, and `KHR_texture_basisu` (`image/ktx2`). `DrivingWorldScene` safely falls back to `casual-man.glb` whenever the decoder rejects the compressed buffer.
- **High-Poly Supercar (`mid-engine-supercar.glb`):** Contains `108,814` triangles (`LOW` tier applies dynamic resolution, SSAO/Bloom disablement, and prop LOD culling).

## 3. Audio & Music Limitations
- **Procedural PCM Audio (`PdgAudioEngine`):** Engine RPM, drift scrub, nitro, collisions, footsteps, police sirens, and mission/action cues are synthesized via `AudioTrack` (`22,050 Hz` mono).
- **Background Music:** No `.ogg` music tracks are bundled in `res/raw/` or `assets/`; background soundtrack awaits licensed `.ogg` assets.

## 4. Gameplay, CI & Environment Boundaries
- **GitHub Actions Remote Execution:** Wait for next push to `main` to confirm the `ubuntu-latest` GitHub Actions workflow completes with the updated v4 database, tests, and Story catalog.
- **Offline Single-Player Only:** No online multiplayer, cloud save sync, or Play Store release AAB signing is included in this deliverable.

## 5. Pre-Distribution Asset Licensing Check
- Before distributing a release APK/AAB publicly, verify commercial licensing and attribution records in `docs/ASSET_LICENSES.md` for all 14 third-party `.glb` models currently marked `Needs verification`.
