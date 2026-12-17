package com.example.game.rendering

import android.content.Context
import android.view.Choreographer
import android.view.SurfaceView
import com.example.data.AssetManifestEntry
import com.example.data.local.GraphicsQuality
import com.example.game.camera.CameraController
import com.example.game.scene.SceneGraphManager
import com.example.utils.GlbProceduralGeometry
import com.google.android.filament.gltfio.FilamentAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Lightweight on-demand 3D inspector for a single organized GLB asset.
 */
class AssetInspectorRenderer(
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
    private var activeModelAsset: FilamentAsset? = null
    private var autoOrbit = true
    private var lastNanos = 0L
    private var animClockSec = 0f
    private var isDestroyed = false

    private var currentOrbitDistance = 4.6
    private var currentTargetY = 0.6

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isDestroyed) return
            choreographer.postFrameCallback(this)

            val dt = if (lastNanos == 0L) 0.016f
            else ((frameTimeNanos - lastNanos) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
            lastNanos = frameTimeNanos
            animClockSec += dt

            if (autoOrbit) {
                cameraController.advanceAutoOrbit(dt)
            }
            cameraController.updateOrbitCamera(
                camera = host.camera,
                distance = currentOrbitDistance,
                eyeHeight = currentTargetY + 1.15,
                targetHeight = currentTargetY
            )

            activeModelAsset?.let { asset ->
                val animator = asset.instance.animator
                if (animator.animationCount > 0) {
                    val dur = animator.getAnimationDuration(0).coerceAtLeast(0.5f)
                    animator.applyAnimation(0, animClockSec % dur)
                    animator.updateBoneMatrices()
                }
            }

            host.renderFrame(frameTimeNanos)
        }
    }

    init {
        loader.createAndUploadAsset(GlbProceduralGeometry.buildDiskPlinthGlb()).getOrNull()?.let { plinth ->
            plinthAsset = plinth
            sceneGraph.attachAsset(plinth)
        }
    }

    fun applyQuality(quality: GraphicsQuality) {
        host.applyQuality(quality)
    }

    fun loadSingleAsset(entry: AssetManifestEntry) {
        onStatusChange(true, null)
        scope.launch {
            val bytesResult = loader.readAssetBytesAsync(entry.relativePath)
            if (isDestroyed) return@launch

            activeModelAsset?.let { prev ->
                sceneGraph.detachAsset(prev)
                loader.destroyAsset(prev)
            }
            activeModelAsset = null

            val buffer = bytesResult.getOrElse { err ->
                onStatusChange(false, "Failed to read ${entry.filename}: ${err.message}")
                return@launch
            }

            val assetResult = loader.createAndUploadAsset(buffer, castShadows = true, receiveShadows = false)
            val asset = assetResult.getOrElse { err ->
                onStatusChange(false, "Decoder error for ${entry.filename}: ${err.message}")
                return@launch
            }

            val box = asset.boundingBox
            val hx = box.halfExtent[0]
            val hy = box.halfExtent[1]
            val hz = box.halfExtent[2]
            val maxDim = max(hx, max(hy, hz)).coerceAtLeast(0.4f)
            val normScale = 1.6f / maxDim
            val bottomOffset = -(box.center[1] - hy) * normScale

            sceneGraph.attachAsset(asset)
            sceneGraph.setTransform(
                entity = asset.root,
                x = -box.center[0] * normScale,
                y = bottomOffset + 0.08f,
                z = -box.center[2] * normScale,
                scale = normScale
            )
            currentTargetY = (hy * normScale).toDouble().coerceIn(0.4, 1.5)
            currentOrbitDistance = 5.2
            activeModelAsset = asset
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
        activeModelAsset?.let {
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
