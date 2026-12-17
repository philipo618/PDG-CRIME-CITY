package com.example.game.camera

import com.example.data.local.CameraViewMode
import com.example.game.physics.CollisionDetector
import com.example.game.physics.SpatialHashGrid
import com.example.game.physics.VehiclePhysicsState
import com.example.game.world.CityWorldLayout
import com.google.android.filament.Camera
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

class CameraController(
    private val staticGrid: SpatialHashGrid = CityWorldLayout.staticSpatialGrid
) {
    private var camX = 0f
    private var camY = 3.0f
    private var camZ = -7.5f
    private var initialized = false
    private var orbitYawDeg = 35f

    fun reset() {
        initialized = false
    }

    fun updateFollowCamera(
        camera: Camera,
        target: VehiclePhysicsState,
        mode: CameraViewMode,
        dt: Float
    ): Double {
        if (target.isOnFoot) {
            val yawRad = Math.toRadians(target.onFootCamYawDeg.toDouble()).toFloat()
            val fwdX = sin(yawRad)
            val fwdZ = cos(yawRad)
            val rightX = cos(yawRad)
            val rightZ = -sin(yawRad)
            val shoulderOffset = 0.44f
            val footHeightLift = (target.charY - 0.05f).coerceAtLeast(0f)
            val limit = CityWorldLayout.WORLD_LIMIT + 4f
            val rawX = (target.charX - fwdX * 3.75f + rightX * shoulderOffset).coerceIn(-limit, limit)
            val rawZ = (target.charZ - fwdZ * 3.75f + rightZ * shoulderOffset).coerceIn(-limit, limit)
            val hitT = CollisionDetector.raycastSegmentFraction(
                target.charX, target.charZ, rawX, rawZ, staticGrid, padding = 0.48f
            )
            val safeT = if (hitT < 1f) (hitT * 0.88f).coerceAtLeast(0.30f) else 1f
            val desiredX = target.charX + (rawX - target.charX) * safeT
            val desiredZ = target.charZ + (rawZ - target.charZ) * safeT
            val desiredY = 1.82f + footHeightLift * 0.65f + (1f - safeT) * 0.48f

            val alpha = 1f - kotlin.math.exp(-10.5f * dt)
            if (!initialized) {
                camX = desiredX
                camY = desiredY
                camZ = desiredZ
                initialized = true
            } else {
                camX += (desiredX - camX) * alpha
                camY += (desiredY - camY) * alpha
                camZ += (desiredZ - camZ) * alpha
            }
            camera.lookAt(
                camX.toDouble(), camY.toDouble(), camZ.toDouble(),
                (target.charX + fwdX * 3.4f + rightX * 0.22f).toDouble(),
                1.30 + footHeightLift * 0.7,
                (target.charZ + fwdZ * 3.4f + rightZ * 0.22f).toDouble(),
                0.0, 1.0, 0.0
            )
            return 48.0
        }

        val yawRad = Math.toRadians(target.yawDeg.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val speedNorm = (target.speedKmh / 220f).coerceIn(0f, 1f)
        val nitroBoostFov = if (target.isNitroActive) 6.5 else 0.0

        when (mode) {
            CameraViewMode.CHASE, CameraViewMode.CLOSE_CHASE -> {
                val baseDist = if (mode == CameraViewMode.CLOSE_CHASE) 5.25f else 6.95f
                val baseHeight = if (mode == CameraViewMode.CLOSE_CHASE) 2.02f else 2.68f
                val dist = baseDist + speedNorm * 0.85f
                val limit = CityWorldLayout.WORLD_LIMIT + 4f
                val rawX = (target.x - fwdX * dist).coerceIn(-limit, limit)
                val rawZ = (target.z - fwdZ * dist).coerceIn(-limit, limit)

                val hitT = CollisionDetector.raycastSegmentFraction(
                    target.x, target.z, rawX, rawZ, staticGrid, padding = 0.65f
                )
                val safeT = if (hitT < 1f) (hitT * 0.88f).coerceAtLeast(0.28f) else 1f
                val desiredX = target.x + (rawX - target.x) * safeT
                val desiredZ = target.z + (rawZ - target.z) * safeT
                val desiredY = baseHeight + (1f - safeT) * 0.68f

                if (!initialized) {
                    camX = desiredX
                    camY = desiredY
                    camZ = desiredZ
                    initialized = true
                } else {
                    val alpha = 1f - kotlin.math.exp(-9.8f * dt)
                    camX += (desiredX - camX) * alpha
                    camY += (desiredY - camY) * alpha
                    camZ += (desiredZ - camZ) * alpha
                }

                camera.lookAt(
                    camX.toDouble(), camY.toDouble(), camZ.toDouble(),
                    (target.x + fwdX * 5.8f).toDouble(), 1.12, (target.z + fwdZ * 5.8f).toDouble(),
                    0.0, 1.0, 0.0
                )
                return 47.0 + speedNorm * 9.0 + nitroBoostFov
            }
            CameraViewMode.HOOD -> {
                camera.lookAt(
                    (target.x + fwdX * 0.65f).toDouble(), 1.38, (target.z + fwdZ * 0.65f).toDouble(),
                    (target.x + fwdX * 15f).toDouble(), 1.15, (target.z + fwdZ * 15f).toDouble(),
                    0.0, 1.0, 0.0
                )
                return 53.0 + speedNorm * 6.0 + nitroBoostFov
            }
        }
    }

    fun updateOrbitCamera(
        camera: Camera,
        distance: Double = 4.6,
        eyeHeight: Double = 1.65,
        targetHeight: Double = 0.55
    ) {
        val rad = Math.toRadians(orbitYawDeg.toDouble())
        camera.lookAt(
            sin(rad) * distance, eyeHeight, cos(rad) * distance,
            0.0, targetHeight, 0.0,
            0.0, 1.0, 0.0
        )
    }

    fun advanceAutoOrbit(dt: Float, speedDegPerSec: Float = 16f) {
        orbitYawDeg = (orbitYawDeg + speedDegPerSec * dt) % 360f
    }

    fun addOrbitDrag(deltaX: Float) {
        orbitYawDeg = (orbitYawDeg - deltaX * 0.45f) % 360f
    }
}
