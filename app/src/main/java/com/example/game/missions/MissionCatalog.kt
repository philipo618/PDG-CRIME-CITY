package com.example.game.missions

import androidx.compose.runtime.Immutable
import com.example.game.vehicle.VehicleCatalog

enum class MissionType {
    FREE_ROAM,
    TIME_TRIAL,
    STREET_RACE,
    SHUTTLE_PICKUP,
    COURIER_DELIVERY,
    DRIFT_SPEED
}

enum class MedalTier(val label: String, val labelSw: String, val rank: Int) {
    NONE("Uncompleted", "Haijakamilika", 0),
    BRONZE("Bronze", "Shaba", 1),
    SILVER("Silver", "Fedha", 2),
    GOLD("Gold", "Dhahabu", 3)
}

@Immutable
data class CheckpointNode(
    val x: Float,
    val z: Float,
    val radius: Float = 6.0f,
    val label: String = ""
)

@Immutable
data class MissionSpec(
    val id: String,
    val title: String,
    val titleSw: String,
    val subtitle: String,
    val difficultyLabel: String,
    val type: MissionType,
    val timeLimitSec: Float,
    val rewardCredits: Int,
    val goldTimeSec: Float,
    val silverTimeSec: Float,
    val targetScore: Int = 0,
    val spawnX: Float,
    val spawnZ: Float,
    val spawnYawDeg: Float,
    val recommendedVehicleId: String,
    val checkpoints: List<CheckpointNode> = emptyList(),
    val hasRivals: Boolean = false,
    val isStoryMission: Boolean = false,
    val storyChapter: Int = 0,
    val storyNumber: Int = 0,
    val contactName: String = "",
    val storySteps: List<StoryStep> = emptyList()
)

object MissionCatalog {
    val FREE_ROAM = MissionSpec(
        id = "free_roam",
        title = "Dar City Free Roam",
        titleSw = "Huru Jijini",
        subtitle = "Cruise Tanzanian-inspired streets, practice drifts, exit on foot, and refuel at Petrol Bays.",
        difficultyLabel = "Open Cruise",
        type = MissionType.FREE_ROAM,
        timeLimitSec = 0f,
        rewardCredits = 0,
        goldTimeSec = 0f,
        silverTimeSec = 0f,
        spawnX = 2.2f,
        spawnZ = -18f,
        spawnYawDeg = 0f,
        recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
        checkpoints = emptyList()
    )

