package com.example.game.rendering

import android.content.Context
import android.util.Log
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class InstancedGlbResult(
    val asset: FilamentAsset,
    val instances: List<FilamentInstance>
)

class GlbAssetLoader(
    private val context: Context,
    private val engine: Engine
) {
    companion object {
        private const val TAG = "PDG_GLB"
        private const val GLTF_MAGIC = 0x46546C67
    }

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)

    suspend fun readAssetBytesAsync(relativePath: String): Result<ByteBuffer> = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(relativePath).use { stream ->
                val bytes = stream.readBytes()
                ByteBuffer.allocateDirect(bytes.size).apply {
                    put(bytes)
                    flip()
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to read asset bytes at $relativePath: ${err.message}")
        }
    }

    fun createAndUploadAsset(
        buffer: ByteBuffer,
        castShadows: Boolean = false,
        receiveShadows: Boolean = false,
        debugName: String = "asset"
    ): Result<FilamentAsset> {
        return runCatching {
            validateGlbHeader(buffer, debugName)
            buffer.rewind()
            val asset = assetLoader.createAsset(buffer)
                ?: error("AssetLoader returned null for $debugName (unsupported glTF extension or invalid GLB).")
            try {
                resourceLoader.loadResources(asset)
                asset.releaseSourceData()
                configureShadows(asset.entities, castShadows, receiveShadows)
                asset
            } catch (t: Throwable) {
                Log.w(TAG, "Resource decode failed for $debugName; releasing partial FilamentAsset: ${t.message}")
                runCatching { assetLoader.destroyAsset(asset) }
                throw t
            }
        }.onFailure { err ->
            Log.w(TAG, "GLB load failed for $debugName: ${err.message}")
        }
    }

    fun createInstancedAsset(
        buffer: ByteBuffer,
        count: Int,
        castShadows: Boolean = false,
        receiveShadows: Boolean = false,
        debugName: String = "instanced_asset"
    ): Result<InstancedGlbResult> {
        return runCatching {
            require(count > 0) { "Instance count must be > 0" }
            validateGlbHeader(buffer, debugName)
            buffer.rewind()
            val instances = arrayOfNulls<FilamentInstance>(count)
            val asset = assetLoader.createInstancedAsset(buffer, instances)
                ?: error("AssetLoader.createInstancedAsset returned null for $debugName.")
            try {
                resourceLoader.loadResources(asset)
                asset.releaseSourceData()
                val validInstances = instances.filterNotNull()
                validInstances.forEach { inst ->
                    configureShadows(inst.entities, castShadows, receiveShadows)
                }
                InstancedGlbResult(asset, validInstances)
            } catch (t: Throwable) {
                Log.w(TAG, "Instanced resource decode failed for $debugName; releasing partial FilamentAsset: ${t.message}")
                runCatching { assetLoader.destroyAsset(asset) }
                throw t
            }
        }.onFailure { err ->
            Log.w(TAG, "Instanced GLB load failed for $debugName: ${err.message}")
        }
    }

    private fun validateGlbHeader(buffer: ByteBuffer, debugName: String) {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        require(dup.remaining() >= 12) { "$debugName buffer too small (${dup.remaining()} bytes)" }
        val magic = dup.getInt(0)
        require(magic == GLTF_MAGIC) { "$debugName invalid glTF magic header: 0x${magic.toString(16)}" }
    }

    fun configureShadows(entities: IntArray, castShadows: Boolean, receiveShadows: Boolean) {
        val rm = engine.renderableManager
        for (entity in entities) {
            val inst = rm.getInstance(entity)
            if (inst != 0) {
                rm.setCastShadows(inst, castShadows)
                rm.setReceiveShadows(inst, receiveShadows)
            }
        }
    }

    fun destroyAsset(asset: FilamentAsset) {
        runCatching { assetLoader.destroyAsset(asset) }
    }

    fun destroy() {
        assetLoader.destroy()
        resourceLoader.destroy()
        materialProvider.destroy()
    }
}
