package com.example.game.rendering

import android.util.Log
import com.example.game.vehicle.PaintColorOption
import com.example.game.vehicle.PaintFinish
import com.example.game.vehicle.VehicleCustomizationCatalog
import com.example.game.vehicle.VehicleSpec
import com.example.utils.BuildingArchetype
import com.google.android.filament.Colors
import com.google.android.filament.MaterialInstance
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance

/**
 * Safely applies custom vehicle paint colors, PBR material finishes (Metallic/Gloss/Matte/Pearl),
 * proportional damage patina, and emissive vehicle lamp states across Filament MaterialInstances
 * without modifying original GLB binaries on disk or overwriting glass/tire/chrome parts.
 */
object VehicleMaterialStyler {
    private const val TAG = "PDG_MAT_STYLER"

    private val excludedKeywords = listOf(
        "glass", "lens", "tyre", "tire", "tread", "sidewall",
        "chrome", "alu", "steel", "carbon", "trim", "seat",
        "frit", "interior", "led", "projector", "reflector",
        "brake", "disc", "caliper", "grille", "emblem", "plate"
    )

    fun isBodyPaintMaterialName(materialName: String?, assetHasNamedPaint: Boolean): Boolean {
        val name = materialName?.trim().orEmpty()
        if (name.isEmpty()) {
            return !assetHasNamedPaint
        }
        val lower = name.lowercase()
        if (lower.startsWith("paint") || lower.contains("carpaint") || lower.contains("body_paint")) {
            return true
        }
        if (excludedKeywords.any { lower.contains(it) }) {
            return false
        }
        return !assetHasNamedPaint && (lower.contains("body") || lower.contains("chassis"))
    }

    fun applyPaintAndFinish(
        asset: FilamentAsset,
        spec: VehicleSpec,
        color: PaintColorOption,
        finish: PaintFinish,
        healthPercent: Float = 100f
    ) {
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
        val hasNamedPaint = materials.any { mi ->
            val n = mi.name.orEmpty().lowercase()
            n.startsWith("paint") || n.contains("carpaint")
        }

        // Subtle wear darkening & matte roughening when vehicle takes moderate/heavy damage
        val wear = ((100f - healthPercent) / 100f).coerceIn(0f, 1f)
        val shadeScale = 1f - wear * 0.24f
        val effectiveRoughness = (finish.roughness + wear * 0.32f).coerceIn(0.05f, 0.95f)
        val effectiveMetallic = (finish.metallic * (1f - wear * 0.30f)).coerceIn(0f, 1f)
        val effectiveClearCoat = (finish.clearCoat * (1f - wear * 0.55f)).coerceIn(0f, 1f)

        // Single-material UV-textured GLBs (angkot-minivan, black-suv) blend paint softly to preserve windows/wheels
        val isSingleMeshUvVehicle = !spec.hasRiggedWheels

        for (mi in materials) {
            if (!isBodyPaintMaterialName(mi.name, hasNamedPaint)) continue

            val r: Float
            val g: Float
            val b: Float
            if (isSingleMeshUvVehicle && !hasNamedPaint) {
                val blend = 0.42f
                r = ((1f - blend) + blend * color.r) * shadeScale
                g = ((1f - blend) + blend * color.g) * shadeScale
                b = ((1f - blend) + blend * color.b) * shadeScale
            } else {
                r = color.r * shadeScale
                g = color.g * shadeScale
                b = color.b * shadeScale
            }

            safeSetColor(mi, "baseColorFactor", r, g, b, 1.0f)
            safeSetFloat(mi, "metallicFactor", effectiveMetallic)
            safeSetFloat(mi, "roughnessFactor", effectiveRoughness)
            safeSetFloat(mi, "clearCoatFactor", effectiveClearCoat)
            safeSetFloat(mi, "clearCoatRoughnessFactor", finish.clearCoatRoughness)
        }
    }

