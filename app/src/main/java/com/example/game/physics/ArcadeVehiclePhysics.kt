package com.example.game.physics

import com.example.data.local.VehicleUnlockEntity
import com.example.data.local.WeatherMode
import com.example.game.controls.DrivingInputState
import com.example.game.vehicle.VehicleSpec
import com.example.game.world.CityWorldLayout
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class VehiclePhysicsState(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val vx: Float = 0f,
    val vz: Float = 0f,
    val yawDeg: Float = 0f,
    val speedMs: Float = 0f,
    val speedKmh: Float = 0f,
    val gearLabel: String = "N",
    val rpmNorm: Float = 0.14f,
    val wheelSpinRad: Float = 0f,
    val steerVisualDeg: Float = 0f,
    val bodyPitchDeg: Float = 0f,
    val bodyRollDeg: Float = 0f,
    val nitroPercent: Float = 100f,
    val fuelPercent: Float = 100f,
    val isNitroActive: Boolean = false,
    val isDrifting: Boolean = false,
    val isRefueling: Boolean = false,
    val totalDistanceMeters: Float = 0f,
    val driftScore: Int = 0,
    val lastImpactIntensity: Float = 0f,
    val isOnFoot: Boolean = false,
    val charX: Float = 0f,
    val charY: Float = 0.05f,
    val charVelY: Float = 0f,
    val charZ: Float = 0f,
    val charYawDeg: Float = 0f,
    val onFootCamYawDeg: Float = 0f,
    val charSpeedMs: Float = 0f,
    val charAnimTimeSec: Float = 0f,
    val isJumping: Boolean = false,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isInteracting: Boolean = false,
    val interactTimerSec: Float = 0f,
    val charTurnRateDegPerSec: Float = 0f,
    val vehicleTransitionTimerSec: Float = 0f,
    val isNearParkedVehicle: Boolean = true,
    val surfaceType: RoadSurfaceType = RoadSurfaceType.ASPHALT,
    val healthPercent: Float = 100f,
    val playerHealth: Float = 100f,
    val playerMaxHealth: Float = 100f,
    val staminaPercent: Float = 100f,
    val damageTier: VehicleDamageTier = VehicleDamageTier.NONE,
    val damageZones: DamageZones = DamageZones(),
    val headlightsOn: Boolean = false,
    val leftSignalOn: Boolean = false,
    val rightSignalOn: Boolean = false,
    val isBrakingLights: Boolean = false,
    val isReversingLights: Boolean = false,
    val tireSlipIntensity: Float = 0f,
    val dustIntensity: Float = 0f,
    val weatherMode: WeatherMode = WeatherMode.CLEAR,
    val lastImpactLayer: CollisionLayer? = null,
    val lastImpactPointX: Float = 0f,
    val lastImpactPointZ: Float = 0f
)

data class TrafficCollider(
    val x: Float,
    val z: Float,
    val radius: Float = 2.0f,
    val yawDeg: Float = 0f,
    val halfWidth: Float = 0.96f,
    val halfDepth: Float = 2.08f,
    val massKg: Float = 1650f,
    val id: String = "ai_traffic"
)

/**
 * Fixed-timestep deterministic arcade vehicle & character physics engine.
 * Uses SpatialHashGrid broad-phase + 2D SAT narrow-phase (OBB/Cylinder/Capsule) + swept CCD sub-stepping.
 */
