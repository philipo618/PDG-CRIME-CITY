package com.example.game.rendering

import android.content.Context
import android.view.Choreographer
import android.view.SurfaceView
import com.example.data.local.GraphicsQuality
import com.example.game.camera.CameraController
import com.example.game.scene.SceneGraphManager
import com.example.game.vehicle.VehicleSpec
import com.example.utils.GlbProceduralGeometry
import com.google.android.filament.gltfio.FilamentAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * 3D Garage Turntable renderer showcasing the selected PDG vehicle on a glowing cyan showroom plinth.
 */
class GarageShowcaseRenderer(
    context: Context,
    surfaceView: SurfaceView,
    private val onStatusChange: (isLoading: Boolean, errorMessage: String?) -> Unit
) {
    private val host = FilamentEngineHost(surfaceView, isDaylightOutdoor = false)
    private val loader = GlbAssetLoader(context, host.engine)
    private val sceneGraph = SceneGraphManager(host.engine, host.scene)
    private val cameraController = CameraController()
    private val choreographer = Choreographer.getInstance()
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    private var plinthAsset: FilamentAsset? = null
    private var activeVehicleAsset: FilamentAsset? = null
    private var autoOrbit = true
    private var lastNanos = 0L
    private var isDestroyed = false
    private var currentVehicleId: String? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isDestroyed) return
            choreographer.postFrameCallback(this)

            val dt = if (lastNanos == 0L) 0.016f
            else ((frameTimeNanos - lastNanos) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
            lastNanos = frameTimeNanos

            if (autoOrbit) {
                cameraController.advanceAutoOrbit(dt, 14f)
            }
            cameraController.updateOrbitCamera(
                camera = host.camera,
                distance = 4.9,
                eyeHeight = 1.55,
                targetHeight = 0.65
            )
            host.renderFrame(frameTimeNanos)
        }
    }

    init {
        loader.createAndUploadAsset(
            GlbProceduralGeometry.buildDiskPlinthGlb(
                radius = 2.6f,
                height = 0.09f,
                r = 0.0f,
                g = 0.85f,
                b = 1.0f,
                a = 0.35f
            ),
            receiveShadows = true
        ).getOrNull()?.let { plinth ->
            plinthAsset = plinth
            sceneGraph.attachAsset(plinth)
        }
    }

    fun applyQuality(quality: GraphicsQuality) {
        host.applyQuality(quality)
    }

    fun showVehicle(
        spec: VehicleSpec,
        paintColor: com.example.game.vehicle.PaintColorOption,
        paintFinish: com.example.game.vehicle.PaintFinish
    ) {
        val loaded = activeVehicleAsset
        if (currentVehicleId == spec.id && loaded != null) {
            VehicleMaterialStyler.applyPaintAndFinish(loaded, spec, paintColor, paintFinish, 100f)
            return
        }
        currentVehicleId = spec.id
        onStatusChange(true, null)

        scope.launch {
            val bytesResult = loader.readAssetBytesAsync(spec.assetRelativePath)
            if (isDestroyed) return@launch

            activeVehicleAsset?.let { prev ->
                sceneGraph.detachAsset(prev)
                loader.destroyAsset(prev)
            }
            activeVehicleAsset = null

            val buffer = bytesResult.getOrElse { err ->
                onStatusChange(false, "Unable to load ${spec.name}: ${err.message}")
                return@launch
            }

            val asset = loader.createAndUploadAsset(
                buffer,
                castShadows = true,
                receiveShadows = true
            ).getOrElse { err ->
                onStatusChange(false, "3D decoder error: ${err.message}")
                return@launch
            }

            val box = asset.boundingBox
            val maxDim = max(box.halfExtent[0], max(box.halfExtent[1], box.halfExtent[2])).coerceAtLeast(0.4f)
            val normScale = 1.9f / maxDim
            val bottomOffset = -(box.center[1] - box.halfExtent[1]) * normScale

            sceneGraph.attachAsset(asset)
            sceneGraph.setTransform(
                entity = asset.root,
                x = -box.center[0] * normScale,
                y = bottomOffset + 0.10f,
                z = -box.center[2] * normScale,
                yawDeg = 20f,
                scale = normScale
            )
            VehicleMaterialStyler.applyPaintAndFinish(asset, spec, paintColor, paintFinish, 100f)
            activeVehicleAsset = asset
            onStatusChange(false, null)
        }
    }

    fun onDragDelta(dx: Float) {
        autoOrbit = false
        cameraController.addOrbitDrag(dx)
    }

    fun onResume() {
        if (isDestroyed) return
        lastNanos = 0L
        choreographer.removeFrameCallback(frameCallback)
        choreographer.postFrameCallback(frameCallback)
    }

    fun onPause() {
        choreographer.removeFrameCallback(frameCallback)
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        choreographer.removeFrameCallback(frameCallback)
        scope.cancel()
        activeVehicleAsset?.let {
            sceneGraph.detachAsset(it)
            loader.destroyAsset(it)
        }
        plinthAsset?.let {
            sceneGraph.detachAsset(it)
            loader.destroyAsset(it)
        }
        loader.destroy()
        host.destroy()
    }
}
