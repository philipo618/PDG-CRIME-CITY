package com.example.game.physics

import kotlin.math.floor

/**
 * Deterministic 2D XZ spatial hash grid for fast broad-phase collision and camera raycast lookups.
 */
class SpatialHashGrid(
    private val cellSize: Float = 12f
) {
    private val buckets = HashMap<Long, MutableList<CollisionShape>>()
    private val allShapes = ArrayList<CollisionShape>()

    fun rebuild(shapes: List<CollisionShape>) {
        buckets.clear()
        allShapes.clear()
        for (shape in shapes) {
            insert(shape)
        }
    }

    fun insert(shape: CollisionShape) {
        if (shape.layer == CollisionLayer.NON_SOLID_VISUAL || shape.layer == CollisionLayer.MISSION_TRIGGER) {
            return
        }
        allShapes.add(shape)
        val x0 = cellIndex(shape.minX)
        val x1 = cellIndex(shape.maxX)
        val z0 = cellIndex(shape.minZ)
        val z1 = cellIndex(shape.maxZ)
        for (cx in x0..x1) {
            for (cz in z0..z1) {
                val key = packCell(cx, cz)
                val list = buckets.getOrPut(key) { ArrayList(4) }
                list.add(shape)
            }
        }
    }

    fun queryAabb(
        minX: Float,
        minZ: Float,
        maxX: Float,
        maxZ: Float,
        out: MutableList<CollisionShape> = ArrayList()
    ): List<CollisionShape> {
        out.clear()
        val x0 = cellIndex(minX)
        val x1 = cellIndex(maxX)
        val z0 = cellIndex(minZ)
        val z1 = cellIndex(maxZ)

        for (cx in x0..x1) {
            for (cz in z0..z1) {
                val list = buckets[packCell(cx, cz)] ?: continue
                for (i in list.indices) {
                    val s = list[i]
                    if (s.maxX >= minX && s.minX <= maxX && s.maxZ >= minZ && s.minZ <= maxZ) {
                        var seen = false
                        for (j in out.indices) {
                            if (out[j] === s) {
                                seen = true
                                break
                            }
                        }
                        if (!seen) out.add(s)
                    }
                }
            }
        }
        return out
    }

    fun shapeCount(): Int = allShapes.size

    private fun cellIndex(coord: Float): Int = floor(coord / cellSize).toInt()

    private fun packCell(cx: Int, cz: Int): Long =
        (cx.toLong() shl 32) or (cz.toLong() and 0xFFFF_FFFFL)
}
