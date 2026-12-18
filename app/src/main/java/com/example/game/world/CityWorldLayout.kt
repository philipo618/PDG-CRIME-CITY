package com.example.game.world

import com.example.game.physics.CollisionLayer
import com.example.game.physics.CollisionShape
import com.example.game.physics.CylinderShape
import com.example.game.physics.ObbShape
import com.example.game.physics.SpatialHashGrid
import com.example.utils.BuildingArchetype

enum class CityDistrict(
    val id: String,
    val labelEn: String,
    val labelSw: String,
    val accentColorHex: Long
) {
    BEACH_FRONT("beach_front", "Beach Front", "Pwani ya Dar", 0xFF00D4FF),
    DOWNTOWN_CBD("downtown_cbd", "Downtown (CBD)", "Katikati ya Jiji", 0xFFFFD166),
    MARKET_DISTRICT("market_district", "Market District", "Wilaya ya Soko", 0xFF22C55E),
    SUBURBS("suburbs", "Suburbs", "Vitongoji", 0xFF38BDF8),
    OLD_TOWN("old_town", "Old Town (Historic)", "Mji Mkongwe", 0xFFF59E0B),
    INDUSTRIAL_ZONE("industrial_zone", "Industrial Zone", "Eneo la Viwanda", 0xFFFB7185),
    AIRPORT("airport", "Airport Terminal", "Uwanja wa Ndege", 0xFFA78BFA),
    HILLS_VINEYARDS("hills_vineyards", "Hills / Lookout", "Vilima vya Kusini", 0xFF34D399)
}

enum class WorldPoiType(
    val labelEn: String,
    val labelSw: String,
    val colorHex: Long,
    val r: Float,
    val g: Float,
    val b: Float
) {
    SAFE_HOUSE("Safe House", "Nyumba Salama", 0xFF22C55E, 0.13f, 0.77f, 0.37f),
    GARAGE("Garage", "Gereji", 0xFF38BDF8, 0.22f, 0.74f, 0.97f),
    WEAPON_SHOP("Gear & Tactical Shop", "Duka la Vifaa", 0xFFEF4444, 0.94f, 0.27f, 0.27f),
    GYM("Kariakoo Gym", "Ukumbi wa Mazoezi", 0xFF3B82F6, 0.23f, 0.51f, 0.96f),
    SHOP_STORE("Duka / Store", "Duka la Bidhaa", 0xFFC084FC, 0.75f, 0.52f, 0.99f),
    GAS_STATION("Gas Station", "Kituo cha Mafuta", 0xFFF59E0B, 0.96f, 0.62f, 0.04f),
    POLICE_HQ("Police Station", "Kituo cha Polisi", 0xFF60A5FA, 0.25f, 0.55f, 0.98f),
    WAREHOUSE("Port Warehouse", "Ghala la Mizigo", 0xFFFB923C, 0.98f, 0.57f, 0.24f),
    AIRPORT("Airport Apron", "Uwanja wa Ndege", 0xFFA78BFA, 0.65f, 0.55f, 0.98f),
    HOSPITAL("Hospital", "Hospitali", 0xFF2DD4BF, 0.18f, 0.83f, 0.75f)
}

data class WorldPoi(
    val id: String,
    val nameEn: String,
    val nameSw: String,
    val type: WorldPoiType,
    val district: CityDistrict,
    val x: Float,
    val z: Float,
    val interactRadius: Float = 7.2f,
    val showBeacon: Boolean = true
)

data class WorldPropPlacement(
    val relativePath: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val scale: Float,
    val colliderHalfWidth: Float = 0f,
    val colliderHalfDepth: Float = 0f,
    val isLowDetailOptional: Boolean = false,
    val signNodePrefix: String? = null,
    val signLocalOffsetX: Float = 0f,
    val tintR: Float? = null,
    val tintG: Float? = null,
    val tintB: Float? = null
)

data class ArchitecturalBuildingPlacement(
    val archetype: BuildingArchetype,
    val variant: Int = 0,
    val x: Float,
    val z: Float,
    val yawDeg: Float = 0f,
    val scale: Float = 1.0f,
    val isLowDetailOptional: Boolean = false
) {
    val colliderHalfWidth: Float get() = archetype.halfWidth * scale
    val colliderHalfDepth: Float get() = archetype.halfDepth * scale
}

data class SurfacePatchPlacement(
    val x: Float,
    val z: Float,
    val yawDeg: Float = 0f,
    val scale: Float = 1.0f
)

data class BarrierPlacement(
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val length: Float = 10.8f
)

data class TrafficRouteNode(val x: Float, val z: Float)

data class PedestrianRoute(
    val relativePath: String,
    val fallbackPath: String,
    val startX: Float,
    val startZ: Float,
    val endX: Float,
    val endZ: Float,
    val speed: Float,
    val scale: Float,
    val yawOffsetDeg: Float,
    val pairPartnerIndex: Int? = null,
    val isCrosswalkRoute: Boolean = false
)

data class FuelZone(val x: Float, val z: Float, val radius: Float)

object CityWorldLayout {
    const val GRID_STEP = 41.8f
    const val WORLD_LIMIT = 104.0f
    const val LEFT_LANE_OFFSET = 2.2f

    // 5x5 full Tanzanian city street intersections
    val intersectionCoords = listOf(-83.6f, -41.8f, 0f, 41.8f, 83.6f)
    private val blockCenterCoords = listOf(-62.7f, -20.9f, 20.9f, 62.7f)
    private val blockStartCoords = listOf(-83.6f, -41.8f, 0f, 41.8f)
    private val segmentOffsets = listOf(10.9f, 20.9f, 30.9f)

    fun districtAt(x: Float, z: Float): CityDistrict {
        return when {
            x < -56f -> CityDistrict.BEACH_FRONT
            x > 56f && z >= 18f -> CityDistrict.AIRPORT
            x > 56f -> CityDistrict.SUBURBS
            z < -22f && x < -4f -> CityDistrict.DOWNTOWN_CBD
            z < -22f -> CityDistrict.MARKET_DISTRICT
            z > 48f -> CityDistrict.HILLS_VINEYARDS
            x >= 16f -> CityDistrict.INDUSTRIAL_ZONE
            else -> CityDistrict.OLD_TOWN
        }
    }

