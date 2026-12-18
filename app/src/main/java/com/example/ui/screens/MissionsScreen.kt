package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.CareerState
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionSpec
import com.example.game.missions.StoryCatalog
import com.example.game.vehicle.VehicleCatalog
import com.example.ui.PdgUiStrings
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCoral
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MissionsScreen(
    career: CareerState,
    language: AppLanguage,
    strings: PdgUiStrings,
    onStartMission: (MissionSpec) -> Unit,
    onBack: () -> Unit
) {
    var activeTabIndex by remember { mutableIntStateOf(0) } // 0 = Story Mode (20), 1 = Side Missions (5)
    var selectedChapter by remember { mutableIntStateOf(0) } // 0 = All Chapters, 1..4 = Specific chapter

    val currentStoryList = remember(selectedChapter) {
        if (selectedChapter == 0) StoryCatalog.storyMissions
        else StoryCatalog.storyMissions.filter { it.storyChapter == selectedChapter }
    }
    val displayedMissions = if (activeTabIndex == 0) currentStoryList else MissionCatalog.missions

    var selectedMission by remember(activeTabIndex) {
        mutableStateOf(
            if (activeTabIndex == 0) {
                StoryCatalog.storyMissions.firstOrNull { it.storyNumber == career.storyNextMissionNumber.coerceIn(1, 20) }
                    ?: StoryCatalog.storyMissions.first()
            } else {
                MissionCatalog.missions.first()
            }
        )
    }

    val isSelectedUnlocked = !selectedMission.isStoryMission ||
        selectedMission.storyNumber <= career.storyNextMissionNumber ||
        career.completedStoryIds.contains(selectedMission.id)

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
            .safeDrawingPadding()
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar + Story/Side Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DeepCarbon)
                            .border(1.dp, CardBorderCarbon, CircleShape)
                            .testTag("missions_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = TextPrimary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.missions.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(12.dp))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TabChip(
                            label = strings.storyModeTab,
                            selected = activeTabIndex == 0,
                            testTag = "missions_tab_story",
                            onClick = { activeTabIndex = 0 }
                        )
                        TabChip(
                            label = strings.sideMissionsTab,
                            selected = activeTabIndex == 1,
                            testTag = "missions_tab_side",
                            onClick = { activeTabIndex = 1 }
                        )
                    }
                }

                StatusChip(
                    icon = Icons.Rounded.MonetizationOn,
                    text = "$${career.credits}",
                    accent = ChampionshipGold
                )
            }

            if (activeTabIndex == 0) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChapterFilterChip("All (20)", selectedChapter == 0) { selectedChapter = 0 }
                    StoryCatalog.chapters.forEach { ch ->
                        ChapterFilterChip("Ch.${ch.chapterNumber}", selectedChapter == ch.chapterNumber) {
                            selectedChapter = ch.chapterNumber
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left Scrollable Mission List
                LazyColumn(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(displayedMissions, key = { _, m -> m.id }) { idx, m ->
                        val record = career.missionRecords[m.id]
                        val isSelected = selectedMission.id == m.id
                        val isUnlocked = !m.isStoryMission ||
                            m.storyNumber <= career.storyNextMissionNumber ||
                            career.completedStoryIds.contains(m.id)
                        val isDone = (record?.bestMedalRank ?: 0) > 0 || career.completedStoryIds.contains(m.id)
                        val title = if (language == AppLanguage.KISWAHILI) m.titleSw else m.title

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isSelected -> ElevatedCarbon
                                        !isUnlocked -> DeepCarbon.copy(alpha = 0.65f)
                                        else -> DeepCarbon
                                    }
                                )
                                .border(
                                    1.5.dp,
                                    if (isSelected) ChampionshipGold else CardBorderCarbon,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedMission = m }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("mission_row_${m.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(
                                    id = if (m.isStoryMission) R.drawable.bg_crime_city_launch else R.drawable.img_hero_banner
                                ),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(width = 68.dp, height = 46.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (m.isStoryMission) title else "${idx + 1}. $title",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isUnlocked) TextPrimary else TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (m.isStoryMission) {
                                        "Ch.${m.storyChapter} • ${m.contactName} • ${formatTimeSec(record?.bestTimeSec)}"
                                    } else {
                                        "Best: ${formatTimeSec(record?.bestTimeSec)} • ${m.difficultyLabel}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) ElectricCyan else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isUnlocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = strings.lockedLabel,
                                    tint = TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = EmeraldFuel,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                MedalTrioBadges(bestMedalRank = record?.bestMedalRank ?: 0)
                            }
                        }
                    }
                }

                // Right Mission Detail & Start Panel
                val selTitle = if (language == AppLanguage.KISWAHILI) selectedMission.titleSw else selectedMission.title
                val selRecord = career.missionRecords[selectedMission.id]
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(DeepCarbon)
                        .border(1.5.dp, CardBorderCarbon, RoundedCornerShape(18.dp))
                        .padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = selTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ChampionshipGold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedMission.isStoryMission) {
                            val chMeta = StoryCatalog.chapters.firstOrNull { it.chapterNumber == selectedMission.storyChapter }
                            if (chMeta != null) {
                                Text(
                                    text = if (language == AppLanguage.KISWAHILI) chMeta.titleSw else chMeta.titleEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = selectedMission.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        if (selectedMission.isStoryMission) {
                            DetailStat("Contact", selectedMission.contactName, ElectricCyan)
                            DetailStat("Objectives", "${selectedMission.storySteps.size} Steps")
                        }
                        DetailStat("Time Limit", formatTimeSec(selectedMission.timeLimitSec))
                        DetailStat("Gold Target", formatTimeSec(selectedMission.goldTimeSec))
                        DetailStat("Base Reward", "$${selectedMission.rewardCredits}", ChampionshipGold)
                        DetailStat(
                            "Recommended",
                            VehicleCatalog.byId(selectedMission.recommendedVehicleId).name,
                            ElectricCyan
                        )
                        DetailStat("Best Time", formatTimeSec(selRecord?.bestTimeSec), EmeraldFuel)
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { if (isSelectedUnlocked) onStartMission(selectedMission) },
                        enabled = isSelectedUnlocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldFuel,
                            contentColor = TextPrimary,
                            disabledContainerColor = ElevatedCarbon,
                            disabledContentColor = TextMuted
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("missions_start_button")
                    ) {
                        if (!isSelectedUnlocked) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Complete Story #${selectedMission.storyNumber - 1} First",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = strings.startMission,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, testTag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ChampionshipGold else DeepCarbon)
            .border(1.dp, if (selected) ChampionshipGold else CardBorderCarbon, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) MidnightAsphalt else TextPrimary
        )
    }
}

