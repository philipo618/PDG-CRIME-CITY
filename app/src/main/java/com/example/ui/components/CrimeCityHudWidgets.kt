package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppLanguage
import com.example.data.local.CareerState
import com.example.data.local.CharacterPerkType
import com.example.game.engine.DrivingHudTelemetry
import com.example.game.missions.StoryDecisionChoice
import com.example.game.physics.VehicleDamageTier
import com.example.game.police.PolicePursuitState
import com.example.game.world.CityWorldLayout
import com.example.game.world.WorldPoi
import com.example.game.world.WorldPoiType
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
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun VirtualJoystickPad(
    onMoveChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            knobX = 0f
            knobY = 0f
            onMoveChange(0f, 0f)
        }
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onMoveChange(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onMoveChange(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val maxR = (minOf(size.width, size.height) * 0.36f).coerceAtLeast(18f)
                        var nx = knobX + dragAmount.x
                        var ny = knobY + dragAmount.y
                        val dist = hypot(nx, ny)
                        if (dist > maxR && dist > 0.01f) {
                            nx = (nx / dist) * maxR
                            ny = (ny / dist) * maxR
                        }
                        knobX = nx
                        knobY = ny
                        onMoveChange((nx / maxR).coerceIn(-1f, 1f), (-ny / maxR).coerceIn(-1f, 1f))
                    }
                )
            }
            .testTag("hud_joystick")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.48f
            val activeMag = (hypot(knobX, knobY) / (size.minDimension * 0.36f).coerceAtLeast(1f)).coerceIn(0f, 1f)

            // Soft radial dark plate without hard opaque rectangle edges
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xAA0C1320),
                        Color(0x660C1320),
                        Color(0x180C1320)
                    ),
                    center = Offset(cx, cy),
                    radius = outerR
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )
            // Outer metallic ring
            drawCircle(
                color = if (activeMag > 0.1f) ElectricCyan.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.28f),
                radius = outerR - 2.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Subtle inner directional ring & cardinal dots
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = outerR * 0.62f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            for (deg in listOf(0f, 90f, 180f, 270f)) {
                val rad = Math.toRadians(deg.toDouble())
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = 1.8.dp.toPx(),
                    center = Offset(
                        cx + cos(rad).toFloat() * (outerR * 0.80f),
                        cy + sin(rad).toFloat() * (outerR * 0.80f)
                    )
                )
            }
            // Inner thumb knob with cyan highlight core
            val thumbCenter = Offset(cx + knobX, cy + knobY)
            val thumbR = size.minDimension * 0.21f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF42E8FF),
                        ElectricCyan.copy(alpha = 0.85f),
                        Color(0xFF0A4D68)
                    ),
                    center = Offset(thumbCenter.x - thumbR * 0.25f, thumbCenter.y - thumbR * 0.25f),
                    radius = thumbR * 1.25f
                ),
                radius = thumbR,
                center = thumbCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = thumbR - 1.dp.toPx(),
                center = thumbCenter,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
    }
}

@Composable
fun CrimeCityStatusPanel(
    credits: Int,
    playerHealth: Float,
    playerMaxHealth: Float,
    armorLevel: Int,
    policeState: PolicePursuitState,
    hudOpacity: Float,
    modifier: Modifier = Modifier
) {
    val hpFrac = (playerHealth / playerMaxHealth.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val armorFrac = (armorLevel / 5f).coerceIn(0.2f, 1f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        MidnightAsphalt.copy(alpha = hudOpacity * 0.38f),
                        MidnightAsphalt.copy(alpha = hudOpacity * 0.86f)
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Wanted Stars 1..5
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (star in 1..5) {
                    val lit = star <= policeState.wantedStars
                    val flashColor = if (policeState.lightFlashRedSide) CrimsonAlert else Color(0xFF60A5FA)
                    Icon(
                        imageVector = if (lit) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (lit) flashColor else TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = "$$credits",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp
                ),
                color = EmeraldFuel
            )
        }

        // Sleek HP & Armor segmented pill bars
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = "Health", tint = NitroCoral, modifier = Modifier.size(13.dp))
            SlimHudBar(
                fraction = hpFrac,
                color = if (playerHealth < 30f) CrimsonAlert else EmeraldFuel,
                width = 68.dp
            )
            Icon(Icons.Rounded.Shield, contentDescription = "Armor", tint = ElectricCyan, modifier = Modifier.size(13.dp))
            SlimHudBar(
                fraction = armorFrac,
                color = ElectricCyan,
                width = 36.dp
            )
        }
    }
}

