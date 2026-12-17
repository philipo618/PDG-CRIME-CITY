package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PdgApplication
import com.example.data.AssetManifest
import com.example.data.AssetManifestEntry
import com.example.data.local.CameraViewMode
import com.example.data.local.CareerState
import com.example.data.local.CharacterPerkType
import com.example.data.local.GameSettings
import com.example.data.local.MissionResultSummary
import com.example.data.local.TimeOfDay
import com.example.data.local.UpgradeStat
import com.example.game.missions.MedalTier
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionProgress
import com.example.game.missions.MissionSpec
import com.example.game.missions.MissionType
import com.example.game.physics.VehiclePhysicsState
import com.example.game.vehicle.VehicleSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ManifestUiState {
    data object Loading : ManifestUiState
    data class Ready(
        val manifest: AssetManifest,
        val readableChecks: Map<String, Boolean>
    ) : ManifestUiState
    data class Error(val message: String) : ManifestUiState
}

class PdgGameViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PdgApplication
    val audioEngine = app.audioEngine
    private val manifestRepo = app.assetManifestRepository
    private val settingsStore = app.settingsStore
    private val careerRepo = app.careerRepository

    val settings: StateFlow<GameSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    val careerState: StateFlow<CareerState> = careerRepo.careerStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CareerState())

    private val _manifestState = MutableStateFlow<ManifestUiState>(ManifestUiState.Loading)
    val manifestState: StateFlow<ManifestUiState> = _manifestState.asStateFlow()

    private val _lastMissionResult = MutableStateFlow<MissionResultSummary?>(null)
    val lastMissionResult: StateFlow<MissionResultSummary?> = _lastMissionResult.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        loadAndVerifyAssets()
    }

    fun loadAndVerifyAssets() {
        viewModelScope.launch {
            _manifestState.value = ManifestUiState.Loading
            manifestRepo.loadManifest().fold(
                onSuccess = { manifest ->
                    val checks = manifest.assets.associate { entry ->
                        entry.id to manifestRepo.verifyAssetReadable(entry.relativePath)
                    }
                    _manifestState.value = ManifestUiState.Ready(manifest, checks)
                },
                onFailure = { err ->
                    _manifestState.value = ManifestUiState.Error(err.message ?: "Unable to read asset manifest")
                }
            )
        }
    }

    fun findAssetById(assetId: String): AssetManifestEntry? {
        val state = _manifestState.value as? ManifestUiState.Ready ?: return null
        return state.manifest.assets.firstOrNull { it.id == assetId }
    }

    fun selectVehicle(vehicleId: String) {
        viewModelScope.launch {
            careerRepo.selectVehicle(vehicleId)
        }
    }

    fun unlockVehicle(spec: VehicleSpec) {
        viewModelScope.launch {
            val ok = careerRepo.unlockVehicle(spec)
            _actionMessage.value = if (!ok) {
                "Need $${spec.price} credits to unlock ${spec.name}"
            } else {
                "${spec.name} unlocked!"
            }
        }
    }

    fun upgradeStat(vehicleId: String, stat: UpgradeStat) {
        viewModelScope.launch {
            val ok = careerRepo.upgradeStat(vehicleId, stat)
            if (!ok) {
                _actionMessage.value = "Insufficient credits or max level reached"
            }
        }
    }

    fun upgradeCharacterPerk(perk: CharacterPerkType, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = careerRepo.upgradeCharacterPerk(perk)
            _actionMessage.value = if (ok) "${perk.labelEn} upgraded!" else "Need more credits or already MAXED"
            onResult(ok)
        }
    }

    fun purchasePoiService(cost: Int, message: String, onPurchased: () -> Unit) {
        viewModelScope.launch {
            val ok = careerRepo.purchaseService(cost)
            if (ok) {
                _actionMessage.value = message
                onPurchased()
            } else {
                _actionMessage.value = "Need $$cost credits"
            }
        }
    }

    fun setActiveOutfit(outfitId: String) {
        viewModelScope.launch {
            careerRepo.setActiveOutfit(outfitId)
        }
    }

    fun setCustomWaypoint(x: Float?, z: Float?) {
        viewModelScope.launch {
            careerRepo.setCustomWaypoint(x, z)
        }
    }

    fun recordStoryChoiceFlag(flag: String, bonusCredits: Int) {
        viewModelScope.launch {
            careerRepo.recordStoryChoiceFlag(flag, bonusCredits)
        }
    }

    fun startNewGame(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            careerRepo.startNewGame()
            _lastMissionResult.value = null
            _actionMessage.value = "New Story Campaign started!"
            onDone()
        }
    }

    fun setVehicleAppearance(vehicleId: String, colorId: String, finishId: String) {
        viewModelScope.launch {
            careerRepo.setVehicleAppearance(vehicleId, colorId, finishId)
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun saveSettings(newSettings: GameSettings) {
        viewModelScope.launch {
            settingsStore.saveSettings(newSettings)
        }
    }

    fun toggleSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setSoundEnabled(enabled)
        }
    }

    fun resetSettings() {
        viewModelScope.launch {
            settingsStore.resetToDefaults()
        }
    }

    fun updateCameraMode(mode: CameraViewMode) {
        viewModelScope.launch {
            settingsStore.setCameraMode(mode)
        }
    }

    fun updateTimeOfDay(mode: TimeOfDay) {
        viewModelScope.launch {
            settingsStore.setTimeOfDay(mode)
        }
    }

    fun handleMissionOutcome(
        completed: Boolean,
        progress: MissionProgress,
        physicsState: VehiclePhysicsState
    ) {
        viewModelScope.launch {
            if (progress.mission.type == MissionType.FREE_ROAM) return@launch
            if (completed) {
                val summary = careerRepo.recordMissionComplete(
                    mission = progress.mission,
                    elapsedTimeSec = progress.elapsedSec,
                    driftScore = physicsState.driftScore,
                    distanceMeters = physicsState.totalDistanceMeters
                )
                _lastMissionResult.value = summary
            } else {
                _lastMissionResult.value = MissionResultSummary(
                    mission = progress.mission,
                    success = false,
                    elapsedTimeSec = progress.elapsedSec,
                    medal = MedalTier.NONE,
                    creditsEarned = 0,
                    driftScore = physicsState.driftScore,
                    isNewRecord = false,
                    rewardAlreadyClaimedNote = false
                )
            }
        }
    }

    fun commitFreeRoamDistance(distanceMeters: Float, driftScore: Int) {
        if (distanceMeters < 25f && driftScore < 50) return
        viewModelScope.launch {
            val driftCash = driftScore / 20
            careerRepo.recordFreeRoamProgress(distanceMeters, driftScore, driftCash)
        }
    }

    fun clearMissionResult() {
        _lastMissionResult.value = null
    }

    fun getNextMission(currentMissionId: String): MissionSpec? =
        careerRepo.getNextMission(currentMissionId)

    fun isStoryMissionUnlocked(mission: MissionSpec, career: CareerState): Boolean =
        careerRepo.isStoryMissionUnlocked(mission, career)

    fun currentStoryMission(career: CareerState): MissionSpec =
        careerRepo.currentStoryMission(career)

    fun nextCareerMission(career: CareerState): MissionSpec {
        return currentStoryMission(career)
    }
}
