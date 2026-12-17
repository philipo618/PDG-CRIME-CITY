package com.example.data.local

import com.example.game.missions.MedalTier
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionSpec
import com.example.game.missions.StoryCatalog
import com.example.game.vehicle.CharacterOutfit
import com.example.game.vehicle.VehicleCatalog
import com.example.game.vehicle.VehicleSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class CharacterPerkType(
    val labelEn: String,
    val labelSw: String,
    val baseCost: Int
) {
    GYM_STAMINA("Gym Stamina", "Nguvu za Mbio", 350),
    ARMOR_VEST("Ballistic Vest", "Fulana ya Ulinzi", 550),
    POLICE_JAMMER("Scanner Jammer", "Kizuizi cha Polisi", 650),
    MAX_HEALTH_TONIC("Vitality Boost", "Afya ya Juu", 450)
}

data class CareerState(
    val credits: Int = 1500,
    val selectedVehicle: VehicleSpec = VehicleCatalog.APEX_GT_R8,
    val unlockedVehicleIds: Set<String> = setOf(VehicleCatalog.APEX_GT_R8.id),
    val vehicleUpgrades: Map<String, VehicleUnlockEntity> = emptyMap(),
    val missionRecords: Map<String, MissionRecordEntity> = emptyMap(),
    val totalDistanceKm: Float = 0f,
    val totalDriftScore: Int = 0,
    val missionsCompleted: Int = 0,
    val storyNextMissionNumber: Int = 1,
    val completedStoryIds: Set<String> = emptySet(),
    val storyFlags: Set<String> = emptySet(),
    val playerMaxHealth: Float = 100f,
    val staminaLevel: Int = 1,
    val armorLevel: Int = 1,
    val jammerLevel: Int = 1,
    val activeOutfit: CharacterOutfit = CharacterOutfit.TANZANIA_PRIDE,
    val customWaypoint: Pair<Float, Float>? = null
)

data class MissionResultSummary(
    val mission: MissionSpec,
    val success: Boolean,
    val elapsedTimeSec: Float,
    val medal: MedalTier,
    val creditsEarned: Int,
    val driftScore: Int,
    val isNewRecord: Boolean,
    val rewardAlreadyClaimedNote: Boolean
)

enum class UpgradeStat {
    ENGINE,
    NITRO,
    HANDLING,
    BRAKING
}