    fun applyProceduralAccessoryPaint(
        asset: FilamentAsset,
        color: PaintColorOption,
        finish: PaintFinish
    ) {
        applyProceduralAccessoryPaint(asset.instance, color, finish)
    }

    fun applyProceduralAccessoryPaint(
        instance: FilamentInstance,
        color: PaintColorOption,
        finish: PaintFinish
    ) {
        val materials = runCatching { instance.materialInstances }.getOrNull() ?: return
        for (mi in materials) {
            safeSetColor(mi, "baseColorFactor", color.r, color.g, color.b, 1.0f)
            safeSetFloat(mi, "metallicFactor", finish.metallic)
            safeSetFloat(mi, "roughnessFactor", finish.roughness)
        }
    }

    fun applyAiTrafficVariation(asset: FilamentAsset, agentId: String) {
        applyAiTrafficVariation(asset.instance, agentId)
    }

    fun applyAiTrafficVariation(instance: FilamentInstance, agentId: String) {
        val (color, finish) = VehicleCustomizationCatalog.deterministicAiAppearance(agentId)
        val materials = runCatching { instance.materialInstances }.getOrNull() ?: return
        val hasNamedPaint = materials.any { mi ->
            mi.name.orEmpty().lowercase().startsWith("paint")
        }

        for (mi in materials) {
            if (!isBodyPaintMaterialName(mi.name, hasNamedPaint)) continue
            if (hasNamedPaint) {
                safeSetColor(mi, "baseColorFactor", color.r, color.g, color.b, 1.0f)
                safeSetFloat(mi, "metallicFactor", finish.metallic)
                safeSetFloat(mi, "roughnessFactor", finish.roughness)
            } else {
                val blend = 0.45f
                safeSetColor(
                    mi,
                    "baseColorFactor",
                    (1f - blend) + blend * color.r,
                    (1f - blend) + blend * color.g,
                    (1f - blend) + blend * color.b,
                    1.0f
                )
                safeSetFloat(mi, "metallicFactor", finish.metallic)
                safeSetFloat(mi, "roughnessFactor", finish.roughness)
            }
        }
    }

