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

enum class PedestrianBehaviorState {
    WALKING,
    CHATTING,
    WAITING_CROSSWALK,
    AVOIDING,
    FLEEING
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
    var stuckTimerSec: Float = 0f,
    val isBodaBoda: Boolean = false,
    val isBraking: Boolean = false,
    val isTurningLeft: Boolean = false,
    val isTurningRight: Boolean = false
)

data class PedestrianAgentState(
    val id: String,
    val route: PedestrianRoute,
    var x: Float,
    var z: Float,
    var yawDeg: Float,
    var goingToEnd: Boolean = true,
    var animTimeSec: Float = 0f,
    var avoidShiftZ: Float = 0f,
    var behaviorState: PedestrianBehaviorState = PedestrianBehaviorState.WALKING,
    var stateTimerSec: Float = 0f,
    var chatCooldownSec: Float = 0f
)

/**
 * Simulates Tanzanian left-hand traffic loops (daladalas, SUVs, sedans, boda-boda motorcycles),
 * traffic-light phase pauses, obstacle recovery, and 22 interactive sidewalk & crosswalk pedestrians
 * supporting walking, pair chatting, crosswalk signal waiting, sidestepping, and panic fleeing.
 */
class TrafficAndPedestrianSim(
    private val staticGrid: SpatialHashGrid = CityWorldLayout.staticSpatialGrid
) {
    val trafficAgents = mutableListOf<TrafficAgentState>()
    val pedestrianAgents = mutableListOf<PedestrianAgentState>()

    var signalPhase: TrafficSignalPhase = TrafficSignalPhase.GREEN_NS
        private set
    private var signalTimerSec = 0f

    fun reset(includeRivalRacers: Boolean, includeExtraStreetTraffic: Boolean = false) {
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

        if (includeExtraStreetTraffic) {
            trafficAgents.add(
                TrafficAgentState(
                    id = "ai_suv_2",
                    assetPath = "game/models/11_SECOND_VEHICLE/black-suv.glb",
                    x = outer[2].x, y = 0.98f, z = outer[2].z,
                    yawDeg = 90f, scale = 2.3f, route = outer, targetNodeIdx = 3,
                    speedMs = 9.0f, maxSpeedMs = 11.5f,
                    massKg = 2180f, halfWidth = 1.03f, halfDepth = 2.21f
                )
            )
            trafficAgents.add(
                TrafficAgentState(
                    id = "ai_boda_1",
                    assetPath = "procedural://boda_boda_1",
                    x = inner[5].x, y = 0.02f, z = inner[5].z,
                    yawDeg = 90f, scale = 1.0f, route = inner, targetNodeIdx = 6,
                    speedMs = 10.5f, maxSpeedMs = 13.5f,
                    massKg = 210f, halfWidth = 0.42f, halfDepth = 1.05f,
                    isBodaBoda = true
                )
            )
            trafficAgents.add(
                TrafficAgentState(
                    id = "ai_boda_2",
                    assetPath = "procedural://boda_boda_2",
                    x = outer[1].x, y = 0.02f, z = outer[1].z,
                    yawDeg = 0f, scale = 1.0f, route = outer, targetNodeIdx = 2,
                    speedMs = 11.0f, maxSpeedMs = 14.0f,
                    massKg = 210f, halfWidth = 0.42f, halfDepth = 1.05f,
                    isBodaBoda = true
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
                    animTimeSec = idx * 0.45f,
                    chatCooldownSec = (idx % 4) * 2.5f
                )
            )
        }
    }

    fun step(
        dtRaw: Float,
        playerX: Float,
        playerZ: Float,
        sirenActive: Boolean = false,
        hostilePulseActive: Boolean = false
    ) {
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
            val yawDiff = normalizeSignedDeg(desiredYaw - agent.yawDeg)
            val smoothedYaw = normalizePositiveDeg(agent.yawDeg + yawDiff * (8.0f * dt).coerceIn(0f, 1f))
            val turningLeft = yawDiff > 12f
            val turningRight = yawDiff < -12f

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
                if (oDist < 9.0f && (oDx * dirX + oDz * dirZ) > 0.5f * oDist) {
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

            val braking = desiredSpeed < 1.2f || desiredSpeed < agent.speedMs - 0.8f
            val accelRate = if (desiredSpeed > agent.speedMs) 7.5f else 13.0f
            agent.speedMs += (desiredSpeed - agent.speedMs) * (accelRate * dt).coerceIn(0f, 1f)

            var nx = (agent.x + dirX * agent.speedMs * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
            var nz = (agent.z + dirZ * agent.speedMs * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)

            val aiObb = ObbShape(
                id = agent.id,
                layer = CollisionLayer.AI_VEHICLE,
                centerX = nx,
                centerZ = nz,
                halfWidth = agent.halfWidth,
                halfDepth = agent.halfDepth,
                yawDeg = smoothedYaw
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

            for (j in trafficAgents.indices) {
                if (i == j) continue
                val other = trafficAgents[j]
                val sDx = nx - other.x
                val sDz = nz - other.z
                val sDist = hypot(sDx, sDz)
                if (sDist in 0.01f..3.8f) {
                    val push = (3.8f - sDist) * 0.5f
                    nx += (sDx / sDist) * push
                    nz += (sDz / sDist) * push
                }
            }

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
                yawDeg = smoothedYaw,
                targetNodeIdx = agent.targetNodeIdx,
                speedMs = agent.speedMs,
                stuckTimerSec = agent.stuckTimerSec,
                isBraking = braking,
                isTurningLeft = turningLeft,
                isTurningRight = turningRight
            )
        }

        // Step interactive pedestrians
        for (idx in pedestrianAgents.indices) {
            val ped = pedestrianAgents[idx]
            ped.chatCooldownSec = (ped.chatCooldownSec - dt).coerceAtLeast(0f)

            val pDx = ped.x - playerX
            val pDz = ped.z - playerZ
            val pDist = hypot(pDx, pDz)
            val panicRadius = if (hostilePulseActive) 18.0f else 14.0f
            val shouldFlee = (sirenActive || hostilePulseActive) && pDist < panicRadius

            if (shouldFlee) {
                ped.behaviorState = PedestrianBehaviorState.FLEEING
                ped.stateTimerSec = 0f
                val awayLen = pDist.coerceAtLeast(0.05f)
                val fleeVx = (pDx / awayLen) * 3.35f
                val fleeVz = (pDz / awayLen) * 3.35f
                ped.x = (ped.x + fleeVx * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                ped.z = (ped.z + fleeVz * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                ped.yawDeg = Math.toDegrees(atan2(fleeVx.toDouble(), fleeVz.toDouble())).toFloat()
                ped.animTimeSec += dt * 1.45f
                continue
            }

            // Proximity sidestep toward inner sidewalk verge when vehicle/player approaches
            val targetShift = if (pDist < 5.5f) {
                if (ped.route.startZ < 0f) 1.4f else -1.4f
            } else {
                0f
            }
            ped.avoidShiftZ += (targetShift - ped.avoidShiftZ) * (4.5f * dt).coerceIn(0f, 1f)

            // Chatting state with nearby pair partner
            val partnerIdx = ped.route.pairPartnerIndex
            if (ped.behaviorState == PedestrianBehaviorState.CHATTING) {
                ped.stateTimerSec -= dt
                val partner = partnerIdx?.let { pedestrianAgents.getOrNull(it) }
                if (partner != null) {
                    ped.yawDeg = Math.toDegrees(atan2((partner.x - ped.x).toDouble(), (partner.z - ped.z).toDouble())).toFloat()
                }
                ped.animTimeSec += dt * 0.85f
                if (ped.stateTimerSec <= 0f) {
                    ped.behaviorState = PedestrianBehaviorState.WALKING
                    ped.chatCooldownSec = 9.0f
                }
                continue
            }

            if (partnerIdx != null && ped.chatCooldownSec <= 0f) {
                val partner = pedestrianAgents.getOrNull(partnerIdx)
                if (partner != null && hypot(partner.x - ped.x, partner.z - ped.z) < 3.2f) {
                    ped.behaviorState = PedestrianBehaviorState.CHATTING
                    ped.stateTimerSec = 2.6f
                    ped.yawDeg = Math.toDegrees(atan2((partner.x - ped.x).toDouble(), (partner.z - ped.z).toDouble())).toFloat()
                    ped.animTimeSec += dt
                    continue
                }
            }

            val destX = if (ped.goingToEnd) ped.route.endX else ped.route.startX
            val destZ = if (ped.goingToEnd) ped.route.endZ else ped.route.startZ
            val dx = destX - ped.x
            val dz = destZ - ped.z
            val dist = hypot(dx, dz)

            // Crosswalk curb wait logic synchronized with TrafficSignalPhase
            if (ped.route.isCrosswalkRoute && dist > 3.5f) {
                val crossingNS = abs(dz) >= abs(dx)
                val greenForPed = if (crossingNS) {
                    signalPhase == TrafficSignalPhase.GREEN_NS
                } else {
                    signalPhase == TrafficSignalPhase.GREEN_EW
                }
                val nearCurb = if (crossingNS) abs(ped.z) in 5.8f..8.2f || abs(abs(ped.z) - 41.8f) in 5.8f..8.2f
                else abs(ped.x) in 5.8f..8.2f || abs(abs(ped.x) - 41.8f) in 5.8f..8.2f
                if (!greenForPed && nearCurb) {
                    ped.behaviorState = PedestrianBehaviorState.WAITING_CROSSWALK
                    ped.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                    ped.animTimeSec += dt * 0.65f
                    continue
                }
            }

            ped.behaviorState = if (pDist < 5.5f) PedestrianBehaviorState.AVOIDING else PedestrianBehaviorState.WALKING

            if (dist < 0.45f) {
                ped.goingToEnd = !ped.goingToEnd
            } else {
                val speed = ped.route.speed * if (ped.behaviorState == PedestrianBehaviorState.AVOIDING) 1.25f else 1.0f
                val vx = (dx / dist) * speed
                val vz = (dz / dist) * speed
                ped.x = (ped.x + vx * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                ped.z = (ped.z + vz * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                ped.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            }
            ped.animTimeSec += dt
        }

        // Gentle sidewalk personal-space separation so non-chatting pedestrians don't overlap each other
        for (i in pedestrianAgents.indices) {
            val a = pedestrianAgents[i]
            if (a.behaviorState == PedestrianBehaviorState.CHATTING) continue
            for (j in i + 1 until pedestrianAgents.size) {
                val b = pedestrianAgents[j]
                if (b.behaviorState == PedestrianBehaviorState.CHATTING) continue
                val sDx = b.x - a.x
                val sDz = b.z - a.z
                val sDist = hypot(sDx, sDz)
                if (sDist in 0.01f..0.85f) {
                    val push = (0.85f - sDist) * 0.35f
                    val nx = sDx / sDist
                    val nz = sDz / sDist
                    a.x = (a.x - nx * push).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                    a.z = (a.z - nz * push).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                    b.x = (b.x + nx * push).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                    b.z = (b.z + nz * push).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                }
            }
        }
    }

    private fun normalizeSignedDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    private fun normalizePositiveDeg(deg: Float): Float {
        var a = deg % 360f
        if (a < 0f) a += 360f
        return a
    }

    fun colliders(): List<TrafficCollider> =
        trafficAgents.map {
            TrafficCollider(
                x = it.x,
                z = it.z,
                radius = if (it.isBodaBoda) 1.0f else 2.05f,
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
