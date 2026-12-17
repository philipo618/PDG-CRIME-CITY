package com.example.game.rendering

import android.util.Log
import com.example.game.vehicle.PaintColorOption
import com.example.game.vehicle.PaintFinish
import com.example.game.vehicle.VehicleCustomizationCatalog
import com.example.game.vehicle.VehicleSpec
import com.google.android.filament.Colors
import com.google.android.filament.MaterialInstance
import com.google.android.filament.gltfio.FilamentAsset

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
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
        for (mi in materials) {
            safeSetColor(mi, "baseColorFactor", color.r, color.g, color.b, 1.0f)
            safeSetFloat(mi, "metallicFactor", finish.metallic)
            safeSetFloat(mi, "roughnessFactor", finish.roughness)
        }
    }

    fun applyAiTrafficVariation(asset: FilamentAsset, agentId: String) {
        val (color, finish) = VehicleCustomizationCatalog.deterministicAiAppearance(agentId)
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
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

    fun updateVehicleEmissiveLamps(
        asset: FilamentAsset,
        headlightsOn: Boolean,
        braking: Boolean,
        reversing: Boolean,
        leftSignalBlinkOn: Boolean,
        rightSignalBlinkOn: Boolean
    ) {
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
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
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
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

    fun applyBuildingTint(asset: FilamentAsset, r: Float, g: Float, b: Float) {
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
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

    fun updateCityArchitectureLighting(
        assets: List<FilamentAsset>,
        timeOfDay: com.example.data.local.TimeOfDay
    ) {
        val isNight = timeOfDay == com.example.data.local.TimeOfDay.NIGHT
        val isSunset = timeOfDay == com.example.data.local.TimeOfDay.SUNSET
        for (asset in assets) {
            val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: continue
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
        val isNight = timeOfDay == com.example.data.local.TimeOfDay.NIGHT
        val isSunset = timeOfDay == com.example.data.local.TimeOfDay.SUNSET
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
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
