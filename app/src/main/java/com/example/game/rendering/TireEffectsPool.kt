package com.example.game.rendering

import com.example.data.local.WeatherMode
import com.example.game.physics.RoadSurfaceType
import com.example.game.physics.VehicleDamageTier
import com.example.game.physics.VehiclePhysicsState
import com.example.game.scene.SceneGraphManager
import com.example.game.vehicle.VehicleSpec
import com.example.utils.GlbProceduralGeometry
import com.example.utils.VfxTexturePack
import com.google.android.filament.gltfio.FilamentInstance
import kotlin.math.cos
import kotlin.math.sin

private data class PuffSlot(
    val instance: FilamentInstance,
    var x: Float = 0f,
    var y: Float = -45f,
    var z: Float = 0f,
    var ageSec: Float = 99f,
    var maxLifeSec: Float = 0.75f
)

private data class RainSlot(
    val instance: FilamentInstance,
    val offsetX: Float,
    val offsetZ: Float,
    var y: Float,
    val fallSpeed: Float
)

/**
 * Fixed ring-buffer particle pool for textured tire skid/scorch marks, billboarded drift/dust/damage
 * smoke puffs, impact sparks, nitro exhaust flames, heavy-damage hood fire, and rain curtains.
 * Zero per-frame allocations (backed by shared Filament instanced assets).
 */
