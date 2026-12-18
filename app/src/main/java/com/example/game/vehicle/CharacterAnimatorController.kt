package com.example.game.vehicle

import android.opengl.Matrix
import com.example.game.physics.VehiclePhysicsState
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.sin

/**
 * Manages smooth skeletal crossfade animation blending (0.18s) and subtle procedural
 * TransformManager bone modulation (turn lean, head look, breathing/dialogue nod,
 * and seated steering while inside the supercar) for the player character.
 */
class CharacterAnimatorController {
    companion object {
        private const val CROSSFADE_SEC = 0.18f
    }

    private var boundAsset: FilamentAsset? = null
    private var spineEntity = 0
    private var chestEntity = 0
    private var neckEntity = 0
    private var headEntity = 0
    private var upperArmLEntity = 0
    private var upperArmREntity = 0
    private var lowerArmLEntity = 0
    private var lowerArmREntity = 0

    private var currentClipName: String = "idle"
    private var currentClipIdx: Int = -1
    private var prevClipIdx: Int = -1
    private var currentTimeSec: Float = 0f
    private var prevTimeSec: Float = 0f
    private var blendElapsedSec: Float = CROSSFADE_SEC

    private val boneTmpMat = FloatArray(16)
    private val boneRotMat = FloatArray(16)
    private val boneCombinedMat = FloatArray(16)

    fun bindAsset(asset: FilamentAsset) {
        boundAsset = asset
        spineEntity = asset.getFirstEntityByName("Spine")
        chestEntity = asset.getFirstEntityByName("Chest")
        neckEntity = asset.getFirstEntityByName("Neck")
        headEntity = asset.getFirstEntityByName("Head")
        upperArmLEntity = asset.getFirstEntityByName("UpperArm_L")
        upperArmREntity = asset.getFirstEntityByName("UpperArm_R")
        lowerArmLEntity = asset.getFirstEntityByName("LowerArm_L")
        lowerArmREntity = asset.getFirstEntityByName("LowerArm_R")
        reset()
    }

    fun reset() {
        currentClipName = "idle"
        currentClipIdx = -1
        prevClipIdx = -1
        currentTimeSec = 0f
        prevTimeSec = 0f
        blendElapsedSec = CROSSFADE_SEC
    }

    fun selectOnFootClip(state: VehiclePhysicsState): Pair<String, Float> {
        return when {
            state.vehicleTransitionTimerSec > 0.05f -> "Enter_Vehicle" to 1.0f
            state.isInteracting -> "Interact" to 1.0f
            state.isJumping -> "Jump" to 1.0f
            state.isCrouching && state.charSpeedMs > 0.25f ->
                "Crouch_Walk" to (state.charSpeedMs / 1.25f).coerceIn(0.75f, 1.35f)
            state.isCrouching -> "Crouch_Idle" to 1.0f
            state.isSprinting -> "Sprint" to (state.charSpeedMs / 4.4f).coerceIn(0.90f, 1.30f)
            state.charSpeedMs > 3.1f -> "Run" to (state.charSpeedMs / 4.0f).coerceIn(0.85f, 1.25f)
            state.charSpeedMs > 0.18f -> "Walk" to (state.charSpeedMs / 2.2f).coerceIn(0.72f, 1.30f)
            else -> "Idle" to 1.0f
        }
    }

    fun updateOnFootAnimation(
        engine: Engine,
        asset: FilamentAsset,
        dt: Float,
        state: VehiclePhysicsState,
        isDialogueActive: Boolean = false
    ) {
        val animator = asset.instance.animator
        if (animator.animationCount <= 0) return

        val (targetClip, speedScale) = selectOnFootClip(state)
        val resolvedIdx = resolveClipIndex(asset, targetClip)

        if (resolvedIdx != currentClipIdx) {
            if (currentClipIdx >= 0) {
                prevClipIdx = currentClipIdx
                prevTimeSec = currentTimeSec
                blendElapsedSec = 0f
            }
            currentClipIdx = resolvedIdx
            currentClipName = targetClip
            currentTimeSec = 0f
        }

        val curDur = animator.getAnimationDuration(currentClipIdx).coerceAtLeast(0.4f)
        val isOneShot = targetClip.equals("Interact", true) ||
            targetClip.equals("Enter_Vehicle", true) ||
            targetClip.equals("Jump", true)

        currentTimeSec = if (isOneShot) {
            (currentTimeSec + dt * speedScale).coerceAtMost(curDur * 0.98f)
        } else {
            (currentTimeSec + dt * speedScale) % curDur
        }

        animator.applyAnimation(currentClipIdx, currentTimeSec)

        if (prevClipIdx in 0 until animator.animationCount && blendElapsedSec < CROSSFADE_SEC) {
            blendElapsedSec = (blendElapsedSec + dt).coerceAtMost(CROSSFADE_SEC)
            val prevWeight = (1f - blendElapsedSec / CROSSFADE_SEC).coerceIn(0f, 1f)
            if (prevWeight > 0.01f) {
                val prevDur = animator.getAnimationDuration(prevClipIdx).coerceAtLeast(0.4f)
                prevTimeSec = (prevTimeSec + dt) % prevDur
                animator.applyCrossFade(prevClipIdx, prevTimeSec, prevWeight)
            }
        }

        // Subtle procedural spine lean, relaxed idle breathing/arm posture & head look-ahead
        val tm = engine.transformManager
        val isIdleStand = targetClip.equals("Idle", true)
        if (isIdleStand) {
            val breathPhase = sin((state.charAnimTimeSec * 2.1f).toDouble()).toFloat()
            applyLocalBoneEuler(tm, chestEntity, pitchDeg = breathPhase * 1.4f, yawDeg = 0f, rollDeg = 0f)
            applyLocalBoneEuler(tm, upperArmLEntity, pitchDeg = 0f, yawDeg = 0f, rollDeg = -(5.5f + breathPhase * 0.8f))
            applyLocalBoneEuler(tm, upperArmREntity, pitchDeg = 0f, yawDeg = 0f, rollDeg = +(5.5f + breathPhase * 0.8f))
            applyLocalBoneEuler(tm, lowerArmLEntity, pitchDeg = 8.0f, yawDeg = 0f, rollDeg = 0f)
            applyLocalBoneEuler(tm, lowerArmREntity, pitchDeg = 8.0f, yawDeg = 0f, rollDeg = 0f)
        }

        val turnLeanDeg = (state.charTurnRateDegPerSec * 0.06f).coerceIn(-12f, 12f)
        if (spineEntity != 0 && kotlin.math.abs(turnLeanDeg) > 0.6f && state.charSpeedMs > 0.3f) {
            applyLocalBoneEuler(tm, spineEntity, pitchDeg = 0f, yawDeg = 0f, rollDeg = -turnLeanDeg)
        }
        if (headEntity != 0) {
            val lookYaw = (state.charTurnRateDegPerSec * 0.10f).coerceIn(-18f, 18f)
            val talkNod = if (isDialogueActive || state.isInteracting) {
                sin((state.charAnimTimeSec * 5.2f).toDouble()).toFloat() * 4.5f
            } else {
                0f
            }
            if (kotlin.math.abs(lookYaw) > 0.5f || kotlin.math.abs(talkNod) > 0.2f) {
                applyLocalBoneEuler(tm, headEntity, pitchDeg = talkNod, yawDeg = lookYaw, rollDeg = 0f)
            }
        }

        animator.updateBoneMatrices()
    }

