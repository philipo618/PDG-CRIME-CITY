package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.CareerState
import com.example.game.missions.MissionSpec
import com.example.game.world.CityDistrict
import com.example.game.world.CityWorldLayout
import com.example.game.world.WorldPoi
import com.example.game.world.WorldPoiType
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
import com.example.ui.theme.TextSecondary
import kotlin.math.hypot

@Composable
fun CityMapScreen(
    career: CareerState,
    activeStoryMission: MissionSpec,
    language: AppLanguage,
    strings: PdgUiStrings,
    playerX: Float = activeStoryMission.spawnX,
    playerZ: Float = activeStoryMission.spawnZ,
    onSetWaypoint: (Float, Float) -> Unit,
    onClearWaypoint: () -> Unit,
    onStartFreeRoamHere: () -> Unit,
    onStartActiveStory: () -> Unit,
    onBack: () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panZ by remember { mutableFloatStateOf(0f) }
    var selectedPoi by remember { mutableStateOf<WorldPoi?>(null) }
    var activeFilter by remember { mutableStateOf<WorldPoiType?>(null) }

    val activeStoryTarget = activeStoryMission.storySteps.firstOrNull()?.let { it.x to it.z }
        ?: (activeStoryMission.spawnX to activeStoryMission.spawnZ)

    val visiblePois = remember(activeFilter) {
        if (activeFilter == null) CityWorldLayout.worldPois
        else CityWorldLayout.worldPois.filter { it.type == activeFilter }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
            .safeDrawingPadding()
            .padding(12.dp)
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
                            .testTag("citymap_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "PDG CRIME CITY — ${strings.cityMap.uppercase()}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap anywhere on map to drop custom GPS waypoint • Drag to pan • Pinch to zoom",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCyan
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (career.customWaypoint != null) {
                        OutlinedButton(
                            onClick = onClearWaypoint,
                            modifier = Modifier.height(48.dp).testTag("citymap_clear_waypoint")
                        ) {
                            Icon(Icons.Rounded.Clear, contentDescription = null, modifier = Modifier.size(16.dp), tint = NitroCoral)
                            Spacer(Modifier.width(4.dp))
                            Text("Clear GPS", color = NitroCoral, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = onStartFreeRoamHere,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldFuel, contentColor = TextPrimary),
                        modifier = Modifier.height(48.dp).testTag("citymap_launch_roam")
                    ) {
                        Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.freeRoam, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Interactive City Map Canvas (Left)
                Box(
                    modifier = Modifier
                        .weight(1.45f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0A141E))
                        .border(1.5.dp, CardBorderCarbon, RoundedCornerShape(16.dp))
                        .clipToBounds()
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val nextZoom = (zoom * gestureZoom).coerceIn(0.95f, 3.4f)
                                    zoom = nextZoom
                                    val worldPerPx = (224f / size.height.coerceAtLeast(1)) / zoom
                                    panX = (panX - pan.x * worldPerPx).coerceIn(-90f, 90f)
                                    panZ = (panZ - pan.y * worldPerPx).coerceIn(-90f, 90f)
                                }
                            }
                            .pointerInput(visiblePois) {
                                detectTapGestures { tap ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val baseScale = (minOf(size.width, size.height) / 224f) * zoom
                                    val wx = ((tap.x - cx) / baseScale + panX).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)
                                    val wz = ((tap.y - cy) / baseScale + panZ).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT)

                                    val tappedPoi = visiblePois.minByOrNull { hypot(it.x - wx, it.z - wz) }
                                    if (tappedPoi != null && hypot(tappedPoi.x - wx, tappedPoi.z - wz) <= 10f / zoom) {
                                        selectedPoi = tappedPoi
                                        onSetWaypoint(tappedPoi.x, tappedPoi.z)
                                    } else {
                                        selectedPoi = null
                                        onSetWaypoint(wx, wz)
                                    }
                                }
                            }
                            .testTag("citymap_interactive_canvas")
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val scale = (minOf(size.width, size.height) / 224f) * zoom

                        fun toScreen(wx: Float, wz: Float): Offset =
                            Offset(cx + (wx - panX) * scale, cy + (wz - panZ) * scale)

                        // Land base
                        val worldTopLeft = toScreen(-112f, -112f)
                        val worldSpan = 224f * scale
                        drawRect(
                            color = Color(0xFF1A2823),
                            topLeft = worldTopLeft,
                            size = Size(worldSpan, worldSpan)
                        )

                        // Coastal Beach Front Ocean (West edge)
                        val oceanLeft = toScreen(-122f, -112f)
                        drawRect(
                            color = Color(0xFF0E4B68),
                            topLeft = oceanLeft,
                            size = Size(44f * scale, worldSpan)
                        )
                        drawRect(
                            color = Color(0xFFC8B07B).copy(alpha = 0.55f),
                            topLeft = toScreen(-78f, -112f),
                            size = Size(8f * scale, worldSpan)
                        )

                        // Airport Concrete Tarmac (Southeast)
                        drawRect(
                            color = Color(0xFF333B46),
                            topLeft = toScreen(52f, 44f),
                            size = Size(54f * scale, 60f * scale)
                        )
                        // Airport Runway Line
                        drawLine(
                            color = Color.White.copy(alpha = 0.55f),
                            start = toScreen(58f, 94f),
                            end = toScreen(98f, 54f),
                            strokeWidth = (2.5f * scale).coerceAtLeast(2f)
                        )

                        // 5x5 Street Grid
                        val roadWidthPx = (6.8f * scale).coerceAtLeast(2.5f)
                        for (coord in CityWorldLayout.intersectionCoords) {
                            drawLine(
                                color = Color(0xFF475569),
                                start = toScreen(-102f, coord),
                                end = toScreen(102f, coord),
                                strokeWidth = roadWidthPx
                            )
                            drawLine(
                                color = Color(0xFF475569),
                                start = toScreen(coord, -102f),
                                end = toScreen(coord, 102f),
                                strokeWidth = roadWidthPx
                            )
                            drawLine(
                                color = ChampionshipGold.copy(alpha = 0.4f),
                                start = toScreen(-102f, coord),
                                end = toScreen(102f, coord),
                                strokeWidth = 1.2f
                            )
                        }

                        // District Boundary Highlights
                        drawCircle(
                            color = Color(0xFF00D4FF).copy(alpha = 0.14f),
                            radius = 30f * scale,
                            center = toScreen(-20f, -55f)
                        )

                        // POI Landmarks
                        for (poi in visiblePois) {
                            val pos = toScreen(poi.x, poi.z)
                            val poiColor = Color(poi.type.colorHex)
                            val isChosen = selectedPoi?.id == poi.id
                            if (isChosen) {
                                drawCircle(
                                    color = poiColor.copy(alpha = 0.35f),
                                    radius = 15.dp.toPx(),
                                    center = pos
                                )
                            }
                            drawCircle(
                                color = MidnightAsphalt,
                                radius = 7.5.dp.toPx(),
                                center = pos
                            )
                            drawCircle(
                                color = poiColor,
                                radius = 5.5.dp.toPx(),
                                center = pos
                            )
                        }

                        // Active Story Mission Marker (Gold Pulsing Ring)
                        val missionPos = toScreen(activeStoryTarget.first, activeStoryTarget.second)
                        drawCircle(
                            color = ChampionshipGold.copy(alpha = 0.32f),
                            radius = 14.dp.toPx(),
                            center = missionPos
                        )
                        drawCircle(
                            color = ChampionshipGold,
                            radius = 6.dp.toPx(),
                            center = missionPos
                        )

                        // Custom GPS Waypoint Pin
                        career.customWaypoint?.let { (wx, wz) ->
                            val wp = toScreen(wx, wz)
                            drawCircle(
                                color = NitroCoral.copy(alpha = 0.35f),
                                radius = 14.dp.toPx(),
                                center = wp
                            )
                            drawCircle(
                                color = NitroCoral,
                                radius = 6.dp.toPx(),
                                center = wp,
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }

                        // Player Arrow Marker (Cyan)
                        val playerPos = toScreen(playerX, playerZ)
                        val arrow = Path().apply {
                            moveTo(playerPos.x, playerPos.y - 9.dp.toPx())
                            lineTo(playerPos.x + 6.dp.toPx(), playerPos.y + 7.dp.toPx())
                            lineTo(playerPos.x, playerPos.y + 3.dp.toPx())
                            lineTo(playerPos.x - 6.dp.toPx(), playerPos.y + 7.dp.toPx())
                            close()
                        }
                        drawPath(arrow, color = ElectricCyan)
                    }

                    // District Label Overlay Chips (8 Districts from IMAGE 1)
                    Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        DistrictOverlayTag("BEACH FRONT", Alignment.CenterStart, Color(0xFF00D4FF))
                        DistrictOverlayTag("DOWNTOWN (CBD)", Alignment.TopStart, Color(0xFFFFD166), Modifier.padding(start = 74.dp))
                        DistrictOverlayTag("MARKET DISTRICT", Alignment.TopCenter, Color(0xFF22C55E))
                        DistrictOverlayTag("SUBURBS", Alignment.TopEnd, Color(0xFF38BDF8))
                        DistrictOverlayTag("OLD TOWN", Alignment.Center, Color(0xFFF59E0B))
                        DistrictOverlayTag("INDUSTRIAL", Alignment.CenterEnd, Color(0xFFFB7185))
                        DistrictOverlayTag("AIRPORT", Alignment.BottomEnd, Color(0xFFA78BFA))
                        DistrictOverlayTag("HILLS / LOOKOUT", Alignment.BottomCenter, Color(0xFF34D399))
                    }

                    // Zoom & Re-Center Controls (Bottom-Left)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { zoom = (zoom + 0.35f).coerceAtMost(3.4f) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(DeepCarbon.copy(alpha = 0.9f))
                                .border(1.dp, CardBorderCarbon, CircleShape)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zoom In", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = { zoom = (zoom - 0.35f).coerceAtLeast(0.95f) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(DeepCarbon.copy(alpha = 0.9f))
                                .border(1.dp, CardBorderCarbon, CircleShape)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Zoom Out", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = {
                                zoom = 1.1f
                                panX = 0f
                                panZ = 0f
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(DeepCarbon.copy(alpha = 0.9f))
                                .border(1.dp, CardBorderCarbon, CircleShape)
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "Reset View", tint = ElectricCyan)
                        }
                    }
                }

                // Right Legend, Selected POI & Directory Column
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepCarbon)
                        .border(1.5.dp, CardBorderCarbon, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CITY LEGEND & GPS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = ChampionshipGold
                    )

                    // Filter / Legend Grid matching IMAGE 1
                    val legendTypes = listOf(
                        WorldPoiType.SAFE_HOUSE,
                        WorldPoiType.GARAGE,
                        WorldPoiType.WEAPON_SHOP,
                        WorldPoiType.GYM,
                        WorldPoiType.SHOP_STORE,
                        WorldPoiType.GAS_STATION
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        legendTypes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { t ->
                                    val isSelectedFilter = activeFilter == t
                                    val color = Color(t.colorHex)
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSelectedFilter) color.copy(alpha = 0.22f) else ElevatedCarbon)
                                            .border(
                                                1.dp,
                                                if (isSelectedFilter) color else CardBorderCarbon,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                activeFilter = if (activeFilter == t) null else t
                                            }
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (language == AppLanguage.KISWAHILI) t.labelSw else t.labelEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active Selection / Waypoint Banner
                    val activePoi = selectedPoi
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElevatedCarbon)
                            .border(1.dp, ChampionshipGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        if (activePoi != null) {
                            val name = if (language == AppLanguage.KISWAHILI) activePoi.nameSw else activePoi.nameEn
                            val dist = hypot(activePoi.x - playerX, activePoi.z - playerZ).toInt()
                            Column {
                                Text(text = name, style = MaterialTheme.typography.labelLarge, color = Color(activePoi.type.colorHex))
                                Text(
                                    text = "${activePoi.district.labelEn} • ${dist}m away • GPS Waypoint Set",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        } else if (career.customWaypoint != null) {
                            val (wx, wz) = career.customWaypoint
                            val dist = hypot(wx - playerX, wz - playerZ).toInt()
                            val distZone = CityWorldLayout.districtAt(wx, wz)
                            Column {
                                Text(text = "Custom GPS Pin (${distZone.labelEn})", style = MaterialTheme.typography.labelLarge, color = NitroCoral)
                                Text(text = "Coords (${wx.toInt()}, ${wz.toInt()}) • ${dist}m away", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        } else {
                            val mTitle = if (language == AppLanguage.KISWAHILI) activeStoryMission.titleSw else activeStoryMission.title
                            Column {
                                Text(text = "Next Story: $mTitle", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                                Text(
                                    text = "Contact: ${activeStoryMission.contactName.ifBlank { "Dar Syndicate" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    // Scrollable POI Quick-Select List
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visiblePois, key = { it.id }) { poi ->
                            val poiColor = Color(poi.type.colorHex)
                            val poiTitle = if (language == AppLanguage.KISWAHILI) poi.nameSw else poi.nameEn
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selectedPoi?.id == poi.id) poiColor.copy(alpha = 0.16f) else ElevatedCarbon)
                                    .clickable {
                                        selectedPoi = poi
                                        panX = poi.x * 0.45f
                                        panZ = poi.z * 0.45f
                                        onSetWaypoint(poi.x, poi.z)
                                    }
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(poiColor))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = poiTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = poiColor, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Button(
                        onClick = onStartActiveStory,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = MidnightAsphalt),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("citymap_start_story")
                    ) {
                        Text(
                            text = "${strings.continueStory}: ${activeStoryMission.title}",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.DistrictOverlayTag(
    label: String,
    alignment: Alignment,
    color: Color,
    extraModifier: Modifier = Modifier
) {
    Box(
        modifier = extraModifier
            .align(alignment)
            .clip(RoundedCornerShape(6.dp))
            .background(MidnightAsphalt.copy(alpha = 0.72f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
