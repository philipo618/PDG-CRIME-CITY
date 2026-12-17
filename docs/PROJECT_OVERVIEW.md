# PDG Crime City — Project Overview

## Identity
- **Project Name:** PDG Crime City (`philipo618/PDG`)
- **Application ID / Namespace:** `com.aistudio.pdgracing.xmkqvr` / `com.example`
- **Genre:** Open-World Tanzanian Urban Crime Action & 3D Driving Game
- **Target Platform:** Native Android (Kotlin, Jetpack Compose, Material 3, Google Filament 3D)
- **Playable Mode:** Single-player offline-first (landscape action & driving gameplay)
- **Setting:** **Tanzanian-inspired 5×5 urban metropolis** spanning 8 distinct districts (`Beach Front`, `Downtown CBD`, `Market District`, `Suburbs`, `Old Town (Historic)`, `Industrial Zone`, `Airport`, and `Hills / Vineyards`), featuring two-lane left-hand traffic avenues, intersections, signals, shops, petrol stations, daladalas, palm trees, and pedestrians.

## Architecture & Game Scope
- **Native 3D Engine:** All 3D rendering runs natively on Android GPU via Google Filament (`filament-android` + `gltfio-android`) using the 14 preserved GLB assets plus procedural glTF 2.0 props (`Tanzania Badge`, `Police Lightbar`, `Briefcase Pickup`, `Sparks`, `Landmark Beacons`).
- **Core Gameplay Systems:**
  1. **20-Mission Story Mode (4 Chapters) + 5 Classic Racing Side Missions + Free Roam** with NPC dialogues, player moral choices, crate pickups, and getaway objectives.
  2. **On-Foot & Driving Dual Controls:** Camera-relative 360° virtual joystick, Sprint/Stamina, Jump, Crouch stealth, Action, Interact, and seamless Exit/Enter Vehicle.
  3. **Dynamic 1–5 Star Police Pursuit System:** Collisions and offenses raise wanted stars, spawn up to 3 active patrol interceptors, and clear via shadow crouch / outrunning patrols.
  4. **Interactive City Map & 13 POIs:** Zoomable/pannable 8-district tactical map with legend category filters, Safe House heal, Armory armor upgrade, Gym stamina training, Garage access, and Petrol Station repair/refuel.
  5. **Garage & Career Progression:** Multi-vehicle unlocks, performance upgrades, 11 paints × 4 PBR finishes, Character Outfits, HUD Scale/Opacity, and English/Kiswahili localization persisted via Room v4 & DataStore.
