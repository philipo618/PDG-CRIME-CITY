package com.example.game.engine

import android.content.Context
import android.util.Log
import android.view.Choreographer
import android.view.SurfaceView
import com.example.data.local.CameraViewMode
import com.example.data.local.GameSettings
import com.example.data.local.SteeringMode
import com.example.data.local.TimeOfDay
import com.example.data.local.VehicleUnlockEntity
import com.example.data.local.WeatherMode
import com.example.game.audio.PdgAudioEngine
import com.example.game.camera.CameraController
import com.example.game.controls.InputController
import com.example.game.controls.TiltSteeringSensor
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionManager
import com.example.game.missions.MissionProgress
import com.example.game.missions.MissionSpec
import com.example.game.missions.MissionType
import com.example.game.missions.StoryObjectiveType
import com.example.game.physics.ArcadeVehiclePhysics
import com.example.game.physics.VehiclePhysicsState
import com.example.game.police.PolicePursuitManager
import com.example.game.police.PolicePursuitState
import com.example.game.rendering.DrivingWorldScene
import com.example.game.rendering.FilamentEngineHost
import com.example.game.rendering.GlbAssetLoader
import com.example.game.scene.SceneGraphManager
import com.example.game.vehicle.CharacterOutfit
import com.example.game.vehicle.VehicleCatalog
import com.example.game.vehicle.VehicleController
import com.example.game.vehicle.VehicleCustomizationCatalog
import com.example.game.vehicle.VehicleSpec
import com.example.game.world.CityDistrict
import com.example.game.world.CityWorldLayout
import com.example.game.world.TrafficAndPedestrianSim
import com.example.game.world.TrafficSignalPhase
import com.example.game.world.WorldEnvironmentManager
import com.example.game.world.WorldPoi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

enum class EngineLifecycleState {
    UNINITIALIZED,
    READY,
    RUNNING,
    PAUSED,
    RELEASED
}

data class MinimapBlip(
    val x: Float,
    val z: Float,
    val isCheckpoint: Boolean = false,
    val isPetrol: Boolean = false,
    val isRacer: Boolean = false,
    val isPolice: Boolean = false,
    val isWaypoint: Boolean = false
)

data class DrivingHudTelemetry(
    val isWorldReady: Boolean = false,
    val worldLoadError: String? = null,
    val vehicleState: VehiclePhysicsState = VehiclePhysicsState(),
    val missionProgress: MissionProgress = MissionProgress(MissionCatalog.FREE_ROAM),
    val policeState: PolicePursuitState = PolicePursuitState(),
    val signalPhase: TrafficSignalPhase = TrafficSignalPhase.GREEN_NS,
    val trafficBlips: List<MinimapBlip> = emptyList(),
    val policeBlips: List<MinimapBlip> = emptyList(),
    val pedestrianFallbackActive: Boolean = false,
    val activeVehicleName: String = VehicleCatalog.APEX_GT_R8.name,
    val activeStreetName: String = "Samora Avenue • Dar es Salaam",
    val activeDistrict: CityDistrict = CityDistrict.DOWNTOWN_CBD,
    val nearbyPoi: WorldPoi? = null,
    val customWaypoint: Pair<Float, Float>? = null,
    val weatherMode: WeatherMode = WeatherMode.CLEAR,
    val timeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT
)

/**
 * Core GameEngine coordinator integrating Google Filament 3D rendering, 5x5 Tanzanian Crime City world,
 * fixed-timestep vehicle & on-foot physics, Police Pursuit AI, Story & Side Missions, POIs, and audio.
 */
