package com.example.game.rendering

import com.example.game.physics.RoadSurfaceType
import com.example.game.physics.VehicleDamageTier
import com.example.game.physics.VehiclePhysicsState
import com.example.game.scene.SceneGraphManager
import com.example.game.vehicle.VehicleSpec
import com.example.utils.GlbProceduralGeometry
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.cos
import kotlin.math.sin

private data class PuffSlot(
    val asset: FilamentAsset,
    var x: Float = 0f,
    var y: Float = -45f,
    var z: Float = 0f,
    var ageSec: Float = 99f,
    var maxLifeSec: Float = 0.75f
)

/**
 * Fixed ring-buffer pool for tire skid marks and exhaust/tire/dust/damage smoke puffs.
 * Zero per-frame asset allocations once initialized.
 */
class TireEffectsPool(
    private val loader: GlbAssetLoader,
    private val sceneGraph: SceneGraphManager
) {
    companion object {
        private const val MAX_SKIDS = 36
        private const val MAX_PUFFS = 18
        private const val MAX_SPARKS = 14
    }

    private val skidAssets = ArrayList<FilamentAsset>(MAX_SKIDS)
    private val puffSlots = ArrayList<PuffSlot>(MAX_PUFFS)
    private val sparkSlots = ArrayList<PuffSlot>(MAX_SPARKS)
    private var skidCursor = 0
    private var puffCursor = 0
    private var sparkCursor = 0
    private var skidCooldown = 0f
    private var puffCooldown = 0f
    private var sparkCooldown = 0f

    fun initPool() {
        release()
        val skidBuf = GlbProceduralGeometry.buildSkidQuadGlb()
        repeat(MAX_SKIDS) { idx ->
            loader.createAndUploadAsset(
                skidBuf.duplicate(),
                castShadows = false,
                receiveShadows = false,
                debugName = "skid_$idx"
            ).getOrNull()?.let { asset ->
                skidAssets.add(asset)
                sceneGraph.attachAsset(asset)
                sceneGraph.setTransform(asset.root, 0f, -45f, 0f)
            }
        }
        val puffBuf = GlbProceduralGeometry.buildSmokePuffGlb()
        repeat(MAX_PUFFS) { idx ->
            loader.createAndUploadAsset(
                puffBuf.duplicate(),
                castShadows = false,
                receiveShadows = false,
                debugName = "puff_$idx"
            ).getOrNull()?.let { asset ->
                puffSlots.add(PuffSlot(asset = asset))
                sceneGraph.attachAsset(asset)
                sceneGraph.setTransform(asset.root, 0f, -45f, 0f)
            }
        }
        val sparkBuf = GlbProceduralGeometry.buildSparkQuadGlb()
        repeat(MAX_SPARKS) { idx ->
            loader.createAndUploadAsset(
                sparkBuf.duplicate(),
                castShadows = false,
                receiveShadows = false,
                debugName = "spark_$idx"
            ).getOrNull()?.let { asset ->
                sparkSlots.add(PuffSlot(asset = asset, maxLifeSec = 0.28f))
                sceneGraph.attachAsset(asset)
                sceneGraph.setTransform(asset.root, 0f, -45f, 0f)
            }
        }
    }

    fun update(dt: Float, st: VehiclePhysicsState, spec: VehicleSpec) {
        sparkCooldown -= dt
        if (!st.isOnFoot && st.lastImpactIntensity > 0.24f && sparkCooldown <= 0f && sparkSlots.isNotEmpty()) {
            sparkCooldown = 0.08f
            val baseX = if (st.lastImpactPointX != 0f || st.lastImpactPointZ != 0f) st.lastImpactPointX else st.x
            val baseZ = if (st.lastImpactPointX != 0f || st.lastImpactPointZ != 0f) st.lastImpactPointZ else st.z
            repeat(5) { burstIdx ->
                val s = sparkSlots[sparkCursor % sparkSlots.size]
                sparkCursor = (sparkCursor + 1) % sparkSlots.size
                val spread = (burstIdx - 2) * 0.28f
                s.x = baseX + spread
                s.y = 0.55f + (burstIdx % 3) * 0.14f
                s.z = baseZ + (if (burstIdx % 2 == 0) spread else -spread)
                s.ageSec = 0f
                s.maxLifeSec = 0.26f
            }
        }

        if (st.isOnFoot) {
            updateExistingPuffs(dt)
            updateExistingSparks(dt)
            return
        }

        val yawRad = Math.toRadians(st.yawDeg.toDouble()).toFloat()
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)

        // Rear tire skid marks when drifting or slipping on asphalt
        skidCooldown -= dt
        val onPavedRoad = st.surfaceType == RoadSurfaceType.ASPHALT || st.surfaceType == RoadSurfaceType.WET_ASPHALT
        if (onPavedRoad && st.tireSlipIntensity > 0.22f && skidCooldown <= 0f && skidAssets.size >= 2) {
            skidCooldown = 0.045f
            val rearZ = -spec.halfLength * 0.62f
            val halfTrack = spec.halfWidth * 0.72f
            for (side in floatArrayOf(-halfTrack, halfTrack)) {
                val asset = skidAssets[skidCursor % skidAssets.size]
                skidCursor = (skidCursor + 1) % skidAssets.size
                val wx = st.x + side * cosY + rearZ * sinY
                val wz = st.z - side * sinY + rearZ * cosY
                sceneGraph.setTransform(asset.root, wx, 0.02f, wz, yawDeg = st.yawDeg, scale = 1.0f)
            }
        }

        // Tire drift smoke, off-road dirt dust, or heavy collision hood smoke
        puffCooldown -= dt
        val heavyDamageSmoke = st.damageTier == VehicleDamageTier.HEAVY
        val wantPuff = st.tireSlipIntensity > 0.30f || st.dustIntensity > 0.20f || heavyDamageSmoke
        if (wantPuff && puffCooldown <= 0f && puffSlots.isNotEmpty()) {
            puffCooldown = if (heavyDamageSmoke) 0.09f else 0.07f
            val slot = puffSlots[puffCursor % puffSlots.size]
            puffCursor = (puffCursor + 1) % puffSlots.size

            val localZ = if (heavyDamageSmoke && st.tireSlipIntensity < 0.25f) {
                spec.halfLength * 0.45f
            } else {
                -spec.halfLength * 0.68f
            }
            val localX = if (heavyDamageSmoke && st.tireSlipIntensity < 0.25f) 0f else {
                if (puffCursor % 2 == 0) spec.halfWidth * 0.65f else -spec.halfWidth * 0.65f
            }
            slot.x = st.x + localX * cosY + localZ * sinY
            slot.y = if (heavyDamageSmoke && st.tireSlipIntensity < 0.25f) 0.95f else 0.16f
            slot.z = st.z - localX * sinY + localZ * cosY
            slot.ageSec = 0f
            slot.maxLifeSec = 0.75f
        }

        updateExistingPuffs(dt)
        updateExistingSparks(dt)
    }

    private fun updateExistingPuffs(dt: Float) {
        for (i in puffSlots.indices) {
            val s = puffSlots[i]
            if (s.ageSec < s.maxLifeSec) {
                s.ageSec += dt
                val t = (s.ageSec / s.maxLifeSec).coerceIn(0f, 1f)
                val riseY = s.y + t * 1.15f
                val puffScale = (0.55f + t * 1.45f) * (1f - t * 0.45f)
                sceneGraph.setTransform(s.asset.root, s.x, riseY, s.z, scale = puffScale.coerceAtLeast(0.05f))
            } else if (s.y > -20f) {
                s.y = -45f
                sceneGraph.setTransform(s.asset.root, 0f, -45f, 0f)
            }
        }
    }

    private fun updateExistingSparks(dt: Float) {
        for (i in sparkSlots.indices) {
            val s = sparkSlots[i]
            if (s.ageSec < s.maxLifeSec) {
                s.ageSec += dt
                val t = (s.ageSec / s.maxLifeSec).coerceIn(0f, 1f)
                val arcY = s.y + t * 0.9f - t * t * 1.2f
                val scale = (1.15f - t * 0.8f).coerceAtLeast(0.05f)
                sceneGraph.setTransform(
                    s.asset.root,
                    s.x + (i % 3 - 1) * t * 0.55f,
                    arcY,
                    s.z + ((i + 1) % 3 - 1) * t * 0.55f,
                    yawDeg = (i * 42f + t * 180f) % 360f,
                    scale = scale
                )
            } else if (s.y > -20f) {
                s.y = -45f
                sceneGraph.setTransform(s.asset.root, 0f, -45f, 0f)
            }
        }
    }

    fun resetVisuals() {
        for (asset in skidAssets) {
            sceneGraph.setTransform(asset.root, 0f, -45f, 0f)
        }
        for (s in puffSlots) {
            s.ageSec = 99f
            s.y = -45f
            sceneGraph.setTransform(s.asset.root, 0f, -45f, 0f)
        }
        for (s in sparkSlots) {
            s.ageSec = 99f
            s.y = -45f
            sceneGraph.setTransform(s.asset.root, 0f, -45f, 0f)
        }
    }

    fun release() {
        skidAssets.forEach {
            sceneGraph.detachAsset(it)
            loader.destroyAsset(it)
        }
        skidAssets.clear()
        puffSlots.forEach {
            sceneGraph.detachAsset(it.asset)
            loader.destroyAsset(it.asset)
        }
        puffSlots.clear()
        sparkSlots.forEach {
            sceneGraph.detachAsset(it.asset)
            loader.destroyAsset(it.asset)
        }
        sparkSlots.clear()
    }
}
