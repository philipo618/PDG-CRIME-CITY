package com.example.game.physics

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin 2D SAT & analytical narrow-phase collision solver for OBB, Cylinder, and Capsule shapes.
 * Normal always points from shape B toward shape A (pushing A out of B).
 */
object CollisionDetector {

    fun detect(carObb: ObbShape, other: CollisionShape): CollisionContact? {
        if (carObb.maxX < other.minX || carObb.minX > other.maxX ||
            carObb.maxZ < other.minZ || carObb.minZ > other.maxZ
        ) {
            return null
        }
        return when (other) {
            is ObbShape -> collideObbVsObb(carObb, other)
            is CylinderShape -> collideObbVsCylinder(carObb, other)
            is CapsuleShape -> collideObbVsCapsule(carObb, other)
        }
    }

    fun collideObbVsObb(a: ObbShape, b: ObbShape): CollisionContact? {
        val dx = a.centerX - b.centerX
        val dz = a.centerZ - b.centerZ

        var minOverlap = Float.MAX_VALUE
        var bestNx = 0f
        var bestNz = 0f

        val axesX = floatArrayOf(a.axisRightX, a.axisFwdX, b.axisRightX, b.axisFwdX)
        val axesZ = floatArrayOf(a.axisRightZ, a.axisFwdZ, b.axisRightZ, b.axisFwdZ)

        for (i in 0 until 4) {
            val ax = axesX[i]
            val az = axesZ[i]

            val rA = a.halfWidth * abs(a.axisRightX * ax + a.axisRightZ * az) +
                a.halfDepth * abs(a.axisFwdX * ax + a.axisFwdZ * az)
            val rB = b.halfWidth * abs(b.axisRightX * ax + b.axisRightZ * az) +
                b.halfDepth * abs(b.axisFwdX * ax + b.axisFwdZ * az)

            val centerProj = dx * ax + dz * az
            val overlap = (rA + rB) - abs(centerProj)
            if (overlap <= 0f) return null

            if (overlap < minOverlap) {
                minOverlap = overlap
                if (centerProj >= 0f) {
                    bestNx = ax
                    bestNz = az
                } else {
                    bestNx = -ax
                    bestNz = -az
                }
            }
        }

        val hitX = a.centerX - bestNx * min(a.halfWidth, a.halfDepth)
        val hitZ = a.centerZ - bestNz * min(a.halfWidth, a.halfDepth)
        return CollisionContact(
            normalX = bestNx,
            normalZ = bestNz,
            penetration = minOverlap,
            layer = b.layer,
            surfaceHardness = b.surfaceHardness,
            hitX = hitX,
            hitZ = hitZ,
            targetId = b.id
        )
    }

    fun collideObbVsCylinder(a: ObbShape, cyl: CylinderShape): CollisionContact? {
        val relX = cyl.centerX - a.centerX
        val relZ = cyl.centerZ - a.centerZ

        val localX = relX * a.axisRightX + relZ * a.axisRightZ
        val localZ = relX * a.axisFwdX + relZ * a.axisFwdZ

        val clampedX = localX.coerceIn(-a.halfWidth, a.halfWidth)
        val clampedZ = localZ.coerceIn(-a.halfDepth, a.halfDepth)

        val diffX = localX - clampedX
        val diffZ = localZ - clampedZ
        val distSq = diffX * diffX + diffZ * diffZ

        if (distSq > cyl.radius * cyl.radius) return null

        val localNx: Float
        val localNz: Float
        val penetration: Float

        if (distSq > 1e-6f) {
            val dist = kotlin.math.sqrt(distSq)
            // Normal points from cylinder to OBB
            localNx = -diffX / dist
            localNz = -diffZ / dist
            penetration = cyl.radius - dist
        } else {
            // Cylinder center is inside OBB: pick closest face
            val penRight = a.halfWidth - localX
            val penLeft = a.halfWidth + localX
            val penFront = a.halfDepth - localZ
            val penBack = a.halfDepth + localZ
            val minFace = minOf(penRight, penLeft, penFront, penBack)
            when (minFace) {
                penRight -> { localNx = -1f; localNz = 0f }
                penLeft -> { localNx = 1f; localNz = 0f }
                penFront -> { localNx = 0f; localNz = -1f }
                else -> { localNx = 0f; localNz = 1f }
            }
            penetration = minFace + cyl.radius
        }

        val worldNx = localNx * a.axisRightX + localNz * a.axisFwdX
        val worldNz = localNx * a.axisRightZ + localNz * a.axisFwdZ
        val closestWorldX = a.centerX + clampedX * a.axisRightX + clampedZ * a.axisFwdX
        val closestWorldZ = a.centerZ + clampedX * a.axisRightZ + clampedZ * a.axisFwdZ

        return CollisionContact(
            normalX = worldNx,
            normalZ = worldNz,
            penetration = penetration,
            layer = cyl.layer,
            surfaceHardness = cyl.surfaceHardness,
            hitX = closestWorldX,
            hitZ = closestWorldZ,
            targetId = cyl.id
        )
    }