    fun applyArchitectureVariantTint(
        instance: FilamentInstance,
        archetype: BuildingArchetype,
        variant: Int
    ) {
        val materials = runCatching { instance.materialInstances }.getOrNull() ?: return
        val v = variant.coerceAtLeast(0)
        val facadeTint: FloatArray? = when (archetype) {
            BuildingArchetype.SKYSCRAPER_GLASS -> when (v % 3) {
                0 -> floatArrayOf(0.56f, 0.62f, 0.69f)
                1 -> floatArrayOf(0.42f, 0.49f, 0.58f)
                else -> floatArrayOf(0.72f, 0.66f, 0.58f)
            }
            BuildingArchetype.HIGHRISE_TOWER -> when (v % 3) {
                0 -> floatArrayOf(0.76f, 0.66f, 0.54f)
                1 -> floatArrayOf(0.50f, 0.56f, 0.64f)
                else -> floatArrayOf(0.72f, 0.50f, 0.36f)
            }
            BuildingArchetype.OFFICE_MIDRISE -> when (v % 3) {
                0 -> floatArrayOf(0.76f, 0.72f, 0.64f)
                1 -> floatArrayOf(0.58f, 0.66f, 0.74f)
                else -> floatArrayOf(0.74f, 0.58f, 0.44f)
            }
            BuildingArchetype.APARTMENT_BLOCK -> when (v % 4) {
                0 -> floatArrayOf(0.84f, 0.65f, 0.46f)
                1 -> floatArrayOf(0.82f, 0.46f, 0.34f)
                2 -> floatArrayOf(0.76f, 0.71f, 0.60f)
                else -> floatArrayOf(0.54f, 0.70f, 0.64f)
            }
            BuildingArchetype.RESIDENTIAL_HOUSE -> when (v % 4) {
                0 -> floatArrayOf(0.84f, 0.73f, 0.56f)
                1 -> floatArrayOf(0.68f, 0.78f, 0.72f)
                2 -> floatArrayOf(0.82f, 0.64f, 0.52f)
                else -> floatArrayOf(0.80f, 0.76f, 0.68f)
            }
            BuildingArchetype.HOTEL_TOWER -> if (v % 2 == 0) floatArrayOf(0.78f, 0.73f, 0.64f) else floatArrayOf(0.72f, 0.66f, 0.58f)
            BuildingArchetype.COMMERCIAL_PLAZA -> if (v % 2 == 0) floatArrayOf(0.72f, 0.66f, 0.58f) else floatArrayOf(0.56f, 0.63f, 0.70f)
            else -> null
        }
        val roofTint: FloatArray? = when (archetype) {
            BuildingArchetype.RESIDENTIAL_HOUSE -> when (v % 3) {
                0 -> floatArrayOf(0.68f, 0.28f, 0.19f)
                1 -> floatArrayOf(0.18f, 0.44f, 0.34f)
                else -> floatArrayOf(0.22f, 0.34f, 0.50f)
            }
            BuildingArchetype.WAREHOUSE_PORT -> if (v % 2 == 0) floatArrayOf(0.38f, 0.45f, 0.52f) else floatArrayOf(0.50f, 0.42f, 0.35f)
            else -> null
        }
        val accentTint: FloatArray? = when (archetype) {
            BuildingArchetype.SHOPPING_MALL -> when (v % 3) {
                0 -> floatArrayOf(0.88f, 0.28f, 0.18f)
                1 -> floatArrayOf(0.08f, 0.54f, 0.76f)
                else -> floatArrayOf(0.86f, 0.64f, 0.12f)
            }
            BuildingArchetype.SUPERMARKET -> if (v % 2 == 0) floatArrayOf(0.10f, 0.58f, 0.32f) else floatArrayOf(0.84f, 0.50f, 0.10f)
            BuildingArchetype.HOTEL_TOWER -> if (v % 2 == 0) floatArrayOf(0.0f, 0.58f, 0.70f) else floatArrayOf(0.82f, 0.60f, 0.18f)
            BuildingArchetype.RESTAURANT_BISTRO -> if (v % 2 == 0) floatArrayOf(0.84f, 0.22f, 0.18f) else floatArrayOf(0.12f, 0.56f, 0.36f)
            else -> null
        }
        for (mi in materials) {
            val lower = mi.name?.lowercase().orEmpty()
            when {
                lower == "arch_facade" && facadeTint != null ->
                    safeSetColor(mi, "baseColorFactor", facadeTint[0], facadeTint[1], facadeTint[2], 1.0f)
                (lower == "arch_roof" || (archetype == BuildingArchetype.WAREHOUSE_PORT && lower == "arch_steel")) && roofTint != null ->
                    safeSetColor(mi, "baseColorFactor", roofTint[0], roofTint[1], roofTint[2], 1.0f)
                (lower == "arch_signage" || lower == "arch_canopy" || lower == "arch_trim") && accentTint != null ->
                    safeSetColor(mi, "baseColorFactor", accentTint[0], accentTint[1], accentTint[2], 1.0f)
            }
        }
    }

    fun updateVehicleEmissiveLamps(
        asset: FilamentAsset,
        headlightsOn: Boolean,
        braking: Boolean,
        reversing: Boolean,
        leftSignalBlinkOn: Boolean,
        rightSignalBlinkOn: Boolean
    ) {
        updateVehicleEmissiveLamps(
            instance = asset.instance,
            headlightsOn = headlightsOn,
            braking = braking,
            reversing = reversing,
            leftSignalBlinkOn = leftSignalBlinkOn,
            rightSignalBlinkOn = rightSignalBlinkOn
        )
    }