class GameEngine(
    context: Context,
    surfaceView: SurfaceView,
    private val audioEngine: PdgAudioEngine,
    private var activeVehicleSpec: VehicleSpec = VehicleCatalog.APEX_GT_R8,
    initialUpgrades: VehicleUnlockEntity? = null,
    initialMission: MissionSpec = MissionCatalog.FREE_ROAM,
    initialSettings: GameSettings = GameSettings(),
    initialMaxHp: Float = 100f,
    initialStaminaLevel: Int = 1,
    initialArmorLevel: Int = 1,
    initialJammerLevel: Int = 1,
    initialOutfit: CharacterOutfit = CharacterOutfit.TANZANIA_PRIDE,
    initialWaypoint: Pair<Float, Float>? = null,
    private val onPoiInteract: (WorldPoi) -> Unit = {},
    private val onStoryDecisionRecorded: (flag: String, totalBonusCredits: Int) -> Unit = { _, _ -> },
    private val onMissionOutcome: (completed: Boolean, progress: MissionProgress, physicsState: VehiclePhysicsState) -> Unit = { _, _, _ -> }
) {
    val host = FilamentEngineHost(surfaceView, isDaylightOutdoor = true)
    val assetLoader = GlbAssetLoader(context, host.engine)
    val sceneGraph = SceneGraphManager(host.engine, host.scene)
    val cameraController = CameraController()
    val inputController = InputController()
    val tiltSensor = TiltSteeringSensor(context)
    val physics = ArcadeVehiclePhysics(activeVehicleSpec, initialUpgrades ?: VehicleUnlockEntity(activeVehicleSpec.id, true))
    val vehicleController = VehicleController(activeVehicleSpec, physics)
    val missionManager = MissionManager()
    val policeManager = PolicePursuitManager()
    val worldManager = WorldEnvironmentManager()
    val trafficSim = TrafficAndPedestrianSim()
    val worldScene = DrivingWorldScene(assetLoader, sceneGraph, host.engine, context.applicationContext)

    private val engineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        Log.e("PDG_ENGINE", "Async world mount failed", throwable)
        if (lifecycleState != EngineLifecycleState.RELEASED) {
            worldLoadError = throwable.localizedMessage ?: "Failed to load city scene"
            publishTelemetry()
        }
    }
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob() + engineExceptionHandler)
    private var mountJob: Job? = null
    private val choreographer = Choreographer.getInstance()

    private var customWaypoint: Pair<Float, Float>? = initialWaypoint
    private var activeOutfit: CharacterOutfit = initialOutfit
    private var jammerLevel: Int = initialJammerLevel.coerceIn(1, 5)
    private var lastRecordedStoryFlag: String? = null
    private var prevInteractPressed = false
    private var actionCooldownSec = 0f

    private val _telemetry = MutableStateFlow(
        DrivingHudTelemetry(
            activeVehicleName = activeVehicleSpec.name,
            missionProgress = missionManager.state,
            weatherMode = initialSettings.weatherMode,
            timeOfDay = initialSettings.timeOfDay,
            customWaypoint = initialWaypoint
        )
    )
    val telemetry: StateFlow<DrivingHudTelemetry> = _telemetry.asStateFlow()

    var lifecycleState: EngineLifecycleState = EngineLifecycleState.READY
        private set

    var settings: GameSettings = initialSettings
        private set

    private var lastFrameNanos = 0L
    private var hudPublishAccum = 0f
    private var beaconSpinDeg = 0f
    private var worldLoaded = false
    private var worldLoadError: String? = null
    private var outcomeReported = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (lifecycleState == EngineLifecycleState.RELEASED) return
            choreographer.postFrameCallback(this)

            val dt = if (lastFrameNanos == 0L) 0.016f
            else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = frameTimeNanos

            stepFrame(dt, frameTimeNanos)
        }
    }

    init {
        host.applyQuality(initialSettings.graphicsQuality)
        host.applyEnvironmentLighting(initialSettings.timeOfDay, initialSettings.weatherMode)
        audioEngine.applyVolumeSettings(
            enabled = initialSettings.soundEnabled,
            engineVol = initialSettings.engineVolume,
            sfxVol = initialSettings.sfxVolume,
            musicVol = initialSettings.musicVolume
        )
        physics.configureCharacterStats(initialMaxHp, initialStaminaLevel, initialArmorLevel)
        policeManager.reset(jammerLevel)
        startSession(initialMission, activeVehicleSpec, initialUpgrades)
        launchWorldLoad()
    }

    fun retryWorldLoad() {
        if (lifecycleState == EngineLifecycleState.RELEASED) return
        if (worldLoaded || mountJob?.isActive == true) return
        launchWorldLoad()
    }

    private fun launchWorldLoad() {
        worldLoadError = null
        publishTelemetry()
        mountJob?.cancel()
        mountJob = scope.launch {
            try {
                worldScene.mountCityAndActors(
                    quality = settings.graphicsQuality,
                    playerSpec = activeVehicleSpec,
                    characterOutfit = activeOutfit,
                    trafficAgents = trafficSim.trafficAgents,
                    pedestrians = trafficSim.pedestrianAgents,
                    initialTimeOfDay = settings.timeOfDay,
                    onPlayerLoaded = { asset, wheels, roofSign, lamps ->
                        if (lifecycleState == EngineLifecycleState.RELEASED) return@mountCityAndActors
                        vehicleController.bindAsset(host.engine, asset)
                        vehicleController.bindProceduralAttachments(wheels, roofSign, lamps)
                        vehicleController.syncVisuals(host.engine, sceneGraph, asset, 0.016f)
                    }
                )
                if (lifecycleState == EngineLifecycleState.RELEASED) return@launch
                worldLoaded = true
                worldLoadError = null
                publishTelemetry()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("PDG_ENGINE", "City scene load crashed", t)
                if (lifecycleState != EngineLifecycleState.RELEASED) {
                    worldLoadError = t.localizedMessage ?: "Unable to initialize 3D city scene"
                    publishTelemetry()
                }
            }
        }
    }

    fun startSession(
        mission: MissionSpec,
        vehicle: VehicleSpec,
        upgrades: VehicleUnlockEntity?
    ) {
        activeVehicleSpec = vehicle
        outcomeReported = false
        lastRecordedStoryFlag = null
        prevInteractPressed = false
        actionCooldownSec = 0f

        val paintColor = VehicleCustomizationCatalog.colorById(
            upgrades?.paintColorId?.takeIf { it.isNotBlank() } ?: vehicle.defaultPaintColorId
        )
        val paintFinish = VehicleCustomizationCatalog.finishById(
            upgrades?.paintFinishId?.takeIf { it.isNotBlank() } ?: vehicle.defaultPaintFinishId
        )
        vehicleController.updateSpec(vehicle)
        vehicleController.setAppearance(paintColor, paintFinish)

        physics.reset(
            spec = vehicle,
            upgradeEntity = upgrades,
            spawnX = mission.spawnX,
            spawnZ = mission.spawnZ,
            yawDeg = mission.spawnYawDeg,
            weatherMode = settings.weatherMode
        )
        if ((settings.timeOfDay == TimeOfDay.NIGHT || settings.weatherMode == WeatherMode.LIGHT_RAIN) &&
            !physics.state.headlightsOn
        ) {
            physics.toggleHeadlights()
        }
        worldScene.playerAsset?.let { asset ->
            vehicleController.bindAsset(host.engine, asset)
        }
        worldScene.tireEffectsPool.resetVisuals()
        missionManager.startMission(mission)
        policeManager.reset(jammerLevel)
        trafficSim.reset(includeRivalRacers = mission.hasRivals, includeExtraStreetTraffic = true)
        cameraController.reset()
        inputController.reset()
        publishTelemetry()
    }

    fun updateSettings(newSettings: GameSettings) {
        val weatherChanged = newSettings.weatherMode != settings.weatherMode
        val timeChanged = newSettings.timeOfDay != settings.timeOfDay
        settings = newSettings
        host.applyQuality(newSettings.graphicsQuality)
        if (weatherChanged || timeChanged) {
            host.applyEnvironmentLighting(newSettings.timeOfDay, newSettings.weatherMode)
            if (weatherChanged) {
                physics.setWeather(newSettings.weatherMode)
            }
            if (timeChanged) {
                worldScene.applyTimeOfDay(newSettings.timeOfDay)
                if (newSettings.timeOfDay == TimeOfDay.NIGHT && !physics.state.headlightsOn) {
                    physics.toggleHeadlights()
                }
            }
        }
        audioEngine.applyVolumeSettings(
            enabled = newSettings.soundEnabled,
            engineVol = newSettings.engineVolume,
            sfxVol = newSettings.sfxVolume,
            musicVol = newSettings.musicVolume
        )
        if (lifecycleState == EngineLifecycleState.RUNNING &&
            newSettings.steeringMode == SteeringMode.TILT
        ) {
            tiltSensor.start()
        } else {
            tiltSensor.stop()
        }
        publishTelemetry()
    }

    fun updateCharacterProgress(
        maxHp: Float,
        staminaLv: Int,
        armorLv: Int,
        jammerLv: Int,
        outfit: CharacterOutfit
    ) {
        jammerLevel = jammerLv.coerceIn(1, 5)
        activeOutfit = outfit
        physics.configureCharacterStats(maxHp, staminaLv, armorLv)
        policeManager.setJammerLevel(jammerLevel)
        worldScene.applyCharacterOutfit(outfit)
        publishTelemetry()
    }

    fun setCustomWaypoint(x: Float, z: Float) {
        customWaypoint = x.coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT) to
            z.coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
        publishTelemetry()
    }

    fun clearCustomWaypoint() {
        customWaypoint = null
        publishTelemetry()
    }

    fun submitStoryDecision(useOptionA: Boolean) {
        missionManager.submitStoryDecision(useOptionA)
        val flag = missionManager.state.recordedStoryFlag
        if (flag != null && flag != lastRecordedStoryFlag) {
            lastRecordedStoryFlag = flag
            onStoryDecisionRecorded(flag, missionManager.state.decisionBonusCredits)
        }
        audioEngine.playCheckpointCleared()
        publishTelemetry()
    }

    fun dismissStoryDialogue() {
        missionManager.dismissDialogue()
        publishTelemetry()
    }

    fun clearWantedAtSafeHouse() {
        policeManager.clearWanted(countedAsEvade = true)
        physics.healPlayer(100f)
        audioEngine.playCheckpointCleared()
        publishTelemetry()
    }

    fun healPlayerAtPoi(amount: Float = 100f) {
        physics.healPlayer(amount)
        audioEngine.playInteractPulse()
        publishTelemetry()
    }

    fun cycleCameraMode(): CameraViewMode {
        val modes = CameraViewMode.entries
        val next = modes[(modes.indexOf(settings.cameraMode) + 1) % modes.size]
        settings = settings.copy(cameraMode = next)
        return next
    }

    fun cycleTimeOfDay(): TimeOfDay {
        val entries = TimeOfDay.entries
        val next = entries[(entries.indexOf(settings.timeOfDay) + 1) % entries.size]
        settings = settings.copy(timeOfDay = next)
        host.applyEnvironmentLighting(next, settings.weatherMode)
        worldScene.applyTimeOfDay(next)
        if (next == TimeOfDay.NIGHT && !physics.state.headlightsOn) {
            physics.toggleHeadlights()
        } else if (next == TimeOfDay.DAYLIGHT && settings.weatherMode == WeatherMode.CLEAR && physics.state.headlightsOn) {
            physics.toggleHeadlights()
        }
        publishTelemetry()
        return next
    }

    fun toggleHeadlights() {
        physics.toggleHeadlights()
        publishTelemetry()
    }

    fun toggleLeftIndicator() {
        physics.toggleLeftSignal()
        publishTelemetry()
    }

    fun toggleRightIndicator() {
        physics.toggleRightSignal()
        publishTelemetry()
    }

    fun recoverStuckCar() {
        physics.resetToNearestRoad()
        cameraController.reset()
        publishTelemetry()
    }

    fun toggleOnFootMode(): Boolean {
        val changed = if (!physics.state.isOnFoot) {
            physics.exitVehicle()
        } else {
            physics.enterVehicle()
        }
        if (changed) {
            cameraController.reset()
            inputController.reset()
            publishTelemetry()
        }
        return changed
    }

    fun start() {
        if (lifecycleState == EngineLifecycleState.RELEASED) return
        if (lifecycleState != EngineLifecycleState.RUNNING) {
            lifecycleState = EngineLifecycleState.RUNNING
            lastFrameNanos = 0L
            choreographer.removeFrameCallback(frameCallback)
            choreographer.postFrameCallback(frameCallback)
            audioEngine.startLoop()
            if (settings.steeringMode == SteeringMode.TILT) {
                tiltSensor.start()
            }
        }
    }

    fun pause() {
        if (lifecycleState == EngineLifecycleState.RUNNING) {
            lifecycleState = EngineLifecycleState.PAUSED
            choreographer.removeFrameCallback(frameCallback)
            inputController.reset()
            tiltSensor.stop()
            audioEngine.pauseLoop()
        }
    }

    fun stepFrame(dt: Float, frameTimeNanos: Long) {
        if (lifecycleState == EngineLifecycleState.RUNNING && worldLoaded) {
            val rawInput = inputController.currentInput
            val interactEdge = rawInput.interact && !prevInteractPressed
            prevInteractPressed = rawInput.interact

            if (actionCooldownSec > 0f) {
                actionCooldownSec = (actionCooldownSec - dt).coerceAtLeast(0f)
            }

            val effectiveSteer = if (settings.steeringMode == SteeringMode.TILT) {
                tiltSensor.steerValue
            } else {
                rawInput.steer
            }
            val effectiveThrottle = if (settings.autoAccelerate && rawInput.brake < 0.1f) {
                maxOf(rawInput.throttle, 0.85f)
            } else {
                rawInput.throttle
            }
            val effectiveInput = rawInput.copy(
                throttle = effectiveThrottle,
                steer = effectiveSteer
            )

            val prevX = if (physics.state.isOnFoot) physics.state.charX else physics.state.x
            val prevZ = if (physics.state.isOnFoot) physics.state.charZ else physics.state.z

            trafficSim.step(
                dtRaw = dt,
                playerX = prevX,
                playerZ = prevZ,
                sirenActive = policeManager.state.sirenActive,
                hostilePulseActive = rawInput.action
            )
            policeManager.step(
                dtRaw = dt,
                playerX = prevX,
                playerZ = prevZ,
                playerCrouchingInShadows = physics.state.isOnFoot && physics.state.isCrouching
            )

            physics.step(
                dtRaw = dt,
                input = effectiveInput,
                steeringSensitivity = settings.steeringSensitivity,
                trafficColliders = trafficSim.colliders() + policeManager.colliders(),
                pedestrianCapsules = trafficSim.pedestrianCapsules(),
                weatherMode = settings.weatherMode
            )

            val st = physics.state
            if (st.lastImpactIntensity > 0.18f) {
                audioEngine.playCollision(st.lastImpactIntensity)
                st.lastImpactLayer?.let { layer ->
                    policeManager.onVehicleCollisionImpact(layer, st.lastImpactIntensity)
                }
            }

            val activeX = if (st.isOnFoot) st.charX else st.x
            val activeZ = if (st.isOnFoot) st.charZ else st.z
            val activeYaw = if (st.isOnFoot) st.charYawDeg else st.yawDeg

            // Hostile action button (on-foot strike / vehicle horn-boost pulse)
            if (rawInput.action && actionCooldownSec <= 0f) {
                actionCooldownSec = 0.45f
                if (st.isOnFoot) {
                    physics.triggerInteractAnim(0.55f)
                }
                audioEngine.playActionPulse()
                val nearCrowdOrUnit = trafficSim.pedestrianAgents.any {
                    hypot(it.x - activeX, it.z - activeZ) < 6.5f
                } || policeManager.state.units.any {
                    it.active && hypot(it.x - activeX, it.z - activeZ) < 12f
                }
                policeManager.onPlayerHostileAction(nearPoliceOrCrowd = nearCrowdOrUnit)
            }

            val currentNearbyPoi = findNearbyPoi(activeX, activeZ)
            val mState = missionManager.state

            if (interactEdge) {
                if (st.isOnFoot) {
                    physics.triggerInteractAnim(0.85f)
                }
                val distToStep = hypot(mState.activeTargetX - activeX, mState.activeTargetZ - activeZ)
                if (mState.mission.isStoryMission &&
                    mState.activeStepType == StoryObjectiveType.ENTER_TARGET_VEHICLE &&
                    distToStep <= 7.5f
                ) {
                    physics.teleportVehicleAndBoard(mState.activeTargetX, mState.activeTargetZ, st.yawDeg)
                    audioEngine.playInteractPulse()
                } else if (currentNearbyPoi != null) {
                    audioEngine.playInteractPulse()
                    onPoiInteract(currentNearbyPoi)
                }
            }

            // Clear custom GPS waypoint once arrived within 7m
            customWaypoint?.let { (wx, wz) ->
                if (hypot(wx - activeX, wz - activeZ) <= 7.0f) {
                    customWaypoint = null
                    audioEngine.playInteractPulse()
                }
            }

            audioEngine.updateTelemetry(
                rpmNorm = if (st.isOnFoot) 0.12f else st.rpmNorm,
                throttle = if (st.isOnFoot) 0f else effectiveInput.throttle,
                isDrifting = !st.isOnFoot && st.isDrifting,
                isNitro = !st.isOnFoot && st.isNitroActive,
                isOnFoot = st.isOnFoot,
                footSpeedMs = st.charSpeedMs,
                sirenActive = policeManager.state.sirenActive
            )

            val prevCheckpoint = missionManager.state.checkpointIndex
            val nitroReward = missionManager.update(
                dt = dt,
                playerX = activeX,
                playerZ = activeZ,
                playerYawDeg = activeYaw,
                effectiveDriftScore = st.driftScore,
                activeWantedStars = policeManager.state.wantedStars,
                interactTriggered = interactEdge,
                playerIsOnFoot = st.isOnFoot
            )

            val pendingStars = missionManager.consumePendingWantedTrigger()
            if (pendingStars > 0) {
                policeManager.forceWantedStars(pendingStars)
            }

            if (nitroReward > 0f) {
                physics.addNitro(nitroReward)
                audioEngine.playCheckpointCleared()
            } else if (missionManager.state.checkpointIndex > prevCheckpoint) {
                audioEngine.playCheckpointCleared()
            }

            // Check player HP depletion (e.g. heavy police/impact trauma)
            if (st.playerHealth <= 0f) {
                if (missionManager.state.mission.type != MissionType.FREE_ROAM && !outcomeReported) {
                    outcomeReported = true
                    audioEngine.playMissionFinished(false)
                    onMissionOutcome(
                        false,
                        missionManager.state.copy(failed = true, failureReason = "Incapacitated"),
                        st
                    )
                } else {
                    policeManager.clearWanted(countedAsEvade = false)
                    physics.healPlayer(100f)
                    physics.resetToNearestRoad()
                }
            }

            if (!outcomeReported && (missionManager.state.completed || missionManager.state.failed)) {
                outcomeReported = true
                audioEngine.playMissionFinished(missionManager.state.completed)
                onMissionOutcome(missionManager.state.completed, missionManager.state, st)
            }

            beaconSpinDeg = (beaconSpinDeg + 55f * dt) % 360f
            worldScene.playerAsset?.let { pAsset ->
                vehicleController.syncVisuals(host.engine, sceneGraph, pAsset, dt)
            }
            worldScene.updateDynamicActors(
                dt = dt,
                missionProgress = missionManager.state,
                beaconSpinDeg = beaconSpinDeg,
                trafficAgents = trafficSim.trafficAgents,
                pedestrians = trafficSim.pedestrianAgents,
                policeState = policeManager.state,
                playerState = st,
                playerSpec = activeVehicleSpec,
                signalPhase = trafficSim.signalPhase,
                customWaypoint = customWaypoint,
                cameraMode = settings.cameraMode,
                weatherMode = settings.weatherMode
            )
            val targetFov = cameraController.updateFollowCamera(
                camera = host.camera,
                target = st,
                mode = settings.cameraMode,
                dt = dt
            )
            host.setFovDeg(targetFov)

            hudPublishAccum += dt
            if (hudPublishAccum >= 0.05f) {
                hudPublishAccum = 0f
                publishTelemetry()
            }
        } else {
            val st = physics.state
            val targetFov = cameraController.updateFollowCamera(
                camera = host.camera,
                target = st,
                mode = settings.cameraMode,
                dt = 0.016f
            )
            host.setFovDeg(targetFov)
        }

        host.renderFrame(frameTimeNanos)
    }

    private fun findNearbyPoi(x: Float, z: Float): WorldPoi? {
        var best: WorldPoi? = null
        var bestDist = Float.MAX_VALUE
        for (poi in CityWorldLayout.worldPois) {
            val d = hypot(poi.x - x, poi.z - z)
            if (d <= poi.interactRadius && d < bestDist) {
                best = poi
                bestDist = d
            }
        }
        return best
    }

    private fun publishTelemetry() {
        val st = physics.state
        val px = if (st.isOnFoot) st.charX else st.x
        val pz = if (st.isOnFoot) st.charZ else st.z
        val district = CityWorldLayout.districtAt(px, pz)
        val street = when {
            abs(px) < 10f && abs(pz) < 10f -> "Central 4-Way Plaza • ${district.labelEn}"
            pz < -48f -> "Masaki Coastal Highway • ${district.labelEn}"
            pz > 48f -> "Kurasini - Southern Hills Rd • ${district.labelEn}"
            px > 48f -> "Nyerere Airport Expressway • ${district.labelEn}"
            else -> "Samora Avenue • ${district.labelEn}"
        }
        val trafficBlips = trafficSim.trafficAgents.map {
            MinimapBlip(x = it.x, z = it.z, isRacer = it.isRacer)
        }
        val policeBlips = policeManager.state.units.filter { it.active }.map {
            MinimapBlip(x = it.x, z = it.z, isPolice = true)
        }
        _telemetry.value = DrivingHudTelemetry(
            isWorldReady = worldLoaded,
            worldLoadError = worldLoadError,
            vehicleState = st,
            missionProgress = missionManager.state,
            policeState = policeManager.state,
            signalPhase = trafficSim.signalPhase,
            trafficBlips = trafficBlips,
            policeBlips = policeBlips,
            pedestrianFallbackActive = worldScene.pedestrianFallbackTriggered,
            activeVehicleName = activeVehicleSpec.name,
            activeStreetName = street,
            activeDistrict = district,
            nearbyPoi = findNearbyPoi(px, pz),
            customWaypoint = customWaypoint,
            weatherMode = settings.weatherMode,
            timeOfDay = settings.timeOfDay
        )
    }

    fun release() {
        if (lifecycleState == EngineLifecycleState.RELEASED) return
        lifecycleState = EngineLifecycleState.RELEASED
        choreographer.removeFrameCallback(frameCallback)
        tiltSensor.stop()
        inputController.reset()
        audioEngine.pauseLoop()
        scope.cancel()
        worldScene.release()
        sceneGraph.clearTracked().forEach { assetLoader.destroyAsset(it) }
        assetLoader.destroy()
        host.destroy()
    }
}
