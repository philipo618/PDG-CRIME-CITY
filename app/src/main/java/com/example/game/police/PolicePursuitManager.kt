package com.example.game.police

import com.example.game.physics.CollisionDetector
import com.example.game.physics.CollisionLayer
import com.example.game.physics.ObbShape
import com.example.game.physics.SpatialHashGrid
import com.example.game.physics.TrafficCollider
import com.example.game.world.CityWorldLayout
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class PoliceUnitState(
    val id: String,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val speedMs: Float,
    val active: Boolean = false
)

data class PolicePursuitState(
    val wantedStars: Int = 0,
    val heatPoints: Float = 0f,
    val isEvading: Boolean = false,
    val evasionProgress: Float = 0f,
    val lightFlashRedSide: Boolean = true,
    val units: List<PoliceUnitState> = emptyList(),
    val evadedPursuitsCount: Int = 0,
    val sirenActive: Boolean = false
)

/**
 * Real-time Police Interceptor pursuit and 1..5 Wanted Star evasion AI for PDG Crime City.
 * Uses black-suv.glb instances equipped with procedural red/blue roof lightbars.
 */
class PolicePursuitManager(
    private val staticGrid: SpatialHashGrid = CityWorldLayout.staticSpatialGrid
) {
    companion object {
        const val MAX_UNITS = 3
        private const val EVADE_DISTANCE_METERS = 38f
        private const val PARKED_Y = -40f
    }

    var state = PolicePursuitState(
        units = List(MAX_UNITS) { idx ->
            PoliceUnitState(id = "police_$idx", x = 0f, z = 0f, yawDeg = 0f, speedMs = 0f, active = false)
        }
    )
        private set

    private var evadeClockSec = 0f
    private var flashClockSec = 0f
    private var jammerLevel = 1

    fun reset(jammerLv: Int = 1) {
        jammerLevel = jammerLv.coerceIn(1, 5)
        evadeClockSec = 0f
        flashClockSec = 0f
        state = PolicePursuitState(
            wantedStars = 0,
            heatPoints = 0f,
            isEvading = false,
            evasionProgress = 0f,
            lightFlashRedSide = true,
            units = List(MAX_UNITS) { idx ->
                PoliceUnitState(id = "police_$idx", x = 0f, z = 0f, yawDeg = 0f, speedMs = 0f, active = false)
            },
            evadedPursuitsCount = state.evadedPursuitsCount,
            sirenActive = false
        )
    }

    fun setJammerLevel(level: Int) {
        jammerLevel = level.coerceIn(1, 5)
    }

    fun addHeat(amount: Float, minStars: Int = 0) {
        val nextHeat = (state.heatPoints + amount).coerceIn(0f, 500f)
        val computedStars = when {
            nextHeat >= 400f -> 5
            nextHeat >= 280f -> 4
            nextHeat >= 180f -> 3
            nextHeat >= 95f -> 2
            nextHeat >= 35f -> 1
            else -> 0
        }
        val nextStars = max(max(state.wantedStars, computedStars), minStars.coerceIn(0, 5))
        val floorHeat = when (nextStars) {
            5 -> 400f; 4 -> 280f; 3 -> 180f; 2 -> 95f; 1 -> 40f; else -> 0f
        }
        evadeClockSec = 0f
        state = state.copy(
            wantedStars = nextStars,
            heatPoints = max(nextHeat, floorHeat),
            isEvading = false,
            evasionProgress = 0f,
            sirenActive = nextStars > 0
        )
    }

    fun forceWantedStars(stars: Int) {
        val clamped = stars.coerceIn(0, 5)
        if (clamped == 0) {
            clearWanted(countedAsEvade = false)
            return
        }
        val targetHeat = when (clamped) {
            1 -> 45f; 2 -> 105f; 3 -> 195f; 4 -> 300f; else -> 425f
        }
        evadeClockSec = 0f
        state = state.copy(
            wantedStars = clamped,
            heatPoints = max(state.heatPoints, targetHeat),
            isEvading = false,
            evasionProgress = 0f,
            sirenActive = true
        )
    }

    fun clearWanted(countedAsEvade: Boolean = true) {
        evadeClockSec = 0f
        val wasWanted = state.wantedStars > 0
        state = state.copy(
            wantedStars = 0,
            heatPoints = 0f,
            isEvading = false,
            evasionProgress = 0f,
            sirenActive = false,
            evadedPursuitsCount = state.evadedPursuitsCount + if (countedAsEvade && wasWanted) 1 else 0,
            units = state.units.map { it.copy(active = false, speedMs = 0f) }
        )
    }

    fun onVehicleCollisionImpact(layer: CollisionLayer, intensity: Float) {
        if (intensity < 0.28f) return
        when (layer) {
            CollisionLayer.AI_VEHICLE -> addHeat(22f + intensity * 35f, minStars = 1)
            CollisionLayer.PEDESTRIAN -> addHeat(45f + intensity * 40f, minStars = 2)
            else -> Unit
        }
    }

    fun onPlayerHostileAction(nearPoliceOrCrowd: Boolean) {
        addHeat(if (nearPoliceOrCrowd) 55f else 28f, minStars = if (nearPoliceOrCrowd) 1 else 0)
    }

    fun step(
        dtRaw: Float,
        playerX: Float,
        playerZ: Float,
        playerCrouchingInShadows: Boolean
    ) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        if (state.wantedStars <= 0) {
            if (state.units.any { it.active }) {
                state = state.copy(units = state.units.map { it.copy(active = false, speedMs = 0f) }, sirenActive = false)
            }
            return
        }

        flashClockSec = (flashClockSec + dt) % 10f
        val redSide = (flashClockSec % 0.36f) < 0.18f

        val desiredCount = when (state.wantedStars) {
            1 -> 1
            2, 3 -> 2
            else -> 3
        }
        val maxSpeed = when (state.wantedStars) {
            1 -> 18f
            2 -> 21f
            3 -> 24f
            4 -> 27f
            else -> 30f
        }

        val updatedUnits = state.units.toMutableList()
        var closestDist = Float.MAX_VALUE

        for (i in 0 until MAX_UNITS) {
            val u = updatedUnits[i]
            if (i >= desiredCount) {
                if (u.active) updatedUnits[i] = u.copy(active = false, speedMs = 0f)
                continue
            }

            if (!u.active) {
                val (sx, sz) = pickSpawnRoadPoint(playerX, playerZ, i)
                val yaw = Math.toDegrees(atan2((playerX - sx).toDouble(), (playerZ - sz).toDouble())).toFloat()
                updatedUnits[i] = u.copy(x = sx, z = sz, yawDeg = yaw, speedMs = 8f, active = true)
                continue
            }

            val dx = playerX - u.x
            val dz = playerZ - u.z
            val dist = hypot(dx, dz)
            closestDist = min(closestDist, dist)

            val desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val dirX = if (dist > 0.05f) dx / dist else 0f
            val dirZ = if (dist > 0.05f) dz / dist else 1f

            val targetSpeed = when {
                dist < 5.2f -> 4.5f
                dist < 14f -> maxSpeed * 0.72f
                else -> maxSpeed
            }
            val nextSpeed = u.speedMs + (targetSpeed - u.speedMs) * min(1f, 3.8f * dt)

            var nx = (u.x + dirX * nextSpeed * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT + 1.5f, CityWorldLayout.WORLD_LIMIT - 1.5f)
            var nz = (u.z + dirZ * nextSpeed * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT + 1.5f, CityWorldLayout.WORLD_LIMIT - 1.5f)

            // Resolve static buildings/poles so police interceptors slide cleanly around corners
            val obb = ObbShape(
                id = u.id,
                layer = CollisionLayer.AI_VEHICLE,
                centerX = nx,
                centerZ = nz,
                halfWidth = 1.03f,
                halfDepth = 2.21f,
                yawDeg = desiredYaw
            )
            val nearby = staticGrid.queryAabb(obb.minX - 0.6f, obb.minZ - 0.6f, obb.maxX + 0.6f, obb.maxZ + 0.6f)
            for (k in nearby.indices) {
                val c = CollisionDetector.detect(obb, nearby[k])
                if (c != null) {
                    nx += c.normalX * (c.penetration + 0.02f)
                    nz += c.normalZ * (c.penetration + 0.02f)
                }
            }

            // Separation from other active police cars
            for (j in 0 until i) {
                val other = updatedUnits[j]
                if (!other.active) continue
                val odx = nx - other.x
                val odz = nz - other.z
                val odist = hypot(odx, odz)
                if (odist in 0.01f..4.5f) {
                    val push = (4.5f - odist) * 0.5f
                    nx += (odx / odist) * push
                    nz += (odz / odist) * push
                }
            }

            updatedUnits[i] = u.copy(
                x = nx.coerceIn(-CityWorldLayout.WORLD_LIMIT + 1.5f, CityWorldLayout.WORLD_LIMIT - 1.5f),
                z = nz.coerceIn(-CityWorldLayout.WORLD_LIMIT + 1.5f, CityWorldLayout.WORLD_LIMIT - 1.5f),
                yawDeg = desiredYaw,
                speedMs = nextSpeed
            )
        }

        val stealthThreshold = if (playerCrouchingInShadows) EVADE_DISTANCE_METERS * 0.68f else EVADE_DISTANCE_METERS
        val isEvadingNow = closestDist >= stealthThreshold
        val evadeTimeNeeded = (6.5f + state.wantedStars * 2.0f) * (1f - (jammerLevel - 1) * 0.12f).coerceIn(0.45f, 1f)

        if (isEvadingNow) {
            evadeClockSec += dt
            if (evadeClockSec >= evadeTimeNeeded) {
                clearWanted(countedAsEvade = true)
                return
            }
        } else {
            evadeClockSec = max(0f, evadeClockSec - dt * 1.4f)
        }

        state = state.copy(
            isEvading = isEvadingNow,
            evasionProgress = (evadeClockSec / evadeTimeNeeded).coerceIn(0f, 1f),
            lightFlashRedSide = redSide,
            units = updatedUnits,
            sirenActive = true
        )
    }

    private fun pickSpawnRoadPoint(playerX: Float, playerZ: Float, unitIndex: Int): Pair<Float, Float> {
        val candidates = CityWorldLayout.leftHandOuterLoop + CityWorldLayout.leftHandInnerLoop
        val ranked = candidates
            .map { node -> node to hypot(node.x - playerX, node.z - playerZ) }
            .filter { it.second >= 36f }
            .sortedBy { it.second }
        if (ranked.isNotEmpty()) {
            val pick = ranked[unitIndex % ranked.size].first
            return pick.x to pick.z
        }
        return (if (playerX >= 0f) -81.4f else 81.4f) to (if (playerZ >= 0f) -81.4f else 81.4f)
    }

    fun colliders(): List<TrafficCollider> =
        state.units.filter { it.active }.map {
            TrafficCollider(
                x = it.x,
                z = it.z,
                radius = 2.15f,
                yawDeg = it.yawDeg,
                halfWidth = 1.03f,
                halfDepth = 2.21f,
                massKg = 2250f,
                id = it.id
            )
        }
}
