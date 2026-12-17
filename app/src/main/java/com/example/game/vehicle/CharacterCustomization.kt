package com.example.game.vehicle

import android.util.Log
import androidx.compose.runtime.Immutable
import com.google.android.filament.Colors
import com.google.android.filament.MaterialInstance
import com.google.android.filament.gltfio.FilamentAsset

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
        shirtR = 0.08f,
        shirtG = 0.09f,
        shirtB = 0.11f,
        pantsR = 0.16f,
        pantsG = 0.18f,
        pantsB = 0.22f,
        sneakerR = 0.94f,
        sneakerG = 0.95f,
        sneakerB = 0.97f,
        showsTanzaniaBadge = true
    ),
    DAR_SYNDICATE(
        id = "dar_syndicate",
        labelEn = "Dar Syndicate",
        labelSw = "Suti ya Jiji",
        shirtR = 0.62f,
        shirtG = 0.08f,
        shirtB = 0.10f,
        pantsR = 0.10f,
        pantsG = 0.11f,
        pantsB = 0.13f,
        sneakerR = 0.88f,
        sneakerG = 0.88f,
        sneakerB = 0.90f,
        showsTanzaniaBadge = true
    ),
    COASTAL_RUNNER(
        id = "coastal_runner",
        labelEn = "Coastal Runner",
        labelSw = "Mtindo wa Pwani",
        shirtR = 0.04f,
        shirtG = 0.56f,
        shirtB = 0.26f,
        pantsR = 0.19f,
        pantsG = 0.26f,
        pantsB = 0.36f,
        sneakerR = 0.96f,
        sneakerG = 0.78f,
        sneakerB = 0.12f,
        showsTanzaniaBadge = true
    ),
    NIGHT_ENFORCER(
        id = "night_enforcer",
        labelEn = "Night Enforcer",
        labelSw = "Mtendaji Usiku",
        shirtR = 0.05f,
        shirtG = 0.24f,
        shirtB = 0.52f,
        pantsR = 0.12f,
        pantsG = 0.14f,
        pantsB = 0.18f,
        sneakerR = 0.22f,
        sneakerG = 0.24f,
        sneakerB = 0.28f,
        showsTanzaniaBadge = false
    );

    companion object {
        fun byId(id: String?): CharacterOutfit =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TANZANIA_PRIDE
    }
}

/**
 * Applies runtime PBR material styling to the rigged casual-man.glb protagonist without altering
 * the source GLB binary. Preserves facial features while supporting Tanzanian outfits & contact NPC looks.
 */
object CharacterMaterialStyler {
    private const val TAG = "PDG_CHAR_STYLER"

    fun applyOutfit(asset: FilamentAsset, outfit: CharacterOutfit) {
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
        for (mi in materials) {
            val name = mi.name?.trim().orEmpty()
            when {
                name.contains("Tee", ignoreCase = true) -> {
                    safeSetColor(mi, "baseColorFactor", outfit.shirtR, outfit.shirtG, outfit.shirtB)
                    safeSetFloat(mi, "roughnessFactor", 0.78f)
                }
                name.contains("Denim", ignoreCase = true) -> {
                    safeSetColor(mi, "baseColorFactor", outfit.pantsR, outfit.pantsG, outfit.pantsB)
                    safeSetFloat(mi, "roughnessFactor", 0.85f)
                }
                name.contains("Sneaker", ignoreCase = true) || name.contains("Sole", ignoreCase = true) -> {
                    safeSetColor(mi, "baseColorFactor", outfit.sneakerR, outfit.sneakerG, outfit.sneakerB)
                    safeSetFloat(mi, "roughnessFactor", 0.48f)
                }
                name.contains("Skin_3", ignoreCase = true) -> {
                    // Rich warm East African skin tone on torso/arms matching Face_Casual_Man
                    safeSetColor(mi, "baseColorFactor", 0.36f, 0.21f, 0.14f)
                    safeSetFloat(mi, "roughnessFactor", 0.62f)
                }
                name.contains("Face", ignoreCase = true) -> {
                    safeSetColor(mi, "baseColorFactor", 0.39f, 0.23f, 0.16f)
                }
            }
        }
    }

    fun applyNpcVariant(asset: FilamentAsset, npcId: String) {
        val materials = runCatching { asset.instance.materialInstances }.getOrNull() ?: return
        val palette = listOf(
            floatArrayOf(0.82f, 0.56f, 0.10f), // Gold/Amber broker
            floatArrayOf(0.08f, 0.48f, 0.68f), // Coastal Cyan fixer
            floatArrayOf(0.12f, 0.52f, 0.28f), // Emerald handler
            floatArrayOf(0.68f, 0.14f, 0.18f), // Crimson syndicate
            floatArrayOf(0.90f, 0.90f, 0.92f)  // Clean white street
        )
        val c = palette[kotlin.math.abs(npcId.hashCode()) % palette.size]
        for (mi in materials) {
            val name = mi.name?.trim().orEmpty()
            if (name.contains("Tee", ignoreCase = true)) {
                safeSetColor(mi, "baseColorFactor", c[0], c[1], c[2])
            } else if (name.contains("Skin_3", ignoreCase = true)) {
                safeSetColor(mi, "baseColorFactor", 0.38f, 0.22f, 0.15f)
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
