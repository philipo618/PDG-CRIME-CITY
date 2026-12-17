# PDG

**PDG** is a native Android 3D car racing and mission-based urban driving game inspired by Tanzanian city streets, built with **Kotlin**, **Jetpack Compose (Material 3)**, **Gradle Kotlin DSL**, and **Google Filament**.

## Project Documentation
- [Project Overview](docs/PROJECT_OVERVIEW.md)
- [Asset Inventory](docs/ASSET_INVENTORY.md)
- [Asset Licenses](docs/ASSET_LICENSES.md)
- [Game Architecture](docs/GAME_ARCHITECTURE.md)
- [Development Roadmap](docs/DEVELOPMENT_ROADMAP.md)
- [Technical Decisions](docs/TECHNICAL_DECISIONS.md)

## Structure
- `app/src/main/assets/game/models/` — 14 audited `.glb` assets organized into categories `01_CARS` through `14_ROAD_SIGNS`.
- `app/src/main/assets/game/config/asset_manifest.json` — Verified JSON manifest of all 3D assets.
- `app/src/main/java/com/example/game/` — Modular game engine, Filament rendering, scene graph, camera, vehicle, arcade physics, controls, missions, and world management packages.