class CareerRepository(private val dao: PdgDao) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    init {
        scope.launch {
            writeMutex.withLock { ensureSeededUnlocked() }
        }
    }

    suspend fun ensureSeeded() = writeMutex.withLock {
        ensureSeededUnlocked()
    }

    private suspend fun ensureSeededUnlocked() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(CareerProfileEntity())
        }
        VehicleCatalog.all.forEach { spec ->
            if (dao.getVehicleOnce(spec.id) == null) {
                dao.upsertVehicle(
                    VehicleUnlockEntity(
                        vehicleId = spec.id,
                        unlocked = spec.price == 0,
                        paintColorId = spec.defaultPaintColorId,
                        paintFinishId = spec.defaultPaintFinishId
                    )
                )
            }
        }
    }

    private fun parseCsv(raw: String): Set<String> =
        raw.split(",").mapNotNull { token -> token.trim().takeIf { it.isNotEmpty() } }.toSet()

    val careerStateFlow: Flow<CareerState> = combine(
        dao.observeProfile(),
        dao.observeVehicles(),
        dao.observeMissionRecords()
    ) { profile, vehicles, records ->
        val p = profile ?: CareerProfileEntity()
        val unlockedIds = vehicles.filter { it.unlocked }.map { it.vehicleId }.toSet() + VehicleCatalog.APEX_GT_R8.id
        val wp = if (p.customWaypointX != null && p.customWaypointZ != null) {
            p.customWaypointX to p.customWaypointZ
        } else null

        CareerState(
            credits = p.credits,
            selectedVehicle = VehicleCatalog.byId(p.selectedVehicleId),
            unlockedVehicleIds = unlockedIds,
            vehicleUpgrades = vehicles.associateBy { it.vehicleId },
            missionRecords = records.associateBy { it.missionId },
            totalDistanceKm = p.totalDistanceMeters / 1000f,
            totalDriftScore = p.totalDriftScore,
            missionsCompleted = p.missionsCompleted,
            storyNextMissionNumber = p.storyNextMissionNumber.coerceIn(1, 21),
            completedStoryIds = parseCsv(p.completedStoryIdsCsv),
            storyFlags = parseCsv(p.storyFlagsCsv),
            playerMaxHealth = p.playerMaxHealth.coerceIn(100f, 250f),
            staminaLevel = p.staminaLevel.coerceIn(1, 5),
            armorLevel = p.armorLevel.coerceIn(1, 5),
            jammerLevel = p.jammerLevel.coerceIn(1, 5),
            activeOutfit = CharacterOutfit.byId(p.activeOutfitId),
            customWaypoint = wp
        )
    }

    fun isStoryMissionUnlocked(mission: MissionSpec, career: CareerState): Boolean {
        if (!mission.isStoryMission) return true
        return mission.storyNumber <= career.storyNextMissionNumber ||
            career.completedStoryIds.contains(mission.id)
    }

    fun currentStoryMission(career: CareerState): MissionSpec {
        val nextNum = career.storyNextMissionNumber.coerceIn(1, 20)
        return StoryCatalog.storyMissions.firstOrNull { it.storyNumber == nextNum }
            ?: StoryCatalog.storyMissions.first()
    }

    suspend fun selectVehicle(vehicleId: String) = writeMutex.withLock {
        ensureSeededUnlocked()
        val v = dao.getVehicleOnce(vehicleId)
        if (v?.unlocked == true || vehicleId == VehicleCatalog.APEX_GT_R8.id) {
            val p = dao.getProfileOnce() ?: CareerProfileEntity()
            dao.upsertProfile(p.copy(selectedVehicleId = vehicleId))
        }
    }

    suspend fun setVehicleAppearance(
        vehicleId: String,
        paintColorId: String,
        paintFinishId: String
    ) = writeMutex.withLock {
        ensureSeededUnlocked()
        val spec = VehicleCatalog.byId(vehicleId)
        val existing = dao.getVehicleOnce(vehicleId) ?: VehicleUnlockEntity(
            vehicleId = spec.id,
            unlocked = spec.price == 0,
            paintColorId = spec.defaultPaintColorId,
            paintFinishId = spec.defaultPaintFinishId
        )
        dao.upsertVehicle(
            existing.copy(
                paintColorId = paintColorId,
                paintFinishId = paintFinishId
            )
        )
    }

    suspend fun unlockVehicle(spec: VehicleSpec): Boolean = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: CareerProfileEntity()
        val existing = dao.getVehicleOnce(spec.id)
        if (existing?.unlocked == true) {
            dao.upsertProfile(p.copy(selectedVehicleId = spec.id))
            return@withLock true
        }
        if (p.credits < spec.price) return@withLock false
        dao.upsertProfile(p.copy(credits = p.credits - spec.price, selectedVehicleId = spec.id))
        dao.upsertVehicle(
            (existing ?: VehicleUnlockEntity(
                vehicleId = spec.id,
                unlocked = true,
                paintColorId = spec.defaultPaintColorId,
                paintFinishId = spec.defaultPaintFinishId
            )).copy(unlocked = true)
        )
        true
    }

    suspend fun upgradeStat(vehicleId: String, stat: UpgradeStat): Boolean = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: return@withLock false
        val v = dao.getVehicleOnce(vehicleId) ?: return@withLock false
        if (!v.unlocked) return@withLock false

        val currentLv = when (stat) {
            UpgradeStat.ENGINE -> v.engineLevel
            UpgradeStat.NITRO -> v.nitroLevel
            UpgradeStat.HANDLING -> v.handlingLevel
            UpgradeStat.BRAKING -> v.brakingLevel
        }
        if (currentLv >= 5) return@withLock false
        val cost = currentLv * 450
        if (p.credits < cost) return@withLock false

        val updated = when (stat) {
            UpgradeStat.ENGINE -> v.copy(engineLevel = currentLv + 1)
            UpgradeStat.NITRO -> v.copy(nitroLevel = currentLv + 1)
            UpgradeStat.HANDLING -> v.copy(handlingLevel = currentLv + 1)
            UpgradeStat.BRAKING -> v.copy(brakingLevel = currentLv + 1)
        }
        dao.upsertProfile(p.copy(credits = p.credits - cost))
        dao.upsertVehicle(updated)
        true
    }

    suspend fun upgradeCharacterPerk(perk: CharacterPerkType): Boolean = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: return@withLock false
        val currentLv = when (perk) {
            CharacterPerkType.GYM_STAMINA -> p.staminaLevel
            CharacterPerkType.ARMOR_VEST -> p.armorLevel
            CharacterPerkType.POLICE_JAMMER -> p.jammerLevel
            CharacterPerkType.MAX_HEALTH_TONIC -> ((p.playerMaxHealth - 100f) / 25f).toInt() + 1
        }
        if (currentLv >= 5) return@withLock false
        val cost = perk.baseCost * currentLv
        if (p.credits < cost) return@withLock false

        val nextProfile = when (perk) {
            CharacterPerkType.GYM_STAMINA -> p.copy(credits = p.credits - cost, staminaLevel = currentLv + 1)
            CharacterPerkType.ARMOR_VEST -> p.copy(credits = p.credits - cost, armorLevel = currentLv + 1)
            CharacterPerkType.POLICE_JAMMER -> p.copy(credits = p.credits - cost, jammerLevel = currentLv + 1)
            CharacterPerkType.MAX_HEALTH_TONIC -> p.copy(
                credits = p.credits - cost,
                playerMaxHealth = (p.playerMaxHealth + 25f).coerceAtMost(200f)
            )
        }
        dao.upsertProfile(nextProfile)
        true
    }

    suspend fun purchaseService(cost: Int): Boolean = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: return@withLock false
        if (cost < 0 || p.credits < cost) return@withLock false
        if (cost > 0) {
            dao.upsertProfile(p.copy(credits = p.credits - cost))
        }
        true
    }

    suspend fun setActiveOutfit(outfitId: String) = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: CareerProfileEntity()
        val resolved = CharacterOutfit.byId(outfitId).id
        dao.upsertProfile(p.copy(activeOutfitId = resolved))
    }

    suspend fun setCustomWaypoint(x: Float?, z: Float?) = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: CareerProfileEntity()
        dao.upsertProfile(p.copy(customWaypointX = x, customWaypointZ = z))
    }

    suspend fun recordStoryChoiceFlag(flag: String, bonusCredits: Int) = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: CareerProfileEntity()
        val flags = parseCsv(p.storyFlagsCsv)
        val alreadySet = flags.contains(flag)
        val updatedFlags = (flags + flag).joinToString(",")
        dao.upsertProfile(
            p.copy(
                storyFlagsCsv = updatedFlags,
                credits = p.credits + if (!alreadySet) bonusCredits.coerceAtLeast(0) else 0
            )
        )
    }

    suspend fun recordFreeRoamProgress(distanceMeters: Float, driftPoints: Int, bonusCredits: Int) = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: CareerProfileEntity()
        dao.upsertProfile(
            p.copy(
                credits = p.credits + bonusCredits,
                totalDistanceMeters = p.totalDistanceMeters + distanceMeters,
                totalDriftScore = p.totalDriftScore + driftPoints
            )
        )
    }

    suspend fun recordMissionComplete(
        mission: MissionSpec,
        elapsedTimeSec: Float,
        driftScore: Int,
        distanceMeters: Float
    ): MissionResultSummary = writeMutex.withLock {
        ensureSeededUnlocked()
        val p = dao.getProfileOnce() ?: CareerProfileEntity()
        val medal = when {
            elapsedTimeSec <= mission.goldTimeSec -> MedalTier.GOLD
            elapsedTimeSec <= mission.silverTimeSec -> MedalTier.SILVER
            else -> MedalTier.BRONZE
        }

        val existing = dao.getMissionRecordOnce(mission.id)
        val prevClaimedRank = existing?.rewardClaimedRank ?: 0

        val tierTotal = { rank: Int ->
            when (rank) {
                3 -> (mission.rewardCredits * 1.5f).toInt()
                2 -> (mission.rewardCredits * 1.25f).toInt()
                1 -> mission.rewardCredits
                else -> 0
            }
        }
        val newlyEarnedTier = (tierTotal(medal.rank) - tierTotal(prevClaimedRank)).coerceAtLeast(0)
        val driftBonus = if (newlyEarnedTier > 0) (driftScore / 15) else 0
        val totalEarned = newlyEarnedTier + driftBonus
        val alreadyClaimed = newlyEarnedTier == 0

        val isNewBestTime = existing?.bestTimeSec == null || elapsedTimeSec < existing.bestTimeSec
        val updatedBestTime = if (isNewBestTime) elapsedTimeSec else existing?.bestTimeSec
        val updatedMedal = maxOf(existing?.bestMedalRank ?: 0, medal.rank)
        val updatedClaimedRank = maxOf(prevClaimedRank, medal.rank)
        val updatedBestScore = maxOf(existing?.bestScore ?: 0, driftScore)

        dao.upsertMissionRecord(
            MissionRecordEntity(
                missionId = mission.id,
                bestTimeSec = updatedBestTime,
                bestScore = updatedBestScore,
                bestMedalRank = updatedMedal,
                rewardClaimedRank = updatedClaimedRank
            )
        )

        val updatedCompletedStory = if (mission.isStoryMission) {
            (parseCsv(p.completedStoryIdsCsv) + mission.id).joinToString(",")
        } else {
            p.completedStoryIdsCsv
        }
        val updatedStoryNext = if (mission.isStoryMission) {
            maxOf(p.storyNextMissionNumber, mission.storyNumber + 1).coerceAtMost(21)
        } else {
            p.storyNextMissionNumber
        }

        dao.upsertProfile(
            p.copy(
                credits = p.credits + totalEarned,
                totalDistanceMeters = p.totalDistanceMeters + distanceMeters,
                totalDriftScore = p.totalDriftScore + driftScore,
                missionsCompleted = p.missionsCompleted + (if (prevClaimedRank == 0) 1 else 0),
                storyNextMissionNumber = updatedStoryNext,
                completedStoryIdsCsv = updatedCompletedStory
            )
        )
        MissionResultSummary(
            mission = mission,
            success = true,
            elapsedTimeSec = elapsedTimeSec,
            medal = medal,
            creditsEarned = totalEarned,
            driftScore = driftScore,
            isNewRecord = isNewBestTime,
            rewardAlreadyClaimedNote = alreadyClaimed
        )
    }

    suspend fun startNewGame() = writeMutex.withLock {
        dao.clearAllMissionRecords()
        dao.clearAllVehicles()
        dao.upsertProfile(CareerProfileEntity())
        ensureSeededUnlocked()
    }

    fun getNextMission(currentMissionId: String): MissionSpec? {
        if (currentMissionId.startsWith("story_")) {
            val list = StoryCatalog.storyMissions
            val idx = list.indexOfFirst { it.id == currentMissionId }
            return if (idx in 0 until list.lastIndex) list[idx + 1] else null
        }
        val list = MissionCatalog.missions
        val idx = list.indexOfFirst { it.id == currentMissionId }
        return if (idx in 0 until list.lastIndex) list[idx + 1] else null
    }
}