    fun updateVehicleEmissiveLamps(
        instance: FilamentInstance,
        headlightsOn: Boolean,
        braking: Boolean,
        reversing: Boolean,
        leftSignalBlinkOn: Boolean,
        rightSignalBlinkOn: Boolean
    ) {
        val materials = runCatching { instance.materialInstances }.getOrNull() ?: return
        for (mi in materials) {
            val name = mi.name?.trim().orEmpty()
            when {
                name.equals("Projector", ignoreCase = true) ||
                    name.equals("LED", ignoreCase = true) ||
                    name.equals("Reflector", ignoreCase = true) -> {
                    val lvl = if (headlightsOn) 2.2f else 0.12f
                    safeSetVec3(mi, "emissiveFactor", lvl, lvl * 0.96f, lvl * 0.88f)
                }
                name.equals("LED_Red", ignoreCase = true) -> {
                    val tailIntensity = when {
                        braking -> 2.8f
                        headlightsOn -> 0.85f
                        else -> 0.15f
                    }
                    val signalAmber = if (leftSignalBlinkOn || rightSignalBlinkOn) 0.45f else 0f
                    val revWhite = if (reversing) 0.8f else 0f
                    safeSetVec3(
                        mi,
                        "emissiveFactor",
                        tailIntensity + signalAmber + revWhite,
                        signalAmber * 0.65f + revWhite,
                        revWhite
                    )
                }
            }
        }
    }

    fun updateTrafficSignalLens(
        asset: FilamentAsset,
        phase: com.example.game.world.TrafficSignalPhase
    ) {
        updateTrafficSignalLens(listOf(asset.instance), phase)
    }

    fun updateTrafficSignalLens(
        instances: List<FilamentInstance>,
        phase: com.example.game.world.TrafficSignalPhase
    ) {
        for (inst in instances) {
            val materials = runCatching { inst.materialInstances }.getOrNull() ?: continue
            for (mi in materials) {
                val lower = mi.name?.lowercase().orEmpty()
                when {
                    lower.contains("lens_green") -> {
                        val on = phase == com.example.game.world.TrafficSignalPhase.GREEN_NS ||
                            phase == com.example.game.world.TrafficSignalPhase.GREEN_EW
                        safeSetVec3(mi, "emissiveFactor", 0f, if (on) 2.4f else 0.08f, 0f)
                    }
                    lower.contains("lens_yellow") -> {
                        val on = phase == com.example.game.world.TrafficSignalPhase.YELLOW
                        safeSetVec3(mi, "emissiveFactor", if (on) 2.4f else 0.08f, if (on) 1.75f else 0.05f, 0f)
                    }
                    lower.contains("lens_red") -> {
                        val on = phase == com.example.game.world.TrafficSignalPhase.GREEN_EW
                        safeSetVec3(mi, "emissiveFactor", if (on) 2.4f else 0.08f, 0f, 0f)
                    }
                }
            }
        }
    }

    fun applyBuildingTint(asset: FilamentAsset, r: Float, g: Float, b: Float) {
        applyBuildingTint(listOf(asset.instance), r, g, b)
    }

    fun applyBuildingTint(instances: List<FilamentInstance>, r: Float, g: Float, b: Float) {
        for (inst in instances) {
            val materials = runCatching { inst.materialInstances }.getOrNull() ?: continue
            for (mi in materials) {
                val lower = mi.name?.lowercase().orEmpty()
                if (lower.contains("glass") || lower.contains("window") || lower.contains("roof")) continue
                val blend = 0.52f
                safeSetColor(
                    mi,
                    "baseColorFactor",
                    (1f - blend) + blend * r,
                    (1f - blend) + blend * g,
                    (1f - blend) + blend * b,
                    1.0f
                )
            }
        }
    }

    fun updateCityArchitectureLighting(
        assets: List<FilamentAsset>,
        timeOfDay: com.example.data.local.TimeOfDay
    ) {
        updateCityArchitectureLightingInstances(assets.map { it.instance }, timeOfDay)
    }

