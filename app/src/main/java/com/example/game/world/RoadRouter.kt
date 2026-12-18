package com.example.game.world

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Computes shortest GPS navigation polylines along PDG Crime City's 5x5 orthogonal street grid
 * (`CityWorldLayout.intersectionCoords`).
 */
object RoadRouter {

    private const val MAX_ROAD_EXTENT = 96.0f

    fun findRoute(
        startX: Float,
        startZ: Float,
        targetX: Float,
        targetZ: Float,
        coords: List<Float> = CityWorldLayout.intersectionCoords
    ): List<Pair<Float, Float>> {
        if (!startX.isFinite() || !startZ.isFinite() || !targetX.isFinite() || !targetZ.isFinite()) {
            return emptyList()
        }
        if (coords.isEmpty() || hypot(targetX - startX, targetZ - startZ) < 12f) {
            return listOf(startX to startZ, targetX to targetZ)
        }

        val clampedStartX = startX.coerceIn(-MAX_ROAD_EXTENT, MAX_ROAD_EXTENT)
        val clampedStartZ = startZ.coerceIn(-MAX_ROAD_EXTENT, MAX_ROAD_EXTENT)
        val clampedTargetX = targetX.coerceIn(-MAX_ROAD_EXTENT, MAX_ROAD_EXTENT)
        val clampedTargetZ = targetZ.coerceIn(-MAX_ROAD_EXTENT, MAX_ROAD_EXTENT)

        val sxRoadZ = nearestCoord(startZ, coords)
        val sxRoadX = nearestCoord(startX, coords)
        val txRoadZ = nearestCoord(targetZ, coords)
        val txRoadX = nearestCoord(targetX, coords)

        val candidates = mutableListOf<List<Pair<Float, Float>>>()

        // 1. Horizontal entry -> Horizontal exit
        if (abs(sxRoadZ - txRoadZ) < 0.01f) {
            candidates += listOf(
                startX to startZ,
                clampedStartX to sxRoadZ,
                clampedTargetX to txRoadZ,
                targetX to targetZ
            )
        } else {
            for (bridgeX in coords) {
                candidates += listOf(
                    startX to startZ,
                    clampedStartX to sxRoadZ,
                    bridgeX to sxRoadZ,
                    bridgeX to txRoadZ,
                    clampedTargetX to txRoadZ,
                    targetX to targetZ
                )
            }
        }

        // 2. Vertical entry -> Vertical exit
        if (abs(sxRoadX - txRoadX) < 0.01f) {
            candidates += listOf(
                startX to startZ,
                sxRoadX to clampedStartZ,
                txRoadX to clampedTargetZ,
                targetX to targetZ
            )
        } else {
            for (bridgeZ in coords) {
                candidates += listOf(
                    startX to startZ,
                    sxRoadX to clampedStartZ,
                    sxRoadX to bridgeZ,
                    txRoadX to bridgeZ,
                    txRoadX to clampedTargetZ,
                    targetX to targetZ
                )
            }
        }

        // 3. Horizontal entry -> Vertical exit
        candidates += listOf(
            startX to startZ,
            clampedStartX to sxRoadZ,
            txRoadX to sxRoadZ,
            txRoadX to clampedTargetZ,
            targetX to targetZ
        )

        // 4. Vertical entry -> Horizontal exit
        candidates += listOf(
            startX to startZ,
            sxRoadX to clampedStartZ,
            sxRoadX to txRoadZ,
            clampedTargetX to txRoadZ,
            targetX to targetZ
        )

        val best = candidates.minByOrNull { polylineLength(it) } ?: listOf(startX to startZ, targetX to targetZ)
        return simplifyPolyline(best)
    }

    fun routeDistanceMeters(route: List<Pair<Float, Float>>): Float = polylineLength(route)

    private fun nearestCoord(value: Float, coords: List<Float>): Float =
        coords.minByOrNull { abs(it - value) } ?: 0f

    private fun polylineLength(pts: List<Pair<Float, Float>>): Float {
        if (pts.size < 2) return 0f
        var sum = 0f
        for (i in 0 until pts.lastIndex) {
            sum += hypot(pts[i + 1].first - pts[i].first, pts[i + 1].second - pts[i].second)
        }
        return sum
    }

    private fun simplifyPolyline(pts: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        if (pts.size <= 2) return pts
        val deduped = ArrayList<Pair<Float, Float>>(pts.size)
        for (p in pts) {
            val prev = deduped.lastOrNull()
            if (prev == null || hypot(p.first - prev.first, p.second - prev.second) > 0.35f) {
                deduped.add(p)
            }
        }
        return if (deduped.size >= 2) deduped else pts.take(1) + pts.takeLast(1)
    }
}
