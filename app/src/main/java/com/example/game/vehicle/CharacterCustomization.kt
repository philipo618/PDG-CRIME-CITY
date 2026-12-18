package com.example.game.vehicle

import android.util.Log
import androidx.compose.runtime.Immutable
import com.google.android.filament.Colors
import com.google.android.filament.MaterialInstance
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance

@Immutable
enum class CharacterOutfit(
    val id: String,
    val labelEn: String,
    val labelSw: String,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val pantsR: Float,
    val pantsG: Float,
    val pantsB: Float,
    val sneakerR: Float,
    val sneakerG: Float,
    val sneakerB: Float,
    val showsTanzaniaBadge: Boolean = true
) {
    TANZANIA_PRIDE(
        id = "tanzania_pride",
        labelEn = "Tanzania Pride",
        labelSw = "Uzalendo Tanzania",
        shirtR = 0.56f,
        shirtG = 0.78f,
        shirtB = 1.00f,
        pantsR = 0.64f,
        pantsG = 0.76f,
        pantsB = 0.96f,
        sneakerR = 0.96f,
        sneakerG = 0.97f,
        sneakerB = 0.99f,
        showsTanzaniaBadge = true
    ),
    DAR_SYNDICATE(
        id = "dar_syndicate",
        labelEn = "Dar Syndicate",
        labelSw = "Suti ya Jiji",
        shirtR = 0.98f,
        shirtG = 0.42f,
        shirtB = 0.38f,
        pantsR = 0.52f,
        pantsG = 0.56f,
        pantsB = 0.64f,
        sneakerR = 0.92f,
        sneakerG = 0.92f,
        sneakerB = 0.94f,
        showsTanzaniaBadge = true
    ),
    COASTAL_RUNNER(
        id = "coastal_runner",
        labelEn = "Coastal Runner",
        labelSw = "Mtindo wa Pwani",
        shirtR = 0.40f,
        shirtG = 0.94f,
        shirtB = 0.58f,
        pantsR = 0.60f,
        pantsG = 0.74f,
        pantsB = 0.94f,
        sneakerR = 0.98f,
        sneakerG = 0.84f,
        sneakerB = 0.28f,
        showsTanzaniaBadge = true
    ),
    NIGHT_ENFORCER(
        id = "night_enforcer",
        labelEn = "Night Enforcer",
        labelSw = "Mtendaji Usiku",
        shirtR = 0.46f,
        shirtG = 0.66f,
        shirtB = 0.98f,
        pantsR = 0.48f,
        pantsG = 0.54f,
        pantsB = 0.64f,
        sneakerR = 0.62f,
        sneakerG = 0.65f,
        sneakerB = 0.72f,
        showsTanzaniaBadge = false
    );

    companion object {
        fun byId(id: String?): CharacterOutfit =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TANZANIA_PRIDE
    }
}

/**
 * Applies runtime PBR material styling to the rigged protagonist and pedestrians without altering
 * source GLB binaries. Preserves high-resolution Phase 2 East African PBR skin/face textures.
 */
object CharacterMaterialStyler {
    private const val TAG = "PDG_CHAR_STYLER"

