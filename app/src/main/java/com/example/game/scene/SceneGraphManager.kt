package com.example.game.scene

import com.example.utils.MatrixUtils
import com.google.android.filament.Engine
import com.google.android.filament.Scene
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance

class SceneGraphManager(
    private val engine: Engine,
    private val scene: Scene
) {
    private val attachedAssets = mutableListOf<FilamentAsset>()

    fun attachAsset(asset: FilamentAsset) {
        if (!attachedAssets.contains(asset)) {
            scene.addEntities(asset.entities)
            attachedAssets.add(asset)
        }
    }

    fun attachInstancedAsset(asset: FilamentAsset, instances: List<FilamentInstance>) {
        if (!attachedAssets.contains(asset)) {
            instances.forEach { inst ->
                scene.addEntities(inst.entities)
            }
            attachedAssets.add(asset)
        }
    }

    fun detachInstancedAsset(asset: FilamentAsset, instances: List<FilamentInstance>) {
        if (attachedAssets.remove(asset)) {
            instances.forEach { inst ->
                scene.removeEntities(inst.entities)
            }
        }
    }

    fun detachAsset(asset: FilamentAsset) {
        if (attachedAssets.remove(asset)) {
            scene.removeEntities(asset.entities)
        }
    }

    fun setTransform(
        entity: Int,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float = 0f,
        pitchDeg: Float = 0f,
        rollDeg: Float = 0f,
        scale: Float = 1f
    ) {
        val tm = engine.transformManager
        val inst = tm.getInstance(entity)
        if (inst != 0) {
            tm.setTransform(inst, MatrixUtils.composeTransform(x, y, z, yawDeg, pitchDeg, rollDeg, scale))
        }
    }

    fun clearTracked(): List<FilamentAsset> {
        val snapshot = attachedAssets.toList()
        snapshot.forEach { scene.removeEntities(it.entities) }
        attachedAssets.clear()
        return snapshot
    }
}