    fun collideObbVsCapsule(a: ObbShape, cap: CapsuleShape): CollisionContact? {
        // Approximate capsule segment by sampling closest point to OBB center, then refining once
        val segDx = cap.bx - cap.ax
        val segDz = cap.bz - cap.az
        val segLenSq = segDx * segDx + segDz * segDz

        val sampleT = if (segLenSq > 1e-6f) {
            val dot = (a.centerX - cap.ax) * segDx + (a.centerZ - cap.az) * segDz
            (dot / segLenSq).coerceIn(0f, 1f)
        } else {
            0.5f
        }
        val px = cap.ax + segDx * sampleT
        val pz = cap.az + segDz * sampleT

        val cyl = CylinderShape(
            id = cap.id,
            layer = cap.layer,
            centerX = px,
            centerZ = pz,
            radius = cap.radius,
            surfaceHardness = cap.surfaceHardness
        )
        return collideObbVsCylinder(a, cyl)
    }

    /**
     * Sweeps a 2D ray segment from (startX, startZ) to (endX, endZ) against buildings & barriers
     * so follow camera pushes inward instead of clipping inside walls.
     * Returns parametric t in [0f..1f] of the closest hit, or 1f if unobstructed.
     */
    fun raycastSegmentFraction(
        startX: Float,
        startZ: Float,
        endX: Float,
        endZ: Float,
        grid: SpatialHashGrid,
        padding: Float = 0.55f
    ): Float {
        val minX = min(startX, endX) - padding - 1f
        val maxX = max(startX, endX) + padding + 1f
        val minZ = min(startZ, endZ) - padding - 1f
        val maxZ = max(startZ, endZ) + padding + 1f
        val candidates = grid.queryAabb(minX, minZ, maxX, maxZ)

        val dirX = endX - startX
        val dirZ = endZ - startZ
        val segLen = hypot(dirX, dirZ)
        if (segLen < 0.05f) return 1f

        var closestT = 1f
        for (i in candidates.indices) {
            val shape = candidates[i]
            if (shape.layer != CollisionLayer.BUILDING && shape.layer != CollisionLayer.BARRIER) continue
            val tHit = when (shape) {
                is ObbShape -> raycastObb(startX, startZ, dirX, dirZ, shape, padding)
                is CylinderShape -> raycastCircle(startX, startZ, dirX, dirZ, shape.centerX, shape.centerZ, shape.radius + padding)
                is CapsuleShape -> null
            }
            if (tHit != null && tHit in 0.05f..closestT) {
                closestT = tHit
            }
        }
        return closestT
    }

    private fun raycastObb(
        ox: Float,
        oz: Float,
        dx: Float,
        dz: Float,
        obb: ObbShape,
        padding: Float
    ): Float? {
        val relX = ox - obb.centerX
        val relZ = oz - obb.centerZ

        val localOx = relX * obb.axisRightX + relZ * obb.axisRightZ
        val localOz = relX * obb.axisFwdX + relZ * obb.axisFwdZ
        val localDx = dx * obb.axisRightX + dz * obb.axisRightZ
        val localDz = dx * obb.axisFwdX + dz * obb.axisFwdZ

        val hx = obb.halfWidth + padding
        val hz = obb.halfDepth + padding

        var tMin = 0f
        var tMax = 1f

        if (abs(localDx) < 1e-6f) {
            if (localOx < -hx || localOx > hx) return null
        } else {
            val invD = 1f / localDx
            var t1 = (-hx - localOx) * invD
            var t2 = (hx - localOx) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        if (abs(localDz) < 1e-6f) {
            if (localOz < -hz || localOz > hz) return null
        } else {
            val invD = 1f / localDz
            var t1 = (-hz - localOz) * invD
            var t2 = (hz - localOz) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        return if (tMin in 0.0f..1.0f) tMin else null
    }

    private fun raycastCircle(
        ox: Float,
        oz: Float,
        dx: Float,
        dz: Float,
        cx: Float,
        cz: Float,
        r: Float
    ): Float? {
        val fx = ox - cx
        val fz = oz - cz
        val a = dx * dx + dz * dz
        if (a < 1e-6f) return null
        val b = 2f * (fx * dx + fz * dz)
        val c = fx * fx + fz * fz - r * r
        val disc = b * b - 4f * a * c
        if (disc < 0f) return null
        val sqrtD = kotlin.math.sqrt(disc)
        val t = (-b - sqrtD) / (2f * a)
        return if (t in 0f..1f) t else null
    }
}
