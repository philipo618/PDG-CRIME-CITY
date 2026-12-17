package com.example.game.vehicle

import android.opengl.Matrix
import com.example.game.physics.ArcadeVehiclePhysics
import com.example.game.physics.VehicleDamageTier
import com.example.game.physics.VehiclePhysicsState
import com.example.game.rendering.VehicleMaterialStyler
import com.example.game.scene.SceneGraphManager
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.cos
import kotlin.math.sin

data class VehicleLampPods(
    val headLeft: FilamentAsset? = null,
    val headRight: FilamentAsset? = null,
    val brakeLeft: FilamentAsset? = null,
    val brakeRight: FilamentAsset? = null,
    val reverseLamp: FilamentAsset? = null,
    val indicatorLeft: FilamentAsset? = null,
    val indicatorRight: FilamentAsset? = null
)

class VehicleController(
    private var spec: VehicleSpec,
    private val physics: ArcadeVehiclePhysics
) {
    private var wheelEntities: List<Pair<Int, FloatArray>> = emptyList()
    private var steeringWheelEntity: Pair<Int, FloatArray>? = null
    private var proceduralWheelAssets: List<FilamentAsset> = emptyList()
    private var daladalaOverlayAsset: FilamentAsset? = null
    private var lampPods: VehicleLampPods = VehicleLampPods()

    private var activePaintColor: PaintColorOption = VehicleCustomizationCatalog.colorById(spec.defaultPaintColorId)
    private var activePaintFinish: PaintFinish = VehicleCustomizationCatalog.finishById(spec.defaultPaintFinishId)
    private var lastAppliedDamageTier: VehicleDamageTier? = null
    private var blinkClockSec = 0f

    fun updateSpec(newSpec: VehicleSpec) {
        spec = newSpec
        wheelEntities = emptyList()
        steeringWheelEntity = null
        lastAppliedDamageTier = null
    }

    fun setAppearance(color: PaintColorOption, finish: PaintFinish) {
        activePaintColor = color
        activePaintFinish = finish
        lastAppliedDamageTier = null
    }

    fun bindProceduralAttachments(
        wheels: List<FilamentAsset>,
        daladalaOverlay: FilamentAsset?,
        lamps: VehicleLampPods = VehicleLampPods()
    ) {
        proceduralWheelAssets = wheels
        daladalaOverlayAsset = daladalaOverlay
        lampPods = lamps
        wheels.forEach { w ->
            VehicleMaterialStyler.applyProceduralAccessoryPaint(w, activePaintColor, PaintFinish.METALLIC)
        }
    }

    fun bindAsset(engine: Engine, asset: FilamentAsset) {
        lastAppliedDamageTier = null
        VehicleMaterialStyler.applyPaintAndFinish(
            asset = asset,
            spec = spec,
            color = activePaintColor,
            finish = activePaintFinish,
            healthPercent = physics.state.healthPercent
        )
        if (!spec.hasRiggedWheels) {
            wheelEntities = emptyList()
            steeringWheelEntity = null
            return
        }
        val tm = engine.transformManager
        val names = listOf("Wheel_FL", "Wheel_FR", "Wheel_RL", "Wheel_RR")
        wheelEntities = names.mapNotNull { name ->
            val entity = asset.getFirstEntityByName(name)
            if (entity != 0) {
                val inst = tm.getInstance(entity)
                if (inst != 0) {
                    val base = FloatArray(16)
                    tm.getTransform(inst, base)
                    entity to base
                } else null
            } else null
        }

        val steerEntity = asset.getFirstEntityByName("Steering_Wheel")
        steeringWheelEntity = if (steerEntity != 0) {
            val inst = tm.getInstance(steerEntity)
            if (inst != 0) {
                val base = FloatArray(16)
                tm.getTransform(inst, base)
                steerEntity to base
            } else null
        } else null
    }

    fun syncVisuals(engine: Engine, sceneGraph: SceneGraphManager, asset: FilamentAsset, dt: Float = 0.016f) {
        val st: VehiclePhysicsState = physics.state
        blinkClockSec = (blinkClockSec + dt) % 100f
        val blinkOn = (blinkClockSec % 0.68f) < 0.34f

        if (lastAppliedDamageTier != st.damageTier) {
            lastAppliedDamageTier = st.damageTier
            VehicleMaterialStyler.applyPaintAndFinish(
                asset = asset,
                spec = spec,
                color = activePaintColor,
                finish = activePaintFinish,
                healthPercent = st.healthPercent
            )
        }

        VehicleMaterialStyler.updateVehicleEmissiveLamps(
            asset = asset,
            headlightsOn = st.headlightsOn,
            braking = st.isBrakingLights,
            reversing = st.isReversingLights,
            leftSignalBlinkOn = st.leftSignalOn && blinkOn,
            rightSignalBlinkOn = st.rightSignalOn && blinkOn
        )

        sceneGraph.setTransform(
            entity = asset.root,
            x = st.x,
            y = spec.pivotOffsetY,
            z = st.z,
            yawDeg = st.yawDeg,
            pitchDeg = st.bodyPitchDeg,
            rollDeg = st.bodyRollDeg,
            scale = spec.modelScale
        )

        val tm = engine.transformManager
        if (wheelEntities.isNotEmpty()) {
            val spinDeg = Math.toDegrees(st.wheelSpinRad.toDouble()).toFloat()
            wheelEntities.forEachIndexed { idx, (entity, baseMat) ->
                val inst = tm.getInstance(entity)
                if (inst != 0) {
                    val rot = FloatArray(16)
                    val out = FloatArray(16)
                    Matrix.setIdentityM(rot, 0)
                    if (idx < 2) {
                        Matrix.rotateM(rot, 0, st.steerVisualDeg, 0f, 1f, 0f)
                    }
                    Matrix.rotateM(rot, 0, spinDeg, 1f, 0f, 0f)
                    Matrix.multiplyMM(out, 0, baseMat, 0, rot, 0)
                    tm.setTransform(inst, out)
                }
            }
        }

        steeringWheelEntity?.let { (entity, baseMat) ->
            val inst = tm.getInstance(entity)
            if (inst != 0) {
                val rot = FloatArray(16)
                val out = FloatArray(16)
                Matrix.setIdentityM(rot, 0)
                Matrix.rotateM(rot, 0, -st.steerVisualDeg * 2.2f, 0f, 0f, 1f)
                Matrix.multiplyMM(out, 0, baseMat, 0, rot, 0)
                tm.setTransform(inst, out)
            }
        }

        val layout = spec.measuredWheelLayout
        if (!spec.hasRiggedWheels && layout != null && proceduralWheelAssets.size == 4) {
            val poses = WheelPoseCalculator.computeWheelPoses(st, spec, layout)
            proceduralWheelAssets.forEachIndexed { idx, wAsset ->
                val p = poses[idx]
                val inst = tm.getInstance(wAsset.root)
                if (inst != 0) {
                    val m = FloatArray(16)
                    Matrix.setIdentityM(m, 0)
                    Matrix.translateM(m, 0, p.x, p.y, p.z)
                    Matrix.rotateM(m, 0, p.yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(m, 0, p.spinDeg, 1f, 0f, 0f)
                    Matrix.scaleM(m, 0, spec.modelScale, spec.modelScale, spec.modelScale)
                    tm.setTransform(inst, m)
                }
            }
        }

        daladalaOverlayAsset?.let { roofSign ->
            val yawRad = Math.toRadians(st.yawDeg.toDouble()).toFloat()
            val forwardOff = 0.48f * spec.modelScale
            val sx = st.x + sin(yawRad) * forwardOff
            val sz = st.z + cos(yawRad) * forwardOff
            val sy = spec.pivotOffsetY + 0.49f * spec.modelScale
            sceneGraph.setTransform(
                entity = roofSign.root,
                x = sx,
                y = sy,
                z = sz,
                yawDeg = st.yawDeg,
                pitchDeg = st.bodyPitchDeg,
                rollDeg = st.bodyRollDeg,
                scale = spec.modelScale
            )
        }

        syncLampPods(sceneGraph, st, blinkOn)
    }

    private fun syncLampPods(
        sceneGraph: SceneGraphManager,
        st: VehiclePhysicsState,
        blinkOn: Boolean
    ) {
        val yawRad = Math.toRadians(st.yawDeg.toDouble()).toFloat()
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)

        fun placePod(pod: FilamentAsset?, visible: Boolean, lx: Float, ly: Float, lz: Float, scale: Float = 1f) {
            pod ?: return
            if (!visible) {
                sceneGraph.setTransform(pod.root, 0f, -45f, 0f)
                return
            }
            val wx = st.x + lx * cosY + lz * sinY
            val wz = st.z - lx * sinY + lz * cosY
            sceneGraph.setTransform(
                entity = pod.root,
                x = wx,
                y = ly,
                z = wz,
                yawDeg = st.yawDeg,
                pitchDeg = st.bodyPitchDeg,
                rollDeg = st.bodyRollDeg,
                scale = scale
            )
        }

        placePod(lampPods.headLeft, st.headlightsOn, spec.frontLampX, spec.frontLampY, spec.frontLampZ)
        placePod(lampPods.headRight, st.headlightsOn, -spec.frontLampX, spec.frontLampY, spec.frontLampZ)

        val tailVisible = st.isBrakingLights || st.headlightsOn
        val brakeScale = if (st.isBrakingLights) 1.18f else 0.78f
        placePod(lampPods.brakeLeft, tailVisible, spec.rearLampX, spec.rearLampY, spec.rearLampZ, brakeScale)
        placePod(lampPods.brakeRight, tailVisible, -spec.rearLampX, spec.rearLampY, spec.rearLampZ, brakeScale)

        placePod(lampPods.reverseLamp, st.isReversingLights, 0f, spec.rearLampY - 0.08f, spec.rearLampZ - 0.03f, 0.9f)

        placePod(
            lampPods.indicatorLeft,
            st.leftSignalOn && blinkOn,
            spec.rearLampX + 0.12f,
            spec.rearLampY + 0.02f,
            spec.rearLampZ + 0.03f,
            0.95f
        )
        placePod(
            lampPods.indicatorRight,
            st.rightSignalOn && blinkOn,
            -(spec.rearLampX + 0.12f),
            spec.rearLampY + 0.02f,
            spec.rearLampZ + 0.03f,
            0.95f
        )
    }
}