    val missions: List<MissionSpec> = listOf(
        MissionSpec(
            id = "boulevard_sprint",
            title = "Boulevard Sprint",
            titleSw = "Mbio za Barabara Kuu",
            subtitle = "Blast through 8 glowing street checkpoints around the full Mwenge-Masaki perimeter.",
            difficultyLabel = "Easy",
            type = MissionType.TIME_TRIAL,
            timeLimitSec = 82f,
            rewardCredits = 1000,
            goldTimeSec = 44f,
            silverTimeSec = 58f,
            spawnX = 0f,
            spawnZ = -44.0f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            checkpoints = listOf(
                CheckpointNode(41.8f, -41.8f, 6.2f, "Masaki Corner"),
                CheckpointNode(41.8f, 0f, 6.2f, "Ocean Road"),
                CheckpointNode(41.8f, 41.8f, 6.2f, "Posta South"),
                CheckpointNode(0f, 41.8f, 6.2f, "Kariakoo Strip"),
                CheckpointNode(-41.8f, 41.8f, 6.2f, "Ubungo Plaza"),
                CheckpointNode(-41.8f, 0f, 6.2f, "Mwenge Ave"),
                CheckpointNode(-41.8f, -41.8f, 6.2f, "Petrol Junction"),
                CheckpointNode(0f, -41.8f, 6.5f, "Finish Gate")
            )
        ),
        MissionSpec(
            id = "apex_intersection_duel",
            title = "Apex Intersection Duel",
            titleSw = "Mpambano wa Makutano",
            subtitle = "Outrun rival street racers across a tight inner-city circuit with active signals.",
            difficultyLabel = "Medium",
            type = MissionType.STREET_RACE,
            timeLimitSec = 95f,
            rewardCredits = 1600,
            goldTimeSec = 48f,
            silverTimeSec = 65f,
            spawnX = -39.6f,
            spawnZ = -2.2f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            hasRivals = true,
            checkpoints = listOf(
                CheckpointNode(0f, 0f, 6.2f, "Central 4-Way"),
                CheckpointNode(41.8f, 0f, 6.2f, "East Gate"),
                CheckpointNode(41.8f, -41.8f, 6.2f, "Retail Turn"),
                CheckpointNode(0f, -41.8f, 6.2f, "North Straight"),
                CheckpointNode(0f, 41.8f, 6.2f, "Grand Crossing"),
                CheckpointNode(-41.8f, 41.8f, 6.2f, "Transit Bend"),
                CheckpointNode(-41.8f, 0f, 6.5f, "Checkered Line")
            )
        ),
        MissionSpec(
            id = "angkot_commuter_run",
            title = "Daladala Commuter Run",
            titleSw = "Safari ya Daladala",
            subtitle = "Service all 4 Daladala bus-stop shelters across the district before rush hour closes.",
            difficultyLabel = "Medium",
            type = MissionType.SHUTTLE_PICKUP,
            timeLimitSec = 88f,
            rewardCredits = 1200,
            goldTimeSec = 46f,
            silverTimeSec = 64f,
            spawnX = -20f,
            spawnZ = 2.2f,
            spawnYawDeg = 270f,
            recommendedVehicleId = VehicleCatalog.METRO_ANGKOT_GT.id,
            checkpoints = listOf(
                CheckpointNode(-16f, 35.6f, 6.8f, "Mwenge Bus Stop"),
                CheckpointNode(22f, 35.6f, 6.8f, "Kariakoo Shelter"),
                CheckpointNode(22f, -35.6f, 6.8f, "Masaki Stop"),
                CheckpointNode(-16f, -35.6f, 6.8f, "Petrol Plaza Stop")
            )
        ),
        MissionSpec(
            id = "express_shop_courier",
            title = "Express Shop Courier",
            titleSw = "Usafirishaji wa Haraka",
            subtitle = "Deliver urgent spare parts from the Retail Strip to the Petrol Bay and South Depot.",
            difficultyLabel = "Hard",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 78f,
            rewardCredits = 1400,
            goldTimeSec = 42f,
            silverTimeSec = 57f,
            spawnX = 20f,
            spawnZ = -39.6f,
            spawnYawDeg = 270f,
            recommendedVehicleId = VehicleCatalog.OBSIDIAN_V8_SUV.id,
            checkpoints = listOf(
                CheckpointNode(18f, -35.6f, 6.8f, "Duka Retail Pickup"),
                CheckpointNode(-21f, -35.6f, 7.0f, "Petrol Station Bay"),
                CheckpointNode(-21f, 35.6f, 6.8f, "West Market Shop"),
                CheckpointNode(20f, 35.6f, 6.8f, "Final Depot Drop-Off")
            )
        ),
        MissionSpec(
            id = "intersection_drift_showdown",
            title = "Intersection Drift Showdown",
            titleSw = "Maonyesho ya Drift",
            subtitle = "Score 1,800 Drift Points through the 4-way plazas and clear all 4 speed gates.",
            difficultyLabel = "Pro",
            type = MissionType.DRIFT_SPEED,
            timeLimitSec = 92f,
            rewardCredits = 1800,
            goldTimeSec = 50f,
            silverTimeSec = 68f,
            targetScore = 1800,
            spawnX = 2.2f,
            spawnZ = 0f,
            spawnYawDeg = 0f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            checkpoints = listOf(
                CheckpointNode(0f, 41.8f, 6.5f, "South Drift Gate"),
                CheckpointNode(41.8f, 0f, 6.5f, "East Drift Gate"),
                CheckpointNode(0f, -41.8f, 6.5f, "North Drift Gate"),
                CheckpointNode(-41.8f, 0f, 6.5f, "Finish Gate")
            )
        )
    )

    fun allPlayableMissions(): List<MissionSpec> = StoryCatalog.storyMissions + missions

    fun byId(id: String): MissionSpec =
        if (id == FREE_ROAM.id) {
            FREE_ROAM
        } else {
            missions.firstOrNull { it.id == id }
                ?: StoryCatalog.byId(id)
                ?: FREE_ROAM
        }
}