    private fun applyLocalBoneEuler(
        tm: com.google.android.filament.TransformManager,
        entity: Int,
        pitchDeg: Float,
        yawDeg: Float,
        rollDeg: Float
    ) {
        if (entity == 0) return
        val inst = tm.getInstance(entity)
        if (inst == 0) return
        tm.getTransform(inst, boneTmpMat)
        Matrix.setIdentityM(boneRotMat, 0)
        if (yawDeg != 0f) Matrix.rotateM(boneRotMat, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(boneRotMat, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(boneRotMat, 0, rollDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(boneCombinedMat, 0, boneTmpMat, 0, boneRotMat, 0)
        tm.setTransform(inst, boneCombinedMat)
    }

    fun updateSeatedDriverAnimation(
        engine: Engine,
        asset: FilamentAsset,
        dt: Float,
        steerVisualDeg: Float
    ) {
        val animator = asset.instance.animator
        if (animator.animationCount <= 0) return

        val seatedIdx = resolveClipIndex(asset, "Drive_Seated")
        if (seatedIdx != currentClipIdx) {
            currentClipIdx = seatedIdx
            currentClipName = "Drive_Seated"
            currentTimeSec = 0f
            blendElapsedSec = CROSSFADE_SEC
        }
        val dur = animator.getAnimationDuration(seatedIdx).coerceAtLeast(0.5f)
        currentTimeSec = (currentTimeSec + dt) % dur
        animator.applyAnimation(seatedIdx, currentTimeSec)

        // Subtle head glance toward steering turn direction
        val tm = engine.transformManager
        if (headEntity != 0) {
            val glanceDeg = (-steerVisualDeg * 0.45f).coerceIn(-14f, 14f)
            val inst = tm.getInstance(headEntity)
            if (inst != 0) {
                tm.getTransform(inst, boneTmpMat)
                Matrix.setRotateM(boneRotMat, 0, glanceDeg, 0f, 1f, 0f)
                Matrix.multiplyMM(boneCombinedMat, 0, boneTmpMat, 0, boneRotMat, 0)
                tm.setTransform(inst, boneCombinedMat)
            }
        }
        animator.updateBoneMatrices()
    }

    private fun resolveClipIndex(asset: FilamentAsset, desiredName: String): Int {
        val animator = asset.instance.animator
        val count = animator.animationCount
        if (count <= 0) return 0

        // 1. Exact case-insensitive match first (e.g. "Walk" vs "Crouch_Walk")
        for (i in 0 until count) {
            if (animator.getAnimationName(i).equals(desiredName, ignoreCase = true)) {
                return i
            }
        }
        // 2. Partial match
        for (i in 0 until count) {
            if (animator.getAnimationName(i).contains(desiredName, ignoreCase = true)) {
                return i
            }
        }
        // 3. Semantic fallbacks when a simpler mesh (e.g. casual-man.glb) is mounted
        val fallbackKey = when (desiredName.lowercase()) {
            "sprint", "jump" -> "run"
            "crouch_walk" -> "walk"
            "crouch_idle", "interact", "drive_seated" -> "idle"
            "enter_vehicle" -> "walk"
            else -> "idle"
        }
        for (i in 0 until count) {
            if (animator.getAnimationName(i).contains(fallbackKey, ignoreCase = true)) {
                return i
            }
        }
        return 0
    }
}
