package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pdg_settings")

enum class SteeringMode(val labelEn: String, val labelSw: String) {
    BUTTONS("Touch Arrows", "Mishale ya Kugusa"),
    WHEEL("Steering Wheel", "Usukani wa Skrini"),
    TILT("Tilt Sensor", "Kugeuza Simu")
}

enum class CameraViewMode(val labelEn: String, val labelSw: String) {
    CHASE("Follow Cam", "Kamera ya Nyuma"),
    CLOSE_CHASE("Close Chase", "Kamera ya Karibu"),
    HOOD("Hood Cam", "Kamera ya Mbele")
}

enum class GraphicsQuality(val labelEn: String, val labelSw: String) {
    LOW("Low", "Chini"),
    MEDIUM("Medium", "Wastani"),
    HIGH("High", "Juu")
}

enum class AppLanguage(val label: String) {
    ENGLISH("English"),
    KISWAHILI("Kiswahili")
}

enum class WeatherMode(val labelEn: String, val labelSw: String) {
    CLEAR("Clear Sky", "Anga Safi"),
    CLOUDY("Overcast", "Mawingu"),
    LIGHT_RAIN("Light Rain", "Mvua Nyepesi")
}

enum class TimeOfDay(val labelEn: String, val labelSw: String) {
    DAYLIGHT("Daylight", "Mchana"),
    SUNSET("Sunset", "Machweo"),
    NIGHT("Night", "Usiku")
}

data class GameSettings(
    val steeringMode: SteeringMode = SteeringMode.BUTTONS,
    val steeringSensitivity: Float = 1.0f,
    val cameraMode: CameraViewMode = CameraViewMode.CHASE,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val sfxVolume: Float = 0.85f,
    val engineVolume: Float = 0.80f,
    val musicVolume: Float = 0.0f,
    val soundEnabled: Boolean = true,
    val showMinimap: Boolean = true,
    val autoAccelerate: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val weatherMode: WeatherMode = WeatherMode.CLEAR,
    val timeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT,
    val hudScale: Float = 1.0f,
    val hudOpacity: Float = 0.85f
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val STEERING_MODE = stringPreferencesKey("steering_mode")
        val STEERING_SENSITIVITY = floatPreferencesKey("steering_sensitivity")
        val CAMERA_MODE = stringPreferencesKey("camera_mode")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val ENGINE_VOLUME = floatPreferencesKey("engine_volume")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SHOW_MINIMAP = booleanPreferencesKey("show_minimap")
        val AUTO_ACCELERATE = booleanPreferencesKey("auto_accelerate")
        val LANGUAGE = stringPreferencesKey("language")
        val WEATHER_MODE = stringPreferencesKey("weather_mode")
        val TIME_OF_DAY = stringPreferencesKey("time_of_day")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        val HUD_OPACITY = floatPreferencesKey("hud_opacity")
    }

    val settingsFlow: Flow<GameSettings> = context.dataStore.data.map { prefs ->
        GameSettings(
            steeringMode = prefs[Keys.STEERING_MODE]?.let { runCatching { SteeringMode.valueOf(it) }.getOrNull() }
                ?: SteeringMode.BUTTONS,
            steeringSensitivity = (prefs[Keys.STEERING_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.6f),
            cameraMode = prefs[Keys.CAMERA_MODE]?.let { runCatching { CameraViewMode.valueOf(it) }.getOrNull() }
                ?: CameraViewMode.CHASE,
            graphicsQuality = prefs[Keys.GRAPHICS_QUALITY]?.let { runCatching { GraphicsQuality.valueOf(it) }.getOrNull() }
                ?: GraphicsQuality.MEDIUM,
            sfxVolume = (prefs[Keys.SFX_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            engineVolume = (prefs[Keys.ENGINE_VOLUME] ?: 0.80f).coerceIn(0f, 1f),
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.0f).coerceIn(0f, 1f),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            showMinimap = prefs[Keys.SHOW_MINIMAP] ?: true,
            autoAccelerate = prefs[Keys.AUTO_ACCELERATE] ?: false,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH,
            weatherMode = prefs[Keys.WEATHER_MODE]?.let { runCatching { WeatherMode.valueOf(it) }.getOrNull() }
                ?: WeatherMode.CLEAR,
            timeOfDay = prefs[Keys.TIME_OF_DAY]?.let { runCatching { TimeOfDay.valueOf(it) }.getOrNull() }
                ?: TimeOfDay.DAYLIGHT,
            hudScale = (prefs[Keys.HUD_SCALE] ?: 1.0f).coerceIn(0.80f, 1.25f),
            hudOpacity = (prefs[Keys.HUD_OPACITY] ?: 0.85f).coerceIn(0.45f, 1.0f)
        )
    }

    suspend fun saveSettings(settings: GameSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STEERING_MODE] = settings.steeringMode.name
            prefs[Keys.STEERING_SENSITIVITY] = settings.steeringSensitivity.coerceIn(0.5f, 1.6f)
            prefs[Keys.CAMERA_MODE] = settings.cameraMode.name
            prefs[Keys.GRAPHICS_QUALITY] = settings.graphicsQuality.name
            prefs[Keys.SFX_VOLUME] = settings.sfxVolume.coerceIn(0f, 1f)
            prefs[Keys.ENGINE_VOLUME] = settings.engineVolume.coerceIn(0f, 1f)
            prefs[Keys.MUSIC_VOLUME] = settings.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.SOUND_ENABLED] = settings.soundEnabled
            prefs[Keys.SHOW_MINIMAP] = settings.showMinimap
            prefs[Keys.AUTO_ACCELERATE] = settings.autoAccelerate
            prefs[Keys.LANGUAGE] = settings.language.name
            prefs[Keys.WEATHER_MODE] = settings.weatherMode.name
            prefs[Keys.TIME_OF_DAY] = settings.timeOfDay.name
            prefs[Keys.HUD_SCALE] = settings.hudScale.coerceIn(0.80f, 1.25f)
            prefs[Keys.HUD_OPACITY] = settings.hudOpacity.coerceIn(0.45f, 1.0f)
        }
    }

    suspend fun setCameraMode(mode: CameraViewMode) {
        context.dataStore.edit { it[Keys.CAMERA_MODE] = mode.name }
    }

    suspend fun setWeatherMode(mode: WeatherMode) {
        context.dataStore.edit { it[Keys.WEATHER_MODE] = mode.name }
    }

    suspend fun setTimeOfDay(mode: TimeOfDay) {
        context.dataStore.edit { it[Keys.TIME_OF_DAY] = mode.name }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun resetToDefaults() {
        saveSettings(GameSettings())
    }
}
