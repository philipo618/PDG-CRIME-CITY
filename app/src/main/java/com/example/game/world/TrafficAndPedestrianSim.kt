package com.example.game.world

import com.example.game.physics.CapsuleShape
import com.example.game.physics.CollisionDetector
import com.example.game.physics.CollisionLayer
import com.example.game.physics.ObbShape
import com.example.game.physics.SpatialHashGrid
import com.example.game.physics.TrafficCollider
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class TrafficSignalPhase {
    GREEN_NS,
    YELLOW,
    GREEN_EW
}

data class TrafficAgentState(
    val id: String,
    val assetPath: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val scale: Float,
    val route: List<TrafficRouteNode>,
    var targetNodeIdx: Int,
    var speedMs: Float,
    val maxSpeedMs: Float,
    val isRacer: Boolean = false,
    val massKg: Float = 1650f,
    val halfWidth: Float = 0.95f,
    val halfDepth: Float = 2.08f,
    var stuckTimerSec: Float = 0f
)

data class PedestrianAgentState(
    val id: String,
    val route: PedestrianRoute,
    var x: Float,
    var z: Float,
    var yawDeg: Float,
    var goingToEnd: Boolean = true,
    var animTimeSec: Float = 0f,
    var avoidShiftZ: Float = 0f
)

/**
 * Simulates Tanzanian left-hand traffic loops, traffic-light phase pauses, obstacle recovery,
 * and sidewalk pedestrians with vehicle-proximity avoidance.
 */
