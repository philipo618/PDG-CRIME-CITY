package com.example.game.vehicle

import androidx.compose.runtime.Immutable
import com.example.game.physics.VehiclePhysicsState
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class MeasuredWheelLayout(
    val frontZ: Float,
    val rearZ: Float,
    val trackHalfX: Float,
    val centerY: Float,
    val wheelRadius: Float,
    val wheelThickness: Float
)

data class ComputedWheelTransform(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val spinDeg: Float,
    val isFront: Boolean
)

/**
 * Pure Kotlin wheel placement & rotation calculator for vehicles without rigged wheel nodes.
 * Guarantees wheel meshes stay rigidly anchored to chassis coordinates and never detach or float.
 */
object WheelPoseCalculator {
    fun computeWheelPoses(
        chassis: VehiclePhysicsState,
        spec: VehicleSpec,
        layout: MeasuredWheelLayout
    ): List<ComputedWheelTransform> {
        val yawRad = Math.toRadians(chassis.yawDeg.toDouble()).toFloat()
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)
        val scale = spec.modelScale
        val spinDeg = Math.toDegrees(chassis.wheelSpinRad.toDouble()).toFloat()

        // Order: FL (+X, +Z), FR (-X, +Z), RL (+X, -Z), RR (-X, -Z)
        val localOffsets = listOf(
            Triple(layout.trackHalfX, layout.frontZ, true),
            Triple(-layout.trackHalfX, layout.frontZ, true),
            Triple(layout.trackHalfX, layout.rearZ, false),
            Triple(-layout.trackHalfX, layout.rearZ, false)
        )

        return localOffsets.map { (lx, lz, isFront) ->
            val sx = lx * scale
            val sz = lz * scale
            val wx = chassis.x + sx * cosY + sz * sinY
            val wz = chassis.z - sx * sinY + sz * cosY
            val wy = spec.pivotOffsetY + layout.centerY * scale
            val wheelYaw = chassis.yawDeg + if (isFront) chassis.steerVisualDeg else 0f
            ComputedWheelTransform(
                x = wx,
                y = wy,
                z = wz,
                yawDeg = wheelYaw,
                spinDeg = spinDeg,
                isFront = isFront
            )
        }
    }
}
