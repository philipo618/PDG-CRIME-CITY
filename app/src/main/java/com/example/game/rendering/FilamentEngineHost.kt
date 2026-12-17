package com.example.game.rendering

import android.view.Surface
import android.view.SurfaceView
import com.example.data.local.GraphicsQuality
import com.example.data.local.TimeOfDay
import com.example.data.local.WeatherMode
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

class FilamentEngineHost(
    surfaceView: SurfaceView,
    private val isDaylightOutdoor: Boolean = false
) {
    companion object {
        init {
            Utils.init()
        }
    }

    val engine: Engine = Engine.create()
    val renderer: Renderer = engine.createRenderer()
    val scene: Scene = engine.createScene()
    private val cameraEntity: Int = EntityManager.get().create()
    val camera: Camera = engine.createCamera(cameraEntity)
    val view: View = engine.createView().apply {
        this.scene = this@FilamentEngineHost.scene
        this.camera = this@FilamentEngineHost.camera
        blendMode = View.BlendMode.OPAQUE
    }

    private var swapChain: SwapChain? = null
    private var skybox: Skybox? = null
    private var skyTexture: Texture? = null
    private var iblTexture: Texture? = null
    private var indirectLight: IndirectLight? = null
    private var colorGrading: ColorGrading? = null
    private var keyLightEntity = 0
    private var rimLightEntity = 0
    private var aspectRatio: Double = 16.0 / 9.0
    private var currentFovDeg: Double = 47.0

    private var activeTimeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT
    private var activeWeather: WeatherMode = WeatherMode.CLEAR
    private var activeQuality: GraphicsQuality = GraphicsQuality.MEDIUM

    val uiHelper: UiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
        isOpaque = true
        renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                aspectRatio = if (height > 0) width.toDouble() / height.toDouble() else 16.0 / 9.0
                camera.setProjection(currentFovDeg, aspectRatio, 0.2, 260.0, Camera.Fov.VERTICAL)
            }
        }
        attachTo(surfaceView)
    }

    init {
        configureColorGrading()
        configureInitialLights()
        applyEnvironmentLighting(TimeOfDay.DAYLIGHT, WeatherMode.CLEAR)
        applyQuality(GraphicsQuality.MEDIUM)
    }

    fun setFovDeg(fovDeg: Double) {
        if (abs(fovDeg - currentFovDeg) > 0.25) {
            currentFovDeg = fovDeg
            camera.setProjection(currentFovDeg, aspectRatio, 0.2, 260.0, Camera.Fov.VERTICAL)
        }
    }

    private fun configureColorGrading() {
        colorGrading = ColorGrading.Builder()
            .toneMapper(com.google.android.filament.ToneMapper.ACES())
            .contrast(1.06f)
            .vibrance(1.09f)
            .saturation(1.04f)
            .build(engine)
        view.colorGrading = colorGrading
    }

    private fun configureInitialLights() {
        val shadowOpts = LightManager.ShadowOptions().apply {
            mapSize = 2048
            shadowCascades = 2
            shadowFar = 125f
            stable = true
            screenSpaceContactShadows = true
            stepCount = 6
            maxShadowDistance = 0.42f
        }

        keyLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.96f, 0.88f)
            .intensity(if (isDaylightOutdoor) 118_000f else 108_000f)
            .direction(-0.45f, -0.82f, -0.36f)
            .castShadows(true)
            .shadowOptions(shadowOpts)
            .build(engine, keyLightEntity)
        scene.addEntity(keyLightEntity)

        rimLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.35f, 0.78f, 1.0f)
            .intensity(if (isDaylightOutdoor) 28_000f else 48_000f)
            .direction(0.55f, -0.35f, 0.65f)
            .castShadows(false)
            .build(engine, rimLightEntity)
        scene.addEntity(rimLightEntity)
    }

    fun applyWeather(weather: WeatherMode) {
        applyEnvironmentLighting(activeTimeOfDay, weather)
    }

    fun applyTimeOfDay(timeOfDay: TimeOfDay) {
        applyEnvironmentLighting(timeOfDay, activeWeather)
    }

    fun applyEnvironmentLighting(timeOfDay: TimeOfDay, weather: WeatherMode) {
        activeTimeOfDay = timeOfDay
        activeWeather = weather

        val oldSky = skybox
        val oldSkyTex = skyTexture
        val oldIbl = indirectLight
        val oldIblTex = iblTexture

        if (!isDaylightOutdoor) {
            val studioTex = buildStudioEnvironmentCubemap()
            val newSky = Skybox.Builder().color(0.045f, 0.085f, 0.165f, 1.0f).build(engine)
            val studioSh = floatArrayOf(
                0.88f, 0.96f, 1.10f,
                0.10f, 0.15f, 0.22f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0.05f, 0.05f, 0.06f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0.05f, 0.05f, 0.06f
            )
            val newIbl = IndirectLight.Builder()
                .irradiance(3, studioSh)
                .reflections(studioTex)
                .intensity(36_000f)
                .build(engine)
            skyTexture = null
            skybox = newSky
            iblTexture = studioTex
            indirectLight = newIbl
            scene.skybox = newSky
            scene.indirectLight = newIbl
            oldSky?.let { engine.destroySkybox(it) }
            oldSkyTex?.let { engine.destroyTexture(it) }
            oldIbl?.let { engine.destroyIndirectLight(it) }
            oldIblTex?.let { engine.destroyTexture(it) }
            view.fogOptions = View.FogOptions().apply { enabled = false }
            return
        }

        val skyTex = buildOutdoorAtmosphereCubemap(timeOfDay, weather)
        val envTex = buildOutdoorAtmosphereCubemap(timeOfDay, weather)
        val skyIntensity = when (timeOfDay) {
            TimeOfDay.DAYLIGHT -> when (weather) {
                WeatherMode.CLEAR -> 38_000f
                WeatherMode.CLOUDY -> 28_000f
                WeatherMode.LIGHT_RAIN -> 21_000f
            }
            TimeOfDay.SUNSET -> when (weather) {
                WeatherMode.CLEAR -> 29_000f
                WeatherMode.CLOUDY -> 22_000f
                WeatherMode.LIGHT_RAIN -> 16_000f
            }
            TimeOfDay.NIGHT -> 7_500f
        }

        val newSky = Skybox.Builder()
            .environment(skyTex)
            .intensity(skyIntensity)
            .showSun(timeOfDay != TimeOfDay.NIGHT && weather == WeatherMode.CLEAR)
            .build(engine)

        val (sh, iblIntensity) = when (timeOfDay) {
            TimeOfDay.DAYLIGHT -> floatArrayOf(
                1.04f, 1.08f, 1.14f,
                0.18f, 0.22f, 0.28f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0.06f, 0.06f, 0.07f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0.06f, 0.06f, 0.07f
            ) to when (weather) {
                WeatherMode.CLEAR -> 42_000f
                WeatherMode.CLOUDY -> 34_000f
                WeatherMode.LIGHT_RAIN -> 28_000f
            }
            TimeOfDay.SUNSET -> floatArrayOf(
                1.15f, 0.88f, 0.72f,
                0.24f, 0.16f, 0.14f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0.07f, 0.05f, 0.04f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0.07f, 0.05f, 0.04f
            ) to when (weather) {
                WeatherMode.CLEAR -> 33_000f
                WeatherMode.CLOUDY -> 27_000f
                WeatherMode.LIGHT_RAIN -> 22_000f
            }
            TimeOfDay.NIGHT -> floatArrayOf(
                0.42f, 0.54f, 0.80f,
                0.08f, 0.10f, 0.18f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0.03f, 0.04f, 0.06f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0.03f, 0.04f, 0.06f
            ) to 13_500f
        }

        val newIbl = IndirectLight.Builder()
            .irradiance(3, sh)
            .reflections(envTex)
            .intensity(iblIntensity)
            .build(engine)

        skyTexture = skyTex
        skybox = newSky
        iblTexture = envTex
        indirectLight = newIbl
        scene.skybox = newSky
        scene.indirectLight = newIbl

        oldSky?.let { engine.destroySkybox(it) }
        oldSkyTex?.let { engine.destroyTexture(it) }
        oldIbl?.let { engine.destroyIndirectLight(it) }
        oldIblTex?.let { engine.destroyTexture(it) }

        val keyInst = engine.lightManager.getInstance(keyLightEntity)
        val rimInst = engine.lightManager.getInstance(rimLightEntity)
        when (timeOfDay) {
            TimeOfDay.DAYLIGHT -> {
                if (keyInst != 0) {
                    engine.lightManager.setDirection(keyInst, -0.45f, -0.82f, -0.36f)
                    when (weather) {
                        WeatherMode.CLEAR -> {
                            engine.lightManager.setColor(keyInst, 1.0f, 0.96f, 0.88f)
                            engine.lightManager.setIntensity(keyInst, 118_000f)
                        }
                        WeatherMode.CLOUDY -> {
                            engine.lightManager.setColor(keyInst, 0.90f, 0.93f, 0.98f)
                            engine.lightManager.setIntensity(keyInst, 78_000f)
                        }
                        WeatherMode.LIGHT_RAIN -> {
                            engine.lightManager.setColor(keyInst, 0.78f, 0.85f, 0.95f)
                            engine.lightManager.setIntensity(keyInst, 56_000f)
                        }
                    }
                }
                if (rimInst != 0) {
                    engine.lightManager.setColor(rimInst, 0.40f, 0.78f, 1.0f)
                    engine.lightManager.setIntensity(
                        rimInst,
                        when (weather) {
                            WeatherMode.CLEAR -> 28_000f
                            WeatherMode.CLOUDY -> 35_000f
                            WeatherMode.LIGHT_RAIN -> 40_000f
                        }
                    )
                }
            }
            TimeOfDay.SUNSET -> {
                if (keyInst != 0) {
                    engine.lightManager.setDirection(keyInst, -0.70f, -0.34f, -0.62f)
                    engine.lightManager.setColor(keyInst, 1.0f, 0.64f, 0.34f)
                    val mult = when (weather) {
                        WeatherMode.CLEAR -> 1.0f
                        WeatherMode.CLOUDY -> 0.72f
                        WeatherMode.LIGHT_RAIN -> 0.56f
                    }
                    engine.lightManager.setIntensity(keyInst, 92_000f * mult)
                }
                if (rimInst != 0) {
                    engine.lightManager.setColor(rimInst, 0.32f, 0.44f, 0.86f)
                    engine.lightManager.setIntensity(rimInst, 34_000f)
                }
            }
            TimeOfDay.NIGHT -> {
                if (keyInst != 0) {
                    engine.lightManager.setDirection(keyInst, -0.36f, -0.78f, -0.52f)
                    engine.lightManager.setColor(keyInst, 0.58f, 0.72f, 1.0f)
                    engine.lightManager.setIntensity(keyInst, 24_000f)
                }
                if (rimInst != 0) {
                    engine.lightManager.setColor(rimInst, 0.22f, 0.38f, 0.78f)
                    engine.lightManager.setIntensity(rimInst, 18_000f)
                }
            }
        }

        updateAtmosphereFog()
    }

    private fun updateAtmosphereFog() {
        if (!isDaylightOutdoor) return
        val (fogColor, density) = when (activeTimeOfDay) {
            TimeOfDay.DAYLIGHT -> when (activeWeather) {
                WeatherMode.CLEAR -> floatArrayOf(0.58f, 0.75f, 0.90f) to 0.0068f
                WeatherMode.CLOUDY -> floatArrayOf(0.54f, 0.60f, 0.66f) to 0.0115f
                WeatherMode.LIGHT_RAIN -> floatArrayOf(0.36f, 0.43f, 0.51f) to 0.0175f
            }
            TimeOfDay.SUNSET -> when (activeWeather) {
                WeatherMode.CLEAR -> floatArrayOf(0.76f, 0.44f, 0.34f) to 0.0082f
                WeatherMode.CLOUDY -> floatArrayOf(0.55f, 0.38f, 0.36f) to 0.0125f
                WeatherMode.LIGHT_RAIN -> floatArrayOf(0.36f, 0.30f, 0.35f) to 0.0175f
            }
            TimeOfDay.NIGHT -> floatArrayOf(0.06f, 0.09f, 0.16f) to 0.011f
        }
        view.fogOptions = View.FogOptions().apply {
            enabled = true
            distance = 32f
            cutOffDistance = 320f
            maximumOpacity = 0.70f
            height = 0f
            heightFalloff = 1.4f
            color = fogColor
            this.density = density
            inScatteringStart = 14f
            inScatteringSize = 36f
            fogColorFromIbl = false
        }
    }

    private fun buildStudioEnvironmentCubemap(): Texture {
        val size = 8
        val tex = Texture.Builder()
            .width(size)
            .height(size)
            .levels(1)
            .format(Texture.InternalFormat.RGB8)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .build(engine)

        for (face in Texture.CubemapFace.entries) {
            val buf = ByteBuffer.allocateDirect(size * size * 3)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val (r, g, b) = when (face) {
                        Texture.CubemapFace.POSITIVE_Y -> Triple(185, 215, 248)
                        Texture.CubemapFace.NEGATIVE_Y -> Triple(22, 30, 48)
                        else -> if (y < size / 2) Triple(125, 175, 232) else Triple(30, 42, 62)
                    }
                    buf.put(r.toByte()); buf.put(g.toByte()); buf.put(b.toByte())
                }
            }
            buf.flip()
            tex.setImage(
                engine, 0, 0, 0, face.ordinal, size, size, 1,
                Texture.PixelBufferDescriptor(buf, Texture.Format.RGB, Texture.Type.UBYTE)
            )
        }
        return tex
    }

    private fun buildOutdoorAtmosphereCubemap(timeOfDay: TimeOfDay, weather: WeatherMode): Texture {
        val size = 16
        val tex = Texture.Builder()
            .width(size)
            .height(size)
            .levels(1)
            .format(Texture.InternalFormat.RGB8)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .build(engine)

        val (zenith, horizon, ground) = when (timeOfDay) {
            TimeOfDay.DAYLIGHT -> when (weather) {
                WeatherMode.CLEAR -> Triple(
                    floatArrayOf(0.20f, 0.50f, 0.88f),
                    floatArrayOf(0.68f, 0.84f, 0.96f),
                    floatArrayOf(0.22f, 0.24f, 0.23f)
                )
                WeatherMode.CLOUDY -> Triple(
                    floatArrayOf(0.38f, 0.46f, 0.56f),
                    floatArrayOf(0.64f, 0.68f, 0.72f),
                    floatArrayOf(0.20f, 0.22f, 0.22f)
                )
                WeatherMode.LIGHT_RAIN -> Triple(
                    floatArrayOf(0.22f, 0.29f, 0.38f),
                    floatArrayOf(0.42f, 0.49f, 0.56f),
                    floatArrayOf(0.14f, 0.16f, 0.17f)
                )
            }
            TimeOfDay.SUNSET -> Triple(
                floatArrayOf(0.18f, 0.22f, 0.48f),
                floatArrayOf(0.95f, 0.54f, 0.28f),
                floatArrayOf(0.18f, 0.14f, 0.15f)
            )
            TimeOfDay.NIGHT -> Triple(
                floatArrayOf(0.02f, 0.04f, 0.11f),
                floatArrayOf(0.08f, 0.13f, 0.24f),
                floatArrayOf(0.04f, 0.05f, 0.08f)
            )
        }

        fun mix(a: FloatArray, b: FloatArray, t: Float, boost: Float = 0f): Triple<Int, Int, Int> {
            val k = t.coerceIn(0f, 1f)
            val r = ((a[0] * (1f - k) + b[0] * k + boost).coerceIn(0f, 1f) * 255f).toInt()
            val g = ((a[1] * (1f - k) + b[1] * k + boost * 0.72f).coerceIn(0f, 1f) * 255f).toInt()
            val bl = ((a[2] * (1f - k) + b[2] * k + boost * 0.45f).coerceIn(0f, 1f) * 255f).toInt()
            return Triple(r, g, bl)
        }

        for (face in Texture.CubemapFace.entries) {
            val buf = ByteBuffer.allocateDirect(size * size * 3)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val (r, g, b) = when (face) {
                        Texture.CubemapFace.POSITIVE_Y -> mix(zenith, zenith, 0f)
                        Texture.CubemapFace.NEGATIVE_Y -> mix(ground, ground, 0f)
                        else -> {
                            val v = y.toFloat() / (size - 1).toFloat()
                            val sunFaceBoost = if (
                                (face == Texture.CubemapFace.NEGATIVE_Z || face == Texture.CubemapFace.NEGATIVE_X) &&
                                timeOfDay != TimeOfDay.NIGHT &&
                                weather == WeatherMode.CLEAR
                            ) {
                                val dx = abs(x - size * 0.5f) / (size * 0.5f)
                                val dy = abs(y - size * 0.42f) / (size * 0.42f)
                                val dist = max(0f, 1f - (dx * dx + dy * dy))
                                dist.pow(3f) * if (timeOfDay == TimeOfDay.SUNSET) 0.45f else 0.25f
                            } else 0f

                            if (v <= 0.52f) {
                                mix(zenith, horizon, v / 0.52f, sunFaceBoost)
                            } else {
                                mix(horizon, ground, (v - 0.52f) / 0.48f)
                            }
                        }
                    }
                    buf.put(r.toByte()); buf.put(g.toByte()); buf.put(b.toByte())
                }
            }
            buf.flip()
            tex.setImage(
                engine, 0, 0, 0, face.ordinal, size, size, 1,
                Texture.PixelBufferDescriptor(buf, Texture.Format.RGB, Texture.Type.UBYTE)
            )
        }
        return tex
    }

    fun applyQuality(preset: GraphicsQuality) {
        activeQuality = preset
        val keyInst = engine.lightManager.getInstance(keyLightEntity)
        when (preset) {
            GraphicsQuality.LOW -> {
                view.antiAliasing = View.AntiAliasing.NONE
                view.dithering = View.Dithering.NONE
                view.setShadowingEnabled(false)
                view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply { enabled = false }
                view.bloomOptions = View.BloomOptions().apply { enabled = false }
                if (keyInst != 0) engine.lightManager.setShadowCaster(keyInst, false)
                view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
                    enabled = true
                    minScale = 0.70f
                    maxScale = 0.85f
                    quality = View.QualityLevel.LOW
                }
            }
            GraphicsQuality.MEDIUM -> {
                view.antiAliasing = View.AntiAliasing.FXAA
                view.dithering = View.Dithering.NONE
                view.setShadowingEnabled(true)
                view.setShadowType(View.ShadowType.PCF)
                view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                    enabled = true
                    radius = 0.36f
                    intensity = 0.85f
                    quality = View.QualityLevel.LOW
                }
                view.bloomOptions = View.BloomOptions().apply {
                    enabled = true
                    strength = 0.11f
                    resolution = 256
                    threshold = true
                    highlight = 1.0f
                }
                if (keyInst != 0) engine.lightManager.setShadowCaster(keyInst, true)
                view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
                    enabled = true
                    minScale = 0.85f
                    maxScale = 1.0f
                    quality = View.QualityLevel.MEDIUM
                }
            }
            GraphicsQuality.HIGH -> {
                view.antiAliasing = View.AntiAliasing.FXAA
                view.dithering = View.Dithering.TEMPORAL
                view.setShadowingEnabled(true)
                view.setShadowType(View.ShadowType.PCF)
                view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                    enabled = true
                    radius = 0.48f
                    intensity = 1.05f
                    quality = View.QualityLevel.MEDIUM
                }
                view.bloomOptions = View.BloomOptions().apply {
                    enabled = true
                    strength = 0.17f
                    resolution = 360
                    threshold = true
                    highlight = 0.92f
                }
                if (keyInst != 0) engine.lightManager.setShadowCaster(keyInst, true)
                view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
                    enabled = false
                }
            }
        }
        if (isDaylightOutdoor) {
            updateAtmosphereFog()
        }
    }

    fun renderFrame(frameTimeNanos: Long) {
        val sc = swapChain
        if (uiHelper.isReadyToRender && sc != null) {
            if (renderer.beginFrame(sc, frameTimeNanos)) {
                renderer.render(view)
                renderer.endFrame()
            }
        }
    }

    fun destroy() {
        uiHelper.detach()
        swapChain?.let { engine.destroySwapChain(it) }
        colorGrading?.let {
            view.colorGrading = null
            engine.destroyColorGrading(it)
        }
        skybox?.let { engine.destroySkybox(it) }
        skyTexture?.let { engine.destroyTexture(it) }
        indirectLight?.let { engine.destroyIndirectLight(it) }
        iblTexture?.let { engine.destroyTexture(it) }
        if (keyLightEntity != 0) engine.destroyEntity(keyLightEntity)
        if (rimLightEntity != 0) engine.destroyEntity(rimLightEntity)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.destroy()
    }
}
