package com.example.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Holds CC0 transparent PNG particle textures loaded on Dispatchers.IO from
 * assets/game/textures/vfx/ for GPU-instanced billboards and weather effects.
 */
data class VfxTexturePack(
    val smokePuffPng: ByteArray?,
    val smokeDarkPng: ByteArray?,
    val impactSparkPng: ByteArray?,
    val nitroFlamePng: ByteArray?,
    val hoodFirePng: ByteArray?,
    val rainSheetPng: ByteArray?,
    val tireScorchPng: ByteArray?
) {
    companion object {
        private const val BASE = "game/textures/vfx/"

        suspend fun loadAsync(context: Context): VfxTexturePack = withContext(Dispatchers.IO) {
            fun readOrNull(name: String): ByteArray? = runCatching {
                context.assets.open("$BASE$name").use { it.readBytes() }
            }.getOrNull()

            VfxTexturePack(
                smokePuffPng = readOrNull("smoke_puff.png"),
                smokeDarkPng = readOrNull("smoke_dark.png"),
                impactSparkPng = readOrNull("impact_spark.png"),
                nitroFlamePng = readOrNull("nitro_flame.png"),
                hoodFirePng = readOrNull("hood_fire.png"),
                rainSheetPng = readOrNull("rain_sheet.png"),
                tireScorchPng = readOrNull("tire_scorch.png")
            )
        }
    }
}
