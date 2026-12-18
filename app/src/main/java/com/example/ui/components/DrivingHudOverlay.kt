package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppLanguage
import com.example.data.local.CameraViewMode
import com.example.data.local.CareerState
import com.example.data.local.GameSettings
import com.example.data.local.MissionResultSummary
import com.example.data.local.SteeringMode
import com.example.data.local.TimeOfDay
import com.example.game.engine.DrivingHudTelemetry
import com.example.game.missions.MedalTier
import com.example.game.missions.MissionType
import com.example.game.missions.StoryObjectiveType
import com.example.game.physics.VehicleDamageTier
import com.example.game.world.TrafficSignalPhase
import com.example.ui.PdgUiStrings
import com.example.ui.screens.formatTimeSec
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCoral
import com.example.ui.theme.RacingBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DrivingHudOverlay(
    telemetry: DrivingHudTelemetry,
    career: CareerState,
    settings: GameSettings,
    strings: PdgUiStrings,
    isPaused: Boolean,
    missionResult: MissionResultSummary?,
    hasNextMission: Boolean,
    onLeftHold: (Boolean) -> Unit,
    onRightHold: (Boolean) -> Unit,
    onWheelSteer: (Float) -> Unit,
    onGasHold: (Boolean) -> Unit,
    onBrakeHold: (Boolean) -> Unit,
    onHandbrakeHold: (Boolean) -> Unit,
    onNitroHold: (Boolean) -> Unit,
    onJoystickMove: (Float, Float) -> Unit,
    onSprintHold: (Boolean) -> Unit,
    onJumpHold: (Boolean) -> Unit,
    onCrouchToggle: () -> Unit,
    onInteractHold: (Boolean) -> Unit,
    onActionHold: (Boolean) -> Unit,
    onOpenCityMap: () -> Unit,
    onPauseToggle: () -> Unit,
    onCycleCamera: () -> Unit,
    onCycleTimeOfDay: () -> Unit = {},
    onResetStuckCar: () -> Unit,
    onToggleOnFoot: () -> Unit,
    onToggleHeadlights: () -> Unit,
    onToggleLeftSignal: () -> Unit,
    onToggleRightSignal: () -> Unit,
    onSubmitStoryDecision: (Boolean) -> Unit,
    onDismissDialogue: () -> Unit,
    onRestartMission: () -> Unit,
    onNextMission: () -> Unit,
    onReturnToGarage: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val vehicle = telemetry.vehicleState
    val missionState = telemetry.missionProgress
    val mission = missionState.mission
    val police = telemetry.policeState
    val showModal = isPaused || missionResult != null || missionState.pendingDecision != null

    val hudScale = settings.hudScale.coerceIn(0.80f, 1.25f)
    val hudAlpha = settings.hudOpacity.coerceIn(0.45f, 1.0f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        val isCompactWidth = maxWidth < 680.dp
        val isTabletWidth = maxWidth >= 900.dp
        val edgePad = if (isCompactWidth) 8.dp else 12.dp
        val steerBtnSize = ((if (isCompactWidth) 62.dp else if (isTabletWidth) 78.dp else 70.dp) * hudScale).coerceAtLeast(48.dp)
        val wheelSize = ((if (isCompactWidth) 118.dp else if (isTabletWidth) 148.dp else 134.dp) * hudScale).coerceAtLeast(96.dp)
        val joystickSize = ((if (isCompactWidth) 118.dp else 138.dp) * hudScale).coerceAtLeast(96.dp)
        val minimapSize = ((if (isCompactWidth) 82.dp else if (isTabletWidth) 114.dp else 94.dp) * hudScale).coerceAtLeast(72.dp)
        val gasWidth = ((if (isCompactWidth) 64.dp else 74.dp) * hudScale).coerceAtLeast(52.dp)
        val gasHeight = ((if (isCompactWidth) 90.dp else 102.dp) * hudScale).coerceAtLeast(72.dp)
        val brakeSize = ((if (isCompactWidth) 58.dp else 64.dp) * hudScale).coerceAtLeast(48.dp)
        val auxBtnSize = ((if (isCompactWidth) 50.dp else 56.dp) * hudScale).coerceAtLeast(48.dp)
        val useCompactTopGrid = maxWidth < 820.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(edgePad)
        ) {
            // NON-OVERLAPPING TOP BAR: Left (Minimap + Utility Grid) | Center (Weighted Ribbon) | Right (Status)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                // TOP-LEFT CLUSTER
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (settings.showMinimap) {
                            CrimeCityRadarMinimap(
                                telemetry = telemetry,
                                onOpenFullMap = onOpenCityMap,
                                modifier = Modifier.size(minimapSize)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HudCircleIconButton(
                                    icon = Icons.Rounded.Pause,
                                    contentDescription = strings.pausedTitle,
                                    testTag = "hud_pause_button",
                                    hudAlpha = hudAlpha,
                                    onClick = onPauseToggle
                                )
                                HudCircleIconButton(
                                    icon = Icons.Rounded.Cameraswitch,
                                    contentDescription = strings.cameraLabel,
                                    testTag = "hud_camera_button",
                                    badgeText = when (settings.cameraMode) {
                                        CameraViewMode.CHASE -> "FAR"
                                        CameraViewMode.CLOSE_CHASE -> "CLS"
                                        CameraViewMode.HOOD -> "HOOD"
                                    },
                                    hudAlpha = hudAlpha,
                                    onClick = onCycleCamera
                                )
                                if (!useCompactTopGrid) {
                                    HudCircleIconButton(
                                        icon = when (telemetry.timeOfDay) {
                                            TimeOfDay.DAYLIGHT -> Icons.Rounded.WbSunny
                                            TimeOfDay.SUNSET -> Icons.Rounded.WbTwilight
                                            TimeOfDay.NIGHT -> Icons.Rounded.DarkMode
                                        },
                                        contentDescription = strings.timeOfDayLabel,
                                        testTag = "hud_timeofday_button",
                                        badgeText = when (telemetry.timeOfDay) {
                                            TimeOfDay.DAYLIGHT -> "DAY"
                                            TimeOfDay.SUNSET -> "DUSK"
                                            TimeOfDay.NIGHT -> "NGT"
                                        },
                                        isActive = telemetry.timeOfDay != TimeOfDay.DAYLIGHT,
                                        activeTint = ChampionshipGold,
                                        hudAlpha = hudAlpha,
                                        onClick = onCycleTimeOfDay
                                    )
                                    HudCircleIconButton(
                                        icon = Icons.Rounded.Refresh,
                                        contentDescription = strings.resetCar,
                                        testTag = "hud_reset_car_button",
                                        hudAlpha = hudAlpha,
                                        onClick = onResetStuckCar
                                    )
                                }
                            }

                            if (useCompactTopGrid) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HudCircleIconButton(
                                        icon = when (telemetry.timeOfDay) {
                                            TimeOfDay.DAYLIGHT -> Icons.Rounded.WbSunny
                                            TimeOfDay.SUNSET -> Icons.Rounded.WbTwilight
                                            TimeOfDay.NIGHT -> Icons.Rounded.DarkMode
                                        },
                                        contentDescription = strings.timeOfDayLabel,
                                        testTag = "hud_timeofday_button",
                                        badgeText = when (telemetry.timeOfDay) {
                                            TimeOfDay.DAYLIGHT -> "DAY"
                                            TimeOfDay.SUNSET -> "DUSK"
                                            TimeOfDay.NIGHT -> "NGT"
                                        },
                                        isActive = telemetry.timeOfDay != TimeOfDay.DAYLIGHT,
                                        activeTint = ChampionshipGold,
                                        hudAlpha = hudAlpha,
                                        onClick = onCycleTimeOfDay
                                    )
                                    HudCircleIconButton(
                                        icon = Icons.Rounded.Refresh,
                                        contentDescription = strings.resetCar,
                                        testTag = "hud_reset_car_button",
                                        hudAlpha = hudAlpha,
                                        onClick = onResetStuckCar
                                    )
                                }
                            } else if (!vehicle.isOnFoot && !showModal) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HudCircleIconButton(
                                        icon = Icons.Rounded.Highlight,
                                        contentDescription = strings.headlightsLabel,
                                        testTag = "hud_headlights_button",
                                        isActive = vehicle.headlightsOn,
                                        activeTint = ChampionshipGold,
                                        hudAlpha = hudAlpha,
                                        onClick = onToggleHeadlights
                                    )
                                    HudCircleIconButton(
                                        icon = Icons.Rounded.TurnLeft,
                                        contentDescription = "Left Turn Signal",
                                        testTag = "hud_left_signal_button",
                                        isActive = vehicle.leftSignalOn,
                                        activeTint = WarningAmber,
                                        hudAlpha = hudAlpha,
                                        onClick = onToggleLeftSignal
                                    )
                                    HudCircleIconButton(
                                        icon = Icons.Rounded.TurnRight,
                                        contentDescription = "Right Turn Signal",
                                        testTag = "hud_right_signal_button",
                                        isActive = vehicle.rightSignalOn,
                                        activeTint = WarningAmber,
                                        hudAlpha = hudAlpha,
                                        onClick = onToggleRightSignal
                                    )
                                    if (vehicle.speedKmh < 8f) {
                                        HudCircleIconButton(
                                            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                            contentDescription = strings.exitCar,
                                            testTag = "hud_vehicle_toggle_button",
                                            badgeText = strings.exitCar,
                                            isActive = true,
                                            activeTint = EmeraldFuel,
                                            hudAlpha = hudAlpha,
                                            onClick = onToggleOnFoot
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (useCompactTopGrid && !vehicle.isOnFoot && !showModal) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HudCircleIconButton(
                                icon = Icons.Rounded.Highlight,
                                contentDescription = strings.headlightsLabel,
                                testTag = "hud_headlights_button",
                                isActive = vehicle.headlightsOn,
                                activeTint = ChampionshipGold,
                                hudAlpha = hudAlpha,
                                onClick = onToggleHeadlights
                            )
                            HudCircleIconButton(
                                icon = Icons.Rounded.TurnLeft,
                                contentDescription = "Left Turn Signal",
                                testTag = "hud_left_signal_button",
                                isActive = vehicle.leftSignalOn,
                                activeTint = WarningAmber,
                                hudAlpha = hudAlpha,
                                onClick = onToggleLeftSignal
                            )
                            HudCircleIconButton(
                                icon = Icons.Rounded.TurnRight,
                                contentDescription = "Right Turn Signal",
                                testTag = "hud_right_signal_button",
                                isActive = vehicle.rightSignalOn,
                                activeTint = WarningAmber,
                                hudAlpha = hudAlpha,
                                onClick = onToggleRightSignal
                            )
                            if (vehicle.speedKmh < 8f) {
                                HudCircleIconButton(
                                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                    contentDescription = strings.exitCar,
                                    testTag = "hud_vehicle_toggle_button",
                                    badgeText = strings.exitCar,
                                    isActive = true,
                                    activeTint = EmeraldFuel,
                                    hudAlpha = hudAlpha,
                                    onClick = onToggleOnFoot
                                )
                            }
                        }
                    }
                }

                // TOP-CENTER: Weighted Non-Overlapping Timer, Objective & Event Ribbon
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val surfaceText = if (settings.language == AppLanguage.KISWAHILI) vehicle.surfaceType.labelSw else vehicle.surfaceType.labelEn
                    val objLabel = if (settings.language == AppLanguage.KISWAHILI) {
                        missionState.activeObjectiveLabelSw.ifBlank { mission.titleSw }
                    } else {
                        missionState.activeObjectiveLabelEn.ifBlank { mission.title }
                    }
                    val signalColor = when (telemetry.signalPhase) {
                        TrafficSignalPhase.GREEN_NS -> EmeraldFuel
                        TrafficSignalPhase.YELLOW -> WarningAmber
                        TrafficSignalPhase.GREEN_EW -> ElectricCyan
                    }

                    @Composable
                    fun TimerBadge() {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MidnightAsphalt.copy(alpha = hudAlpha * 0.85f))
                                .border(1.dp, ChampionshipGold.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = formatTimeSec(missionState.remainingSec),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (missionState.remainingSec < 12f) CrimsonAlert else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    @Composable
                    fun ObjectiveRibbon(modifier: Modifier = Modifier) {
                        Column(
                            modifier = modifier
                                .widthIn(max = 460.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MidnightAsphalt.copy(alpha = hudAlpha * 0.55f),
                                            MidnightAsphalt.copy(alpha = hudAlpha * 0.88f),
                                            MidnightAsphalt.copy(alpha = hudAlpha * 0.55f)
                                        )
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (mission.type == MissionType.FREE_ROAM) {
                                    telemetry.activeStreetName
                                } else {
                                    "$objLabel • ${missionState.distanceToTargetMeters.toInt()}m"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val totalSteps = missionState.totalStepsCount.coerceAtLeast(1)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(signalColor)
                                )
                                Text(
                                    text = if (mission.type == MissionType.FREE_ROAM) {
                                        "$surfaceText • ${telemetry.weatherMode.labelEn}"
                                    } else {
                                        "Step ${missionState.checkpointIndex + 1}/$totalSteps • ${telemetry.activeDistrict.labelEn}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (useCompactTopGrid) {
                        if (mission.type != MissionType.FREE_ROAM) {
                            TimerBadge()
                        }
                        ObjectiveRibbon()
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (mission.type != MissionType.FREE_ROAM) {
                                TimerBadge()
                            }
                            ObjectiveRibbon()
                        }
                    }

                    // Dynamic Alert / Evasion / POI Banner
                    if (police.wantedStars > 0 && police.isEvading) {
                        EventPill("${strings.evadingLabel} ${(police.evasionProgress * 100).toInt()}%", ElectricCyan)
                    } else if (telemetry.nearbyPoi != null) {
                        val poiName = if (settings.language == AppLanguage.KISWAHILI) telemetry.nearbyPoi.nameSw else telemetry.nearbyPoi.nameEn
                        EventPill("$poiName — Tap USE", Color(telemetry.nearbyPoi.type.colorHex))
                    } else if (vehicle.isRefueling) {
                        EventPill(strings.repairingBanner, EmeraldFuel)
                    } else if (vehicle.isDrifting) {
                        EventPill("${strings.drifting} • ${vehicle.driftScore} PTS", ChampionshipGold)
                    } else if (vehicle.damageTier == VehicleDamageTier.HEAVY) {
                        EventPill(strings.damageHeavy, CrimsonAlert)
                    } else if (missionState.recentEventBanner != null) {
                        EventPill(missionState.recentEventBanner, ElectricCyan)
                    }

                    // Story Dialogue Banner
                    val dSpeaker = missionState.activeDialogueSpeaker
                    val dBody = if (settings.language == AppLanguage.KISWAHILI) missionState.activeDialogueSw else missionState.activeDialogueEn
                    if (!dSpeaker.isNullOrBlank() && !dBody.isNullOrBlank() && !showModal) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MidnightAsphalt.copy(alpha = 0.88f))
                                .border(1.dp, ChampionshipGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .clickable(onClick = onDismissDialogue)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$dSpeaker: ",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = ChampionshipGold
                            )
                            Text(
                                text = dBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // TOP-RIGHT: Scrimmed $Credits + 1..5 Wanted Stars + HP & Armor
                CrimeCityStatusPanel(
                    credits = career.credits,
                    playerHealth = vehicle.playerHealth,
                    playerMaxHealth = vehicle.playerMaxHealth,
                    armorLevel = career.armorLevel,
                    policeState = police,
                    hudOpacity = hudAlpha
                )
            }

            // BOTTOM ACTION CONTROLS
            if (!showModal) {
                val interactHighlighted = telemetry.nearbyPoi != null ||
                    missionState.activeStepType == StoryObjectiveType.TALK_TO_NPC ||
                    missionState.activeStepType == StoryObjectiveType.COLLECT_PACKAGE ||
                    missionState.activeStepType == StoryObjectiveType.ENTER_TARGET_VEHICLE

                if (vehicle.isOnFoot) {
                    // ON-FOOT BOTTOM-LEFT: Concentric 360° Joystick + Run + Crouch
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        VirtualJoystickPad(
                            onMoveChange = onJoystickMove,
                            modifier = Modifier.size(joystickSize)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HoldActionCircle(
                                modifier = Modifier.size(auxBtnSize).testTag("hud_sprint_button"),
                                activeColor = ChampionshipGold,
                                hudAlpha = hudAlpha,
                                onHoldChange = onSprintHold
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = strings.sprintLabel, tint = ChampionshipGold, modifier = Modifier.size(20.dp))
                                    Text(strings.sprintLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary)
                                }
                            }
                            ToggleActionCircle(
                                modifier = Modifier.size(auxBtnSize).testTag("hud_crouch_button"),
                                isActive = vehicle.isCrouching,
                                activeColor = ElectricCyan,
                                hudAlpha = hudAlpha,
                                onClick = onCrouchToggle
                            ) {
                                Text(strings.crouchLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary)
                            }
                        }
                    }

                    // ON-FOOT BOTTOM-CENTER: Minimal Floating Stamina & HP Ribbon
                    OnFootStatusRibbon(
                        isCrouching = vehicle.isCrouching,
                        charSpeedMs = vehicle.charSpeedMs,
                        staminaPercent = vehicle.staminaPercent,
                        playerHealth = vehicle.playerHealth,
                        playerMaxHealth = vehicle.playerMaxHealth,
                        hudOpacity = hudAlpha,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    // ON-FOOT BOTTOM-RIGHT: Enter Car, USE, Jump, Strike/Action
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (vehicle.isNearParkedVehicle || missionState.activeStepType == StoryObjectiveType.ENTER_TARGET_VEHICLE) {
                            ToggleActionCircle(
                                modifier = Modifier.size(auxBtnSize).testTag("hud_enter_vehicle_button"),
                                isActive = true,
                                activeColor = EmeraldFuel,
                                hudAlpha = hudAlpha,
                                onClick = onToggleOnFoot
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Rounded.DirectionsCar, contentDescription = strings.enterCar, tint = EmeraldFuel, modifier = Modifier.size(20.dp))
                                    Text(strings.enterCar, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary)
                                }
                            }
                        }

                        HoldActionCircle(
                            modifier = Modifier.size(auxBtnSize).testTag("hud_interact_button"),
                            activeColor = if (interactHighlighted) ChampionshipGold else ElectricCyan,
                            hudAlpha = hudAlpha,
                            onHoldChange = onInteractHold
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Rounded.PanTool,
                                    contentDescription = strings.interactLabel,
                                    tint = if (interactHighlighted) ChampionshipGold else ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(strings.interactLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary)
                            }
                        }

                        HoldActionCircle(
                            modifier = Modifier.size(brakeSize).testTag("hud_jump_button"),
                            activeColor = ElectricCyan,
                            hudAlpha = hudAlpha,
                            onHoldChange = onJumpHold
                        ) {
                            Text(strings.jumpLabel, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }

                        HoldActionCircle(
                            modifier = Modifier.size(brakeSize + 6.dp).testTag("hud_action_button"),
                            activeColor = NitroCoral,
                            hudAlpha = hudAlpha,
                            onHoldChange = onActionHold
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.SportsMma, contentDescription = strings.actionLabel, tint = NitroCoral, modifier = Modifier.size(22.dp))
                                Text(strings.actionLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary)
                            }
                        }
                    }
                } else {
                    // DRIVING BOTTOM-LEFT: Touch Arrows / Sport Wheel / Tilt Bar
                    Box(modifier = Modifier.align(Alignment.BottomStart)) {
                        when (settings.steeringMode) {
                            SteeringMode.BUTTONS -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 10.dp else 14.dp)) {
                                    HoldActionCircle(
                                        modifier = Modifier.size(steerBtnSize).testTag("hud_steer_left"),
                                        activeColor = ElectricCyan,
                                        hudAlpha = hudAlpha,
                                        onHoldChange = onLeftHold
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Steer Left", tint = TextPrimary, modifier = Modifier.size(38.dp))
                                    }
                                    HoldActionCircle(
                                        modifier = Modifier.size(steerBtnSize).testTag("hud_steer_right"),
                                        activeColor = ElectricCyan,
                                        hudAlpha = hudAlpha,
                                        onHoldChange = onRightHold
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Steer Right", tint = TextPrimary, modifier = Modifier.size(38.dp))
                                    }
                                }
                            }
                            SteeringMode.WHEEL -> {
                                VirtualSteeringWheel(
                                    onSteerChange = onWheelSteer,
                                    modifier = Modifier.size(wheelSize).testTag("hud_steer_wheel")
                                )
                            }
                            SteeringMode.TILT -> {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MidnightAsphalt.copy(alpha = hudAlpha * 0.8f))
                                        .border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = "TILT ACTIVE", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { ((vehicle.steerVisualDeg / 28f) * 0.5f + 0.5f).coerceIn(0f, 1f) },
                                        modifier = Modifier.width(105.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = ChampionshipGold,
                                        trackColor = ElevatedCarbon
                                    )
                                }
                            }
                        }
                    }

                    // DRIVING BOTTOM-CENTER: Custom Canvas Radial Tach/Speedometer + Gear + N2O/Fuel/Chassis
                    RadialSpeedometerCluster(
                        speedKmh = vehicle.speedKmh,
                        gearLabel = vehicle.gearLabel,
                        rpmNorm = vehicle.rpmNorm,
                        nitroPercent = vehicle.nitroPercent,
                        fuelPercent = vehicle.fuelPercent,
                        healthPercent = vehicle.healthPercent,
                        damageTier = vehicle.damageTier,
                        isNitroActive = vehicle.isNitroActive,
                        hudOpacity = hudAlpha,
                        isCompact = isCompactWidth,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    // DRIVING BOTTOM-RIGHT: USE (contextual), DRIFT, Sculpted Brake Pedal, N2O, Sculpted Gas Pedal
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 7.dp else 10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (interactHighlighted) {
                            HoldActionCircle(
                                modifier = Modifier.size(auxBtnSize).testTag("hud_interact_button"),
                                activeColor = ChampionshipGold,
                                hudAlpha = hudAlpha,
                                onHoldChange = onInteractHold
                            ) {
                                Text(strings.interactLabel, style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                            }
                        }

                        HoldActionCircle(
                            modifier = Modifier.size(auxBtnSize).testTag("hud_handbrake_button"),
                            activeColor = ChampionshipGold,
                            hudAlpha = hudAlpha,
                            onHoldChange = onHandbrakeHold
                        ) {
                            Text(text = "DRIFT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ChampionshipGold)
                        }

                        SculptedPedalControl(
                            modifier = Modifier
                                .size(width = brakeSize, height = brakeSize * 1.08f)
                                .testTag("hud_brake_button"),
                            label = "BRK",
                            activeColor = CrimsonAlert,
                            isGas = false,
                            hudAlpha = hudAlpha,
                            onHoldChange = onBrakeHold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            HoldActionCircle(
                                modifier = Modifier.size(auxBtnSize).testTag("hud_nitro_button"),
                                activeColor = ElectricCyan,
                                hudAlpha = hudAlpha,
                                onHoldChange = onNitroHold
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = "Nitro Boost", tint = ElectricCyan, modifier = Modifier.size(25.dp))
                            }

                            SculptedPedalControl(
                                modifier = Modifier
                                    .size(width = gasWidth, height = gasHeight)
                                    .testTag("hud_gas_button"),
                                label = "GAS",
                                activeColor = EmeraldFuel,
                                isGas = true,
                                hudAlpha = hudAlpha,
                                onHoldChange = onGasHold
                            )
                        }
                    }
                }
            }

            // STORY DECISION OVERLAY
            missionState.pendingDecision?.let { decision ->
                StoryDecisionModal(
                    decision = decision,
                    onChooseOptionA = { onSubmitStoryDecision(true) },
                    onChooseOptionB = { onSubmitStoryDecision(false) }
                )
            }

            // PAUSE MODAL OVERLAY
            if (isPaused && missionResult == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MidnightAsphalt.copy(alpha = 0.80f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .width(340.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(DeepCarbon.copy(alpha = 0.96f))
                            .border(1.5.dp, ElectricCyan.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = strings.pausedTitle, style = MaterialTheme.typography.headlineMedium, color = ChampionshipGold)
                        ModalButton(strings.resume, EmeraldFuel, "pause_resume_button", onPauseToggle, Modifier.fillMaxWidth())
                        ModalButton(strings.cityMap, RacingBlue, "pause_map_button", onOpenCityMap, Modifier.fillMaxWidth())
                        ModalButton(strings.restart, RacingBlue, "pause_restart_button", onRestartMission, Modifier.fillMaxWidth())
                        ModalButton(strings.returnToGarage, ElevatedCarbon, "pause_garage_button", onReturnToGarage, Modifier.fillMaxWidth())
                        ModalButton(strings.mainMenu, CrimsonAlert, "pause_menu_button", onExitToMenu, Modifier.fillMaxWidth())
                    }
                }
            }

            // MISSION RESULTS MODAL OVERLAY
            if (missionResult != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MidnightAsphalt.copy(alpha = 0.84f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .width(420.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(DeepCarbon)
                            .border(2.dp, if (missionResult.success) ChampionshipGold else CrimsonAlert, RoundedCornerShape(22.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (missionResult.success) ChampionshipGold else CrimsonAlert,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (missionResult.success) strings.missionComplete else strings.missionFailed,
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (missionResult.success) ChampionshipGold else CrimsonAlert
                        )
                        Text(
                            text = if (settings.language == AppLanguage.KISWAHILI) missionResult.mission.titleSw else missionResult.mission.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElevatedCarbon)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ResultStat("TIME", formatTimeSec(missionResult.elapsedTimeSec))
                            ResultStat(
                                "MEDAL",
                                if (missionResult.medal == MedalTier.NONE) "--" else missionResult.medal.label.uppercase(),
                                ChampionshipGold
                            )
                            ResultStat("CREDITS", "+$${missionResult.creditsEarned}", EmeraldFuel)
                        }

                        if (missionResult.rewardAlreadyClaimedNote) {
                            Text(
                                text = "Tier reward previously claimed • Improve medal for bonus!",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModalButton(strings.retry, RacingBlue, "result_retry_button", onRestartMission, Modifier.weight(1f))
                            if (missionResult.success && hasNextMission) {
                                ModalButton(strings.nextMission, EmeraldFuel, "result_next_button", onNextMission, Modifier.weight(1f))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModalButton(strings.returnToGarage, ElevatedCarbon, "result_garage_button", onReturnToGarage, Modifier.weight(1f))
                            ModalButton(strings.mainMenu, CrimsonAlert, "result_menu_button", onExitToMenu, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudCircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    badgeText: String? = null,
    isActive: Boolean = false,
    activeTint: Color = ElectricCyan,
    hudAlpha: Float = 0.80f,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isActive) activeTint.copy(alpha = 0.24f) else MidnightAsphalt.copy(alpha = hudAlpha * 0.78f))
                .border(1.dp, if (isActive) activeTint.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.24f), CircleShape)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = contentDescription, tint = if (isActive) activeTint else TextPrimary, modifier = Modifier.size(21.dp))
        }
        if (badgeText != null) {
            Text(text = badgeText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = ElectricCyan)
        }
    }
}

