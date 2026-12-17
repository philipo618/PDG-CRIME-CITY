package com.example.game.physics

import com.example.data.local.WeatherMode
import com.example.game.world.CityWorldLayout
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Classifies world (x, z) coordinates across the 5x5 Tanzanian city grid into drivable
 * surface types so asphalt, wet rain asphalt, airport tarmac, grass medians, and coastal
 * beachfront sand produce distinct grip and rolling resistance.
 */
object SurfaceMap {
    private const val ROAD_HALF_WIDTH = 5.9f
    private const val ROAD_EXTENT = 89.5f
    private const val OUTER_SAND_LIMIT = 89.0f

    fun isOnRoadOrApron(x: Float, z: Float): Boolean {
        if (abs(x) <= ROAD_EXTENT && abs(z) <= ROAD_EXTENT) {
            for (coord in CityWorldLayout.intersectionCoords) {
                if (abs(x - coord) <= ROAD_HALF_WIDTH || abs(z - coord) <= ROAD_HALF_WIDTH) {
                    return true
                }
            }
        }
        // Airport Runway / Apron in SE quadrant
        if (x in 52f..98f && z in 50f..98f) {
            return true
        }
        for (zone in CityWorldLayout.fuelZones) {
            if (hypot(x - zone.x, z - zone.z) <= zone.radius + 2.5f) {
                return true
            }
        }
        return false
    }

    fun sampleSurface(x: Float, z: Float, weather: WeatherMode): RoadSurfaceType {
        if (isOnRoadOrApron(x, z)) {
            return if (weather == WeatherMode.LIGHT_RAIN) {
                RoadSurfaceType.WET_ASPHALT
            } else {
                RoadSurfaceType.ASPHALT
            }
        }
        // Western Beachfront promenade and outer city desert verges
        if (x < -74f || abs(x) > OUTER_SAND_LIMIT || abs(z) > OUTER_SAND_LIMIT) {
            return RoadSurfaceType.SAND_DIRT
        }
        return RoadSurfaceType.GRASS
    }
}