@Composable
private fun SlimHudBar(fraction: Float, color: Color, width: Dp) {
    Canvas(modifier = Modifier.width(width).height(5.dp)) {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f)
        )
        val fillW = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(0f)
        if (fillW > 0.5f) {
            drawRoundRect(
                color = color,
                size = Size(fillW, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f)
            )
        }
    }
}

@Composable
fun CrimeCityRadarMinimap(
    telemetry: DrivingHudTelemetry,
    onOpenFullMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val st = telemetry.vehicleState
    val pxWorld = if (st.isOnFoot) st.charX else st.x
    val pzWorld = if (st.isOnFoot) st.charZ else st.z
    val headingDeg = if (st.isOnFoot) st.onFootCamYawDeg else st.yawDeg
    val mission = telemetry.missionProgress.mission
    val activeX = telemetry.missionProgress.activeTargetX
    val activeZ = telemetry.missionProgress.activeTargetZ
    val hasActiveObjective = mission.isStoryMission || mission.checkpoints.isNotEmpty()

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xD80A111C))
            .border(
                width = 2.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        ElectricCyan.copy(alpha = 0.85f),
                        ChampionshipGold.copy(alpha = 0.65f),
                        ElectricCyan.copy(alpha = 0.45f),
                        ElectricCyan.copy(alpha = 0.85f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onOpenFullMap)
            .testTag("hud_minimap_button")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f
            val radarZoomPxPerMeter = r / 58f // 58m local radius around player

            val clipCircle = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(2f, 2f, size.width - 2f, size.height - 2f))
            }

            clipPath(clipCircle) {
                // Rotate map around player heading so UP on radar matches forward travel
                rotate(degrees = headingDeg - 180f, pivot = Offset(cx, cy)) {
                    fun toRadar(wx: Float, wz: Float): Offset = Offset(
                        cx + (wx - pxWorld) * radarZoomPxPerMeter,
                        cy + (wz - pzWorld) * radarZoomPxPerMeter
                    )

                    // Indian Ocean shoreline on west side (x < -90m)
                    val coastLeft = toRadar(-150f, -150f)
                    val coastRightTop = toRadar(-89f, -150f)
                    val coastRightBot = toRadar(-89f, 150f)
                    drawRect(
                        color = Color(0xFF0A3A58),
                        topLeft = coastLeft,
                        size = Size(
                            (coastRightTop.x - coastLeft.x).coerceAtLeast(0f),
                            (coastRightBot.y - coastLeft.y).coerceAtLeast(0f)
                        )
                    )

                    // Dark city blocks
                    val blockCenters = listOf(-62.7f, -20.9f, 20.9f, 62.7f)
                    val blockHalfPx = 15.0f * radarZoomPxPerMeter
                    for (bx in blockCenters) {
                        for (bz in blockCenters) {
                            val center = toRadar(bx, bz)
                            drawRect(
                                color = Color(0xFF172232),
                                topLeft = Offset(center.x - blockHalfPx, center.y - blockHalfPx),
                                size = Size(blockHalfPx * 2f, blockHalfPx * 2f)
                            )
                        }
                    }

                    // Street network lines
                    val roadSpan = 112f * radarZoomPxPerMeter
                    val roadStroke = (10.5f * radarZoomPxPerMeter).coerceIn(4f, 16f)
                    for (coord in CityWorldLayout.intersectionCoords) {
                        val hCenter = toRadar(0f, coord)
                        val vCenter = toRadar(coord, 0f)
                        drawLine(
                            color = Color(0xFF314155),
                            start = Offset(hCenter.x - roadSpan, hCenter.y),
                            end = Offset(hCenter.x + roadSpan, hCenter.y),
                            strokeWidth = roadStroke
                        )
                        drawLine(
                            color = Color(0xFF314155),
                            start = Offset(vCenter.x, vCenter.y - roadSpan),
                            end = Offset(vCenter.x, vCenter.y + roadSpan),
                            strokeWidth = roadStroke
                        )
                    }

                    // POIs
                    for (poi in CityWorldLayout.worldPois) {
                        val pPos = toRadar(poi.x, poi.z)
                        drawCircle(
                            color = Color(poi.type.colorHex),
                            radius = 2.6.dp.toPx(),
                            center = pPos
                        )
                    }

                    // Traffic & Racers
                    for (blip in telemetry.trafficBlips) {
                        val bPos = toRadar(blip.x, blip.z)
                        drawCircle(
                            color = if (blip.isRacer) NitroCoral else Color(0xFFFBBF24),
                            radius = 2.2.dp.toPx(),
                            center = bPos
                        )
                    }

                    // Police cruisers
                    for (cop in telemetry.policeBlips) {
                        val cPos = toRadar(cop.x, cop.z)
                        drawCircle(
                            color = if (telemetry.policeState.lightFlashRedSide) CrimsonAlert else Color(0xFF3B82F6),
                            radius = 3.2.dp.toPx(),
                            center = cPos
                        )
                    }

                    // Active mission target + edge clamping ring arrow
                    if (hasActiveObjective && !telemetry.missionProgress.completed) {
                        val tPos = toRadar(activeX, activeZ)
                        val dx = tPos.x - cx
                        val dy = tPos.y - cy
                        val d = hypot(dx, dy)
                        val edgeR = r - 7.dp.toPx()
                        if (d <= edgeR) {
                            drawCircle(color = ChampionshipGold, radius = 4.5.dp.toPx(), center = tPos)
                            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = tPos)
                        } else if (d > 0.01f) {
                            val clamped = Offset(cx + (dx / d) * edgeR, cy + (dy / d) * edgeR)
                            drawCircle(color = ChampionshipGold, radius = 4.dp.toPx(), center = clamped)
                        }
                    }

                    // Custom waypoint
                    telemetry.customWaypoint?.let { (wx, wz) ->
                        val wPos = toRadar(wx, wz)
                        val dx = wPos.x - cx
                        val dy = wPos.y - cy
                        val d = hypot(dx, dy)
                        val edgeR = r - 7.dp.toPx()
                        val pos = if (d <= edgeR || d < 0.01f) wPos else Offset(cx + (dx / d) * edgeR, cy + (dy / d) * edgeR)
                        drawCircle(color = NitroCoral, radius = 3.8.dp.toPx(), center = pos)
                    }
                }
            }

            // Subtle radar crosshairs & range circle
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = r * 0.56f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )

            // Rotating North marker on outer bezel
            val northAngleRad = Math.toRadians((headingDeg - 270f).toDouble())
            val nx = cx + cos(northAngleRad).toFloat() * (r - 4.dp.toPx())
            val ny = cy + sin(northAngleRad).toFloat() * (r - 4.dp.toPx())
            drawCircle(color = CrimsonAlert, radius = 3.2.dp.toPx(), center = Offset(nx, ny))

            // Forward-pointing Player Chevron at center
            val arrow = Path().apply {
                moveTo(cx, cy - 6.5.dp.toPx())
                lineTo(cx + 4.8.dp.toPx(), cy + 5.dp.toPx())
                lineTo(cx, cy + 2.5.dp.toPx())
                lineTo(cx - 4.8.dp.toPx(), cy + 5.dp.toPx())
                close()
            }
            drawPath(arrow, ElectricCyan)
            drawPath(arrow, Color.White.copy(alpha = 0.85f), style = Stroke(width = 1.dp.toPx()))
        }
    }
}