    val worldPois: List<WorldPoi> = listOf(
        WorldPoi(
            id = "poi_safehouse_suburbs",
            nameEn = "Masaki Safe House",
            nameSw = "Nyumba Salama ya Masaki",
            type = WorldPoiType.SAFE_HOUSE,
            district = CityDistrict.SUBURBS,
            x = 62.7f,
            z = -55.0f,
            interactRadius = 7.5f
        ),
        WorldPoi(
            id = "poi_safehouse_hills",
            nameEn = "Southern Hills Hideout",
            nameSw = "Maficho ya Kusini",
            type = WorldPoiType.SAFE_HOUSE,
            district = CityDistrict.HILLS_VINEYARDS,
            x = -20.9f,
            z = 70.0f,
            interactRadius = 7.5f
        ),
        WorldPoi(
            id = "poi_garage_cbd",
            nameEn = "Samora Performance Garage",
            nameSw = "Gereji ya Samora",
            type = WorldPoiType.GARAGE,
            district = CityDistrict.DOWNTOWN_CBD,
            x = -20.9f,
            z = -20.9f,
            interactRadius = 7.5f
        ),
        WorldPoi(
            id = "poi_weapon_shop",
            nameEn = "Kariakoo Tactical Armory",
            nameSw = "Duka la Vifaa na Ulinzi",
            type = WorldPoiType.WEAPON_SHOP,
            district = CityDistrict.MARKET_DISTRICT,
            x = 20.9f,
            z = -62.7f,
            interactRadius = 7.2f
        ),
        WorldPoi(
            id = "poi_gym",
            nameEn = "Old Town Boxing Gym",
            nameSw = "Ukumbi wa Mazoezi",
            type = WorldPoiType.GYM,
            district = CityDistrict.OLD_TOWN,
            x = -20.9f,
            z = 20.9f,
            interactRadius = 7.2f
        ),
        WorldPoi(
            id = "poi_shop_market",
            nameEn = "Mwenge Super Duka",
            nameSw = "Duka Kuu la Mwenge",
            type = WorldPoiType.SHOP_STORE,
            district = CityDistrict.MARKET_DISTRICT,
            x = 20.9f,
            z = -20.9f,
            interactRadius = 7.2f
        ),
        WorldPoi(
            id = "poi_shop_beach",
            nameEn = "Coco Beach Supplies",
            nameSw = "Duka la Coco Beach",
            type = WorldPoiType.SHOP_STORE,
            district = CityDistrict.BEACH_FRONT,
            x = -62.7f,
            z = -20.9f,
            interactRadius = 7.2f
        ),
        WorldPoi(
            id = "poi_gas_cbd",
            nameEn = "CBD Express Petrol",
            nameSw = "Kituo cha Mafuta CBD",
            type = WorldPoiType.GAS_STATION,
            district = CityDistrict.DOWNTOWN_CBD,
            x = -20.9f,
            z = -55.0f,
            interactRadius = 8.0f
        ),
        WorldPoi(
            id = "poi_gas_industrial",
            nameEn = "Kurasini Fuel Depot",
            nameSw = "Kituo cha Mafuta Kurasini",
            type = WorldPoiType.GAS_STATION,
            district = CityDistrict.INDUSTRIAL_ZONE,
            x = 20.9f,
            z = 25.0f,
            interactRadius = 8.0f
        ),
        WorldPoi(
            id = "poi_gas_suburbs",
            nameEn = "North Coastal Petrol",
            nameSw = "Mafuta ya Pwani Kaskazini",
            type = WorldPoiType.GAS_STATION,
            district = CityDistrict.SUBURBS,
            x = 62.7f,
            z = -25.0f,
            interactRadius = 8.0f
        ),
        WorldPoi(
            id = "poi_police_hq",
            nameEn = "Central Police HQ",
            nameSw = "Makao Makuu ya Polisi",
            type = WorldPoiType.POLICE_HQ,
            district = CityDistrict.DOWNTOWN_CBD,
            x = -62.7f,
            z = -62.7f,
            interactRadius = 7.2f
        ),
        WorldPoi(
            id = "poi_warehouse",
            nameEn = "Industrial Dock Warehouse",
            nameSw = "Ghala la Bandari",
            type = WorldPoiType.WAREHOUSE,
            district = CityDistrict.INDUSTRIAL_ZONE,
            x = 24.0f,
            z = 62.7f,
            interactRadius = 7.5f
        ),
        WorldPoi(
            id = "poi_airport",
            nameEn = "Nyerere Cargo Hangar",
            nameSw = "Uwanja wa Ndege Terminal",
            type = WorldPoiType.AIRPORT,
            district = CityDistrict.AIRPORT,
            x = 68.0f,
            z = 66.0f,
            interactRadius = 8.0f
        ),
        WorldPoi(
            id = "poi_hospital_coco",
            nameEn = "Coco Beach Coastal Clinic",
            nameSw = "Zahanati ya Coco Beach",
            type = WorldPoiType.HOSPITAL,
            district = CityDistrict.BEACH_FRONT,
            x = -62.7f,
            z = 62.7f,
            interactRadius = 7.5f
        ),
        WorldPoi(
            id = "poi_hospital_muhimbili",
            nameEn = "Muhimbili East Hospital",
            nameSw = "Hospitali ya Muhimbili",
            type = WorldPoiType.HOSPITAL,
            district = CityDistrict.AIRPORT,
            x = 62.7f,
            z = 20.9f,
            interactRadius = 7.5f
        )
    )

    val fuelZones: List<FuelZone> by lazy {
        worldPois.filter { it.type == WorldPoiType.GAS_STATION }.map {
            FuelZone(x = it.x, z = it.z, radius = it.interactRadius)
        }
    }

    val intersections: List<WorldPropPlacement> by lazy {
        buildList {
            for (ix in intersectionCoords) {
                for (iz in intersectionCoords) {
                    add(
                        WorldPropPlacement(
                            relativePath = "game/models/04_INTERSECTIONS/road-intersection-4way.glb",
                            x = ix,
                            y = 0f,
                            z = iz,
                            yawDeg = 0f,
                            scale = 1.0f
                        )
                    )
                }
            }
        }
    }

    val roadSegments: List<WorldPropPlacement> by lazy {
        buildList {
            for (iz in intersectionCoords) {
                for (baseX in blockStartCoords) {
                    for (off in segmentOffsets) {
                        add(
                            WorldPropPlacement(
                                relativePath = "game/models/03_ROADS/road-segment.glb",
                                x = baseX + off,
                                y = 0f,
                                z = iz,
                                yawDeg = 0f,
                                scale = 1.0f
                            )
                        )
                    }
                }
            }
            for (ix in intersectionCoords) {
                for (baseZ in blockStartCoords) {
                    for (off in segmentOffsets) {
                        add(
                            WorldPropPlacement(
                                relativePath = "game/models/03_ROADS/road-segment.glb",
                                x = ix,
                                y = 0f,
                                z = baseZ + off,
                                yawDeg = 90f,
                                scale = 1.0f
                            )
                        )
                    }
                }
            }
        }
    }

