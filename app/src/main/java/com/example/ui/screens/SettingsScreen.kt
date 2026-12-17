package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.CameraViewMode
import com.example.data.local.GameSettings
import com.example.data.local.GraphicsQuality
import com.example.data.local.SteeringMode
import com.example.data.local.TimeOfDay
import com.example.data.local.WeatherMode
import com.example.game.vehicle.CharacterOutfit
import com.example.ui.PdgUiStrings
import com.example.ui.StringsL10n
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.RacingBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: GameSettings,
    activeOutfit: CharacterOutfit = CharacterOutfit.TANZANIA_PRIDE,
    onSelectOutfit: (String) -> Unit = {},
    onSave: (GameSettings) -> Unit,
    onReset: () -> Unit,
    onOpenAssetLibrary: () -> Unit,
    onBack: () -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    var draftOutfit by remember(activeOutfit) { mutableStateOf(activeOutfit) }
    var showSavedBanner by remember { mutableStateOf(false) }
    val strings: PdgUiStrings = StringsL10n.forLang(draft.language)

    LaunchedEffect(settings) {
        draft = settings
    }

    BackHandler(onBack = onBack)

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
                            .clip(CircleShape)
                            .background(DeepCarbon)
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = TextPrimary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = strings.settings.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (showSavedBanner) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldFuel.copy(alpha = 0.22f))
                                .border(1.dp, EmeraldFuel, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = strings.savedToast, style = MaterialTheme.typography.labelSmall, color = EmeraldFuel)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DeepCarbon)
                            .border(1.dp, CardBorderCarbon, RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAssetLibrary)
                            .padding(horizontal = 12.dp)
                            .testTag("settings_asset_library_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(text = strings.assetInspector, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Landscape 2-Column Settings Grid
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CycleSettingRow(
                        label = strings.graphicsQuality,
                        valueText = if (draft.language == AppLanguage.KISWAHILI) draft.graphicsQuality.labelSw else draft.graphicsQuality.labelEn,
                        testTag = "settings_graphics_cycle",
                        onPrev = {
                            val entries = GraphicsQuality.entries
                            val idx = (entries.indexOf(draft.graphicsQuality) - 1 + entries.size) % entries.size
                            draft = draft.copy(graphicsQuality = entries[idx])
                        },
                        onNext = {
                            val entries = GraphicsQuality.entries
                            val idx = (entries.indexOf(draft.graphicsQuality) + 1) % entries.size
                            draft = draft.copy(graphicsQuality = entries[idx])
                        }
                    )

                    CycleSettingRow(
                        label = strings.controlMode,
                        valueText = if (draft.language == AppLanguage.KISWAHILI) draft.steeringMode.labelSw else draft.steeringMode.labelEn,
                        testTag = "settings_controls_cycle",
                        onPrev = {
                            val entries = SteeringMode.entries
                            val idx = (entries.indexOf(draft.steeringMode) - 1 + entries.size) % entries.size
                            draft = draft.copy(steeringMode = entries[idx])
                        },
                        onNext = {
                            val entries = SteeringMode.entries
                            val idx = (entries.indexOf(draft.steeringMode) + 1) % entries.size
                            draft = draft.copy(steeringMode = entries[idx])
                        }
                    )

                    CycleSettingRow(
                        label = strings.defaultCamera,
                        valueText = if (draft.language == AppLanguage.KISWAHILI) draft.cameraMode.labelSw else draft.cameraMode.labelEn,
                        testTag = "settings_camera_cycle",
                        onPrev = {
                            val entries = CameraViewMode.entries
                            val idx = (entries.indexOf(draft.cameraMode) - 1 + entries.size) % entries.size
                            draft = draft.copy(cameraMode = entries[idx])
                        },
                        onNext = {
                            val entries = CameraViewMode.entries
                            val idx = (entries.indexOf(draft.cameraMode) + 1) % entries.size
                            draft = draft.copy(cameraMode = entries[idx])
                        }
                    )

                    CycleSettingRow(
                        label = strings.characterOutfitLabel,
                        valueText = if (draft.language == AppLanguage.KISWAHILI) draftOutfit.labelSw else draftOutfit.labelEn,
                        testTag = "settings_outfit_cycle",
                        onPrev = {
                            val entries = CharacterOutfit.entries
                            val idx = (entries.indexOf(draftOutfit) - 1 + entries.size) % entries.size
                            draftOutfit = entries[idx]
                        },
                        onNext = {
                            val entries = CharacterOutfit.entries
                            val idx = (entries.indexOf(draftOutfit) + 1) % entries.size
                            draftOutfit = entries[idx]
                        }
                    )

                    CycleSettingRow(
                        label = strings.language,
                        valueText = draft.language.label,
                        testTag = "settings_language_cycle",
                        onPrev = {
                            val entries = AppLanguage.entries
                            val idx = (entries.indexOf(draft.language) - 1 + entries.size) % entries.size
                            draft = draft.copy(language = entries[idx])
                        },
                        onNext = {
                            val entries = AppLanguage.entries
                            val idx = (entries.indexOf(draft.language) + 1) % entries.size
                            draft = draft.copy(language = entries[idx])
                        }
                    )

                    SliderSettingRow(
                        label = strings.steeringSensitivity,
                        valueLabel = String.format(java.util.Locale.US, "%.1fx", draft.steeringSensitivity),
                        value = draft.steeringSensitivity,
                        range = 0.5f..1.6f,
                        onValueChange = { draft = draft.copy(steeringSensitivity = it) }
                    )

                    SliderSettingRow(
                        label = strings.hudScaleLabel,
                        valueLabel = "${(draft.hudScale * 100).toInt()}%",
                        value = draft.hudScale,
                        range = 0.80f..1.25f,
                        onValueChange = { draft = draft.copy(hudScale = it) }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CycleSettingRow(
                        label = strings.timeOfDayLabel,
                        valueText = if (draft.language == AppLanguage.KISWAHILI) draft.timeOfDay.labelSw else draft.timeOfDay.labelEn,
                        testTag = "settings_timeofday_cycle",
                        onPrev = {
                            val entries = TimeOfDay.entries
                            val idx = (entries.indexOf(draft.timeOfDay) - 1 + entries.size) % entries.size
                            draft = draft.copy(timeOfDay = entries[idx])
                        },
                        onNext = {
                            val entries = TimeOfDay.entries
                            val idx = (entries.indexOf(draft.timeOfDay) + 1) % entries.size
                            draft = draft.copy(timeOfDay = entries[idx])
                        }
                    )

                    CycleSettingRow(
                        label = strings.weatherLabel,
                        valueText = if (draft.language == AppLanguage.KISWAHILI) draft.weatherMode.labelSw else draft.weatherMode.labelEn,
                        testTag = "settings_weather_cycle",
                        onPrev = {
                            val entries = WeatherMode.entries
                            val idx = (entries.indexOf(draft.weatherMode) - 1 + entries.size) % entries.size
                            draft = draft.copy(weatherMode = entries[idx])
                        },
                        onNext = {
                            val entries = WeatherMode.entries
                            val idx = (entries.indexOf(draft.weatherMode) + 1) % entries.size
                            draft = draft.copy(weatherMode = entries[idx])
                        }
                    )

                    ToggleSettingRow(
                        label = strings.soundEffects,
                        checked = draft.soundEnabled,
                        testTag = "settings_sound_toggle",
                        onCheckedChange = { draft = draft.copy(soundEnabled = it) }
                    )

                    SliderSettingRow(
                        label = strings.engineAudio,
                        valueLabel = "${(draft.engineVolume * 100).toInt()}%",
                        value = draft.engineVolume,
                        range = 0f..1f,
                        onValueChange = { draft = draft.copy(engineVolume = it) }
                    )

                    SliderSettingRow(
                        label = strings.hudOpacityLabel,
                        valueLabel = "${(draft.hudOpacity * 100).toInt()}%",
                        value = draft.hudOpacity,
                        range = 0.45f..1.0f,
                        onValueChange = { draft = draft.copy(hudOpacity = it) }
                    )

                    SliderSettingRow(
                        label = strings.musicAudio,
                        subtitle = strings.musicNote,
                        valueLabel = "${(draft.musicVolume * 100).toInt()}%",
                        value = draft.musicVolume,
                        range = 0f..1f,
                        onValueChange = { draft = draft.copy(musicVolume = it) }
                    )

                    ToggleSettingRow(
                        label = strings.showMinimap,
                        checked = draft.showMinimap,
                        testTag = "settings_minimap_toggle",
                        onCheckedChange = { draft = draft.copy(showMinimap = it) }
                    )

                    ToggleSettingRow(
                        label = strings.autoAccelerate,
                        checked = draft.autoAccelerate,
                        testTag = "settings_autoaccel_toggle",
                        onCheckedChange = { draft = draft.copy(autoAccelerate = it) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Reset & Save Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Button(
                    onClick = {
                        onReset()
                        draft = GameSettings()
                        draftOutfit = CharacterOutfit.TANZANIA_PRIDE
                        showSavedBanner = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RacingBlue, contentColor = TextPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_reset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = strings.reset, style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        onSave(draft)
                        onSelectOutfit(draftOutfit.id)
                        showSavedBanner = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFuel, contentColor = TextPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_save_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = strings.save, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CycleSettingRow(
    label: String,
    valueText: String,
    testTag: String,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepCarbon)
            .border(1.dp, CardBorderCarbon, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ElevatedCarbon)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrev, modifier = Modifier.testTag("${testTag}_prev")) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous", tint = ElectricCyan, modifier = Modifier.size(22.dp))
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = ChampionshipGold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            IconButton(onClick = onNext, modifier = Modifier.testTag("${testTag}_next")) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next", tint = ElectricCyan, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepCarbon)
            .border(1.dp, CardBorderCarbon, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MidnightAsphalt,
                checkedTrackColor = EmeraldFuel
            )
        )
    }
}

@Composable
private fun SliderSettingRow(
    label: String,
    subtitle: String? = null,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepCarbon)
            .border(1.dp, CardBorderCarbon, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(text = valueLabel, style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
        }
        if (subtitle != null) {
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ChampionshipGold,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = ElevatedCarbon
            )
        )
    }
}
