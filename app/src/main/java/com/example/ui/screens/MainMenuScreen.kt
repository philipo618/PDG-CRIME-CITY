package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CareerState
import com.example.ui.PdgUiStrings
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCoral
import com.example.ui.theme.TextPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainMenuScreen(
    career: CareerState,
    strings: PdgUiStrings,
    onContinueStoryClick: () -> Unit,
    onNewGameClick: () -> Unit,
    onFreeRoamClick: () -> Unit,
    onCityMapClick: () -> Unit,
    onGarageClick: () -> Unit,
    onMissionsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onExitClick: () -> Unit
) {
    var showNewGameConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
    ) {
        Image(
            painter = painterResource(id = R.drawable.bg_crime_city_launch),
            contentDescription = "PDG Crime City backdrop",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MidnightAsphalt.copy(alpha = 0.95f),
                            MidnightAsphalt.copy(alpha = 0.72f),
                            MidnightAsphalt.copy(alpha = 0.30f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val useTwoColumnRail = maxHeight < 500.dp
            val railWidth = if (useTwoColumnRail) 304.dp else 275.dp

            Row(modifier = Modifier.fillMaxSize()) {
                // Left Menu Rail (all 8 actions visible without scrolling on landscape phones)
                Column(
                    modifier = Modifier
                        .width(railWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (useTwoColumnRail) 6.dp else 7.dp)
                ) {
                    Column(modifier = Modifier.padding(bottom = 2.dp)) {
                        Text(
                            text = "PDG CRIME CITY",
                            style = if (useTwoColumnRail) {
                                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black)
                            } else {
                                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black)
                            },
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.storyMode.uppercase()} • ${career.completedStoryIds.size}/20",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampionshipGold
                        )
                    }

                    MenuActionButton(
                        icon = Icons.Rounded.PlayArrow,
                        label = "${strings.continueStory} (${career.storyNextMissionNumber.coerceIn(1, 20)}/20)",
                        isHighlighted = true,
                        testTag = "menu_career_button",
                        onClick = onContinueStoryClick
                    )

                    if (useTwoColumnRail) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MenuActionButton(
                                icon = Icons.Rounded.AddCircleOutline,
                                label = strings.newGame,
                                isHighlighted = false,
                                compact = true,
                                testTag = "menu_new_game_button",
                                modifier = Modifier.weight(1f),
                                onClick = { showNewGameConfirm = true }
                            )
                            MenuActionButton(
                                icon = Icons.Rounded.DirectionsCar,
                                label = strings.freeRoam,
                                isHighlighted = false,
                                compact = true,
                                testTag = "menu_freeroam_button",
                                modifier = Modifier.weight(1f),
                                onClick = onFreeRoamClick
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MenuActionButton(
                                icon = Icons.Rounded.Map,
                                label = strings.cityMap,
                                isHighlighted = false,
                                compact = true,
                                testTag = "menu_citymap_button",
                                modifier = Modifier.weight(1f),
                                onClick = onCityMapClick
                            )
                            MenuActionButton(
                                icon = Icons.Rounded.Flag,
                                label = strings.missions,
                                isHighlighted = false,
                                compact = true,
                                testTag = "menu_missions_button",
                                modifier = Modifier.weight(1f),
                                onClick = onMissionsClick
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MenuActionButton(
                                icon = Icons.Rounded.Build,
                                label = strings.garage,
                                isHighlighted = false,
                                compact = true,
                                testTag = "menu_garage_button",
                                modifier = Modifier.weight(1f),
                                onClick = onGarageClick
                            )
                            MenuActionButton(
                                icon = Icons.Rounded.Settings,
                                label = strings.settings,
                                isHighlighted = false,
                                compact = true,
                                testTag = "menu_settings_button",
                                modifier = Modifier.weight(1f),
                                onClick = onSettingsClick
                            )
                        }
                        MenuActionButton(
                            icon = Icons.AutoMirrored.Rounded.ExitToApp,
                            label = strings.exit,
                            isHighlighted = false,
                            compact = true,
                            testTag = "menu_exit_button",
                            onClick = onExitClick
                        )
                    } else {
                        MenuActionButton(
                            icon = Icons.Rounded.AddCircleOutline,
                            label = strings.newGame,
                            isHighlighted = false,
                            testTag = "menu_new_game_button",
                            onClick = { showNewGameConfirm = true }
                        )
                        MenuActionButton(
                            icon = Icons.Rounded.DirectionsCar,
                            label = strings.freeRoam,
                            isHighlighted = false,
                            testTag = "menu_freeroam_button",
                            onClick = onFreeRoamClick
                        )
                        MenuActionButton(
                            icon = Icons.Rounded.Map,
                            label = strings.cityMap,
                            isHighlighted = false,
                            testTag = "menu_citymap_button",
                            onClick = onCityMapClick
                        )
                        MenuActionButton(
                            icon = Icons.Rounded.Flag,
                            label = strings.missions,
                            isHighlighted = false,
                            testTag = "menu_missions_button",
                            onClick = onMissionsClick
                        )
                        MenuActionButton(
                            icon = Icons.Rounded.Build,
                            label = strings.garage,
                            isHighlighted = false,
                            testTag = "menu_garage_button",
                            onClick = onGarageClick
                        )
                        MenuActionButton(
                            icon = Icons.Rounded.Settings,
                            label = strings.settings,
                            isHighlighted = false,
                            testTag = "menu_settings_button",
                            onClick = onSettingsClick
                        )
                        MenuActionButton(
                            icon = Icons.AutoMirrored.Rounded.ExitToApp,
                            label = strings.exit,
                            isHighlighted = false,
                            testTag = "menu_exit_button",
                            onClick = onExitClick
                        )
                    }
                }

                Spacer(Modifier.width(16.dp))

                // Right Status Showcase
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    FlowRow(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusChip(
                            icon = Icons.Rounded.DirectionsCar,
                            text = career.selectedVehicle.name,
                            accent = ElectricCyan
                        )
                        StatusChip(
                            icon = Icons.Rounded.Shield,
                            text = "HP ${career.playerMaxHealth.toInt()} • Arm L${career.armorLevel}",
                            accent = NitroCoral
                        )
                        StatusChip(
                            icon = Icons.Rounded.EmojiEvents,
                            text = "Story ${career.completedStoryIds.size}/20",
                            accent = EmeraldFuel
                        )
                        StatusChip(
                            icon = Icons.Rounded.MonetizationOn,
                            text = "$${career.credits}",
                            accent = ChampionshipGold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MidnightAsphalt.copy(alpha = 0.80f))
                            .border(1.dp, ChampionshipGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = strings.experienceStreets,
                            style = MaterialTheme.typography.titleSmall,
                            color = ChampionshipGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showNewGameConfirm) {
        AlertDialog(
            onDismissRequest = { showNewGameConfirm = false },
            containerColor = DeepCarbon,
            title = {
                Text(strings.newGame, color = ChampionshipGold, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Start a fresh Story Mode campaign from Mission 1? This resets Story progress, credits ($1,500), and upgrades while keeping your Settings.",
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewGameConfirm = false
                        onNewGameClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NitroCoral, contentColor = TextPrimary),
                    modifier = Modifier.testTag("confirm_new_game_button")
                ) {
                    Text(strings.newGame)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGameConfirm = false }) {
                    Text(strings.back, color = ElectricCyan)
                }
            }
        )
    }
}

@Composable
private fun MenuActionButton(
    icon: ImageVector,
    label: String,
    isHighlighted: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val bg = if (isHighlighted) ChampionshipGold else DeepCarbon.copy(alpha = 0.88f)
    val contentColor = if (isHighlighted) MidnightAsphalt else TextPrimary
    val borderColor = if (isHighlighted) ChampionshipGold else CardBorderCarbon

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isHighlighted) MidnightAsphalt else ElectricCyan,
            modifier = Modifier.size(if (compact) 18.dp else 20.dp)
        )
        Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
        Text(
            text = label,
            style = if (compact) {
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            },
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusChip(
    icon: ImageVector,
    text: String,
    accent: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(ElevatedCarbon.copy(alpha = 0.90f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
