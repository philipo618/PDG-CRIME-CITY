package com.example.ui.screens

import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.CareerState
import com.example.data.local.GameSettings
import com.example.data.local.UpgradeStat
import com.example.data.local.VehicleUnlockEntity
import com.example.game.rendering.GarageShowcaseRenderer
import com.example.game.vehicle.VehicleCatalog
import com.example.game.vehicle.VehicleSpec
import com.example.ui.PdgUiStrings
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.RacingBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageScreen(
    career: CareerState,
    settings: GameSettings,
    strings: PdgUiStrings,
    actionMessage: String?,
    onClearMessage: () -> Unit,
    onSelectVehicle: (String) -> Unit,
    onUnlockVehicle: (VehicleSpec) -> Unit,
    onUpgradeStat: (String, UpgradeStat) -> Unit,
    onSetVehicleAppearance: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val vehicles = VehicleCatalog.all
    var currentIdx by remember {
        mutableIntStateOf(
            vehicles.indexOfFirst { it.id == career.selectedVehicle.id }.coerceAtLeast(0)
        )
    }
    val inspectedVehicle = vehicles[currentIdx]
    val isUnlocked = career.unlockedVehicleIds.contains(inspectedVehicle.id)
    val isSelected = career.selectedVehicle.id == inspectedVehicle.id
    val upgrades = career.vehicleUpgrades[inspectedVehicle.id]
        ?: VehicleUnlockEntity(
            vehicleId = inspectedVehicle.id,
            unlocked = isUnlocked,
            paintColorId = inspectedVehicle.defaultPaintColorId,
            paintFinishId = inspectedVehicle.defaultPaintFinishId
        )
    val selectedColor = com.example.game.vehicle.VehicleCustomizationCatalog.colorById(
        upgrades.paintColorId.ifBlank { inspectedVehicle.defaultPaintColorId }
    )
    val selectedFinish = com.example.game.vehicle.VehicleCustomizationCatalog.finishById(
        upgrades.paintFinishId.ifBlank { inspectedVehicle.defaultPaintFinishId }
    )

    var rendererRef by remember { mutableStateOf<GarageShowcaseRenderer?>(null) }
    var isLoading3d by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    LaunchedEffect(inspectedVehicle.id, selectedColor.id, selectedFinish.id, rendererRef) {
        rendererRef?.showVehicle(inspectedVehicle, selectedColor, selectedFinish)
    }

    LaunchedEffect(settings.graphicsQuality) {
        rendererRef?.applyQuality(settings.graphicsQuality)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> rendererRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> rendererRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            rendererRef?.destroy()
            rendererRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
            .safeDrawingPadding()
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(DeepCarbon)
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("garage_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = TextPrimary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = strings.garage.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (actionMessage != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElevatedCarbon)
                                .border(1.dp, ElectricCyan, RoundedCornerShape(14.dp))
                                .clickable { onClearMessage() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = actionMessage, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                    }
                    StatusChip(
                        icon = Icons.Rounded.MonetizationOn,
                        text = "$${career.credits}",
                        accent = ChampionshipGold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Landscape Split: Left 3D Turntable / Right Stats & Upgrades
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 3D Showroom Viewport
                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DeepCarbon)
                        .border(1.5.dp, CardBorderCarbon, RoundedCornerShape(20.dp))
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                rendererRef?.onDragDelta(dragAmount)
                            }
                        }
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SurfaceView(ctx).also { sv ->
                                val renderer = GarageShowcaseRenderer(
                                    context = context,
                                    surfaceView = sv,
                                    onStatusChange = { loading, err ->
                                        isLoading3d = loading
                                        loadError = err
                                    }
                                )
                                renderer.applyQuality(settings.graphicsQuality)
                                renderer.onResume()
                                rendererRef = renderer
                                renderer.showVehicle(inspectedVehicle, selectedColor, selectedFinish)
                            }
                        }
                    )

                    if (isLoading3d) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MidnightAsphalt.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                    }

                    if (loadError != null) {
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonAlert,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp)
                        )
                    }

                    // Left / Right Car Switchers
                    IconButton(
                        onClick = { currentIdx = (currentIdx - 1 + vehicles.size) % vehicles.size },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MidnightAsphalt.copy(alpha = 0.72f))
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("garage_prev_vehicle")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous vehicle", tint = TextPrimary)
                    }
                    IconButton(
                        onClick = { currentIdx = (currentIdx + 1) % vehicles.size },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MidnightAsphalt.copy(alpha = 0.72f))
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("garage_next_vehicle")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next vehicle", tint = TextPrimary)
                    }

                    // Vehicle Name Overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(MidnightAsphalt.copy(alpha = 0.78f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = inspectedVehicle.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${inspectedVehicle.category} • ${inspectedVehicle.wheelLimitationNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }

                // Right Stats, Upgrades & Select Panel
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DeepCarbon)
                        .border(1.5.dp, CardBorderCarbon, RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = inspectedVehicle.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        val speedNorm = ((inspectedVehicle.maxSpeedKmh * (1f + (upgrades.engineLevel - 1) * 0.065f)) / 270f).coerceIn(0f, 1f)
                        val accelNorm = ((inspectedVehicle.acceleration * (1f + (upgrades.engineLevel - 1) * 0.09f)) / 36f).coerceIn(0f, 1f)
                        val handNorm = ((inspectedVehicle.handling * (1f + (upgrades.handlingLevel - 1) * 0.07f)) / 4.2f).coerceIn(0f, 1f)
                        val brakeNorm = ((inspectedVehicle.brakingPower * (1f + (upgrades.brakingLevel - 1) * 0.085f)) / 50f).coerceIn(0f, 1f)

                        StatProgressRow(strings.speed, speedNorm)
                        StatProgressRow(strings.acceleration, accelNorm)
                        StatProgressRow(strings.handling, handNorm)
                        StatProgressRow(strings.braking, brakeNorm)

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = "${strings.paintAndFinish.uppercase()} • ${
                                if (settings.language == com.example.data.local.AppLanguage.KISWAHILI) selectedColor.labelSw else selectedColor.labelEn
                            }",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(
                                items = com.example.game.vehicle.VehicleCustomizationCatalog.paintColors,
                                key = { it.id }
                            ) { colorOption ->
                                val active = colorOption.id == selectedColor.id
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(androidx.compose.ui.graphics.Color(colorOption.argbLong))
                                        .border(
                                            width = if (active) 2.5.dp else 1.2.dp,
                                            color = if (active) ChampionshipGold else CardBorderCarbon,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onSetVehicleAppearance(
                                                inspectedVehicle.id,
                                                colorOption.id,
                                                selectedFinish.id
                                            )
                                        }
                                        .testTag("paint_color_${colorOption.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = colorOption.labelEn,
                                            tint = if (colorOption.id == "pearl_white" || colorOption.id == "yellow" || colorOption.id == "silver") {
                                                MidnightAsphalt
                                            } else {
                                                TextPrimary
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            com.example.game.vehicle.PaintFinish.entries.forEach { finish ->
                                val active = finish == selectedFinish
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) RacingBlue else ElevatedCarbon)
                                        .border(
                                            1.dp,
                                            if (active) ElectricCyan else CardBorderCarbon,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            onSetVehicleAppearance(
                                                inspectedVehicle.id,
                                                selectedColor.id,
                                                finish.id
                                            )
                                        }
                                        .testTag("paint_finish_${finish.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (settings.language == com.example.data.local.AppLanguage.KISWAHILI) finish.labelSw else finish.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) TextPrimary else TextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = strings.upgrade.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UpgradeTile(
                                title = "Engine",
                                level = upgrades.engineLevel,
                                enabled = isUnlocked,
                                strings = strings,
                                modifier = Modifier.weight(1f),
                                testTag = "upgrade_engine_button",
                                onClick = { onUpgradeStat(inspectedVehicle.id, UpgradeStat.ENGINE) }
                            )
                            UpgradeTile(
                                title = "Nitro",
                                level = upgrades.nitroLevel,
                                enabled = isUnlocked,
                                strings = strings,
                                modifier = Modifier.weight(1f),
                                testTag = "upgrade_nitro_button",
                                onClick = { onUpgradeStat(inspectedVehicle.id, UpgradeStat.NITRO) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UpgradeTile(
                                title = strings.handling,
                                level = upgrades.handlingLevel,
                                enabled = isUnlocked,
                                strings = strings,
                                modifier = Modifier.weight(1f),
                                testTag = "upgrade_handling_button",
                                onClick = { onUpgradeStat(inspectedVehicle.id, UpgradeStat.HANDLING) }
                            )
                            UpgradeTile(
                                title = strings.braking,
                                level = upgrades.brakingLevel,
                                enabled = isUnlocked,
                                strings = strings,
                                modifier = Modifier.weight(1f),
                                testTag = "upgrade_braking_button",
                                onClick = { onUpgradeStat(inspectedVehicle.id, UpgradeStat.BRAKING) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (isUnlocked) onSelectVehicle(inspectedVehicle.id)
                            else onUnlockVehicle(inspectedVehicle)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isSelected -> RacingBlue
                                isUnlocked -> EmeraldFuel
                                else -> ChampionshipGold
                            },
                            contentColor = if (isUnlocked) TextPrimary else MidnightAsphalt
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("garage_select_button")
                    ) {
                        Icon(
                            imageVector = when {
                                isUnlocked -> Icons.Rounded.Check
                                else -> Icons.Rounded.Lock
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isSelected -> strings.selected
                                isUnlocked -> strings.select
                                else -> "${strings.unlock} ($${inspectedVehicle.price})"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatProgressRow(label: String, progress: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.width(96.dp)
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = ChampionshipGold,
            trackColor = ElevatedCarbon
        )
    }
}

@Composable
private fun UpgradeTile(
    title: String,
    level: Int,
    enabled: Boolean,
    strings: PdgUiStrings,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    val cost = level * 450
    val maxed = level >= 5
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ElevatedCarbon)
            .border(1.dp, if (enabled && !maxed) RacingBlue.copy(alpha = 0.6f) else CardBorderCarbon, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled && !maxed, onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Build, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                Text(text = "Lv.$level/5", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
        Text(
            text = if (maxed) strings.maxLevel else "$$cost",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (maxed) EmeraldFuel else ChampionshipGold
        )
    }
}
