package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class AssetManifestRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedManifest: AssetManifest? = null

    suspend fun loadManifest(): Result<AssetManifest> = withContext(Dispatchers.IO) {
        cachedManifest?.let { return@withContext Result.success(it) }
        runCatching {
            val raw = context.assets.open("game/config/asset_manifest.json")
                .bufferedReader()
                .use { it.readText() }
            json.decodeFromString<AssetManifest>(raw).also { cachedManifest = it }
        }
    }

    suspend fun verifyAssetReadable(relativePath: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(relativePath).use { stream ->
                val header = ByteArray(4)
                val read = stream.read(header)
                read == 4 &&
                    header[0] == 0x67.toByte() && // 'g'
                    header[1] == 0x6C.toByte() && // 'l'
                    header[2] == 0x54.toByte() && // 'T'
                    header[3] == 0x46.toByte()    // 'F'
            }
        }.getOrDefault(false)
    }
}