@Composable
private fun ChapterFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ElectricCyan.copy(alpha = 0.2f) else DeepCarbon)
            .border(1.dp, if (selected) ElectricCyan else CardBorderCarbon, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ElectricCyan else TextSecondary
        )
    }
}

@Composable
private fun MedalTrioBadges(bestMedalRank: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        MedalCircle(earned = bestMedalRank >= 3, color = ChampionshipGold)
        MedalCircle(earned = bestMedalRank >= 2, color = Color(0xFFD1D5DB))
        MedalCircle(earned = bestMedalRank >= 1, color = Color(0xFFCD7F32))
    }
}

@Composable
private fun MedalCircle(earned: Boolean, color: Color) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (earned) color.copy(alpha = 0.22f) else ElevatedCarbon)
            .border(1.5.dp, if (earned) color else TextMuted.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.EmojiEvents,
            contentDescription = null,
            tint = if (earned) color else TextMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun DetailStat(label: String, value: String, valueColor: Color = TextPrimary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatTimeSec(sec: Float?): String {
    if (sec == null || sec <= 0f) return "--:--.--"
    val totalCs = (sec * 100).toInt()
    val mins = totalCs / 6000
    val secs = (totalCs % 6000) / 100
    val cs = totalCs % 100
    return String.format(java.util.Locale.US, "%02d:%02d.%02d", mins, secs, cs)
}
