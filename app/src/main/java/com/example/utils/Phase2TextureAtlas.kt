package com.example.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Holds compressed Phase 2 architectural & terrain JPEG texture bytes loaded once from assets,
 * ready to be embedded directly inside procedural glTF 2.0 (.glb) buffers.
 */
data class Phase2Textures(
    val curtainGlassAlbedo: ByteArray,
    val curtainGlassNormal: ByteArray,
    val curtainGlassRough: ByteArray,
    val brickFacadeAlbedo: ByteArray,
    val brickFacadeNormal: ByteArray,
    val officeConcreteAlbedo: ByteArray,
    val officeConcreteNormal: ByteArray,
    val shopfrontAlbedo: ByteArray,
    val corrugatedAlbedo: ByteArray,
    val corrugatedNormal: ByteArray,
    val sidewalkPaverAlbedo: ByteArray,
    val sidewalkPaverNormal: ByteArray,
    val asphaltAlbedo: ByteArray,
    val asphaltNormal: ByteArray,
    val sandAlbedo: ByteArray,
    val sandNormal: ByteArray,
    val oceanNormal: ByteArray
)

object Phase2TextureAtlas {
    @Volatile
    private var cached: Phase2Textures? = null

    suspend fun loadAsync(context: Context): Phase2Textures? = withContext(Dispatchers.IO) {
        load(context)
    }

    fun load(context: Context): Phase2Textures? {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return@synchronized it }
            runCatching {
                val am = context.assets
                fun read(name: String): ByteArray =
                    am.open("game/textures/phase2/$name").use { it.readBytes() }

                Phase2Textures(
                    curtainGlassAlbedo = read("arch_curtain_glass_albedo.jpg"),
                    curtainGlassNormal = read("arch_curtain_glass_normal.jpg"),
                    curtainGlassRough = read("arch_curtain_glass_rough.jpg"),
                    brickFacadeAlbedo = read("arch_brick_facade_albedo.jpg"),
                    brickFacadeNormal = read("arch_brick_facade_normal.jpg"),
                    officeConcreteAlbedo = read("arch_office_concrete_albedo.jpg"),
                    officeConcreteNormal = read("arch_office_concrete_normal.jpg"),
                    shopfrontAlbedo = read("arch_shopfront_albedo.jpg"),
                    corrugatedAlbedo = read("arch_corrugated_albedo.jpg"),
                    corrugatedNormal = read("arch_corrugated_normal.jpg"),
                    sidewalkPaverAlbedo = read("arch_sidewalk_paver_albedo.jpg"),
                    sidewalkPaverNormal = read("arch_sidewalk_paver_normal.jpg"),
                    asphaltAlbedo = read("arch_asphalt_albedo.jpg"),
                    asphaltNormal = read("arch_asphalt_normal.jpg"),
                    sandAlbedo = read("arch_sand_albedo.jpg"),
                    sandNormal = read("arch_sand_normal.jpg"),
                    oceanNormal = read("arch_ocean_normal.jpg")
                ).also { cached = it }
            }.getOrNull()
        }
    }
}
