package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.world.CityWorldLayout
import com.example.ui.PdgUiStrings
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCoral
import com.example.ui.theme.RacingBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SplashScreen(
    strings: PdgUiStrings,
    soundEnabled: Boolean,
    onContinue: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenCityMap: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "splash_anim")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
            .clickable(onClick = onContinue)
    ) {
        // Launch Hero Backdrop (IMAGE 2)
        Image(
            painter = painterResource(id = R.drawable.bg_crime_city_launch),
            contentDescription = "PDG Crime City Showcase",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MidnightAsphalt.copy(alpha = 0.45f),
                            MidnightAsphalt.copy(alpha = 0.20f),
                            MidnightAsphalt.copy(alpha = 0.90f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Interactive Settings + Sound Toggle (Left) & Tanzania Flag Badge (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MidnightAsphalt.copy(alpha = 0.72f))
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("splash_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.settings,
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MidnightAsphalt.copy(alpha = 0.72f))
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("splash_sound_button")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = strings.soundEffects,
                            tint = if (soundEnabled) ElectricCyan else NitroCoral,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Tanzania Flag Emblem
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                ) {
                    Box(Modifier.size(width = 18.dp, height = 12.dp).background(EmeraldFuel))
                    Box(Modifier.size(width = 8.dp, height = 12.dp).background(ChampionshipGold))
                    Box(Modifier.size(width = 14.dp, height = 12.dp).background(Color.Black))
                    Box(Modifier.size(width = 8.dp, height = 12.dp).background(ChampionshipGold))
                    Box(Modifier.size(width = 18.dp, height = 12.dp).background(RacingBlue))
                }
            }

            // Middle Right Title + TAP TO START CTA (matching IMAGE 2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(end = 18.dp)
                ) {
                    Text(
                        text = "PDG",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 4.sp
                        ),
                        color = TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NitroCoral)
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "CRIME CITY",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 3.sp
                            ),
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = strings.driveRaceComplete,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ChampionshipGold
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampionshipGold,
                            contentColor = MidnightAsphalt
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .width(240.dp)
                            .alpha(pulseAlpha)
                            .testTag("splash_start_button")
                    ) {
                        Text(
                            text = strings.tapToStart,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }

            // Bottom Dual Cards: Game Controls Preview (Left) + City Map Preview (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Game Controls Card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(DeepCarbon.copy(alpha = 0.88f))
                        .border(1.dp, CardBorderCarbon, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ChampionshipGold)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "GAME CONTROLS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MidnightAsphalt
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ControlPreviewIcon(Icons.Rounded.Gamepad, "Move")
                        ControlPreviewIcon(Icons.AutoMirrored.Rounded.DirectionsRun, "Sprint")
                        ControlPreviewIcon(Icons.Rounded.DirectionsCar, "Vehicle")
                        ControlPreviewIcon(Icons.Rounded.SportsMma, "Action")
                        ControlPreviewIcon(Icons.Rounded.GpsFixed, "Interact")
                    }
                }

                // City Map Card (Tappable to inspect open-world 8-district map)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(DeepCarbon.copy(alpha = 0.88f))
                        .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenCityMap)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("splash_citymap_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ChampionshipGold)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "CITY MAP • 8 DISTRICTS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MidnightAsphalt
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Map, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Safe House • Garage • Gym • Shops",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    // Mini radar schematic
                    Canvas(
                        modifier = Modifier
                            .size(width = 96.dp, height = 52.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E1D2A))
                            .border(1.dp, CardBorderCarbon, RoundedCornerShape(8.dp))
                    ) {
                        for (c in CityWorldLayout.intersectionCoords) {
                            val nx = (c + 105f) / 210f * size.width
                            val nz = (c + 105f) / 210f * size.height
                            drawLine(Color(0xFF475569), Offset(nx, 0f), Offset(nx, size.height), strokeWidth = 1.5f)
                            drawLine(Color(0xFF475569), Offset(0f, nz), Offset(size.width, nz), strokeWidth = 1.5f)
                        }
                        for (poi in CityWorldLayout.worldPois) {
                            val px = (poi.x + 105f) / 210f * size.width
                            val pz = (poi.z + 105f) / 210f * size.height
                            drawCircle(Color(poi.type.colorHex), radius = 2.5f, center = Offset(px, pz))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlPreviewIcon(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(MidnightAsphalt)
                .border(1.dp, CardBorderCarbon, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = ElectricCyan, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