/**
 * Custom Canvas 240-degree radial speedometer + RPM tachometer + Fuel/Nitro/Damage cluster
 * with soft radial backdrop (no rectangular boxed borders).
 */
@Composable
fun RadialSpeedometerCluster(
    speedKmh: Float,
    gearLabel: String,
    rpmNorm: Float,
    nitroPercent: Float,
    fuelPercent: Float,
    healthPercent: Float,
    damageTier: VehicleDamageTier,
    isNitroActive: Boolean,
    hudOpacity: Float,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val healthColor = when (damageTier) {
        VehicleDamageTier.NONE -> EmeraldFuel
        VehicleDamageTier.MINOR -> ChampionshipGold
        VehicleDamageTier.MODERATE -> WarningAmber
        VehicleDamageTier.HEAVY -> CrimsonAlert
    }
    val dialSize = if (isCompact) 114.dp else 132.dp
    val gaugeBarW = if (isCompact) 36.dp else 44.dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier.size(dialSize, dialSize * 0.78f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.62f
                val r = min(size.width, size.height) * 0.56f
                val startAngle = 150f
                val sweepMax = 240f
                val clampedRpm = rpmNorm.coerceIn(0f, 1f)

                // Soft circular vignette shadow behind dial
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MidnightAsphalt.copy(alpha = (hudOpacity * 0.92f).coerceIn(0.45f, 0.95f)),
                            MidnightAsphalt.copy(alpha = (hudOpacity * 0.55f).coerceIn(0.20f, 0.70f)),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy - r * 0.08f),
                        radius = r * 1.25f
                    ),
                    radius = r * 1.25f,
                    center = Offset(cx, cy - r * 0.08f)
                )

                val arcRectTopLeft = Offset(cx - r, cy - r)
                val arcSize = Size(r * 2f, r * 2f)

                // Base track arc
                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = startAngle,
                    sweepAngle = sweepMax,
                    useCenter = false,
                    topLeft = arcRectTopLeft,
                    size = arcSize,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active glowing RPM arc
                if (clampedRpm > 0.01f) {
                    val activeColor = when {
                        isNitroActive -> ElectricCyan
                        clampedRpm > 0.85f -> CrimsonAlert
                        clampedRpm > 0.62f -> ChampionshipGold
                        else -> ElectricCyan
                    }
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                ElectricCyan,
                                ChampionshipGold,
                                NitroCoral,
                                activeColor
                            ),
                            center = Offset(cx, cy)
                        ),
                        startAngle = startAngle,
                        sweepAngle = sweepMax * clampedRpm,
                        useCenter = false,
                        topLeft = arcRectTopLeft,
                        size = arcSize,
                        style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Speedometer radial ticks
                for (i in 0..8) {
                    val aDeg = startAngle + (i / 8f) * sweepMax
                    val aRad = Math.toRadians(aDeg.toDouble())
                    val p0 = Offset(cx + cos(aRad).toFloat() * (r - 9.dp.toPx()), cy + sin(aRad).toFloat() * (r - 9.dp.toPx()))
                    val p1 = Offset(cx + cos(aRad).toFloat() * (r - 3.dp.toPx()), cy + sin(aRad).toFloat() * (r - 3.dp.toPx()))
                    drawLine(
                        color = if (i >= 7) CrimsonAlert.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.55f),
                        start = p0,
                        end = p1,
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }

            // Center Digital Speed + Gear Ring
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = "${speedKmh.toInt()}",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = if (isCompact) 26.sp else 30.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "KM/H",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TextSecondary
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ChampionshipGold)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = gearLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MidnightAsphalt
                        )
                    }
                }
            }
        }

        // Micro telemetry strip below radial arc (N2O, FUEL, CAR)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MidnightAsphalt.copy(alpha = hudOpacity * 0.72f))
                .padding(horizontal = 9.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MicroStatLabel("N2O", nitroPercent / 100f, ElectricCyan, gaugeBarW)
            MicroStatLabel("FUEL", fuelPercent / 100f, EmeraldFuel, gaugeBarW)
            MicroStatLabel("CAR", healthPercent / 100f, healthColor, gaugeBarW)
        }
    }
}