class TireEffectsPool(
    private val loader: GlbAssetLoader,
    private val sceneGraph: SceneGraphManager
) {
    companion object {
        private const val MAX_SKIDS = 36
        private const val MAX_PUFFS = 18
        private const val MAX_SPARKS = 14
        private const val MAX_NITRO_FLAMES = 8
        private const val MAX_HOOD_FIRE = 6
        private const val MAX_RAIN = 18
    }

    private var skidInstanced: InstancedGlbResult? = null
    private var puffInstanced: InstancedGlbResult? = null
    private var sparkInstanced: InstancedGlbResult? = null
    private var nitroInstanced: InstancedGlbResult? = null
    private var fireInstanced: InstancedGlbResult? = null
    private var rainInstanced: InstancedGlbResult? = null

    private val skidInstances = ArrayList<FilamentInstance>(MAX_SKIDS)
    private val puffSlots = ArrayList<PuffSlot>(MAX_PUFFS)
    private val sparkSlots = ArrayList<PuffSlot>(MAX_SPARKS)
    private val nitroSlots = ArrayList<PuffSlot>(MAX_NITRO_FLAMES)
    private val fireSlots = ArrayList<PuffSlot>(MAX_HOOD_FIRE)
    private val rainSlots = ArrayList<RainSlot>(MAX_RAIN)

    private var skidCursor = 0
    private var puffCursor = 0
    private var sparkCursor = 0
    private var nitroCursor = 0
    private var fireCursor = 0

    private var skidCooldown = 0f
    private var puffCooldown = 0f
    private var sparkCooldown = 0f
    private var nitroCooldown = 0f
    private var fireCooldown = 0f
    private var rainWasActive = false

    fun initPool(vfxTextures: VfxTexturePack? = null) {
        release()
        loader.createInstancedAsset(
            buffer = GlbProceduralGeometry.buildSkidQuadGlb(pngBytes = vfxTextures?.tireScorchPng),
            count = MAX_SKIDS,
            castShadows = false,
            receiveShadows = false,
            debugName = "skid_pool"
        ).getOrNull()?.let { res ->
            skidInstanced = res
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            res.instances.forEach { inst ->
                skidInstances.add(inst)
                sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
            }
        }

        loader.createInstancedAsset(
            buffer = GlbProceduralGeometry.buildSmokePuffGlb(pngBytes = vfxTextures?.smokePuffPng),
            count = MAX_PUFFS,
            castShadows = false,
            receiveShadows = false,
            debugName = "puff_pool"
        ).getOrNull()?.let { res ->
            puffInstanced = res
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            res.instances.forEach { inst ->
                puffSlots.add(PuffSlot(instance = inst))
                sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
            }
        }

        loader.createInstancedAsset(
            buffer = GlbProceduralGeometry.buildSparkQuadGlb(pngBytes = vfxTextures?.impactSparkPng),
            count = MAX_SPARKS,
            castShadows = false,
            receiveShadows = false,
            debugName = "spark_pool"
        ).getOrNull()?.let { res ->
            sparkInstanced = res
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            res.instances.forEach { inst ->
                sparkSlots.add(PuffSlot(instance = inst, maxLifeSec = 0.28f))
                sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
            }
        }

        loader.createInstancedAsset(
            buffer = GlbProceduralGeometry.buildFlameBillboardGlb(
                halfW = 0.22f,
                halfH = 0.32f,
                baseColor = floatArrayOf(0.45f, 0.90f, 1.0f, 0.94f),
                emissiveColor = floatArrayOf(1.1f, 2.3f, 3.0f),
                pngBytes = vfxTextures?.nitroFlamePng
            ),
            count = MAX_NITRO_FLAMES,
            castShadows = false,
            receiveShadows = false,
            debugName = "nitro_flame_pool"
        ).getOrNull()?.let { res ->
            nitroInstanced = res
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            res.instances.forEach { inst ->
                nitroSlots.add(PuffSlot(instance = inst, maxLifeSec = 0.16f))
                sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
            }
        }

        loader.createInstancedAsset(
            buffer = GlbProceduralGeometry.buildFlameBillboardGlb(
                halfW = 0.34f,
                halfH = 0.42f,
                baseColor = floatArrayOf(1.0f, 0.62f, 0.18f, 0.92f),
                emissiveColor = floatArrayOf(2.6f, 1.15f, 0.18f),
                pngBytes = vfxTextures?.hoodFirePng
            ),
            count = MAX_HOOD_FIRE,
            castShadows = false,
            receiveShadows = false,
            debugName = "hood_fire_pool"
        ).getOrNull()?.let { res ->
            fireInstanced = res
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            res.instances.forEach { inst ->
                fireSlots.add(PuffSlot(instance = inst, maxLifeSec = 0.38f))
                sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
            }
        }

        loader.createInstancedAsset(
            buffer = GlbProceduralGeometry.buildRainCurtainGlb(pngBytes = vfxTextures?.rainSheetPng),
            count = MAX_RAIN,
            castShadows = false,
            receiveShadows = false,
            debugName = "rain_pool"
        ).getOrNull()?.let { res ->
            rainInstanced = res
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            res.instances.forEachIndexed { idx, inst ->
                val ringDist = 5.5f + (idx % 3) * 5.2f
                val angle = (idx.toFloat() / MAX_RAIN.toFloat()) * (Math.PI * 2.0)
                rainSlots.add(
                    RainSlot(
                        instance = inst,
                        offsetX = (cos(angle) * ringDist).toFloat(),
                        offsetZ = (sin(angle) * ringDist).toFloat(),
                        y = (idx % 6) * 2.2f,
                        fallSpeed = 16.5f + (idx % 4) * 2.2f
                    )
                )
                sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
            }
        }
    }

    fun update(
        dt: Float,
        st: VehiclePhysicsState,
        spec: VehicleSpec,
        weatherMode: WeatherMode = WeatherMode.CLEAR
    ) {
        val focusX = if (st.isOnFoot) st.charX else st.x
        val focusZ = if (st.isOnFoot) st.charZ else st.z
        val billboardYaw = if (st.isOnFoot) st.charYawDeg else st.yawDeg

        updateRainCurtains(dt, weatherMode, focusX, focusZ, billboardYaw)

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
            updateExistingPuffs(dt, billboardYaw)
            updateExistingSparks(dt, billboardYaw)
            updateExistingBillboards(dt, nitroSlots, billboardYaw, riseSpeed = 0.6f, baseScale = 0.7f)
            updateExistingBillboards(dt, fireSlots, billboardYaw, riseSpeed = 1.4f, baseScale = 0.85f)
            return
        }

        val yawRad = Math.toRadians(st.yawDeg.toDouble()).toFloat()
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)

        // Rear tire skid marks when drifting or slipping on asphalt
        skidCooldown -= dt
        val onPavedRoad = st.surfaceType == RoadSurfaceType.ASPHALT || st.surfaceType == RoadSurfaceType.WET_ASPHALT
        if (onPavedRoad && st.tireSlipIntensity > 0.22f && skidCooldown <= 0f && skidInstances.size >= 2) {
            skidCooldown = 0.045f
            val rearZ = -spec.halfLength * 0.62f
            val halfTrack = spec.halfWidth * 0.72f
            for (side in floatArrayOf(-halfTrack, halfTrack)) {
                val inst = skidInstances[skidCursor % skidInstances.size]
                skidCursor = (skidCursor + 1) % skidInstances.size
                val wx = st.x + side * cosY + rearZ * sinY
                val wz = st.z - side * sinY + rearZ * cosY
                sceneGraph.setTransform(inst.root, wx, 0.02f, wz, yawDeg = st.yawDeg, scale = 1.0f)
            }
        }

        // Tire drift smoke, off-road dirt dust, or heavy collision hood smoke
        puffCooldown -= dt
        val heavyDamageSmoke = st.damageTier == VehicleDamageTier.HEAVY
        val wantPuff = st.tireSlipIntensity > 0.30f || st.dustIntensity > 0.20f || heavyDamageSmoke
        if (wantPuff && puffCooldown <= 0f && puffSlots.isNotEmpty()) {
            puffCooldown = if (heavyDamageSmoke) 0.08f else 0.065f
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
            slot.y = if (heavyDamageSmoke && st.tireSlipIntensity < 0.25f) 0.95f else 0.18f
            slot.z = st.z - localX * sinY + localZ * cosY
            slot.ageSec = 0f
            slot.maxLifeSec = 0.78f
        }

        // Twin exhaust nitro flames
        nitroCooldown -= dt
        if (st.isNitroActive && nitroCooldown <= 0f && nitroSlots.isNotEmpty()) {
            nitroCooldown = 0.035f
            val exhaustZ = -spec.halfLength * 1.03f
            val exhaustTrack = spec.halfWidth * 0.36f
            for (side in floatArrayOf(-exhaustTrack, exhaustTrack)) {
                val n = nitroSlots[nitroCursor % nitroSlots.size]
                nitroCursor = (nitroCursor + 1) % nitroSlots.size
                n.x = st.x + side * cosY + exhaustZ * sinY
                n.y = 0.34f
                n.z = st.z - side * sinY + exhaustZ * cosY
                n.ageSec = 0f
                n.maxLifeSec = 0.15f
            }
        }

        // Engine-bay fire on heavy damage
        fireCooldown -= dt
        if (heavyDamageSmoke && fireCooldown <= 0f && fireSlots.isNotEmpty()) {
            fireCooldown = 0.09f
            val f = fireSlots[fireCursor % fireSlots.size]
            fireCursor = (fireCursor + 1) % fireSlots.size
            val hoodZ = spec.halfLength * 0.44f
            val jitterX = ((fireCursor % 3) - 1) * 0.16f
            f.x = st.x + jitterX * cosY + hoodZ * sinY
            f.y = 0.88f
            f.z = st.z - jitterX * sinY + hoodZ * cosY
            f.ageSec = 0f
            f.maxLifeSec = 0.34f
        }

        updateExistingPuffs(dt, billboardYaw)
        updateExistingSparks(dt, billboardYaw)
        updateExistingBillboards(dt, nitroSlots, billboardYaw, riseSpeed = 0.45f, baseScale = 0.85f)
        updateExistingBillboards(dt, fireSlots, billboardYaw, riseSpeed = 1.45f, baseScale = 0.92f)
    }

    private fun updateRainCurtains(
        dt: Float,
        weatherMode: WeatherMode,
        focusX: Float,
        focusZ: Float,
        yawDeg: Float
    ) {
        val active = weatherMode == WeatherMode.LIGHT_RAIN && rainSlots.isNotEmpty()
        if (!active) {
            if (rainWasActive) {
                rainWasActive = false
                for (r in rainSlots) {
                    sceneGraph.setTransform(r.instance.root, 0f, -45f, 0f)
                }
            }
            return
        }
        rainWasActive = true
        for (i in rainSlots.indices) {
            val r = rainSlots[i]
            r.y -= r.fallSpeed * dt
            if (r.y < 0.5f) {
                r.y += 12.5f
            }
            sceneGraph.setTransform(
                entity = r.instance.root,
                x = focusX + r.offsetX,
                y = r.y,
                z = focusZ + r.offsetZ,
                yawDeg = (yawDeg + (i % 3 - 1) * 28f),
                scale = 1.0f
            )
        }
    }

    private fun updateExistingPuffs(dt: Float, billboardYaw: Float) {
        for (i in puffSlots.indices) {
            val s = puffSlots[i]
            if (s.ageSec < s.maxLifeSec) {
                s.ageSec += dt
                val t = (s.ageSec / s.maxLifeSec).coerceIn(0f, 1f)
                val riseY = s.y + t * 1.25f
                val puffScale = (0.62f + t * 1.55f) * (1f - t * 0.42f)
                sceneGraph.setTransform(
                    entity = s.instance.root,
                    x = s.x,
                    y = riseY,
                    z = s.z,
                    yawDeg = billboardYaw,
                    scale = puffScale.coerceAtLeast(0.05f)
                )
            } else if (s.y > -20f) {
                s.y = -45f
                sceneGraph.setTransform(s.instance.root, 0f, -45f, 0f)
            }
        }
    }

    private fun updateExistingSparks(dt: Float, billboardYaw: Float) {
        for (i in sparkSlots.indices) {
            val s = sparkSlots[i]
            if (s.ageSec < s.maxLifeSec) {
                s.ageSec += dt
                val t = (s.ageSec / s.maxLifeSec).coerceIn(0f, 1f)
                val arcY = s.y + t * 0.9f - t * t * 1.2f
                val scale = (1.15f - t * 0.8f).coerceAtLeast(0.05f)
                sceneGraph.setTransform(
                    s.instance.root,
                    s.x + (i % 3 - 1) * t * 0.55f,
                    arcY,
                    s.z + ((i + 1) % 3 - 1) * t * 0.55f,
                    yawDeg = (billboardYaw + (i % 2) * 35f) % 360f,
                    scale = scale
                )
            } else if (s.y > -20f) {
                s.y = -45f
                sceneGraph.setTransform(s.instance.root, 0f, -45f, 0f)
            }
        }
    }

    private fun updateExistingBillboards(
        dt: Float,
        slots: List<PuffSlot>,
        billboardYaw: Float,
        riseSpeed: Float,
        baseScale: Float
    ) {
        for (i in slots.indices) {
            val s = slots[i]
            if (s.ageSec < s.maxLifeSec) {
                s.ageSec += dt
                val t = (s.ageSec / s.maxLifeSec).coerceIn(0f, 1f)
                val yNow = s.y + t * riseSpeed
                val scale = (baseScale * (1.05f - t * 0.55f)).coerceAtLeast(0.08f)
                sceneGraph.setTransform(
                    entity = s.instance.root,
                    x = s.x,
                    y = yNow,
                    z = s.z,
                    yawDeg = (billboardYaw + (i % 2) * 24f) % 360f,
                    scale = scale
                )
            } else if (s.y > -20f) {
                s.y = -45f
                sceneGraph.setTransform(s.instance.root, 0f, -45f, 0f)
            }
        }
    }

    fun resetVisuals() {
        for (inst in skidInstances) {
            sceneGraph.setTransform(inst.root, 0f, -45f, 0f)
        }
        for (s in puffSlots + sparkSlots + nitroSlots + fireSlots) {
            s.ageSec = 99f
            s.y = -45f
            sceneGraph.setTransform(s.instance.root, 0f, -45f, 0f)
        }
        for (r in rainSlots) {
            sceneGraph.setTransform(r.instance.root, 0f, -45f, 0f)
        }
        rainWasActive = false
    }

    fun release() {
        skidInstances.clear()
        puffSlots.clear()
        sparkSlots.clear()
        nitroSlots.clear()
        fireSlots.clear()
        rainSlots.clear()
        listOfNotNull(skidInstanced, puffInstanced, sparkInstanced, nitroInstanced, fireInstanced, rainInstanced).forEach {
            sceneGraph.detachInstancedAsset(it.asset, it.instances)
            loader.destroyAsset(it.asset)
        }
        skidInstanced = null
        puffInstanced = null
        sparkInstanced = null
        nitroInstanced = null
        fireInstanced = null
        rainInstanced = null
    }
}
