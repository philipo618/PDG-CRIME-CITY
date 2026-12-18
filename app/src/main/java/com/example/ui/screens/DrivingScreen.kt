package com.example.ui.screens

import android.app.Activity
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CameraViewMode
import com.example.data.local.CareerState
import com.example.data.local.CharacterPerkType
import com.example.data.local.GameSettings
import com.example.data.local.MissionResultSummary
import com.example.data.local.TimeOfDay
import com.example.game.audio.PdgAudioEngine
import com.example.game.engine.DrivingHudTelemetry
import com.example.game.engine.GameEngine
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionProgress
import com.example.game.missions.MissionSpec
import com.example.game.missions.MissionType
import com.example.game.missions.StoryCatalog
import com.example.game.physics.VehiclePhysicsState
import com.example.game.world.WorldPoi
import com.example.ui.PdgUiStrings
import com.example.ui.components.DrivingHudOverlay
import com.example.ui.components.PoiInteractionModal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.TextPrimary

@Composable
fun DrivingScreen(
    missionId: String,
    career: CareerState,
    settings: GameSettings,
    strings: PdgUiStrings,
    audioEngine: PdgAudioEngine,
    missionResult: MissionResultSummary?,
    hasNextMission: Boolean,
    activeStoryMission: MissionSpec,
    onUpgradePerk: (CharacterPerkType) -> Unit,
    onPurchaseService: (cost: Int, message: String, onDone: () -> Unit) -> Unit,
    onSaveWaypoint: (Float?, Float?) -> Unit,
    onRecordStoryDecision: (flag: String, bonusCredits: Int) -> Unit,
    onMissionOutcome: (Boolean, MissionProgress, VehiclePhysicsState) -> Unit,
    onFreeRoamCommit: (Float, Int) -> Unit,
    onCameraCyclePersist: (CameraViewMode) -> Unit,
    onTimeOfDayCyclePersist: (TimeOfDay) -> Unit = {},
    onClearResult: () -> Unit,
    onNavigateMission: (String) -> Unit,
    onReturnToGarage: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val initialMission = remember(missionId) { MissionCatalog.byId(missionId) }

    var engineRef by remember { mutableStateOf<GameEngine?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var showMapOverlay by remember { mutableStateOf(false) }
    var activePoiOverlay by remember { mutableStateOf<WorldPoi?>(null) }

    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }
    var wheelSteer by remember { mutableFloatStateOf(0f) }
    var gasHeld by remember { mutableStateOf(false) }
    var brakeHeld by remember { mutableStateOf(false) }
    var handbrakeHeld by remember { mutableStateOf(false) }
    var nitroHeld by remember { mutableStateOf(false) }

    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var sprintHeld by remember { mutableStateOf(false) }
    var jumpHeld by remember { mutableStateOf(false) }
    var crouchToggled by remember { mutableStateOf(false) }
    var interactHeld by remember { mutableStateOf(false) }
    var actionHeld by remember { mutableStateOf(false) }

    fun syncInputsToEngine() {
        val steer = when {
            leftHeld && !rightHeld -> -1f
            rightHeld && !leftHeld -> 1f
            else -> wheelSteer
        }
        engineRef?.inputController?.update(
            throttle = if (gasHeld) 1f else 0f,
            brake = if (brakeHeld) 1f else 0f,
            steer = steer,
            handbrake = handbrakeHeld,
            nitro = nitroHeld,
            moveX = joyX,
            moveY = joyY,
            sprint = sprintHeld,
            jump = jumpHeld,
            crouch = crouchToggled,
            interact = interactHeld,
            action = actionHeld
        )
    }

    fun clearTouchInputs() {
        leftHeld = false
        rightHeld = false
        wheelSteer = 0f
        gasHeld = false
        brakeHeld = false
        handbrakeHeld = false
        nitroHeld = false
        joyX = 0f
        joyY = 0f
        sprintHeld = false
        jumpHeld = false
        interactHeld = false
        actionHeld = false
        engineRef?.inputController?.reset()
    }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler {
        when {
            activePoiOverlay != null -> {
                activePoiOverlay = null
                engineRef?.start()
            }
            showMapOverlay -> {
                showMapOverlay = false
                if (!isPaused) engineRef?.start()
            }
            missionResult == null -> {
                isPaused = !isPaused
                if (isPaused) {
                    clearTouchInputs()
                    engineRef?.pause()
                } else {
                    engineRef?.start()
                }
            }
        }
    }

    LaunchedEffect(settings) {
        engineRef?.updateSettings(settings)
    }

    LaunchedEffect(career.playerMaxHealth, career.staminaLevel, career.armorLevel, career.jammerLevel, career.activeOutfit) {
        engineRef?.updateCharacterProgress(
            maxHp = career.playerMaxHealth,
            staminaLv = career.staminaLevel,
            armorLv = career.armorLevel,
            jammerLv = career.jammerLevel,
            outfit = career.activeOutfit
        )
    }

    LaunchedEffect(missionResult) {
        if (missionResult != null) {
            clearTouchInputs()
            engineRef?.pause()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (!isPaused && !showMapOverlay && activePoiOverlay == null && missionResult == null) engineRef?.start()
                Lifecycle.Event.ON_PAUSE -> {
                    clearTouchInputs()
                    engineRef?.pause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            val st = engineRef?.physics?.state
            if (initialMission.type == MissionType.FREE_ROAM && st != null) {
                onFreeRoamCommit(st.totalDistanceMeters, st.driftScore)
            }
            engineRef?.release()
            engineRef = null
        }
    }

    val telemetry by (engineRef?.telemetry?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(DrivingHudTelemetry()) })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SurfaceView(ctx).also { sv ->
                    val upgrades = career.vehicleUpgrades[career.selectedVehicle.id]
                    val eng = GameEngine(
                        context = context,
                        surfaceView = sv,
                        audioEngine = audioEngine,
                        activeVehicleSpec = career.selectedVehicle,
                        initialUpgrades = upgrades,
                        initialMission = initialMission,
                        initialSettings = settings,
                        initialMaxHp = career.playerMaxHealth,
                        initialStaminaLevel = career.staminaLevel,
                        initialArmorLevel = career.armorLevel,
                        initialJammerLevel = career.jammerLevel,
                        initialOutfit = career.activeOutfit,
                        initialWaypoint = career.customWaypoint,
                        onPoiInteract = { poi ->
                            clearTouchInputs()
                            activePoiOverlay = poi
                            engineRef?.pause()
                        },
                        onStoryDecisionRecorded = onRecordStoryDecision,
                        onMissionOutcome = onMissionOutcome
                    )
                    engineRef = eng
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isPaused) {
                        eng.start()
                    }
                }
            }
        )

        if (!telemetry.isWorldReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightAsphalt.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                val err = telemetry.worldLoadError
                if (err != null) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Unable to load Dar es Salaam",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = onExitToMenu,
                                modifier = Modifier.testTag("world_load_back_button")
                            ) {
                                Text("Back to Menu")
                            }
                            Button(
                                onClick = { engineRef?.retryWorldLoad() },
                                modifier = Modifier.testTag("world_load_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = ElectricCyan)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.loading_city),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        } else {
            DrivingHudOverlay(
                telemetry = telemetry,
                career = career,
                settings = settings,
                strings = strings,
                isPaused = isPaused,
                missionResult = missionResult,
                hasNextMission = hasNextMission,
                onLeftHold = { held -> leftHeld = held; syncInputsToEngine() },
                onRightHold = { held -> rightHeld = held; syncInputsToEngine() },
                onWheelSteer = { v -> wheelSteer = v; syncInputsToEngine() },
                onGasHold = { held -> gasHeld = held; syncInputsToEngine() },
                onBrakeHold = { held -> brakeHeld = held; syncInputsToEngine() },
                onHandbrakeHold = { held -> handbrakeHeld = held; syncInputsToEngine() },
                onNitroHold = { held -> nitroHeld = held; syncInputsToEngine() },
                onJoystickMove = { mx, my -> joyX = mx; joyY = my; syncInputsToEngine() },
                onSprintHold = { held -> sprintHeld = held; syncInputsToEngine() },
                onJumpHold = { held -> jumpHeld = held; syncInputsToEngine() },
                onCrouchToggle = { crouchToggled = !crouchToggled; syncInputsToEngine() },
                onInteractHold = { held -> interactHeld = held; syncInputsToEngine() },
                onActionHold = { held -> actionHeld = held; syncInputsToEngine() },
                onOpenCityMap = {
                    clearTouchInputs()
                    showMapOverlay = true
                    engineRef?.pause()
                },
                onPauseToggle = {
                    isPaused = !isPaused
                    if (isPaused) {
                        clearTouchInputs()
                        engineRef?.pause()
                    } else {
                        engineRef?.start()
                    }
                },
                onCycleCamera = {
                    engineRef?.cycleCameraMode()?.let(onCameraCyclePersist)
                },
                onCycleTimeOfDay = {
                    engineRef?.cycleTimeOfDay()?.let(onTimeOfDayCyclePersist)
                },
                onResetStuckCar = {
                    clearTouchInputs()
                    engineRef?.recoverStuckCar()
                },
                onToggleOnFoot = {
                    clearTouchInputs()
                    crouchToggled = false
                    engineRef?.toggleOnFootMode()
                },
                onToggleHeadlights = { engineRef?.toggleHeadlights() },
                onToggleLeftSignal = { engineRef?.toggleLeftIndicator() },
                onToggleRightSignal = { engineRef?.toggleRightIndicator() },
                onSubmitStoryDecision = { useOptionA ->
                    engineRef?.submitStoryDecision(useOptionA)
                },
                onDismissDialogue = { engineRef?.dismissStoryDialogue() },
                onRestartMission = {
                    onClearResult()
                    isPaused = false
                    clearTouchInputs()
                    crouchToggled = false
                    val upgrades = career.vehicleUpgrades[career.selectedVehicle.id]
                    engineRef?.startSession(initialMission, career.selectedVehicle, upgrades)
                    engineRef?.start()
                },
                onNextMission = {
                    onClearResult()
                    val list = if (initialMission.isStoryMission) StoryCatalog.storyMissions else MissionCatalog.missions
                    val idx = list.indexOfFirst { it.id == initialMission.id }
                    val nextM: MissionSpec? = if (idx in 0 until list.lastIndex) list[idx + 1] else null
                    if (nextM != null) {
                        onNavigateMission(nextM.id)
                    } else {
                        onExitToMenu()
                    }
                },
                onReturnToGarage = {
                    onClearResult()
                    onReturnToGarage()
                },
                onExitToMenu = {
                    onClearResult()
                    onExitToMenu()
                }
            )
        }

        // POI Interactive Service Sheet (Safe House, Gym, Weapon Shop, Duka, Garage, Petrol)
        activePoiOverlay?.let { poi ->
            PoiInteractionModal(
                poi = poi,
                career = career,
                language = settings.language,
                onUpgradePerk = onUpgradePerk,
                onPurchaseService = { cost, msg, actionType ->
                    onPurchaseService(cost, msg) {
                        when (actionType) {
                            "SAFEHOUSE_REST" -> engineRef?.clearWantedAtSafeHouse()
                            "HEAL_FULL" -> engineRef?.healPlayerAtPoi(250f)
                            "HEAL_60" -> engineRef?.healPlayerAtPoi(60f)
                            "REPAIR_VEHICLE" -> engineRef?.physics?.repairAndRefuelFull()
                        }
                    }
                },
                onOpenGarage = {
                    activePoiOverlay = null
                    onReturnToGarage()
                },
                onDismiss = {
                    activePoiOverlay = null
                    if (!isPaused) engineRef?.start()
                }
            )
        }

        // In-Drive Live City Map Modal Overlay
        if (showMapOverlay) {
            val st = telemetry.vehicleState
            val px = if (st.isOnFoot) st.charX else st.x
            val pz = if (st.isOnFoot) st.charZ else st.z
            val pyaw = if (st.isOnFoot) st.charYawDeg else st.yawDeg
            CityMapScreen(
                career = career,
                activeStoryMission = activeStoryMission,
                language = settings.language,
                strings = strings,
                playerX = px,
                playerZ = pz,
                playerYawDeg = pyaw,
                onSetWaypoint = { wx, wz ->
                    onSaveWaypoint(wx, wz)
                    engineRef?.setCustomWaypoint(wx, wz)
                },
                onClearWaypoint = {
                    onSaveWaypoint(null, null)
                    engineRef?.clearCustomWaypoint()
                },
                onStartFreeRoamHere = {
                    showMapOverlay = false
                    isPaused = false
                    engineRef?.start()
                },
                onStartActiveStory = {
                    showMapOverlay = false
                    isPaused = false
                    if (initialMission.id != activeStoryMission.id) {
                        onNavigateMission(activeStoryMission.id)
                    } else {
                        engineRef?.start()
                    }
                },
                onBack = {
                    showMapOverlay = false
                    if (!isPaused) engineRef?.start()
                }
            )
        }
    }
}