    // 16 raised sidewalk plazas filling every inner block cleanly between road curbs
    val blockSidewalks: List<SurfacePatchPlacement> by lazy {
        buildList {
            for (bx in blockCenterCoords) {
                for (bz in blockCenterCoords) {
                    add(SurfacePatchPlacement(x = bx, z = bz, yawDeg = 0f, scale = 1.0f))
                }
            }
        }
    }

    val parkingLots: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(x = -71.5f, z = -70.5f, yawDeg = 0f, scale = 0.85f),
            SurfacePatchPlacement(x = 20.9f, z = -12.8f, yawDeg = 0f, scale = 0.85f),
            SurfacePatchPlacement(x = 31.2f, z = 71.0f, yawDeg = 0f, scale = 0.85f),
            SurfacePatchPlacement(x = 53.5f, z = 73.2f, yawDeg = 0f, scale = 0.85f)
        )
    }

    val airportRunways: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(x = 68.0f, z = 74.2f, yawDeg = 0f, scale = 0.90f),
            SurfacePatchPlacement(x = 97.0f, z = 41.8f, yawDeg = 90f, scale = 0.95f)
        )
    }

    // Preserved 16 original retail-shop & petrol-station GLB landmarks (now with applied per-instance tinting!)
    val buildings: List<WorldPropPlacement> by lazy {
        listOf(
            WorldPropPlacement(
                relativePath = "game/models/13_PETROL_STATION/petrol-station.glb",
                x = -20.9f, y = 2.95f, z = -62.7f, yawDeg = 180f, scale = 5.4f,
                colliderHalfWidth = 5.05f, colliderHalfDepth = 4.30f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = -62.7f, y = 2.95f, z = -69.5f, yawDeg = 180f, scale = 5.6f,
                colliderHalfWidth = 5.20f, colliderHalfDepth = 3.58f,
                tintR = 0.20f, tintG = 0.42f, tintB = 0.85f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = -20.9f, y = 2.95f, z = -27.5f, yawDeg = 180f, scale = 5.2f,
                colliderHalfWidth = 4.80f, colliderHalfDepth = 3.35f,
                tintR = 0.16f, tintG = 0.64f, tintB = 0.86f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 20.9f, y = 2.95f, z = -70.0f, yawDeg = 180f, scale = 5.3f,
                colliderHalfWidth = 4.90f, colliderHalfDepth = 3.40f,
                tintR = 0.72f, tintG = 0.16f, tintB = 0.18f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 20.9f, y = 2.95f, z = -28.0f, yawDeg = 180f, scale = 5.3f,
                colliderHalfWidth = 4.90f, colliderHalfDepth = 3.40f,
                tintR = 0.56f, tintG = 0.32f, tintB = 0.82f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 30.8f, y = 2.95f, z = -16.5f, yawDeg = 270f, scale = 4.8f,
                colliderHalfWidth = 4.45f, colliderHalfDepth = 3.10f,
                isLowDetailOptional = true,
                tintR = 0.86f, tintG = 0.56f, tintB = 0.18f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 62.7f, y = 2.95f, z = -63.2f, yawDeg = 180f, scale = 5.4f,
                colliderHalfWidth = 5.00f, colliderHalfDepth = 3.45f,
                tintR = 0.14f, tintG = 0.66f, tintB = 0.34f
            ),
            WorldPropPlacement(
                relativePath = "game/models/13_PETROL_STATION/petrol-station.glb",
                x = 62.7f, y = 2.95f, z = -18.5f, yawDeg = 0f, scale = 5.2f,
                colliderHalfWidth = 4.90f, colliderHalfDepth = 4.15f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = -62.7f, y = 2.95f, z = -27.5f, yawDeg = 180f, scale = 5.0f,
                colliderHalfWidth = 4.65f, colliderHalfDepth = 3.20f,
                tintR = 0.12f, tintG = 0.65f, tintB = 0.72f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = -62.7f, y = 2.95f, z = 20.9f, yawDeg = 90f, scale = 5.0f,
                colliderHalfWidth = 4.65f, colliderHalfDepth = 3.20f,
                isLowDetailOptional = true,
                tintR = 0.82f, tintG = 0.42f, tintB = 0.28f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = -20.9f, y = 2.95f, z = 14.5f, yawDeg = 0f, scale = 5.2f,
                colliderHalfWidth = 4.85f, colliderHalfDepth = 3.35f,
                tintR = 0.16f, tintG = 0.44f, tintB = 0.86f
            ),
            WorldPropPlacement(
                relativePath = "game/models/13_PETROL_STATION/petrol-station.glb",
                x = 20.9f, y = 2.95f, z = 18.0f, yawDeg = 0f, scale = 5.0f,
                colliderHalfWidth = 4.70f, colliderHalfDepth = 4.00f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 24.5f, y = 2.95f, z = 29.8f, yawDeg = 0f, scale = 5.0f,
                colliderHalfWidth = 4.65f, colliderHalfDepth = 3.20f,
                isLowDetailOptional = true,
                tintR = 0.78f, tintG = 0.68f, tintB = 0.22f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 24.0f, y = 2.95f, z = 69.8f, yawDeg = 180f, scale = 5.5f,
                colliderHalfWidth = 5.10f, colliderHalfDepth = 3.55f,
                tintR = 0.72f, tintG = 0.44f, tintB = 0.16f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = -20.9f, y = 2.95f, z = 62.7f, yawDeg = 0f, scale = 5.2f,
                colliderHalfWidth = 4.85f, colliderHalfDepth = 3.35f,
                tintR = 0.14f, tintG = 0.66f, tintB = 0.34f
            ),
            WorldPropPlacement(
                relativePath = "game/models/05_BUILDINGS/small-retail-shop-building.glb",
                x = 68.0f, y = 2.95f, z = 56.8f, yawDeg = 0f, scale = 5.8f,
                colliderHalfWidth = 5.35f, colliderHalfDepth = 3.70f,
                tintR = 0.48f, tintG = 0.44f, tintB = 0.80f
            )
        )
    }

    // 72 diverse multi-part architectural buildings creating a dense Tanzanian skyline & distinct districts
    val architecturalBuildings: List<ArchitecturalBuildingPlacement> by lazy {
        listOf(
            // === DOWNTOWN CBD & NORTH SKYLINE ===
            ArchitecturalBuildingPlacement(BuildingArchetype.SKYSCRAPER_GLASS, 0, -30.5f, -12.0f, 0f, 0.90f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SKYSCRAPER_GLASS, 2, -11.3f, -12.0f, 0f, 0.92f),
            ArchitecturalBuildingPlacement(BuildingArchetype.HIGHRISE_TOWER, 1, -30.8f, -29.8f, 180f, 0.90f),
            ArchitecturalBuildingPlacement(BuildingArchetype.OFFICE_MIDRISE, 0, -11.4f, -29.8f, 180f, 0.86f),

            ArchitecturalBuildingPlacement(BuildingArchetype.SKYSCRAPER_GLASS, 1, -30.6f, -70.6f, 0f, 0.90f),
            ArchitecturalBuildingPlacement(BuildingArchetype.HIGHRISE_TOWER, 0, -11.2f, -70.6f, 180f, 0.90f),
            ArchitecturalBuildingPlacement(BuildingArchetype.COMMERCIAL_PLAZA, 0, -11.2f, -54.2f, 270f, 0.86f),

            // === BEACH FRONT NW & POLICE HQ BLOCK ===
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 0, -71.8f, -54.2f, 90f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SKYSCRAPER_GLASS, 0, -53.6f, -54.4f, 0f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.PARKING_GARAGE, 0, -54.2f, -70.6f, 180f, 0.84f),

            // === MARKET DISTRICT (KARIAKOO / MWENGE) ===
            ArchitecturalBuildingPlacement(BuildingArchetype.SHOPPING_MALL, 2, 11.8f, -54.0f, 0f, 0.76f),
            ArchitecturalBuildingPlacement(BuildingArchetype.COMMERCIAL_PLAZA, 1, 30.8f, -54.2f, 270f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 0, 11.4f, -70.8f, 180f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SUPERMARKET, 1, 30.6f, -70.8f, 180f, 0.84f),

            ArchitecturalBuildingPlacement(BuildingArchetype.SHOPPING_MALL, 0, 11.8f, -12.6f, 0f, 0.75f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SUPERMARKET, 0, 11.4f, -29.6f, 180f, 0.82f),
            ArchitecturalBuildingPlacement(BuildingArchetype.OFFICE_MIDRISE, 1, 30.8f, -29.6f, 270f, 0.84f),

            // === MASAKI SUBURBS (RESIDENTIAL & RESORT HOTELS) ===
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 1, 71.8f, -54.2f, 270f, 0.85f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 0, 53.6f, -54.0f, 90f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 1, 53.6f, -71.0f, 180f, 0.96f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 2, 71.8f, -71.0f, 180f, 0.96f),

            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 3, 53.6f, -12.6f, 0f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 0, 71.8f, -12.6f, 0f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 1, 53.6f, -29.6f, 180f, 0.85f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SUPERMARKET, 1, 71.4f, -29.6f, 180f, 0.82f),

            // === BEACH FRONT CENTRAL & SOUTH ===
            ArchitecturalBuildingPlacement(BuildingArchetype.RESTAURANT_BISTRO, 0, -71.8f, -12.6f, 90f, 0.92f),
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 0, -53.8f, -12.6f, 0f, 0.84f),
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 3, -53.8f, -29.6f, 180f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESTAURANT_BISTRO, 1, -71.8f, -29.6f, 180f, 0.92f),

            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 1, -71.8f, 12.6f, 90f, 0.84f),
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 2, -53.8f, 12.6f, 90f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESTAURANT_BISTRO, 0, -71.8f, 29.6f, 0f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 1, -53.6f, 29.6f, 0f, 0.94f),

            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 3, -71.6f, 54.2f, 180f, 0.86f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 2, -53.6f, 54.2f, 180f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 0, -71.8f, 71.0f, 0f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SUPERMARKET, 0, -53.8f, 71.0f, 0f, 0.82f),

            // === OLD TOWN HISTORIC & BOXING GYM ===
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 0, -30.6f, 12.6f, 180f, 0.85f),
            ArchitecturalBuildingPlacement(BuildingArchetype.COMMERCIAL_PLAZA, 0, -11.4f, 12.6f, 180f, 0.85f),
            ArchitecturalBuildingPlacement(BuildingArchetype.OFFICE_MIDRISE, 2, -30.6f, 29.2f, 0f, 0.84f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESTAURANT_BISTRO, 1, -11.4f, 29.2f, 0f, 0.92f),

            // === SOUTHERN HILLS ===
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 1, -30.8f, 54.2f, 180f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 3, -11.2f, 54.2f, 180f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.COMMERCIAL_PLAZA, 1, -30.6f, 70.8f, 0f, 0.85f),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESTAURANT_BISTRO, 0, -11.2f, 70.8f, 0f, 0.92f),

            // === INDUSTRIAL ZONE & PORT WAREHOUSES ===
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 0, 11.8f, 12.6f, 180f, 0.76f),
            ArchitecturalBuildingPlacement(BuildingArchetype.PARKING_GARAGE, 0, 30.8f, 12.6f, 270f, 0.78f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 1, 11.8f, 29.8f, 0f, 0.76f),

            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 1, 11.8f, 54.0f, 180f, 0.76f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 0, 30.6f, 54.0f, 180f, 0.76f),
            ArchitecturalBuildingPlacement(BuildingArchetype.OFFICE_MIDRISE, 2, 11.8f, 71.0f, 0f, 0.82f),

            // === AIRPORT DISTRICT ===
            ArchitecturalBuildingPlacement(BuildingArchetype.OFFICE_MIDRISE, 1, 53.8f, 12.6f, 180f, 0.84f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 0, 71.6f, 12.6f, 180f, 0.76f),
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 0, 53.8f, 29.6f, 0f, 0.84f),
            ArchitecturalBuildingPlacement(BuildingArchetype.PARKING_GARAGE, 0, 71.4f, 29.6f, 0f, 0.80f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 0, 53.8f, 54.0f, 180f, 0.76f),

            // === OUTER SKYLINE PERIMETER RING (x/z around ±96.5m, completely outside roads & inside 104m walls) ===
            // North CBD Skyline Backdrop (z = -96.8)
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 0, -62.7f, -96.8f, 0f, 0.92f, isLowDetailOptional = true),
            ArchitecturalBuildingPlacement(BuildingArchetype.SKYSCRAPER_GLASS, 2, -20.9f, -96.8f, 0f, 1.02f),
            ArchitecturalBuildingPlacement(BuildingArchetype.HIGHRISE_TOWER, 0, 0f, -96.8f, 0f, 1.0f),
            ArchitecturalBuildingPlacement(BuildingArchetype.SKYSCRAPER_GLASS, 0, 20.9f, -96.8f, 0f, 0.98f),
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 1, 62.7f, -96.8f, 0f, 0.92f, isLowDetailOptional = true),

            // East Perimeter (x = +96.8)
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 2, 96.8f, -62.7f, 270f, 0.96f, isLowDetailOptional = true),
            ArchitecturalBuildingPlacement(BuildingArchetype.APARTMENT_BLOCK, 0, 96.8f, -20.9f, 270f, 0.90f, isLowDetailOptional = true),
            ArchitecturalBuildingPlacement(BuildingArchetype.OFFICE_MIDRISE, 1, 96.8f, 18.0f, 270f, 0.90f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 1, 96.8f, 66.0f, 270f, 0.85f),

            // South Skyline & Docks (z = +96.8)
            ArchitecturalBuildingPlacement(BuildingArchetype.RESIDENTIAL_HOUSE, 0, -62.7f, 96.8f, 180f, 0.96f, isLowDetailOptional = true),
            ArchitecturalBuildingPlacement(BuildingArchetype.SHOPPING_MALL, 1, -20.9f, 96.8f, 180f, 0.82f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 0, 20.9f, 96.8f, 180f, 0.85f),
            ArchitecturalBuildingPlacement(BuildingArchetype.WAREHOUSE_PORT, 1, 62.7f, 96.8f, 180f, 0.85f, isLowDetailOptional = true),

            // West Beachfront Resorts (x = -96.8)
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 1, -96.8f, -62.7f, 90f, 0.86f, isLowDetailOptional = true),
            ArchitecturalBuildingPlacement(BuildingArchetype.RESTAURANT_BISTRO, 0, -96.8f, -20.9f, 90f, 0.94f),
            ArchitecturalBuildingPlacement(BuildingArchetype.HOTEL_TOWER, 0, -96.8f, 20.9f, 90f, 0.86f, isLowDetailOptional = true)
        )
    }

    val busStops: List<WorldPropPlacement> by lazy {
        listOf(
            WorldPropPlacement("game/models/08_BUS_STOPS/bus-stop-shelter.glb", -16f, 1.85f, -33.8f, 180f, 2.1f, 1.98f, 0.45f),
            WorldPropPlacement("game/models/08_BUS_STOPS/bus-stop-shelter.glb", 22f, 1.85f, -33.8f, 180f, 2.1f, 1.98f, 0.45f),
            WorldPropPlacement("game/models/08_BUS_STOPS/bus-stop-shelter.glb", -16f, 1.85f, 33.8f, 0f, 2.1f, 1.98f, 0.45f),
            WorldPropPlacement("game/models/08_BUS_STOPS/bus-stop-shelter.glb", 22f, 1.85f, 33.8f, 0f, 2.1f, 1.98f, 0.45f),
            WorldPropPlacement("game/models/08_BUS_STOPS/bus-stop-shelter.glb", -58f, 1.85f, -33.8f, 180f, 2.1f, 1.98f, 0.45f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/08_BUS_STOPS/bus-stop-shelter.glb", 58f, 1.85f, 33.8f, 0f, 2.1f, 1.98f, 0.45f, isLowDetailOptional = true)
        )
    }

    val palmTrees: List<WorldPropPlacement> by lazy {
        val spots = listOf(
            // Boulevard corners & plaza medians (clear of buildings & POI aprons)
            -35.2f to -35.2f, -6.8f to -35.2f, -35.2f to -6.8f, -6.8f to -6.8f,
            6.8f to -35.2f, 35.2f to -35.2f, 6.8f to -6.8f, 35.2f to -6.8f,
            -35.2f to 6.8f, -6.8f to 6.8f, -35.2f to 35.2f, -6.8f to 35.2f,
            6.8f to 6.8f, 35.2f to 6.8f, 6.8f to 35.2f, 35.2f to 35.2f,
            // Beachfront & coastal palms
            -76.5f to -48.0f, -76.5f to -21.0f, -76.5f to 21.0f, -76.5f to 48.0f,
            -91.2f to -48.0f, -91.2f to -34.0f, -91.2f to 8.0f, -91.2f to 48.0f,
            -48.0f to -76.5f, 35.2f to -76.5f, 48.0f to -76.5f, 76.5f to -48.0f,
            -48.0f to 76.5f, 6.8f to 76.5f, 48.0f to 76.5f, 76.5f to 6.8f
        )
        spots.mapIndexed { idx, (x, z) ->
            WorldPropPlacement(
                relativePath = "game/models/09_TREES/palm-tree.glb",
                x = x,
                y = 4.0f,
                z = z,
                yawDeg = (idx * 47f) % 360f,
                scale = 4.2f,
                colliderHalfWidth = 0.65f,
                colliderHalfDepth = 0.65f,
                isLowDetailOptional = idx >= 20
            )
        }
    }

    // Lush tropical shade trees in parks, hills, suburbs, and Old Town courtyards
    val shadeTrees: List<SurfacePatchPlacement> by lazy {
        val spots = listOf(
            -26.2f to -48.5f, -15.5f to -48.5f, 48.2f to -48.2f, 76.5f to -62.5f,
            -48.5f to -19.5f, -48.5f to 19.5f, -26.5f to 35.2f, -15.5f to 35.2f,
            -26.8f to 48.5f, -15.0f to 48.5f, -48.5f to 62.5f, -76.8f to 62.5f,
            48.5f to -19.5f, 76.8f to -19.5f, 48.5f to 62.5f, 76.8f to 19.5f
        )
        spots.mapIndexed { idx, (x, z) ->
            SurfacePatchPlacement(x = x, z = z, yawDeg = (idx * 61f) % 360f, scale = 0.92f + (idx % 3) * 0.10f)
        }
    }

    val streetLights: List<WorldPropPlacement> by lazy {
        buildList {
            for (x in listOf(-62f, -26f, -14f, 14f, 26f, 62f)) {
                add(WorldPropPlacement("game/models/07_STREET_LIGHTS/street-light.glb", x, 0.1f, -5.6f, 0f, 1.0f, 0.25f, 0.25f))
                add(WorldPropPlacement("game/models/07_STREET_LIGHTS/street-light.glb", x, 0.1f, 5.6f, 180f, 1.0f, 0.25f, 0.25f, isLowDetailOptional = true))
                add(WorldPropPlacement("game/models/07_STREET_LIGHTS/street-light.glb", x, 0.1f, -47.4f, 180f, 1.0f, 0.25f, 0.25f, isLowDetailOptional = true))
                add(WorldPropPlacement("game/models/07_STREET_LIGHTS/street-light.glb", x, 0.1f, 47.4f, 0f, 1.0f, 0.25f, 0.25f))
            }
        }
    }

    val trafficLights: List<WorldPropPlacement> by lazy {
        listOf(
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", -5.8f, 0.1f, -5.8f, 45f, 1.05f, 0.30f, 0.30f),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", 5.8f, 0.1f, 5.8f, 225f, 1.05f, 0.30f, 0.30f),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", -5.8f, 0.1f, 36.0f, 45f, 1.05f, 0.30f, 0.30f),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", 36.0f, 0.1f, -5.8f, 225f, 1.05f, 0.30f, 0.30f),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", -36.0f, 0.1f, -36.0f, 45f, 1.05f, 0.30f, 0.30f),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", 36.0f, 0.1f, 36.0f, 225f, 1.05f, 0.30f, 0.30f),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", -47.6f, 0.1f, 5.8f, 135f, 1.05f, 0.30f, 0.30f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb", 47.6f, 0.1f, -47.6f, 315f, 1.05f, 0.30f, 0.30f, isLowDetailOptional = true)
        )
    }

    val trafficSigns: List<WorldPropPlacement> by lazy {
        listOf(
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", 5.6f, 0.1f, -10.5f, 180f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "yield", signLocalOffsetX = 2.4f),
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", -5.6f, 0.1f, 10.5f, 0f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "yield", signLocalOffsetX = 2.4f),
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", -11.5f, 0.1f, -35.8f, 270f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "crossing", signLocalOffsetX = 0f),
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", 11.5f, 0.1f, 35.8f, 90f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "crossing", signLocalOffsetX = 0f),
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", 13.5f, 0.1f, -35.8f, 270f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "speed30", signLocalOffsetX = 1.2f),
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", -19.5f, 0.1f, 35.8f, 90f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "noparking", signLocalOffsetX = -2.4f),
            WorldPropPlacement("game/models/14_ROAD_SIGNS/traffic-sign-set.glb", 54.0f, 0.1f, 35.8f, 90f, 1.05f, 0.22f, 0.22f, isLowDetailOptional = true, signNodePrefix = "speed30", signLocalOffsetX = 1.2f)
        )
    }

    val perimeterBarriers: List<BarrierPlacement> by lazy {
        buildList {
            val edge = WORLD_LIMIT + 0.55f
            val coords = (-99..99 step 11).map { it.toFloat() }
            for (c in coords) {
                add(BarrierPlacement(x = c, z = -edge, yawDeg = 0f))
                add(BarrierPlacement(x = c, z = edge, yawDeg = 0f))
                add(BarrierPlacement(x = -edge, z = c, yawDeg = 90f))
                add(BarrierPlacement(x = edge, z = c, yawDeg = 90f))
            }
        }
    }

    // Phase 2 living street furniture, parked vehicles, bollards, market duka stalls, benches & planters
    val parkedCars: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(-74.2f, -72.8f, 0f, 1.0f),
            SurfacePatchPlacement(-68.6f, -72.8f, 180f, 1.0f),
            SurfacePatchPlacement(17.2f, -11.5f, 0f, 1.0f),
            SurfacePatchPlacement(24.6f, -11.5f, 0f, 1.0f),
            SurfacePatchPlacement(27.8f, 71.8f, 180f, 1.0f),
            SurfacePatchPlacement(34.2f, 71.8f, 180f, 1.0f),
            SurfacePatchPlacement(50.2f, 73.5f, 0f, 1.0f),
            SurfacePatchPlacement(56.6f, 73.5f, 0f, 1.0f),
            SurfacePatchPlacement(-33.4f, -49.2f, 90f, 1.0f),
            SurfacePatchPlacement(49.2f, -33.4f, 0f, 1.0f),
            SurfacePatchPlacement(-49.2f, 33.4f, 180f, 1.0f),
            SurfacePatchPlacement(33.4f, 49.2f, 270f, 1.0f)
        )
    }

    val streetBenches: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(-89.8f, -28.0f, 270f, 1.0f),
            SurfacePatchPlacement(-89.8f, -10.0f, 270f, 1.0f),
            SurfacePatchPlacement(-89.8f, 16.0f, 270f, 1.0f),
            SurfacePatchPlacement(-89.8f, 34.0f, 270f, 1.0f),
            SurfacePatchPlacement(-20.0f, -34.0f, 180f, 1.0f),
            SurfacePatchPlacement(26.0f, -34.0f, 180f, 1.0f),
            SurfacePatchPlacement(-20.0f, 34.0f, 0f, 1.0f),
            SurfacePatchPlacement(26.0f, 34.0f, 0f, 1.0f),
            SurfacePatchPlacement(-55.0f, -7.8f, 0f, 1.0f),
            SurfacePatchPlacement(55.0f, -7.8f, 0f, 1.0f)
        )
    }

    val streetWasteBins: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(-89.8f, -25.8f, 270f, 1.0f),
            SurfacePatchPlacement(-89.8f, 18.2f, 270f, 1.0f),
            SurfacePatchPlacement(-18.2f, -34.0f, 180f, 1.0f),
            SurfacePatchPlacement(24.2f, -34.0f, 180f, 1.0f),
            SurfacePatchPlacement(-18.2f, 34.0f, 0f, 1.0f),
            SurfacePatchPlacement(-53.2f, -7.8f, 0f, 1.0f),
            SurfacePatchPlacement(53.2f, -7.8f, 0f, 1.0f),
            SurfacePatchPlacement(7.8f, -16.0f, 90f, 1.0f)
        )
    }

    val marketStalls: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(14.5f, -33.2f, 180f, 1.0f),
            SurfacePatchPlacement(26.5f, -23.5f, 270f, 1.0f),
            SurfacePatchPlacement(-76.8f, -18.0f, 270f, 1.0f),
            SurfacePatchPlacement(-76.8f, 20.0f, 270f, 1.0f),
            SurfacePatchPlacement(-16.0f, 7.6f, 0f, 1.0f),
            SurfacePatchPlacement(16.0f, -7.6f, 180f, 1.0f)
        )
    }

    val planterBoxes: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(-7.6f, -9.2f, 0f, 1.0f),
            SurfacePatchPlacement(7.6f, -9.2f, 0f, 1.0f),
            SurfacePatchPlacement(-7.6f, 9.2f, 0f, 1.0f),
            SurfacePatchPlacement(7.6f, 9.2f, 0f, 1.0f),
            SurfacePatchPlacement(-34.2f, -8.5f, 90f, 1.0f),
            SurfacePatchPlacement(34.2f, -8.5f, 90f, 1.0f),
            SurfacePatchPlacement(-34.2f, 8.5f, 90f, 1.0f),
            SurfacePatchPlacement(34.2f, 8.5f, 90f, 1.0f)
        )
    }

    val billboards: List<SurfacePatchPlacement> by lazy {
        listOf(
            SurfacePatchPlacement(-8.5f, -49.5f, 180f, 1.0f),
            SurfacePatchPlacement(49.5f, 8.5f, 270f, 1.0f),
            SurfacePatchPlacement(-49.5f, -49.5f, 135f, 1.0f),
            SurfacePatchPlacement(49.5f, 49.5f, 315f, 1.0f)
        )
    }

    val c2Bollards: List<WorldPropPlacement> by lazy {
        val spots = listOf(
            -6.5f to -6.5f, 6.5f to -6.5f, -6.5f to 6.5f, 6.5f to 6.5f,
            -35.2f to -6.5f, 35.2f to -6.5f, -35.2f to 6.5f, 35.2f to 6.5f,
            -89.5f to -36.0f, -89.5f to -20.0f, -89.5f to 20.0f, -89.5f to 36.0f
        )
        spots.map { (x, z) ->
            WorldPropPlacement(
                relativePath = "game/models/phase2/prop_bollard.glb",
                x = x,
                y = 0.0f,
                z = z,
                yawDeg = 0f,
                scale = 0.92f,
                colliderHalfWidth = 0.22f,
                colliderHalfDepth = 0.22f,
                isLowDetailOptional = true
            )
        }
    }

    val c2AcUnits: List<WorldPropPlacement> by lazy {
        listOf(
            WorldPropPlacement("game/models/phase2/prop_ac_unit.glb", -16.8f, 1.6f, -29.8f, 180f, 0.95f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/phase2/prop_ac_unit.glb", 17.5f, 1.6f, -29.6f, 180f, 0.95f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/phase2/prop_ac_unit.glb", -16.2f, 1.6f, 14.5f, 0f, 0.95f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/phase2/prop_ac_unit.glb", -58.5f, 1.6f, -27.5f, 180f, 0.95f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/phase2/prop_ac_unit.glb", 58.2f, 1.6f, -29.6f, 180f, 0.95f, isLowDetailOptional = true),
            WorldPropPlacement("game/models/phase2/prop_ac_unit.glb", -25.8f, 1.6f, 29.2f, 0f, 0.95f, isLowDetailOptional = true)
        )
    }

    val allSolidColliders: List<WorldPropPlacement> by lazy {
        buildings + busStops + palmTrees
    }

    val solidWorldShapes: List<CollisionShape> by lazy {
        buildList {
            buildings.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "building_$idx",
                        layer = CollisionLayer.BUILDING,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = p.colliderHalfWidth,
                        halfDepth = p.colliderHalfDepth,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 1.0f
                    )
                )
            }
            architecturalBuildings.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "arch_building_$idx",
                        layer = CollisionLayer.BUILDING,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = p.colliderHalfWidth,
                        halfDepth = p.colliderHalfDepth,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 1.0f
                    )
                )
            }
            busStops.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "bus_stop_$idx",
                        layer = CollisionLayer.BUILDING,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = p.colliderHalfWidth,
                        halfDepth = p.colliderHalfDepth,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 0.85f
                    )
                )
            }
            parkedCars.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "parked_car_$idx",
                        layer = CollisionLayer.BARRIER,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = 0.96f * p.scale,
                        halfDepth = 2.08f * p.scale,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 0.90f
                    )
                )
            }
            marketStalls.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "market_stall_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = 1.42f,
                        halfDepth = 0.72f,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 0.65f
                    )
                )
            }
            planterBoxes.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "planter_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = 0.95f,
                        halfDepth = 0.48f,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 0.85f
                    )
                )
            }
            streetBenches.forEachIndexed { idx, p ->
                add(
                    ObbShape(
                        id = "bench_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        halfWidth = 0.90f,
                        halfDepth = 0.35f,
                        yawDeg = p.yawDeg,
                        surfaceHardness = 0.75f
                    )
                )
            }
            c2Bollards.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "bollard_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.24f,
                        surfaceHardness = 0.95f
                    )
                )
            }
            billboards.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "billboard_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.35f,
                        surfaceHardness = 0.95f
                    )
                )
            }
            palmTrees.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "palm_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.65f,
                        surfaceHardness = 0.90f
                    )
                )
            }
            shadeTrees.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "shade_tree_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.45f,
                        surfaceHardness = 0.88f
                    )
                )
            }
            streetLights.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "street_light_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.25f,
                        surfaceHardness = 0.95f
                    )
                )
            }
            trafficLights.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "traffic_light_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.30f,
                        surfaceHardness = 0.95f
                    )
                )
            }
            trafficSigns.forEachIndexed { idx, p ->
                add(
                    CylinderShape(
                        id = "traffic_sign_$idx",
                        layer = CollisionLayer.ROADSIDE_POLE,
                        centerX = p.x,
                        centerZ = p.z,
                        radius = 0.22f,
                        surfaceHardness = 0.75f
                    )
                )
            }
            val edge = WORLD_LIMIT + 0.55f
            add(ObbShape("barrier_north", CollisionLayer.BARRIER, 0f, -edge, WORLD_LIMIT + 1.2f, 0.55f, 0f, 1.0f))
            add(ObbShape("barrier_south", CollisionLayer.BARRIER, 0f, edge, WORLD_LIMIT + 1.2f, 0.55f, 0f, 1.0f))
            add(ObbShape("barrier_west", CollisionLayer.BARRIER, -edge, 0f, 0.55f, WORLD_LIMIT + 1.2f, 0f, 1.0f))
            add(ObbShape("barrier_east", CollisionLayer.BARRIER, edge, 0f, 0.55f, WORLD_LIMIT + 1.2f, 0f, 1.0f))
        }
    }

    val staticSpatialGrid: SpatialHashGrid by lazy {
        SpatialHashGrid(cellSize = 14f).apply {
            rebuild(solidWorldShapes)
        }
    }

    // 22 diverse Phase 2 pedestrians (men & women, Kitenge/urban/coastal/office, chatting pairs, and crosswalks)
    val pedestrianRoutes: List<PedestrianRoute> = listOf(
        // Pair 0 & 1 chatting in Downtown CBD
        PedestrianRoute("game/models/phase2/ped_male_urban.glb", "game/models/02_CHARACTERS/casual-man.glb", -28f, -33.5f, -12f, -33.5f, 1.35f, 1.0f, 90f, pairPartnerIndex = 1),
        PedestrianRoute("game/models/phase2/ped_female_office.glb", "game/models/02_CHARACTERS/casual-man.glb", -12f, -34.2f, -28f, -34.2f, 1.30f, 0.96f, 270f, pairPartnerIndex = 0),
        // Market District walkers & shoppers
        PedestrianRoute("game/models/phase2/ped_female_kitenge.glb", "game/models/02_CHARACTERS/casual-man.glb", 10f, -33.5f, 32f, -33.5f, 1.28f, 0.97f, 90f, pairPartnerIndex = 3),
        PedestrianRoute("game/models/phase2/ped_male_coastal.glb", "game/models/02_CHARACTERS/casual-man.glb", 32f, -34.2f, 10f, -34.2f, 1.32f, 1.0f, 270f, pairPartnerIndex = 2),
        // Old Town & Southern promenades
        PedestrianRoute("game/models/phase2/ped_male_urban.glb", "game/models/02_CHARACTERS/casual-man.glb", -30f, 33.5f, -10f, 33.5f, 1.35f, 1.0f, 90f),
        PedestrianRoute("game/models/phase2/ped_female_kitenge.glb", "game/models/02_CHARACTERS/casual-man.glb", 12f, 33.5f, 32f, 33.5f, 1.26f, 0.96f, 90f),
        // Coco Beach Front promenade
        PedestrianRoute("game/models/phase2/ped_male_coastal.glb", "game/models/02_CHARACTERS/casual-man.glb", -75f, -33.5f, -49f, -33.5f, 1.30f, 1.0f, 90f),
        PedestrianRoute("game/models/phase2/ped_female_kitenge.glb", "game/models/02_CHARACTERS/casual-man.glb", -88f, -30f, -88f, 24f, 1.22f, 0.97f, 0f, pairPartnerIndex = 8),
        PedestrianRoute("game/models/phase2/ped_male_coastal.glb", "game/models/02_CHARACTERS/casual-man.glb", -89f, 24f, -89f, -30f, 1.24f, 1.0f, 180f, pairPartnerIndex = 7),
        // Masaki Suburbs & Samora Ave
        PedestrianRoute("game/models/phase2/ped_female_office.glb", "game/models/02_CHARACTERS/casual-man.glb", 50f, -33.5f, 72f, -33.5f, 1.40f, 0.97f, 90f),
        PedestrianRoute("game/models/phase2/ped_male_urban.glb", "game/models/02_CHARACTERS/casual-man.glb", -34f, -7.2f, -8f, -7.2f, 1.42f, 1.0f, 90f),
        PedestrianRoute("game/models/phase2/ped_female_office.glb", "game/models/02_CHARACTERS/casual-man.glb", 8f, -7.2f, 34f, -7.2f, 1.36f, 0.96f, 90f),
        PedestrianRoute("game/models/phase2/ped_male_coastal.glb", "game/models/02_CHARACTERS/casual-man.glb", -34f, 7.2f, -8f, 7.2f, 1.34f, 1.0f, 90f),
        PedestrianRoute("game/models/phase2/ped_female_kitenge.glb", "game/models/02_CHARACTERS/casual-man.glb", 8f, 7.2f, 34f, 7.2f, 1.28f, 0.96f, 90f),
        // Crosswalk Pedestrians (sync with traffic lights at central & boulevard crossings!)
        PedestrianRoute("game/models/phase2/ped_male_urban.glb", "game/models/02_CHARACTERS/casual-man.glb", -7.2f, -7.5f, -7.2f, 7.5f, 1.45f, 1.0f, 0f, isCrosswalkRoute = true),
        PedestrianRoute("game/models/phase2/ped_female_office.glb", "game/models/02_CHARACTERS/casual-man.glb", 7.2f, 7.5f, 7.2f, -7.5f, 1.42f, 0.96f, 180f, isCrosswalkRoute = true),
        PedestrianRoute("game/models/phase2/ped_female_kitenge.glb", "game/models/02_CHARACTERS/casual-man.glb", -7.5f, -49.0f, 7.5f, -49.0f, 1.38f, 0.97f, 90f, isCrosswalkRoute = true),
        PedestrianRoute("game/models/phase2/ped_male_coastal.glb", "game/models/02_CHARACTERS/casual-man.glb", -7.5f, 49.0f, 7.5f, 49.0f, 1.40f, 1.0f, 90f, isCrosswalkRoute = true),
        // Airport & Industrial Docks
        PedestrianRoute("game/models/phase2/ped_male_urban.glb", "game/models/02_CHARACTERS/casual-man.glb", 49f, 33.5f, 73f, 33.5f, 1.45f, 1.0f, 90f),
        PedestrianRoute("game/models/phase2/ped_female_office.glb", "game/models/02_CHARACTERS/casual-man.glb", 49f, 7.2f, 73f, 7.2f, 1.38f, 0.96f, 90f),
        PedestrianRoute("game/models/phase2/ped_female_kitenge.glb", "game/models/02_CHARACTERS/casual-man.glb", -74f, 7.2f, -49f, 7.2f, 1.32f, 0.97f, 90f),
        PedestrianRoute("game/models/12_PEDESTRIANS/casual-walker.glb", "game/models/02_CHARACTERS/casual-man.glb", -7.2f, -74f, -7.2f, -50f, 1.35f, 1.0f, 0f)
    )

    // Left-hand traffic outer 5x5 city ring road loop
    val leftHandOuterLoop: List<TrafficRouteNode> = listOf(
        TrafficRouteNode(81.4f, -81.4f),
        TrafficRouteNode(-81.4f, -81.4f),
        TrafficRouteNode(-81.4f, 81.4f),
        TrafficRouteNode(81.4f, 81.4f)
    )

    // Left-hand traffic inner downtown/market district loop
    val leftHandInnerLoop: List<TrafficRouteNode> = listOf(
        TrafficRouteNode(2.2f, -39.6f),
        TrafficRouteNode(2.2f, 39.6f),
        TrafficRouteNode(39.6f, 39.6f),
        TrafficRouteNode(39.6f, 2.2f),
        TrafficRouteNode(-39.6f, 2.2f),
        TrafficRouteNode(-39.6f, 39.6f),
        TrafficRouteNode(-2.2f, 39.6f),
        TrafficRouteNode(-2.2f, -39.6f)
    )

    // Left-hand Airport & Industrial courier boulevard loop
    val leftHandAirportLoop: List<TrafficRouteNode> = listOf(
        TrafficRouteNode(39.6f, 44.0f),
        TrafficRouteNode(81.4f, 44.0f),
        TrafficRouteNode(81.4f, 81.4f),
        TrafficRouteNode(39.6f, 81.4f)
    )
}
