package com.example.game.world

/**
 * Defines Tanzanian urban street layout descriptors and scale calibration constants.
 * Keeps original GLB binary assets untouched while normalizing unit-scaled props vs meter-scaled roads.
 */
data class WorldAssetPlacementRule(
    val assetId: String,
    val relativePath: String,
    val defaultScale: Float,
    val pivotOffsetY: Float,
    val leftHandTrafficNotes: String
)

enum class UrbanDistrictTheme(val label: String) {
    DAR_COMMERCIAL_STRIP("Commercial Avenue & Retail Strip"),
    DALADALA_TRANSIT_CORRIDOR("Daladala Bus-Stop Corridor"),
    PETROL_PLAZA_JUNCTION("Petrol Station 4-Way Junction")
}

class WorldEnvironmentManager {
    companion object {
        // Road-intersection (-5.9..5.9) + 3x 10m road segments = 41.8m modular spacing
        const val MODULAR_GRID_STEP_METERS = 41.8f
        const val LEFT_HAND_LANE_OFFSET_METERS = -2.2f
    }

    val placementCalibration: Map<String, WorldAssetPlacementRule> = mapOf(
        "road_segment" to WorldAssetPlacementRule(
            "road_segment",
            "game/models/03_ROADS/road-segment.glb",
            defaultScale = 1.0f,
            pivotOffsetY = 0.0f,
            leftHandTrafficNotes = "10m X x 11.8m Z; keep left-hand lane offset -2.2m in Phase 3."
        ),
        "road_intersection_4way" to WorldAssetPlacementRule(
            "road_intersection_4way",
            "game/models/04_INTERSECTIONS/road-intersection-4way.glb",
            defaultScale = 1.0f,
            pivotOffsetY = 0.0f,
            leftHandTrafficNotes = "11.8m x 11.8m; align traffic-light.glb at left-hand corners."
        ),
        "small_retail_shop_building" to WorldAssetPlacementRule(
            "small_retail_shop_building",
            "game/models/05_BUILDINGS/small-retail-shop-building.glb",
            defaultScale = 5.4f,
            pivotOffsetY = 2.95f,
            leftHandTrafficNotes = "Normalized bounds; target Swahili/Tanzanian storefront signage in Phase 3."
        ),
        "petrol_station" to WorldAssetPlacementRule(
            "petrol_station",
            "game/models/13_PETROL_STATION/petrol-station.glb",
            defaultScale = 5.4f,
            pivotOffsetY = 2.95f,
            leftHandTrafficNotes = "Normalized bounds; future refuel objective trigger."
        ),
        "bus_stop_shelter" to WorldAssetPlacementRule(
            "bus_stop_shelter",
            "game/models/08_BUS_STOPS/bus-stop-shelter.glb",
            defaultScale = 2.1f,
            pivotOffsetY = 1.85f,
            leftHandTrafficNotes = "Normalized bounds; Daladala pickup stop marker."
        ),
        "palm_tree" to WorldAssetPlacementRule(
            "palm_tree",
            "game/models/09_TREES/palm-tree.glb",
            defaultScale = 4.2f,
            pivotOffsetY = 4.0f,
            leftHandTrafficNotes = "Normalized bounds; coastal avenue palm lining."
        )
    )

    var activeDistrict: UrbanDistrictTheme = UrbanDistrictTheme.DAR_COMMERCIAL_STRIP
}