    fun updateCityArchitectureLightingInstances(
        instances: List<FilamentInstance>,
        timeOfDay: com.example.data.local.TimeOfDay
    ) {
        val isNight = timeOfDay == com.example.data.local.TimeOfDay.NIGHT
        val isSunset = timeOfDay == com.example.data.local.TimeOfDay.SUNSET
        for (inst in instances) {
            val materials = runCatching { inst.materialInstances }.getOrNull() ?: continue
            for (mi in materials) {
                val lower = mi.name?.lowercase().orEmpty()
                when {
                    lower.contains("arch_window_glass") -> {
                        when {
                            isNight -> safeSetVec3(mi, "emissiveFactor", 0.92f, 0.72f, 0.36f)
                            isSunset -> safeSetVec3(mi, "emissiveFactor", 0.42f, 0.30f, 0.16f)
                            else -> safeSetVec3(mi, "emissiveFactor", 0.05f, 0.08f, 0.12f)
                        }
                    }
                    lower.contains("arch_beacon_red") -> {
                        val pulse = if (isNight) 3.4f else if (isSunset) 2.2f else 0.9f
                        safeSetVec3(mi, "emissiveFactor", pulse, pulse * 0.12f, pulse * 0.12f)
                    }
                    lower.contains("arch_signage") -> {
                        val mult = if (isNight) 0.72f else if (isSunset) 0.36f else 0.12f
                        safeSetVec3(mi, "emissiveFactor", mult, mult * 0.85f, mult * 0.65f)
                    }
                }
            }
        }
    }

    fun updateStreetLightsGlow(
        asset: FilamentAsset,
        timeOfDay: com.example.data.local.TimeOfDay
    ) {
        updateStreetLightsGlow(listOf(asset.instance), timeOfDay)
    }

    fun updateStreetLightsGlow(
        instances: List<FilamentInstance>,
        timeOfDay: com.example.data.local.TimeOfDay
    ) {
        val isNight = timeOfDay == com.example.data.local.TimeOfDay.NIGHT
        val isSunset = timeOfDay == com.example.data.local.TimeOfDay.SUNSET
        for (inst in instances) {
            val materials = runCatching { inst.materialInstances }.getOrNull() ?: continue
            for (mi in materials) {
                val lower = mi.name?.lowercase().orEmpty()
                if (lower.contains("light") || lower.contains("lamp") || lower.contains("bulb") ||
                    lower.contains("glass") || lower.contains("emit")
                ) {
                    when {
                        isNight -> safeSetVec3(mi, "emissiveFactor", 2.8f, 2.3f, 1.45f)
                        isSunset -> safeSetVec3(mi, "emissiveFactor", 1.5f, 1.15f, 0.65f)
                        else -> safeSetVec3(mi, "emissiveFactor", 0.08f, 0.08f, 0.06f)
                    }
                }
            }
        }
    }

    private fun safeSetColor(mi: MaterialInstance, param: String, r: Float, g: Float, b: Float, a: Float) {
        try {
            if (mi.material.hasParameter(param)) {
                mi.setParameter(param, Colors.RgbaType.SRGB, r, g, b, a)
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Skip color param $param on ${mi.name}: ${t.message}")
        }
    }

    private fun safeSetFloat(mi: MaterialInstance, param: String, value: Float) {
        try {
            if (mi.material.hasParameter(param)) {
                mi.setParameter(param, value)
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Skip float param $param on ${mi.name}: ${t.message}")
        }
    }

    private fun safeSetVec3(mi: MaterialInstance, param: String, x: Float, y: Float, z: Float) {
        try {
            if (mi.material.hasParameter(param)) {
                mi.setParameter(param, x, y, z)
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Skip vec3 param $param on ${mi.name}: ${t.message}")
        }
    }
}