class TrafficAndPedestrianSim(
    private val staticGrid: SpatialHashGrid = CityWorldLayout.staticSpatialGrid
) {
    val trafficAgents = mutableListOf<TrafficAgentState>()
    val pedestrianAgents = mutableListOf<PedestrianAgentState>()

    var signalPhase: TrafficSignalPhase = TrafficSignalPhase.GREEN_NS
        private set
    private var signalTimerSec = 0f

    fun reset(includeRivalRacers: Boolean) {
        trafficAgents.clear()
        pedestrianAgents.clear()
        signalTimerSec = 0f
        signalPhase = TrafficSignalPhase.GREEN_NS

        val outer = CityWorldLayout.leftHandOuterLoop
        val inner = CityWorldLayout.leftHandInnerLoop
        val airport = CityWorldLayout.leftHandAirportLoop

        trafficAgents.add(
            TrafficAgentState(
                id = "ai_angkot_1",
                assetPath = "game/models/10_PUBLIC_TRANSPORT/angkot-minivan.glb",
                x = outer[0].x, y = 0.98f, z = outer[0].z,
                yawDeg = 270f, scale = 2.1f, route = outer, targetNodeIdx = 1,
                speedMs = 8.5f, maxSpeedMs = 10.5f,
                massKg = 1650f, halfWidth = 0.92f, halfDepth = 2.04f
            )
        )
        trafficAgents.add(
            TrafficAgentState(
                id = "ai_suv_1",
                assetPath = "game/models/11_SECOND_VEHICLE/black-suv.glb",
                x = airport[0].x, y = 0.98f, z = airport[0].z,
                yawDeg = 90f, scale = 2.3f, route = airport, targetNodeIdx = 1,
                speedMs = 9.5f, maxSpeedMs = 12.0f,
                massKg = 2180f, halfWidth = 1.03f, halfDepth = 2.21f
            )
        )
        trafficAgents.add(
            TrafficAgentState(
                id = "ai_angkot_2",
                assetPath = "game/models/10_PUBLIC_TRANSPORT/angkot-minivan.glb",
                x = inner[1].x, y = 0.98f, z = inner[1].z,
                yawDeg = 90f, scale = 2.1f, route = inner, targetNodeIdx = 2,
                speedMs = 8.0f, maxSpeedMs = 10.0f,
                massKg = 1650f, halfWidth = 0.92f, halfDepth = 2.04f
            )
        )

        if (includeRivalRacers) {
            trafficAgents.add(
                TrafficAgentState(
                    id = "rival_supercar",
                    assetPath = "game/models/01_CARS/mid-engine-supercar.glb",
                    x = -24f, y = 0f, z = 2.2f,
                    yawDeg = 90f, scale = 1.0f, route = inner, targetNodeIdx = 4,
                    speedMs = 15f, maxSpeedMs = 21f, isRacer = true,
                    massKg = 1390f, halfWidth = 1.04f, halfDepth = 2.20f
                )
            )
        }

        CityWorldLayout.pedestrianRoutes.forEachIndexed { idx, r ->
            pedestrianAgents.add(
                PedestrianAgentState(
                    id = "ped_$idx",
                    route = r,
                    x = r.startX,
                    z = r.startZ,
                    yawDeg = r.yawOffsetDeg,
                    goingToEnd = true,
                    animTimeSec = idx * 0.45f
                )
            )
        }
    }

    fun step(dtRaw: Float, playerX: Float, playerZ: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        signalTimerSec = (signalTimerSec + dt) % 14.0f
        signalPhase = when {
            signalTimerSec < 6.0f -> TrafficSignalPhase.GREEN_NS
            signalTimerSec < 7.0f -> TrafficSignalPhase.YELLOW
            signalTimerSec < 13.0f -> TrafficSignalPhase.GREEN_EW
            else -> TrafficSignalPhase.YELLOW
        }

        for (i in trafficAgents.indices) {
            val agent = trafficAgents[i]
            val target = agent.route[agent.targetNodeIdx]
            val dx = target.x - agent.x
            val dz = target.z - agent.z
            val dist = hypot(dx, dz)

            if (dist < 2.5f) {
                agent.targetNodeIdx = (agent.targetNodeIdx + 1) % agent.route.size
            }

            val desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val dirX = if (dist > 0.01f) dx / dist else sin(Math.toRadians(desiredYaw.toDouble())).toFloat()
            val dirZ = if (dist > 0.01f) dz / dist else cos(Math.toRadians(desiredYaw.toDouble())).toFloat()

            var desiredSpeed = agent.maxSpeedMs

            // Slow/stop if player or another traffic car is directly ahead within 10.5m
            val pDx = playerX - agent.x
            val pDz = playerZ - agent.z
            val pDist = hypot(pDx, pDz)
            if (pDist < 10.5f && (pDx * dirX + pDz * dirZ) > 0.45f * pDist) {
                desiredSpeed = if (pDist < 5.5f) 0f else agent.maxSpeedMs * 0.35f
            }

            for (j in trafficAgents.indices) {
                if (i == j) continue
                val other = trafficAgents[j]
                val oDx = other.x - agent.x
                val oDz = other.z - agent.z
                val oDist = hypot(oDx, oDz)
                if (oDist < 9.5f && (oDx * dirX + oDz * dirZ) > 0.5f * oDist) {
                    desiredSpeed = 0f
                    break
                }
            }

            // Traffic signal yield near central intersection if non-racer
            if (!agent.isRacer) {
                val distToOrigin = hypot(agent.x, agent.z)
                if (distToOrigin in 6.5f..11.5f) {
                    val movingNS = abs(dirZ) > abs(dirX)
                    val blocked = (movingNS && signalPhase == TrafficSignalPhase.GREEN_EW) ||
                        (!movingNS && signalPhase == TrafficSignalPhase.GREEN_NS) ||
                        signalPhase == TrafficSignalPhase.YELLOW
                    if (blocked) {
                        desiredSpeed = 0f
                    }
                }
            }

            val accelRate = if (desiredSpeed > agent.speedMs) 7.5f else 13.0f
            agent.speedMs += (desiredSpeed - agent.speedMs) * (accelRate * dt).coerceIn(0f, 1f)

            var nx = (agent.x + dirX * agent.speedMs * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
            var nz = (agent.z + dirZ * agent.speedMs * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)

            // Resolve static obstacle overlaps cleanly so AI traffic never penetrates buildings or poles
            val aiObb = ObbShape(
                id = agent.id,
                layer = CollisionLayer.AI_VEHICLE,
                centerX = nx,
                centerZ = nz,
                halfWidth = agent.halfWidth,
                halfDepth = agent.halfDepth,
                yawDeg = desiredYaw
            )
            val nearby = staticGrid.queryAabb(aiObb.minX - 0.5f, aiObb.minZ - 0.5f, aiObb.maxX + 0.5f, aiObb.maxZ + 0.5f)
            var hitObstacle = false
            for (k in nearby.indices) {
                val c = CollisionDetector.detect(aiObb, nearby[k])
                if (c != null) {
                    nx += c.normalX * c.penetration
                    nz += c.normalZ * c.penetration
                    hitObstacle = true
                }
            }

            // Car-to-car soft separation between AI agents
            for (j in trafficAgents.indices) {
                if (i == j) continue
                val other = trafficAgents[j]
                val sDx = nx - other.x
                val sDz = nz - other.z
                val sDist = hypot(sDx, sDz)
                if (sDist in 0.01f..4.2f) {
                    val push = (4.2f - sDist) * 0.5f
                    nx += (sDx / sDist) * push
                    nz += (sDz / sDist) * push
                }
            }

            // Recover if blocked against an unexpected snag for > 3.5s
            if (hitObstacle && agent.speedMs < 0.8f) {
                agent.stuckTimerSec += dt
                if (agent.stuckTimerSec > 3.5f) {
                    agent.targetNodeIdx = (agent.targetNodeIdx + 1) % agent.route.size
                    val nextNode = agent.route[agent.targetNodeIdx]
                    nx = nextNode.x
                    nz = nextNode.z
                    agent.stuckTimerSec = 0f
                }
            } else {
                agent.stuckTimerSec = 0f
            }

            trafficAgents[i] = agent.copy(
                x = nx.coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT),
                z = nz.coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT),
                yawDeg = desiredYaw,
                targetNodeIdx = agent.targetNodeIdx,
                speedMs = agent.speedMs,
                stuckTimerSec = agent.stuckTimerSec
            )
        }

        for (ped in pedestrianAgents) {
            val destX = if (ped.goingToEnd) ped.route.endX else ped.route.startX
            val destZ = if (ped.goingToEnd) ped.route.endZ else ped.route.startZ
            val dx = destX - ped.x
            val dz = destZ - ped.z
            val dist = hypot(dx, dz)

            // Proximity avoidance: sidestep toward inner sidewalk verge when player approaches within 5.5m
            val pDx = ped.x - playerX
            val pDz = ped.z - playerZ
            val pDist = hypot(pDx, pDz)
            val targetShift = if (pDist < 5.5f) {
                if (ped.route.startZ < 0f) 1.4f else -1.4f
            } else {
                0f
            }
            ped.avoidShiftZ += (targetShift - ped.avoidShiftZ) * (4.5f * dt).coerceIn(0f, 1f)

            if (dist < 0.45f) {
                ped.goingToEnd = !ped.goingToEnd
            } else {
                val vx = (dx / dist) * ped.route.speed
                val vz = (dz / dist) * ped.route.speed
                ped.x = (ped.x + vx * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                ped.z = (ped.z + vz * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                ped.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            }
            ped.animTimeSec += dt
        }
    }

    fun colliders(): List<TrafficCollider> =
        trafficAgents.map {
            TrafficCollider(
                x = it.x,
                z = it.z,
                radius = 2.05f,
                yawDeg = it.yawDeg,
                halfWidth = it.halfWidth,
                halfDepth = it.halfDepth,
                massKg = it.massKg,
                id = it.id
            )
        }

    fun pedestrianCapsules(): List<CapsuleShape> =
        pedestrianAgents.map { ped ->
            val wz = (ped.z + ped.avoidShiftZ).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
            CapsuleShape(
                id = ped.id,
                layer = CollisionLayer.PEDESTRIAN,
                ax = ped.x,
                az = wz - 0.12f,
                bx = ped.x,
                bz = wz + 0.12f,
                radius = 0.42f,
                surfaceHardness = 0.35f
            )
        }
}