class ArcadeVehiclePhysics(
    private var vehicleSpec: VehicleSpec,
    private var upgrades: VehicleUnlockEntity = VehicleUnlockEntity(vehicleSpec.id, unlocked = true),
    private val staticGrid: SpatialHashGrid = CityWorldLayout.staticSpatialGrid
) {
    companion object {
        const val FIXED_DT = 1f / 120f
        private const val MAX_ACCUM_DT = 0.05f
        private const val MAX_SUBSTEPS = 8
        private const val SWEPT_MAX_STEP_METERS = 0.32f
        private const val MAX_CCD_SUBDIVISIONS = 8
    }

    var state = VehiclePhysicsState()
        private set

    private var accumulatorSec = 0f
    private var bumpTimeSec = 0f
    private var signalTurnAccumDeg = 0f
    private var reverseEngageDelaySec = 0f
    private var staminaLevel = 1
    private var armorLevel = 1
    private var frameImpactLayer: CollisionLayer? = null
    private var frameImpactPointX: Float = 0f
    private var frameImpactPointZ: Float = 0f
    private val broadPhaseScratch = ArrayList<CollisionShape>(16)

    fun configure(spec: VehicleSpec, upgradeEntity: VehicleUnlockEntity?) {
        vehicleSpec = spec
        upgrades = upgradeEntity ?: VehicleUnlockEntity(spec.id, unlocked = true)
    }

    fun configureCharacterStats(maxHp: Float, staminaLv: Int, armorLv: Int) {
        staminaLevel = staminaLv.coerceIn(1, 5)
        armorLevel = armorLv.coerceIn(1, 5)
        val clampedMax = maxHp.coerceIn(100f, 250f)
        state = state.copy(
            playerMaxHealth = clampedMax,
            playerHealth = state.playerHealth.coerceAtMost(clampedMax)
        )
    }

    fun healPlayer(amount: Float) {
        state = state.copy(
            playerHealth = (state.playerHealth + amount).coerceIn(0f, state.playerMaxHealth)
        )
    }

    fun teleportVehicleAndBoard(x: Float, z: Float, yawDeg: Float) {
        state = state.copy(
            x = x.coerceIn(-CityWorldLayout.WORLD_LIMIT + 1f, CityWorldLayout.WORLD_LIMIT - 1f),
            z = z.coerceIn(-CityWorldLayout.WORLD_LIMIT + 1f, CityWorldLayout.WORLD_LIMIT - 1f),
            vx = 0f,
            vz = 0f,
            yawDeg = yawDeg,
            speedMs = 0f,
            speedKmh = 0f,
            gearLabel = "N",
            isOnFoot = false,
            charX = x,
            charY = 0.05f,
            charVelY = 0f,
            charZ = z,
            isJumping = false,
            isCrouching = false,
            isNearParkedVehicle = true,
            healthPercent = 100f,
            damageTier = VehicleDamageTier.NONE,
            damageZones = DamageZones()
        )
    }

    fun reset(
        spec: VehicleSpec = vehicleSpec,
        upgradeEntity: VehicleUnlockEntity? = upgrades,
        spawnX: Float = 2.2f,
        spawnZ: Float = -18f,
        yawDeg: Float = 0f,
        weatherMode: WeatherMode = state.weatherMode
    ) {
        vehicleSpec = spec
        upgrades = upgradeEntity ?: VehicleUnlockEntity(spec.id, unlocked = true)
        accumulatorSec = 0f
        bumpTimeSec = 0f
        signalTurnAccumDeg = 0f
        reverseEngageDelaySec = 0f
        frameImpactLayer = null
        val initSurface = SurfaceMap.sampleSurface(spawnX, spawnZ, weatherMode)
        val maxHp = state.playerMaxHealth.coerceIn(100f, 250f)
        state = VehiclePhysicsState(
            x = spawnX,
            z = spawnZ,
            yawDeg = yawDeg,
            nitroPercent = 100f,
            fuelPercent = 100f,
            healthPercent = 100f,
            playerHealth = maxHp,
            playerMaxHealth = maxHp,
            staminaPercent = 100f,
            damageTier = VehicleDamageTier.NONE,
            damageZones = DamageZones(),
            isOnFoot = false,
            charX = spawnX,
            charY = 0.05f,
            charVelY = 0f,
            charZ = spawnZ,
            charYawDeg = yawDeg,
            onFootCamYawDeg = yawDeg,
            surfaceType = initSurface,
            headlightsOn = weatherMode == WeatherMode.LIGHT_RAIN,
            weatherMode = weatherMode
        )
    }

    fun setWeather(weatherMode: WeatherMode) {
        val nextSurface = SurfaceMap.sampleSurface(state.x, state.z, weatherMode)
        state = state.copy(
            weatherMode = weatherMode,
            surfaceType = nextSurface
        )
    }

    fun toggleHeadlights(): Boolean {
        val next = !state.headlightsOn
        state = state.copy(headlightsOn = next)
        return next
    }

    fun toggleLeftSignal(): Boolean {
        val next = !state.leftSignalOn
        signalTurnAccumDeg = 0f
        state = state.copy(
            leftSignalOn = next,
            rightSignalOn = if (next) false else state.rightSignalOn
        )
        return next
    }

    fun toggleRightSignal(): Boolean {
        val next = !state.rightSignalOn
        signalTurnAccumDeg = 0f
        state = state.copy(
            rightSignalOn = next,
            leftSignalOn = if (next) false else state.leftSignalOn
        )
        return next
    }

    fun repairVehicle() {
        state = state.copy(
            healthPercent = 100f,
            damageTier = VehicleDamageTier.NONE,
            damageZones = DamageZones()
        )
    }

    fun repairAndRefuelFull() {
        state = state.copy(
            healthPercent = 100f,
            fuelPercent = 100f,
            nitroPercent = 100f,
            damageTier = VehicleDamageTier.NONE,
            damageZones = DamageZones()
        )
    }

    fun addNitro(amount: Float) {
        state = state.copy(nitroPercent = (state.nitroPercent + amount).coerceIn(0f, 100f))
    }

    fun triggerInteractAnim(durationSec: Float = 0.85f) {
        if (state.isOnFoot) {
            state = state.copy(
                isInteracting = true,
                interactTimerSec = durationSec.coerceIn(0.25f, 1.5f),
                vehicleTransitionTimerSec = 0f
            )
        }
    }

    fun canExitVehicle(): Boolean = !state.isOnFoot && state.speedKmh < 5.0f

    fun exitVehicle(): Boolean {
        if (!canExitVehicle()) return false
        val yawRad = Math.toRadians(state.yawDeg.toDouble()).toFloat()
        val leftX = cos(yawRad)
        val leftZ = -sin(yawRad)
        val spawnX = (state.x + leftX * 1.95f).coerceIn(-CityWorldLayout.WORLD_LIMIT + 0.5f, CityWorldLayout.WORLD_LIMIT - 0.5f)
        val spawnZ = (state.z + leftZ * 1.95f).coerceIn(-CityWorldLayout.WORLD_LIMIT + 0.5f, CityWorldLayout.WORLD_LIMIT - 0.5f)
        state = state.copy(
            vx = 0f,
            vz = 0f,
            speedMs = 0f,
            speedKmh = 0f,
            gearLabel = "P",
            isDrifting = false,
            isNitroActive = false,
            isBrakingLights = false,
            isReversingLights = false,
            tireSlipIntensity = 0f,
            dustIntensity = 0f,
            isOnFoot = true,
            charX = spawnX,
            charZ = spawnZ,
            charYawDeg = state.yawDeg,
            onFootCamYawDeg = state.yawDeg,
            charSpeedMs = 0f,
            isSprinting = false,
            isInteracting = false,
            interactTimerSec = 0f,
            charTurnRateDegPerSec = 0f,
            vehicleTransitionTimerSec = 0.48f,
            isNearParkedVehicle = true
        )
        return true
    }

    fun enterVehicle(): Boolean {
        if (!state.isOnFoot) return false
        val dist = hypot(state.charX - state.x, state.charZ - state.z)
        if (dist > 4.8f) return false
        state = state.copy(
            isOnFoot = false,
            charSpeedMs = 0f,
            isSprinting = false,
            isInteracting = false,
            interactTimerSec = 0f,
            charTurnRateDegPerSec = 0f,
            vehicleTransitionTimerSec = 0.35f,
            gearLabel = "N",
            isNearParkedVehicle = true
        )
        return true
    }

    fun resetToNearestRoad() {
        val grid = CityWorldLayout.GRID_STEP
        val xs = CityWorldLayout.intersectionCoords
        val zs = CityWorldLayout.intersectionCoords
        val nearestX = xs.minByOrNull { abs(it - state.x) } ?: 0f
        val nearestZ = zs.minByOrNull { abs(it - state.z) } ?: 0f
        val dx = abs(nearestX - state.x)
        val dz = abs(nearestZ - state.z)
        val snapX: Float
        val snapZ: Float
        val snapYaw: Float
        if (dx <= dz) {
            snapX = nearestX + CityWorldLayout.LEFT_LANE_OFFSET
            snapZ = state.z.coerceIn(-grid * 2f, grid * 2f)
            snapYaw = 0f
        } else {
            snapX = state.x.coerceIn(-grid * 2f, grid * 2f)
            snapZ = nearestZ - CityWorldLayout.LEFT_LANE_OFFSET
            snapYaw = 90f
        }
        accumulatorSec = 0f
        state = state.copy(
            x = snapX,
            z = snapZ,
            vx = 0f,
            vz = 0f,
            yawDeg = snapYaw,
            speedMs = 0f,
            speedKmh = 0f,
            gearLabel = "N",
            rpmNorm = 0.16f,
            bodyPitchDeg = 0f,
            bodyRollDeg = 0f,
            isDrifting = false,
            isNitroActive = false,
            isBrakingLights = false,
            isReversingLights = false,
            tireSlipIntensity = 0f,
            dustIntensity = 0f,
            lastImpactIntensity = 0f,
            isOnFoot = false,
            charX = snapX,
            charZ = snapZ,
            charYawDeg = snapYaw,
            onFootCamYawDeg = snapYaw,
            charSpeedMs = 0f,
            isNearParkedVehicle = true,
            surfaceType = SurfaceMap.sampleSurface(snapX, snapZ, state.weatherMode)
        )
    }

    fun step(
        dtRaw: Float,
        input: DrivingInputState,
        steeringSensitivity: Float = 1.0f,
        trafficColliders: List<TrafficCollider> = emptyList(),
        pedestrianCapsules: List<CapsuleShape> = emptyList(),
        weatherMode: WeatherMode = state.weatherMode
    ) {
        val clampedDt = dtRaw.coerceIn(0.0005f, MAX_ACCUM_DT)
        if (state.isOnFoot) {
            stepCharacterOnFoot(clampedDt, input, steeringSensitivity)
            return
        }

        accumulatorSec += clampedDt
        var substeps = 0
        var frameMaxImpact = 0f
        frameImpactLayer = null

        while (accumulatorSec >= FIXED_DT && substeps < MAX_SUBSTEPS) {
            val stepImpact = stepFixedVehicle(
                dt = FIXED_DT,
                input = input,
                steeringSensitivity = steeringSensitivity,
                trafficColliders = trafficColliders,
                pedestrianCapsules = pedestrianCapsules,
                weatherMode = weatherMode
            )
            frameMaxImpact = max(frameMaxImpact, stepImpact)
            accumulatorSec -= FIXED_DT
            substeps++
        }
        if (substeps > 0) {
            state = state.copy(
                lastImpactIntensity = frameMaxImpact,
                lastImpactLayer = if (frameMaxImpact > 0.1f) frameImpactLayer else null,
                lastImpactPointX = frameImpactPointX,
                lastImpactPointZ = frameImpactPointZ
            )
        }
    }

    private fun stepFixedVehicle(
        dt: Float,
        input: DrivingInputState,
        steeringSensitivity: Float,
        trafficColliders: List<TrafficCollider>,
        pedestrianCapsules: List<CapsuleShape>,
        weatherMode: WeatherMode
    ): Float {
        val surface = SurfaceMap.sampleSurface(state.x, state.z, weatherMode)
        val dmgTier = VehicleDamageTier.fromHealth(state.healthPercent)

        val engineMult = (1f + (upgrades.engineLevel - 1) * 0.065f) * dmgTier.engineFactor
        val accelMult = (1f + (upgrades.engineLevel - 1) * 0.09f) * dmgTier.engineFactor
        val handlingMult = (1f + (upgrades.handlingLevel - 1) * 0.07f) * dmgTier.handlingFactor
        val brakingMult = 1f + (upgrades.brakingLevel - 1) * 0.085f
        val nitroMult = 1f + (upgrades.nitroLevel - 1) * 0.07f
        val massScale = (1500f / vehicleSpec.massKg.coerceAtLeast(900f)).coerceIn(0.68f, 1.12f)

        val nitroActive = input.nitro && state.nitroPercent > 1.5f && (input.throttle > 0.1f || state.speedMs > 4f)
        val effectiveNitroBoost = if (nitroActive) vehicleSpec.nitroPower * (0.94f + 0.06f * nitroMult) else 1f
        val fuelLimiter = if (state.fuelPercent <= 0.1f) 0.42f else 1.0f
        val maxSpeedMs = (vehicleSpec.maxSpeedKmh / 3.6f) * engineMult * effectiveNitroBoost *
            fuelLimiter * surface.maxSpeedFactor * dmgTier.topSpeedFactor

        val yawRad = Math.toRadians(state.yawDeg.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        var forwardSpeed = state.vx * fwdX + state.vz * fwdZ
        var lateralSpeed = state.vx * rightX + state.vz * rightZ

        val accelForce = vehicleSpec.acceleration * accelMult * (0.85f + 0.15f * massScale) *
            (if (nitroActive) 1.55f else 1f) * fuelLimiter *
            (0.75f + 0.25f * surface.gripMultiplier)
        forwardSpeed += input.throttle * accelForce * dt

        if (input.brake > 0.05f) {
            val brakeSurface = 0.72f + 0.28f * surface.gripMultiplier
            if (forwardSpeed > 0.8f) {
                forwardSpeed = max(0f, forwardSpeed - input.brake * vehicleSpec.brakingPower * brakingMult * brakeSurface * dt)
                reverseEngageDelaySec = 0.45f
            } else if (reverseEngageDelaySec > 0f) {
                forwardSpeed = 0f
                reverseEngageDelaySec = (reverseEngageDelaySec - dt).coerceAtLeast(0f)
            } else {
                forwardSpeed = max(-14f, forwardSpeed - input.brake * 15f * dt)
            }
        } else {
            reverseEngageDelaySec = 0f
        }
        if (input.handbrake && abs(forwardSpeed) > 1.0f) {
            val dir = if (forwardSpeed >= 0f) 1f else -1f
            forwardSpeed = (abs(forwardSpeed) - 10.5f * dt).coerceAtLeast(0f) * dir
        }

        val baseRollingDrag = if (input.throttle < 0.05f && input.brake < 0.05f) 1.05f else 0.18f
        val surfaceDrag = surface.rollingResistance
        val aeroDrag = 0.0085f * abs(forwardSpeed)
        forwardSpeed *= max(0f, 1f - (baseRollingDrag + surfaceDrag + aeroDrag) * dt)
        forwardSpeed = forwardSpeed.coerceIn(-14f, maxSpeedMs)

        // Speed-dependent progressive steering with high-speed stability and subtle understeer off-road
        val lowSpeedAuthority = (abs(forwardSpeed) / 6.2f).coerceIn(0f, 1f)
        val highSpeedStabilizer = (1.0f - (abs(forwardSpeed) / 70f) * 0.34f).coerceIn(0.60f, 1f)
        val reverseFlip = if (forwardSpeed < -0.5f) -1f else 1f
        val driftTurnBoost = if (input.handbrake) 1.30f else 1.0f
        val gripSteeringFactor = 0.70f + 0.30f * surface.gripMultiplier
        val yawDelta = input.steer * steeringSensitivity.coerceIn(0.5f, 1.6f) *
            vehicleSpec.handling * handlingMult * 46f *
            lowSpeedAuthority * highSpeedStabilizer * reverseFlip * driftTurnBoost * gripSteeringFactor * dt
        val newYaw = ((state.yawDeg - yawDelta) % 360f + 360f) % 360f

        // Auto-cancel turn signal after completing a significant corner
        if (state.leftSignalOn || state.rightSignalOn) {
            signalTurnAccumDeg += yawDelta
            if (abs(signalTurnAccumDeg) > 68f) {
                signalTurnAccumDeg = 0f
            }
        } else {
            signalTurnAccumDeg = 0f
        }

        val newRad = Math.toRadians(newYaw.toDouble()).toFloat()
        val nFwdX = sin(newRad)
        val nFwdZ = cos(newRad)
        val nRightX = cos(newRad)
        val nRightZ = -sin(newRad)

        val gripDecay = (if (input.handbrake) 2.15f else 9.0f * vehicleSpec.driftGrip) * surface.gripMultiplier
        lateralSpeed *= max(0f, 1f - gripDecay * dt)

        var vx = nFwdX * forwardSpeed + nRightX * lateralSpeed
        var vz = nFwdZ * forwardSpeed + nRightZ * lateralSpeed

        // Swept continuous collision detection (CCD) sub-stepping prevents tunneling even at >220 km/h
        val disp = hypot(vx * dt, vz * dt)
        val ccdSteps = ((disp / SWEPT_MAX_STEP_METERS).toInt() + 1).coerceIn(1, MAX_CCD_SUBDIVISIONS)
        val subDt = dt / ccdSteps

        var curX = state.x
        var curZ = state.z
        var curYaw = newYaw
        var stepMaxImpact = 0f
        var curHealth = state.healthPercent
        var curZones = state.damageZones

        for (s in 0 until ccdSteps) {
            curX += vx * subDt
            curZ += vz * subDt

            // Hard containment fallback inside district limits
            val safeLimit = CityWorldLayout.WORLD_LIMIT - min(vehicleSpec.halfWidth, vehicleSpec.halfLength) * 0.4f
            if (abs(curX) > safeLimit) {
                val speedBefore = abs(vx)
                curX = curX.coerceIn(-safeLimit, safeLimit)
                vx *= -0.25f
                if (speedBefore > 3.2f) {
                    val impact = (speedBefore / 34f).coerceIn(0.15f, 1f)
                    stepMaxImpact = max(stepMaxImpact, impact)
                }
            }
            if (abs(curZ) > safeLimit) {
                val speedBefore = abs(vz)
                curZ = curZ.coerceIn(-safeLimit, safeLimit)
                vz *= -0.25f
                if (speedBefore > 3.2f) {
                    val impact = (speedBefore / 34f).coerceIn(0.15f, 1f)
                    stepMaxImpact = max(stepMaxImpact, impact)
                }
            }

            // Iterative solver (up to 3 passes) against SpatialHashGrid + dynamic traffic/pedestrians
            repeat(3) {
                val carObb = ObbShape(
                    id = "player",
                    layer = CollisionLayer.PLAYER_VEHICLE,
                    centerX = curX,
                    centerZ = curZ,
                    halfWidth = vehicleSpec.halfWidth,
                    halfDepth = vehicleSpec.halfLength,
                    yawDeg = curYaw
                )

                var strongestContact: CollisionContact? = null
                var strongestMassKg = 0f

                staticGrid.queryAabb(
                    carObb.minX - 0.5f,
                    carObb.minZ - 0.5f,
                    carObb.maxX + 0.5f,
                    carObb.maxZ + 0.5f,
                    broadPhaseScratch
                )
                for (i in broadPhaseScratch.indices) {
                    val c = CollisionDetector.detect(carObb, broadPhaseScratch[i])
                    if (c != null && (strongestContact == null || c.penetration > strongestContact.penetration)) {
                        strongestContact = c
                        strongestMassKg = 0f
                    }
                }

                for (i in trafficColliders.indices) {
                    val ai = trafficColliders[i]
                    val aiObb = ObbShape(
                        id = ai.id,
                        layer = CollisionLayer.AI_VEHICLE,
                        centerX = ai.x,
                        centerZ = ai.z,
                        halfWidth = ai.halfWidth,
                        halfDepth = ai.halfDepth,
                        yawDeg = ai.yawDeg,
                        surfaceHardness = 0.85f
                    )
                    val c = CollisionDetector.detect(carObb, aiObb)
                    if (c != null && (strongestContact == null || c.penetration > strongestContact.penetration)) {
                        strongestContact = c
                        strongestMassKg = ai.massKg
                    }
                }

                for (i in pedestrianCapsules.indices) {
                    val cap = pedestrianCapsules[i]
                    val c = CollisionDetector.detect(carObb, cap)
                    if (c != null && (strongestContact == null || c.penetration > strongestContact.penetration)) {
                        strongestContact = c
                        strongestMassKg = 75f
                    }
                }

                val contact = strongestContact ?: return@repeat

                // Push out along contact normal
                curX += contact.normalX * (contact.penetration + 0.002f)
                curZ += contact.normalZ * (contact.penetration + 0.002f)

                val vn = vx * contact.normalX + vz * contact.normalZ
                if (vn < 0f) {
                    val closingSpeed = -vn
                    val tx = -contact.normalZ
                    val tz = contact.normalX
                    val vt = vx * tx + vz * tz

                    when (contact.layer) {
                        CollisionLayer.PEDESTRIAN -> {
                            vx = tx * (vt * 0.35f) + contact.normalX * 1.2f
                            vz = tz * (vt * 0.35f) + contact.normalZ * 1.2f
                            val imp = (closingSpeed / 22f).coerceIn(0.22f, 0.7f)
                            if (imp > stepMaxImpact) {
                                stepMaxImpact = imp
                                frameImpactLayer = contact.layer
                                frameImpactPointX = curX - contact.normalX * vehicleSpec.halfWidth
                                frameImpactPointZ = curZ - contact.normalZ * vehicleSpec.halfWidth
                            }
                        }
                        CollisionLayer.AI_VEHICLE -> {
                            val totalMass = (vehicleSpec.massKg + strongestMassKg).coerceAtLeast(1000f)
                            val impulseFactor = (strongestMassKg / totalMass).coerceIn(0.25f, 0.75f)
                            val bounceVn = closingSpeed * 0.38f * impulseFactor
                            val slideVt = vt * 0.78f
                            vx = contact.normalX * bounceVn + tx * slideVt
                            vz = contact.normalZ * bounceVn + tz * slideVt

                            if (closingSpeed > 2.6f) {
                                val impactNorm = (closingSpeed / 28f).coerceIn(0.18f, 1f)
                                if (impactNorm > stepMaxImpact) {
                                    stepMaxImpact = impactNorm
                                    frameImpactLayer = contact.layer
                                    frameImpactPointX = curX - contact.normalX * vehicleSpec.halfWidth
                                    frameImpactPointZ = curZ - contact.normalZ * vehicleSpec.halfWidth
                                }
                                val armorMitigation = 1f - (armorLevel - 1) * 0.12f
                                val dmg = computeImpactDamage(closingSpeed, contact.surfaceHardness, vehicleSpec.massKg) * armorMitigation
                                curHealth = (curHealth - dmg).coerceAtLeast(10f)
                                curZones = applyDirectionalDamage(curZones, contact.normalX, contact.normalZ, curYaw, dmg)
                            }
                        }
                        else -> {
                            val restitution = 0.24f
                            val wallSlide = if (closingSpeed > 12f) 0.74f else 0.90f
                            val newVn = closingSpeed * restitution
                            val newVt = vt * wallSlide
                            vx = contact.normalX * newVn + tx * newVt
                            vz = contact.normalZ * newVn + tz * newVt

                            if (closingSpeed > 3.2f) {
                                val impactNorm = (closingSpeed / 34f).coerceIn(0.16f, 1f)
                                if (impactNorm > stepMaxImpact) {
                                    stepMaxImpact = impactNorm
                                    frameImpactLayer = contact.layer
                                    frameImpactPointX = curX - contact.normalX * vehicleSpec.halfWidth
                                    frameImpactPointZ = curZ - contact.normalZ * vehicleSpec.halfWidth
                                }
                                val armorMitigation = 1f - (armorLevel - 1) * 0.12f
                                val dmg = computeImpactDamage(closingSpeed, contact.surfaceHardness, vehicleSpec.massKg) * armorMitigation
                                curHealth = (curHealth - dmg).coerceAtLeast(10f)
                                curZones = applyDirectionalDamage(curZones, contact.normalX, contact.normalZ, curYaw, dmg)
                            }
                        }
                    }
                }
            }
        }

        val speedMs = hypot(vx, vz)
        val speedKmh = speedMs * 3.6f
        val stepDist = hypot(curX - state.x, curZ - state.z)

        val isDrifting = (abs(lateralSpeed) > 3.1f || (input.handbrake && abs(input.steer) > 0.25f)) && speedMs > 6.8f
        val driftIncrement = if (isDrifting) {
            ((abs(lateralSpeed) + speedMs * 0.2f) * 4.2f * dt).toInt().coerceAtLeast(1)
        } else 0

        val tireSlip = if (isDrifting || (surface == RoadSurfaceType.WET_ASPHALT && abs(lateralSpeed) > 2.2f && speedMs > 6f)) {
            ((abs(lateralSpeed) / 10f) + (if (input.handbrake) 0.35f else 0f)).coerceIn(0f, 1f)
        } else 0f
        val dust = if (surface.producesDust && speedMs > 4f) {
            (speedMs / 24f).coerceIn(0.15f, 1f)
        } else 0f

        val nextNitro = if (nitroActive) {
            (state.nitroPercent - (24f / nitroMult) * dt).coerceAtLeast(0f)
        } else {
            val regen = (if (isDrifting) 11f else 2.2f) * nitroMult
            (state.nitroPercent + regen * dt).coerceAtMost(100f)
        }

        val inPetrolZone = CityWorldLayout.fuelZones.any { zone ->
            hypot(curX - zone.x, curZ - zone.z) <= zone.radius
        }
        val nextFuel = if (inPetrolZone) {
            (state.fuelPercent + 32f * dt).coerceAtMost(100f)
        } else {
            val burnRate = 0.14f + input.throttle * 0.24f + (if (nitroActive) 0.25f else 0f)
            (state.fuelPercent - burnRate * dt).coerceAtLeast(0f)
        }
        if (inPetrolZone && curHealth < 100f) {
            curHealth = (curHealth + 24f * dt).coerceAtMost(100f)
            val fade = max(0f, 1f - 1.2f * dt)
            curZones = if (curHealth >= 99.5f) {
                DamageZones()
            } else {
                DamageZones(
                    front = curZones.front * fade,
                    rear = curZones.rear * fade,
                    left = curZones.left * fade,
                    right = curZones.right * fade
                )
            }
        }
        val nextDmgTier = VehicleDamageTier.fromHealth(curHealth)

        val gearLabel = when {
            forwardSpeed < -0.8f -> "R"
            speedKmh < 2.5f && input.throttle < 0.05f -> "N"
            speedKmh < 36f -> "1"
            speedKmh < 72f -> "2"
            speedKmh < 110f -> "3"
            speedKmh < 150f -> "4"
            speedKmh < 192f -> "5"
            else -> "6"
        }

        val gearFloor = when (gearLabel) {
            "1" -> 0f; "2" -> 30f; "3" -> 64f; "4" -> 102f; "5" -> 142f; "6" -> 180f; else -> 0f
        }
        val gearCeil = when (gearLabel) {
            "1" -> 40f; "2" -> 76f; "3" -> 114f; "4" -> 154f; "5" -> 196f; "6" -> 260f; else -> 40f
        }
        val rpmTarget = when (gearLabel) {
            "N" -> 0.16f + input.throttle * 0.45f
            "R" -> 0.28f + (speedKmh / 50f).coerceIn(0f, 0.55f)
            else -> (0.28f + ((speedKmh - gearFloor) / (gearCeil - gearFloor).coerceAtLeast(20f)) * 0.70f +
                (if (nitroActive) 0.10f else 0f)).coerceIn(0.20f, 0.99f)
        }
        val smoothRpm = state.rpmNorm + (rpmTarget - state.rpmNorm) * min(1f, 12f * dt)

        val targetSteer = -input.steer * 28f
        val steerVisual = state.steerVisualDeg + (targetSteer - state.steerVisualDeg) * min(1f, 11f * dt)
        val wheelSpin = (state.wheelSpinRad + (forwardSpeed / 0.34f) * dt) % (Math.PI.toFloat() * 2f)

        bumpTimeSec += dt * (4f + speedMs * 0.9f)
        val surfaceBump = if (speedMs > 1.5f) sin(bumpTimeSec) * surface.bumpAmplitudeDeg else 0f
        val targetPitch = (if (input.brake > 0.1f && forwardSpeed > 2f) {
            3.2f * input.brake
        } else if (input.throttle > 0.1f) {
            -(1.9f * input.throttle + (if (nitroActive) 1.3f else 0f))
        } else 0f) + surfaceBump
        val targetRoll = -input.steer * (speedKmh / 140f).coerceIn(0f, 1f) * 3.8f
        val smoothPitch = state.bodyPitchDeg + (targetPitch - state.bodyPitchDeg) * min(1f, 8f * dt)
        val smoothRoll = state.bodyRollDeg + (targetRoll - state.bodyRollDeg) * min(1f, 8f * dt)

        val nextLeftSig = if (state.leftSignalOn && abs(signalTurnAccumDeg) <= 68f) true else false
        val nextRightSig = if (state.rightSignalOn && abs(signalTurnAccumDeg) <= 68f) true else false
        if (!nextLeftSig && !nextRightSig) signalTurnAccumDeg = 0f

        state = state.copy(
            x = curX,
            z = curZ,
            vx = vx,
            vz = vz,
            yawDeg = curYaw,
            speedMs = speedMs,
            speedKmh = speedKmh,
            gearLabel = gearLabel,
            rpmNorm = smoothRpm,
            wheelSpinRad = wheelSpin,
            steerVisualDeg = steerVisual,
            bodyPitchDeg = smoothPitch,
            bodyRollDeg = smoothRoll,
            nitroPercent = nextNitro,
            fuelPercent = nextFuel,
            isNitroActive = nitroActive,
            isDrifting = isDrifting,
            isRefueling = inPetrolZone,
            totalDistanceMeters = state.totalDistanceMeters + stepDist,
            driftScore = state.driftScore + driftIncrement,
            lastImpactIntensity = stepMaxImpact,
            surfaceType = surface,
            healthPercent = curHealth,
            damageTier = nextDmgTier,
            damageZones = curZones,
            leftSignalOn = nextLeftSig,
            rightSignalOn = nextRightSig,
            isBrakingLights = (input.brake > 0.08f && forwardSpeed > -0.3f) || input.handbrake,
            isReversingLights = forwardSpeed < -0.5f || (gearLabel == "R"),
            tireSlipIntensity = tireSlip,
            dustIntensity = dust,
            weatherMode = weatherMode,
            charAnimTimeSec = state.charAnimTimeSec + dt,
            vehicleTransitionTimerSec = (state.vehicleTransitionTimerSec - dt).coerceAtLeast(0f)
        )
        return stepMaxImpact
    }

    private fun computeImpactDamage(
        closingSpeedMs: Float,
        hardness: Float,
        massKg: Float
    ): Float {
        val excess = (closingSpeedMs - 3.2f).coerceAtLeast(0f)
        val massWeight = (0.70f + massKg / 3200f).coerceIn(0.8f, 1.45f)
        return (excess * 1.45f * hardness * massWeight).coerceIn(0f, 38f)
    }

    private fun applyDirectionalDamage(
        zones: DamageZones,
        nx: Float,
        nz: Float,
        yawDeg: Float,
        dmg: Float
    ): DamageZones {
        val rad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val fwdX = sin(rad)
        val fwdZ = cos(rad)
        val rightX = cos(rad)
        val rightZ = -sin(rad)
        // Normal points FROM obstacle INTO car, so -normal points FROM car INTO impact zone
        val hitFwd = -(nx * fwdX + nz * fwdZ)
        val hitRight = -(nx * rightX + nz * rightZ)
        return DamageZones(
            front = if (hitFwd > 0.35f) (zones.front + dmg * 0.03f).coerceAtMost(1f) else zones.front,
            rear = if (hitFwd < -0.35f) (zones.rear + dmg * 0.03f).coerceAtMost(1f) else zones.rear,
            right = if (hitRight > 0.35f) (zones.right + dmg * 0.03f).coerceAtMost(1f) else zones.right,
            left = if (hitRight < -0.35f) (zones.left + dmg * 0.03f).coerceAtMost(1f) else zones.left
        )
    }

    private fun stepCharacterOnFoot(
        dt: Float,
        input: DrivingInputState,
        steeringSensitivity: Float
    ) {
        val wantSprint = (input.sprint || input.nitro) && !input.crouch && state.staminaPercent > 2f
        val sprintSpeed = 4.4f + (staminaLevel - 1) * 0.35f
        val walkSpeed = if (input.crouch) 1.25f else 2.35f

        val joyMag = hypot(input.moveX, input.moveY)
        var newYaw = state.charYawDeg
        var newCamYaw = state.onFootCamYawDeg
        var speed = 0f
        var moveVx = 0f
        var moveVz = 0f

        if (joyMag > 0.12f) {
            // Camera-relative 360° movement: moveY > 0 is forward, moveX > 0 is screen right (-cos(yaw), +sin(yaw))
            val camYawRad = Math.toRadians(state.onFootCamYawDeg.toDouble()).toFloat()
            val fwdX = sin(camYawRad)
            val fwdZ = cos(camYawRad)
            val rightX = -cos(camYawRad)
            val rightZ = sin(camYawRad)

            val worldMoveX = rightX * input.moveX + fwdX * input.moveY
            val worldMoveZ = rightZ * input.moveX + fwdZ * input.moveY
            val mLen = hypot(worldMoveX, worldMoveZ).coerceAtLeast(0.001f)
            val targetYaw = Math.toDegrees(kotlin.math.atan2(worldMoveX.toDouble(), worldMoveZ.toDouble())).toFloat()
            val turnDiff = (((targetYaw - state.charYawDeg) % 360f) + 540f) % 360f - 180f
            newYaw = ((state.charYawDeg + turnDiff * min(1f, 10f * dt * steeringSensitivity)) % 360f + 360f) % 360f

            // Gently drift follow-camera behind forward/diagonal movement without flipping when walking back
            if (input.moveY >= -0.25f) {
                val camDiff = (((newYaw - state.onFootCamYawDeg) % 360f) + 540f) % 360f - 180f
                newCamYaw = ((state.onFootCamYawDeg + camDiff * min(1f, 0.45f * dt * steeringSensitivity)) % 360f + 360f) % 360f
            }

            val targetSpeed = (if (wantSprint) sprintSpeed else walkSpeed) * joyMag.coerceIn(0f, 1f)
            speed = targetSpeed
            moveVx = (worldMoveX / mLen) * targetSpeed
            moveVz = (worldMoveZ / mLen) * targetSpeed
        } else {
            val turnRate = 135f * steeringSensitivity.coerceIn(0.5f, 1.6f)
            newYaw = ((state.charYawDeg - input.steer * turnRate * dt) % 360f + 360f) % 360f
            newCamYaw = newYaw
            val yawRad = Math.toRadians(newYaw.toDouble()).toFloat()
            val fwdX = sin(yawRad)
            val fwdZ = cos(yawRad)
            val moveDir = when {
                input.throttle > 0.1f -> if (wantSprint) sprintSpeed else walkSpeed
                input.brake > 0.1f -> -1.5f
                else -> 0f
            }
            speed = abs(moveDir)
            moveVx = fwdX * moveDir
            moveVz = fwdZ * moveDir
        }

        // Jump physics & ground landing
        var nextCharY = state.charY
        var nextVelY = state.charVelY
        val groundY = 0.05f
        if (input.jump && nextCharY <= groundY + 0.02f && !input.crouch) {
            nextVelY = 6.2f
        }
        nextVelY -= 18.5f * dt
        nextCharY += nextVelY * dt
        if (nextCharY <= groundY) {
            nextCharY = groundY
            nextVelY = 0f
        }
        val isJumpingNow = nextCharY > groundY + 0.04f

        val nextStamina = if (wantSprint && speed > 2.5f) {
            (state.staminaPercent - (18f / (1f + (staminaLevel - 1) * 0.2f)) * dt).coerceAtLeast(0f)
        } else {
            (state.staminaPercent + 16f * dt).coerceAtMost(100f)
        }

        var nextX = (state.charX + moveVx * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT + 0.5f, CityWorldLayout.WORLD_LIMIT - 0.5f)
        var nextZ = (state.charZ + moveVz * dt).coerceIn(-CityWorldLayout.WORLD_LIMIT + 0.5f, CityWorldLayout.WORLD_LIMIT - 0.5f)

        val charRadius = 0.45f
        val charObb = ObbShape(
            id = "player_char",
            layer = CollisionLayer.PEDESTRIAN,
            centerX = nextX,
            centerZ = nextZ,
            halfWidth = charRadius,
            halfDepth = charRadius,
            yawDeg = 0f
        )
        staticGrid.queryAabb(
            nextX - 1.5f, nextZ - 1.5f,
            nextX + 1.5f, nextZ + 1.5f,
            broadPhaseScratch
        )
        for (i in broadPhaseScratch.indices) {
            val contact = CollisionDetector.detect(charObb, broadPhaseScratch[i])
            if (contact != null) {
                nextX += contact.normalX * contact.penetration
                nextZ += contact.normalZ * contact.penetration
            }
        }

        val stepDist = hypot(nextX - state.charX, nextZ - state.charZ)
        val distToCar = hypot(nextX - state.x, nextZ - state.z)
        val yawStepDeg = (((newYaw - state.charYawDeg) % 360f) + 540f) % 360f - 180f
        val turnRateDegPerSec = yawStepDeg / dt.coerceAtLeast(0.001f)
        val nextInteractTimer = (state.interactTimerSec - dt).coerceAtLeast(0f)
        val nextTransTimer = (state.vehicleTransitionTimerSec - dt).coerceAtLeast(0f)

        state = state.copy(
            charX = nextX,
            charY = nextCharY,
            charVelY = nextVelY,
            charZ = nextZ,
            charYawDeg = newYaw,
            onFootCamYawDeg = newCamYaw,
            charSpeedMs = speed,
            charAnimTimeSec = state.charAnimTimeSec + dt,
            isJumping = isJumpingNow,
            isCrouching = input.crouch && !isJumpingNow,
            isSprinting = wantSprint && speed > 2.6f && !input.crouch && !isJumpingNow,
            isInteracting = nextInteractTimer > 0f,
            interactTimerSec = nextInteractTimer,
            charTurnRateDegPerSec = turnRateDegPerSec,
            vehicleTransitionTimerSec = nextTransTimer,
            staminaPercent = nextStamina,
            totalDistanceMeters = state.totalDistanceMeters + stepDist,
            isNearParkedVehicle = distToCar <= 4.8f,
            rpmNorm = 0.12f,
            lastImpactIntensity = 0f,
            lastImpactLayer = null,
            surfaceType = SurfaceMap.sampleSurface(nextX, nextZ, state.weatherMode)
        )
    }
}
