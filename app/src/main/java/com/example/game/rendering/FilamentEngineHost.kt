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
            .contrast(1.10f)
            .vibrance(1.12f)
            .saturation(1.06f)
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
            .color(1.0f, 0.95f, 0.86f)
            .intensity(if (isDaylightOutdoor) 86_000f else 102_000f)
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
                WeatherMode.CLEAR -> 29_000f
                WeatherMode.CLOUDY -> 23_000f
                WeatherMode.LIGHT_RAIN -> 18_500f
            }
            TimeOfDay.SUNSET -> when (weather) {
                WeatherMode.CLEAR -> 24_500f
                WeatherMode.CLOUDY -> 19_000f
                WeatherMode.LIGHT_RAIN -> 14_500f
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
                0.96f, 1.00f, 1.08f,
                0.15f, 0.19f, 0.25f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0.05f, 0.05f, 0.06f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0.05f, 0.05f, 0.06f
            ) to when (weather) {
                WeatherMode.CLEAR -> 27_000f
                WeatherMode.CLOUDY -> 23_000f
                WeatherMode.LIGHT_RAIN -> 20_000f
            }
            TimeOfDay.SUNSET -> floatArrayOf(
                1.08f, 0.82f, 0.66f,
                0.22f, 0.15f, 0.13f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0.06f, 0.05f, 0.04f,
                0f, 0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0.06f, 0.05f, 0.04f
            ) to when (weather) {
                WeatherMode.CLEAR -> 26_000f
                WeatherMode.CLOUDY -> 22_000f
                WeatherMode.LIGHT_RAIN -> 18_500f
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
                            engine.lightManager.setColor(keyInst, 1.0f, 0.95f, 0.86f)
                            engine.lightManager.setIntensity(keyInst, 86_000f)
                        }
                        WeatherMode.CLOUDY -> {
                            engine.lightManager.setColor(keyInst, 0.88f, 0.92f, 0.98f)
                            engine.lightManager.setIntensity(keyInst, 64_000f)
                        }
                        WeatherMode.LIGHT_RAIN -> {
                            engine.lightManager.setColor(keyInst, 0.76f, 0.84f, 0.94f)
                            engine.lightManager.setIntensity(keyInst, 48_000f)
                        }
                    }
                }
                if (rimInst != 0) {
                    engine.lightManager.setColor(rimInst, 0.40f, 0.76f, 1.0f)
                    engine.lightManager.setIntensity(
                        rimInst,
                        when (weather) {
                            WeatherMode.CLEAR -> 22_000f
                            WeatherMode.CLOUDY -> 28_000f
                            WeatherMode.LIGHT_RAIN -> 32_000f
                        }
                    )
                }
            }
            TimeOfDay.SUNSET -> {
                if (keyInst != 0) {
                    engine.lightManager.setDirection(keyInst, -0.70f, -0.34f, -0.62f)
                    engine.lightManager.setColor(keyInst, 1.0f, 0.62f, 0.32f)
                    val mult = when (weather) {
                        WeatherMode.CLEAR -> 1.0f
                        WeatherMode.CLOUDY -> 0.72f
                        WeatherMode.LIGHT_RAIN -> 0.56f
                    }
                    engine.lightManager.setIntensity(keyInst, 78_000f * mult)
                }
                if (rimInst != 0) {
                    engine.lightManager.setColor(rimInst, 0.32f, 0.44f, 0.86f)
                    engine.lightManager.setIntensity(rimInst, 28_000f)
                }
            }
            TimeOfDay.NIGHT -> {
                if (keyInst != 0) {
                    engine.lightManager.setDirection(keyInst, -0.36f, -0.78f, -0.52f)
                    engine.lightManager.setColor(keyInst, 0.58f, 0.72f, 1.0f)
                    engine.lightManager.setIntensity(keyInst, 22_000f)
                }
                if (rimInst != 0) {
                    engine.lightManager.setColor(rimInst, 0.22f, 0.38f, 0.78f)
                    engine.lightManager.setIntensity(rimInst, 16_000f)
                }
            }
        }

        updateAtmosphereFog()
    }

    private fun updateAtmosphereFog() {
        if (!isDaylightOutdoor) return
        val (fogColor, density, fogDist, maxOpacity, inScatterStart) = when (activeTimeOfDay) {
            TimeOfDay.DAYLIGHT -> when (activeWeather) {
                WeatherMode.CLEAR -> FogParams(floatArrayOf(0.56f, 0.76f, 0.94f), 0.0026f, 88f, 0.36f, 48f)
                WeatherMode.CLOUDY -> FogParams(floatArrayOf(0.52f, 0.58f, 0.65f), 0.0068f, 68f, 0.52f, 34f)
                WeatherMode.LIGHT_RAIN -> FogParams(floatArrayOf(0.32f, 0.40f, 0.48f), 0.0125f, 50f, 0.62f, 24f)
            }
            TimeOfDay.SUNSET -> when (activeWeather) {
                WeatherMode.CLEAR -> FogParams(floatArrayOf(0.74f, 0.44f, 0.32f), 0.0048f, 74f, 0.46f, 38f)
                WeatherMode.CLOUDY -> FogParams(floatArrayOf(0.52f, 0.36f, 0.34f), 0.0085f, 62f, 0.56f, 30f)
                WeatherMode.LIGHT_RAIN -> FogParams(floatArrayOf(0.34f, 0.28f, 0.33f), 0.0135f, 48f, 0.64f, 22f)
            }
            TimeOfDay.NIGHT -> FogParams(floatArrayOf(0.05f, 0.08f, 0.15f), 0.0078f, 64f, 0.54f, 32f)
        }
        view.fogOptions = View.FogOptions().apply {
            enabled = true
            distance = fogDist
            cutOffDistance = 420f
            maximumOpacity = maxOpacity
            height = 0f
            heightFalloff = 1.4f
            color = fogColor
            this.density = density
            inScatteringStart = inScatterStart
            inScatteringSize = 56f
            fogColorFromIbl = false
        }
    }

    private data class FogParams(
        val color: FloatArray,
        val density: Float,
        val distance: Float,
        val maxOpacity: Float,
        val inScatterStart: Float
    )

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
        val size = 64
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
                    floatArrayOf(0.14f, 0.42f, 0.86f),
                    floatArrayOf(0.56f, 0.78f, 0.94f),
                    floatArrayOf(0.20f, 0.22f, 0.22f)
                )
                WeatherMode.CLOUDY -> Triple(
                    floatArrayOf(0.35f, 0.43f, 0.54f),
                    floatArrayOf(0.60f, 0.65f, 0.70f),
                    floatArrayOf(0.18f, 0.20f, 0.20f)
                )
                WeatherMode.LIGHT_RAIN -> Triple(
                    floatArrayOf(0.20f, 0.27f, 0.36f),
                    floatArrayOf(0.40f, 0.46f, 0.54f),
                    floatArrayOf(0.13f, 0.15f, 0.16f)
                )
            }
            TimeOfDay.SUNSET -> Triple(
                floatArrayOf(0.16f, 0.20f, 0.44f),
                floatArrayOf(0.92f, 0.50f, 0.26f),
                floatArrayOf(0.16f, 0.13f, 0.14f)
            )
            TimeOfDay.NIGHT -> Triple(
                floatArrayOf(0.015f, 0.03f, 0.09f),
                floatArrayOf(0.07f, 0.12f, 0.22f),
                floatArrayOf(0.03f, 0.04f, 0.07f)
            )
        }

        fun cloudMask(fx: Float, fy: Float, seed: Float): Float {
            val w1 = kotlin.math.sin((fx * 5.2f + seed).toDouble()).toFloat() *
                kotlin.math.cos((fy * 4.4f - seed * 0.6f).toDouble()).toFloat()
            val w2 = kotlin.math.sin((fx * 11.4f - fy * 6.8f).toDouble()).toFloat() * 0.45f
            return ((w1 + w2) - 0.18f).coerceIn(0f, 1f)
        }

        fun mix(
            a: FloatArray,
            b: FloatArray,
            t: Float,
            sunBoost: Float = 0f,
            cloudAmt: Float = 0f,
            starAmt: Float = 0f
        ): Triple<Int, Int, Int> {
            val k = t.coerceIn(0f, 1f)
            var r = a[0] * (1f - k) + b[0] * k + sunBoost
            var g = a[1] * (1f - k) + b[1] * k + sunBoost * 0.72f
            var bl = a[2] * (1f - k) + b[2] * k + sunBoost * 0.45f
            if (cloudAmt > 0f) {
                val cwR = if (timeOfDay == TimeOfDay.SUNSET) 0.96f else 0.94f
                val cwG = if (timeOfDay == TimeOfDay.SUNSET) 0.78f else 0.96f
                val cwB = if (timeOfDay == TimeOfDay.SUNSET) 0.66f else 0.99f
                r += (cwR - r) * cloudAmt
                g += (cwG - g) * cloudAmt
                bl += (cwB - bl) * cloudAmt
            }
            if (starAmt > 0f) {
                r += starAmt
                g += starAmt
                bl += starAmt * 1.1f
            }
            return Triple(
                (r.coerceIn(0f, 1f) * 255f).toInt(),
                (g.coerceIn(0f, 1f) * 255f).toInt(),
                (bl.coerceIn(0f, 1f) * 255f).toInt()
            )
        }

        for (face in Texture.CubemapFace.entries) {
            val buf = ByteBuffer.allocateDirect(size * size * 3)
            val faceSeed = face.ordinal * 1.37f
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val u = x.toFloat() / (size - 1).toFloat()
                    val v = y.toFloat() / (size - 1).toFloat()
                    val (r, g, b) = when (face) {
                        Texture.CubemapFace.POSITIVE_Y -> {
                            val cm = if (timeOfDay != TimeOfDay.NIGHT && weather != WeatherMode.LIGHT_RAIN) {
                                cloudMask(u, v, 0.4f) * (if (weather == WeatherMode.CLOUDY) 0.55f else 0.36f)
                            } else 0f
                            val star = if (timeOfDay == TimeOfDay.NIGHT && ((x * 73 + y * 139) % 97 == 0)) 0.75f else 0f
                            mix(zenith, zenith, 0f, cloudAmt = cm, starAmt = star)
                        }
                        Texture.CubemapFace.NEGATIVE_Y -> mix(ground, ground, 0f)
                        else -> {
                            val sunFaceBoost = if (
                                (face == Texture.CubemapFace.NEGATIVE_Z || face == Texture.CubemapFace.NEGATIVE_X) &&
                                timeOfDay != TimeOfDay.NIGHT &&
                                weather == WeatherMode.CLEAR
                            ) {
                                val dx = abs(u - 0.50f) * 2.0f
                                val dy = abs(v - 0.38f) * 2.4f
                                val dist = max(0f, 1f - (dx * dx + dy * dy))
                                dist.pow(3.5f) * if (timeOfDay == TimeOfDay.SUNSET) 0.48f else 0.30f
                            } else 0f

                            val cloudFade = if (v < 0.46f && timeOfDay != TimeOfDay.NIGHT && weather != WeatherMode.LIGHT_RAIN) {
                                val band = 1f - abs(v - 0.25f) / 0.25f
                                cloudMask(u, v, faceSeed) * band.coerceIn(0f, 1f) * if (weather == WeatherMode.CLOUDY) 0.52f else 0.34f
                            } else 0f

                            val star = if (timeOfDay == TimeOfDay.NIGHT && v < 0.42f && ((x * 59 + y * 107 + face.ordinal * 23) % 131 == 0)) 0.65f else 0f

                            if (v <= 0.52f) {
                                mix(zenith, horizon, v / 0.52f, sunFaceBoost, cloudFade, star)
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

    @Volatile
    private var isDestroyed = false

    fun renderFrame(frameTimeNanos: Long) {
        if (isDestroyed) return
        val sc = swapChain
        if (uiHelper.isReadyToRender && sc != null) {
            runCatching {
                if (renderer.beginFrame(sc, frameTimeNanos)) {
                    renderer.render(view)
                    renderer.endFrame()
                }
            }
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        runCatching { uiHelper.detach() }
        runCatching { engine.flushAndWait() }
        swapChain?.let {
            runCatching { engine.destroySwapChain(it) }
            swapChain = null
        }
        colorGrading?.let {
            view.colorGrading = null
            runCatching { engine.destroyColorGrading(it) }
        }
        skybox?.let { runCatching { engine.destroySkybox(it) } }
        skyTexture?.let { runCatching { engine.destroyTexture(it) } }
        indirectLight?.let { runCatching { engine.destroyIndirectLight(it) } }
        iblTexture?.let { runCatching { engine.destroyTexture(it) } }
        if (keyLightEntity != 0) runCatching { engine.destroyEntity(keyLightEntity) }
        if (rimLightEntity != 0) runCatching { engine.destroyEntity(rimLightEntity) }
        runCatching { engine.destroyCameraComponent(cameraEntity) }
        runCatching { EntityManager.get().destroy(cameraEntity) }
        runCatching { engine.destroyView(view) }
        runCatching { engine.destroyScene(scene) }
        runCatching { engine.destroyRenderer(renderer) }
        runCatching { engine.destroy() }
    }
}