@Composable
private fun MicroStatLabel(label: String, frac: Float, color: Color, width: Dp) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SlimHudBar(fraction = frac, color = color, width = width)
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextSecondary)
    }
}

@Composable
fun OnFootStatusRibbon(
    isCrouching: Boolean,
    charSpeedMs: Float,
    staminaPercent: Float,
    playerHealth: Float,
    playerMaxHealth: Float,
    hudOpacity: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MidnightAsphalt.copy(alpha = hudOpacity * 0.55f),
                        MidnightAsphalt.copy(alpha = hudOpacity * 0.85f)
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isCrouching) "STEALTH • ${(charSpeedMs * 3.6f).toInt()} KM/H" else "ON FOOT • ${(charSpeedMs * 3.6f).toInt()} KM/H",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyan
        )
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MicroStatLabel("STAMINA", staminaPercent / 100f, ChampionshipGold, 62.dp)
            MicroStatLabel("HP", playerHealth / playerMaxHealth.coerceAtLeast(1f), EmeraldFuel, 62.dp)
        }
    }
}

@Composable
fun StoryDecisionModal(
    decision: StoryDecisionChoice,
    onChooseOptionA: () -> Unit,
    onChooseOptionB: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt.copy(alpha = 0.84f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(DeepCarbon)
                .border(2.dp, ChampionshipGold, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "STORY DECISION",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = ChampionshipGold
            )
            Text(text = decision.prompt, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Button(
                onClick = onChooseOptionA,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldFuel, contentColor = TextPrimary),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("decision_option_a")
            ) {
                Text("${decision.optionALabel} (+$${decision.optionABonusCredits})", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = onChooseOptionB,
                colors = ButtonDefaults.buttonColors(containerColor = RacingBlue, contentColor = TextPrimary),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("decision_option_b")
            ) {
                Text("${decision.optionBLabel} (+$${decision.optionBBonusCredits})", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun PoiInteractionModal(
    poi: WorldPoi,
    career: CareerState,
    language: AppLanguage,
    onUpgradePerk: (CharacterPerkType) -> Unit,
    onPurchaseService: (cost: Int, label: String, actionType: String) -> Unit,
    onOpenGarage: () -> Unit,
    onDismiss: () -> Unit
) {
    val poiName = if (language == AppLanguage.KISWAHILI) poi.nameSw else poi.nameEn
    val accent = Color(poi.type.colorHex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(DeepCarbon)
                .border(2.dp, accent, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = poiName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${poi.district.labelEn} • Credits: $${career.credits}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChampionshipGold
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("poi_modal_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            when (poi.type) {
                WorldPoiType.SAFE_HOUSE -> {
                    PoiActionButton("Rest & Clear Wanted Level", "FREE", EmeraldFuel) {
                        onPurchaseService(0, "Rested at Safe House — Wanted cleared!", "SAFEHOUSE_REST")
                    }
                    PoiActionButton("Field Repair Vehicle", "$150", ElectricCyan) {
                        onPurchaseService(150, "Vehicle repaired!", "REPAIR_VEHICLE")
                    }
                }
                WorldPoiType.GYM -> {
                    val staminaCost = CharacterPerkType.GYM_STAMINA.baseCost * career.staminaLevel
                    val staminaLabel = if (career.staminaLevel >= 5) "MAX" else "$$staminaCost"
                    PoiActionButton("Train Stamina (Lv.${career.staminaLevel}/5)", staminaLabel, accent) {
                        onUpgradePerk(CharacterPerkType.GYM_STAMINA)
                    }
                    val vitLv = ((career.playerMaxHealth - 100f) / 25f).toInt() + 1
                    val vitCost = CharacterPerkType.MAX_HEALTH_TONIC.baseCost * vitLv
                    PoiActionButton("Heavy Conditioning Max HP (Lv.$vitLv/5)", if (vitLv >= 5) "MAX" else "$$vitCost", EmeraldFuel) {
                        onUpgradePerk(CharacterPerkType.MAX_HEALTH_TONIC)
                    }
                }
                WorldPoiType.WEAPON_SHOP -> {
                    val armorCost = CharacterPerkType.ARMOR_VEST.baseCost * career.armorLevel
                    PoiActionButton("Ballistic Vest Armor (Lv.${career.armorLevel}/5)", if (career.armorLevel >= 5) "MAX" else "$$armorCost", accent) {
                        onUpgradePerk(CharacterPerkType.ARMOR_VEST)
                    }
                    val jammerCost = CharacterPerkType.POLICE_JAMMER.baseCost * career.jammerLevel
                    PoiActionButton("Police Scanner Jammer (Lv.${career.jammerLevel}/5)", if (career.jammerLevel >= 5) "MAX" else "$$jammerCost", ElectricCyan) {
                        onUpgradePerk(CharacterPerkType.POLICE_JAMMER)
                    }
                    PoiActionButton("Tactical Trauma Medkit (+100 HP)", "$120", EmeraldFuel) {
                        onPurchaseService(120, "Medkit used — Full HP restored!", "HEAL_FULL")
                    }
                }
                WorldPoiType.SHOP_STORE -> {
                    PoiActionButton("Coconut Water & First Aid (+60 HP)", "$75", EmeraldFuel) {
                        onPurchaseService(75, "+60 HP restored!", "HEAL_60")
                    }
                    val vitLv = ((career.playerMaxHealth - 100f) / 25f).toInt() + 1
                    val vitCost = CharacterPerkType.MAX_HEALTH_TONIC.baseCost * vitLv
                    PoiActionButton("Vitality Tonic Max HP (Lv.$vitLv/5)", if (vitLv >= 5) "MAX" else "$$vitCost", accent) {
                        onUpgradePerk(CharacterPerkType.MAX_HEALTH_TONIC)
                    }
                }
                WorldPoiType.GARAGE -> {
                    PoiActionButton("Open Vehicle Garage & Paint Shop", "GO", ElectricCyan, onClick = onOpenGarage)
                    PoiActionButton("Quick Bodywork & Engine Tune", "$150", EmeraldFuel) {
                        onPurchaseService(150, "Quick tune & repair complete!", "REPAIR_VEHICLE")
                    }
                }
                WorldPoiType.GAS_STATION -> {
                    PoiActionButton("Full Petrol Tank & Chassis Service", "$80", EmeraldFuel) {
                        onPurchaseService(80, "Tank filled & vehicle repaired!", "REPAIR_VEHICLE")
                    }
                }
                WorldPoiType.HOSPITAL -> {
                    PoiActionButton("Emergency ER Trauma Care (Full HP)", "$100", EmeraldFuel) {
                        onPurchaseService(100, "ER trauma care — Full HP restored!", "HEAL_FULL")
                    }
                    PoiActionButton("Paramedic First-Aid Patch (+60 HP)", "$40", accent) {
                        onPurchaseService(40, "+60 HP patched up!", "HEAL_60")
                    }
                    val vitLv = ((career.playerMaxHealth - 100f) / 25f).toInt() + 1
                    val vitCost = CharacterPerkType.MAX_HEALTH_TONIC.baseCost * vitLv
                    PoiActionButton("Medical Conditioning Max HP (Lv.$vitLv/5)", if (vitLv >= 5) "MAX" else "$$vitCost", ElectricCyan) {
                        onUpgradePerk(CharacterPerkType.MAX_HEALTH_TONIC)
                    }
                }
                else -> {
                    PoiActionButton("Clear Wanted Bribe (Syndicate Fixer)", "$300", NitroCoral) {
                        onPurchaseService(300, "Fixer cleared police heat!", "SAFEHOUSE_REST")
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextSecondary)
                Spacer(Modifier.width(6.dp))
                Text("Back to Street", color = TextPrimary)
            }
        }
    }
}

@Composable
private fun PoiActionButton(
    label: String,
    priceTag: String,
    accent: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = ElevatedCarbon, contentColor = TextPrimary),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
            Text(text = priceTag, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = accent)
        }
    }
}