    fun applyOutfit(
        asset: FilamentAsset,
        outfit: CharacterOutfit,
        isPhase2Protagonist: Boolean = true
    ) {
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
        for (mi in materials) {
            val name = mi.name?.trim().orEmpty()
            when {
                name.contains("Tee", ignoreCase = true) -> {
                    if (isPhase2Protagonist) {
                        safeSetColor(mi, "baseColorFactor", outfit.shirtR, outfit.shirtG, outfit.shirtB)
                    } else {
                        safeSetColor(
                            mi,
                            "baseColorFactor",
                            (outfit.shirtR * 1.05f).coerceIn(0.28f, 0.98f),
                            (outfit.shirtG * 1.05f).coerceIn(0.28f, 0.98f),
                            (outfit.shirtB * 1.05f).coerceIn(0.28f, 0.98f)
                        )
                    }
                    safeSetFloat(mi, "roughnessFactor", 0.72f)
                }
                name.contains("Denim", ignoreCase = true) -> {
                    safeSetColor(mi, "baseColorFactor", outfit.pantsR, outfit.pantsG, outfit.pantsB)
                    safeSetFloat(mi, "roughnessFactor", 0.78f)
                }
                name.contains("Sneaker", ignoreCase = true) || name.contains("Sole", ignoreCase = true) -> {
                    safeSetColor(mi, "baseColorFactor", outfit.sneakerR, outfit.sneakerG, outfit.sneakerB)
                    safeSetFloat(mi, "roughnessFactor", 0.44f)
                }
                name.contains("Skin_3", ignoreCase = true) -> {
                    if (isPhase2Protagonist) {
                        // Phase 2 protagonist & NPCs already embed high-detail East African skin PBR textures
                        safeSetColor(mi, "baseColorFactor", 1.0f, 1.0f, 1.0f)
                    } else {
                        safeSetColor(mi, "baseColorFactor", 0.42f, 0.25f, 0.17f)
                    }
                    safeSetFloat(mi, "roughnessFactor", 0.50f)
                }
                name.contains("Face", ignoreCase = true) -> {
                    if (isPhase2Protagonist) {
                        safeSetColor(mi, "baseColorFactor", 1.0f, 1.0f, 1.0f)
                    } else {
                        safeSetColor(mi, "baseColorFactor", 0.65f, 0.44f, 0.34f)
                    }
                    safeSetFloat(mi, "roughnessFactor", 0.50f)
                }
            }
        }
    }

    fun applyNpcVariant(
        asset: FilamentAsset,
        npcId: String,
        isPhase2Model: Boolean = false
    ) {
        applyNpcVariant(asset.instance, npcId, isPhase2Model)
    }

    fun applyNpcVariant(
        instance: FilamentInstance,
        npcId: String,
        isPhase2Model: Boolean = false
    ) {
        val materials = runCatching { instance.materialInstances }.getOrNull() ?: return
        val palette = listOf(
            floatArrayOf(0.86f, 0.62f, 0.18f), // Gold/Amber broker
            floatArrayOf(0.18f, 0.58f, 0.78f), // Coastal Cyan fixer
            floatArrayOf(0.20f, 0.62f, 0.36f), // Emerald handler
            floatArrayOf(0.76f, 0.22f, 0.24f), // Crimson syndicate
            floatArrayOf(0.92f, 0.90f, 0.86f)  // Clean off-white linen
        )
        val c = palette[kotlin.math.abs(npcId.hashCode()) % palette.size]
        for (mi in materials) {
            val name = mi.name?.trim().orEmpty()
            if (name.contains("Tee", ignoreCase = true)) {
                if (isPhase2Model && (npcId.contains("kitenge", true) || npcId.contains("coastal", true))) {
                    // Preserve vibrant baked Kitenge/Coastal shirt pattern with mild tint
                    safeSetColor(
                        mi,
                        "baseColorFactor",
                        (0.85f + c[0] * 0.15f).coerceAtMost(1f),
                        (0.85f + c[1] * 0.15f).coerceAtMost(1f),
                        (0.85f + c[2] * 0.15f).coerceAtMost(1f)
                    )
                } else {
                    safeSetColor(mi, "baseColorFactor", c[0], c[1], c[2])
                }
            } else if (name.contains("Skin_3", ignoreCase = true) || name.contains("Face", ignoreCase = true)) {
                if (isPhase2Model) {
                    safeSetColor(mi, "baseColorFactor", 1.0f, 1.0f, 1.0f)
                } else {
                    safeSetColor(mi, "baseColorFactor", 0.44f, 0.26f, 0.18f)
                }
            }
        }
    }

    private fun safeSetColor(mi: MaterialInstance, param: String, r: Float, g: Float, b: Float) {
        try {
            if (mi.material.hasParameter(param)) {
                mi.setParameter(param, Colors.RgbaType.SRGB, r, g, b, 1.0f)
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Skip color param $param: ${t.message}")
        }
    }

    private fun safeSetFloat(mi: MaterialInstance, param: String, v: Float) {
        try {
            if (mi.material.hasParameter(param)) {
                mi.setParameter(param, v)
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Skip float param $param: ${t.message}")
        }
    }
}