@Composable
private fun EventPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightAsphalt.copy(alpha = 0.82f))
            .border(1.dp, color.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun ToggleActionCircle(
    modifier: Modifier = Modifier,
    isActive: Boolean,
    activeColor: Color,
    hudAlpha: Float,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (isActive) activeColor.copy(alpha = 0.42f) else MidnightAsphalt.copy(alpha = hudAlpha * 0.82f),
                        MidnightAsphalt.copy(alpha = hudAlpha * 0.55f)
                    )
                )
            )
            .border(1.6.dp, if (isActive) activeColor else Color.White.copy(alpha = 0.36f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun HoldActionCircle(
    modifier: Modifier = Modifier,
    activeColor: Color,
    hudAlpha: Float = 0.72f,
    onHoldChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                onHoldChange(false)
            }
        }
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (pressed) activeColor.copy(alpha = 0.52f) else MidnightAsphalt.copy(alpha = hudAlpha * 0.82f),
                        MidnightAsphalt.copy(alpha = hudAlpha * 0.48f)
                    )
                )
            )
            .border(1.8.dp, if (pressed) activeColor else Color.White.copy(alpha = 0.36f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onHoldChange(true)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                        } while (ev.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        onHoldChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun SculptedPedalControl(
    modifier: Modifier = Modifier,
    label: String,
    activeColor: Color,
    isGas: Boolean,
    hudAlpha: Float = 0.80f,
    onHoldChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                onHoldChange(false)
            }
        }
    }
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onHoldChange(true)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                        } while (ev.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        onHoldChange(false)
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = 12.dp.toPx()
            val baseAlpha = if (pressed) 0.92f else (hudAlpha * 0.78f).coerceIn(0.45f, 0.88f)
            // Metallic brushed pedal housing
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3E4858).copy(alpha = baseAlpha),
                        Color(0xFF1A222E).copy(alpha = baseAlpha)
                    )
                ),
                cornerRadius = CornerRadius(corner, corner)
            )
            // Outer rim highlight
            drawRoundRect(
                color = if (pressed) activeColor else Color.White.copy(alpha = 0.42f),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = if (pressed) 2.2.dp.toPx() else 1.4.dp.toPx())
            )
            // Vertical or horizontal grip ribs (realistic racing pedal tread)
            val gripColor = if (pressed) activeColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.38f)
            if (isGas) {
                val slotTop = h * 0.14f
                val slotBot = h * 0.68f
                for (frac in listOf(0.28f, 0.50f, 0.72f)) {
                    val sx = w * frac
                    drawLine(gripColor, Offset(sx, slotTop), Offset(sx, slotBot), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                }
            } else {
                for (frac in listOf(0.24f, 0.42f, 0.60f)) {
                    val sy = h * frac
                    drawLine(gripColor, Offset(w * 0.22f, sy), Offset(w * 0.78f, sy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            // Bottom accent bar
            drawRoundRect(
                color = activeColor.copy(alpha = if (pressed) 1f else 0.65f),
                topLeft = Offset(w * 0.18f, h * 0.88f),
                size = Size(w * 0.64f, 3.5.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
            color = if (pressed) activeColor else TextPrimary,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun VirtualSteeringWheel(
    onSteerChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var wheelAngleDeg by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) {
        onDispose {
            wheelAngleDeg = 0f
            onSteerChange(0f)
        }
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MidnightAsphalt.copy(alpha = 0.65f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { wheelAngleDeg = 0f; onSteerChange(0f) },
                    onDragCancel = { wheelAngleDeg = 0f; onSteerChange(0f) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val prevPos = change.position - dragAmount
                        val a1 = atan2((prevPos.y - center.y), (prevPos.x - center.x))
                        val a2 = atan2((change.position.y - center.y), (change.position.x - center.x))
                        var delta = Math.toDegrees((a2 - a1).toDouble()).toFloat()
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        wheelAngleDeg = (wheelAngleDeg + delta).coerceIn(-110f, 110f)
                        onSteerChange((wheelAngleDeg / 110f).coerceIn(-1f, 1f))
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f - 4.dp.toPx()
            rotate(wheelAngleDeg, pivot = Offset(cx, cy)) {
                drawCircle(color = ElectricCyan, radius = r, style = Stroke(width = 8.dp.toPx()))
                drawCircle(color = ChampionshipGold, radius = r * 0.25f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy), Offset(cx, cy + r), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                val rad = Math.toRadians(-90.0)
                drawCircle(
                    color = ChampionshipGold,
                    radius = 5.dp.toPx(),
                    center = Offset(cx + (cos(rad) * r).toFloat(), cy + (sin(rad) * r).toFloat())
                )
            }
        }
    }
}

@Composable
private fun ModalButton(
    label: String,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = TextPrimary),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp).testTag(testTag)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ResultStat(label: String, value: String, color: Color = TextPrimary) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
