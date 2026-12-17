package com.example.game.vehicle

import androidx.compose.runtime.Immutable

enum class PaintFinish(
    val id: String,
    val labelEn: String,
    val labelSw: String,
    val metallic: Float,
    val roughness: Float,
    val clearCoat: Float,
    val clearCoatRoughness: Float
) {
    METALLIC(
        id = "METALLIC",
        labelEn = "Metallic",
        labelSw = "Chuma",
        metallic = 0.82f,
        roughness = 0.25f,
        clearCoat = 0.72f,
        clearCoatRoughness = 0.12f
    ),
    GLOSS(
        id = "GLOSS",
        labelEn = "Gloss",
        labelSw = "Mng'ao",
        metallic = 0.16f,
        roughness = 0.12f,
        clearCoat = 0.96f,
        clearCoatRoughness = 0.05f
    ),
    MATTE(
        id = "MATTE",
        labelEn = "Matte",
        labelSw = "Kavu",
        metallic = 0.10f,
        roughness = 0.74f,
        clearCoat = 0.0f,
        clearCoatRoughness = 0.60f
    ),
    PEARL(
        id = "PEARL",
        labelEn = "Pearl",
        labelSw = "Lulu",
        metallic = 0.54f,
        roughness = 0.17f,
        clearCoat = 1.0f,
        clearCoatRoughness = 0.07f
    );

    companion object {
        fun byId(id: String?): PaintFinish =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GLOSS
    }
}

@Immutable
data class PaintColorOption(
    val id: String,
    val labelEn: String,
    val labelSw: String,
    val r: Float,
    val g: Float,
    val b: Float
) {
    val argbLong: Long
        get() {
            val ri = (r * 255f).toInt().coerceIn(0, 255)
            val gi = (g * 255f).toInt().coerceIn(0, 255)
            val bi = (b * 255f).toInt().coerceIn(0, 255)
            return 0xFF000000L or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
        }
}

object VehicleCustomizationCatalog {
    val paintColors: List<PaintColorOption> = listOf(
        PaintColorOption("racing_red", "Racing Red", "Nyekundu", 0.84f, 0.09f, 0.11f),
        PaintColorOption("metallic_blue", "Metallic Blue", "Bluu", 0.08f, 0.36f, 0.86f),
        PaintColorOption("pearl_white", "Pearl White", "Nyeupe", 0.94f, 0.95f, 0.96f),
        PaintColorOption("gloss_black", "Gloss Black", "Nyeusi", 0.06f, 0.07f, 0.09f),
        PaintColorOption("silver", "Silver", "Fedha", 0.75f, 0.78f, 0.82f),
        PaintColorOption("gunmetal_grey", "Gunmetal Grey", "Kijivu", 0.25f, 0.28f, 0.33f),
        PaintColorOption("yellow", "Yellow", "Njano", 0.96f, 0.76f, 0.06f),
        PaintColorOption("orange", "Orange", "Machungwa", 0.95f, 0.38f, 0.05f),
        PaintColorOption("dark_green", "Dark Green", "Kijani", 0.06f, 0.32f, 0.16f),
        PaintColorOption("purple", "Purple", "Zambarau", 0.44f, 0.14f, 0.68f),
        PaintColorOption("bronze", "Bronze", "Shaba", 0.58f, 0.36f, 0.16f)
    )

    val aiTrafficVariations: List<Pair<String, PaintFinish>> = listOf(
        "pearl_white" to PaintFinish.GLOSS,
        "metallic_blue" to PaintFinish.METALLIC,
        "silver" to PaintFinish.METALLIC,
        "racing_red" to PaintFinish.GLOSS,
        "dark_green" to PaintFinish.GLOSS,
        "orange" to PaintFinish.GLOSS,
        "bronze" to PaintFinish.METALLIC,
        "yellow" to PaintFinish.PEARL
    )

    fun colorById(id: String?): PaintColorOption =
        paintColors.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: paintColors.first()

    fun finishById(id: String?): PaintFinish = PaintFinish.byId(id)

    fun deterministicAiAppearance(agentId: String): Pair<PaintColorOption, PaintFinish> {
        val hash = kotlin.math.abs(agentId.hashCode())
        val (colorId, finish) = aiTrafficVariations[hash % aiTrafficVariations.size]
        return colorById(colorId) to finish
    }
}
