package com.example

import com.example.data.AssetManifest
import com.example.data.local.AppLanguage
import com.example.data.local.CareerProfileEntity
import com.example.data.local.CareerRepository
import com.example.data.local.MissionRecordEntity
import com.example.data.local.PdgDao
import com.example.data.local.UpgradeStat
import com.example.data.local.VehicleUnlockEntity
import com.example.game.missions.MedalTier
import com.example.game.missions.MissionCatalog
import com.example.game.vehicle.VehicleCatalog
import com.example.ui.StringsL10n
import com.example.utils.GlbProceduralGeometry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class FakePdgDao : PdgDao {
    private val profileFlow = MutableStateFlow<CareerProfileEntity?>(null)
    private val vehiclesFlow = MutableStateFlow<Map<String, VehicleUnlockEntity>>(emptyMap())
    private val recordsFlow = MutableStateFlow<Map<String, MissionRecordEntity>>(emptyMap())

    override fun observeProfile(): Flow<CareerProfileEntity?> = profileFlow
    override suspend fun getProfileOnce(): CareerProfileEntity? = profileFlow.value
    override suspend fun upsertProfile(profile: CareerProfileEntity) {
        profileFlow.value = profile
    }

    override fun observeVehicles(): Flow<List<VehicleUnlockEntity>> =
        vehiclesFlow.map { it.values.toList() }

    override suspend fun getVehicleOnce(vehicleId: String): VehicleUnlockEntity? =
        vehiclesFlow.value[vehicleId]

    override suspend fun upsertVehicle(vehicle: VehicleUnlockEntity) {
        vehiclesFlow.value = vehiclesFlow.value + (vehicle.vehicleId to vehicle)
    }

    override suspend fun clearAllVehicles() {
        vehiclesFlow.value = emptyMap()
    }

    override fun observeMissionRecords(): Flow<List<MissionRecordEntity>> =
        recordsFlow.map { it.values.toList() }

    override suspend fun getMissionRecordOnce(missionId: String): MissionRecordEntity? =
        recordsFlow.value[missionId]

    override suspend fun upsertMissionRecord(record: MissionRecordEntity) {
        recordsFlow.value = recordsFlow.value + (record.missionId to record)
    }

    override suspend fun clearAllMissionRecords() {
        recordsFlow.value = emptyMap()
    }
}

class PdgCareerAndAssetsUnitTest {

    @Test
    fun `asset manifest and all 14 glb binaries exist on disk with valid gltf headers`() {
        val assetsRoot = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).first { it.exists() }

        val manifestFile = File(assetsRoot, "game/config/asset_manifest.json")
        assertTrue("asset_manifest.json must exist", manifestFile.exists())

        val json = Json { ignoreUnknownKeys = true }
        val manifest = json.decodeFromString<AssetManifest>(manifestFile.readText())
        assertEquals(14, manifest.totalAssets)
        assertEquals(14, manifest.assets.size)

        var totalBytes = 0L
        for (entry in manifest.assets) {
            val file = File(assetsRoot, entry.relativePath)
            assertTrue("Missing GLB file: ${entry.relativePath}", file.exists())
            val bytes = file.readBytes()
            assertEquals("Size mismatch for ${entry.filename}", entry.sizeBytes, bytes.size.toLong())
            assertTrue("Invalid glTF magic header in ${entry.filename}",
                bytes.size >= 4 &&
                    bytes[0] == 0x67.toByte() &&
                    bytes[1] == 0x6C.toByte() &&
                    bytes[2] == 0x54.toByte() &&
                    bytes[3] == 0x46.toByte()
            )
            totalBytes += bytes.size
        }
        assertEquals(manifest.totalSizeBytes, totalBytes)
    }

    @Test
    fun `career repository handles unlocks, upgrades, and anti-exploit reward payouts`() = runBlocking {
        val repo = CareerRepository(FakePdgDao())
        repo.ensureSeeded()

        val initial = repo.careerStateFlow.first()
        assertEquals(1500, initial.credits)
        assertEquals(VehicleCatalog.APEX_GT_R8.id, initial.selectedVehicle.id)

        // Unlock Metro Angkot GT ($1200) -> leaves $300
        assertTrue(repo.unlockVehicle(VehicleCatalog.METRO_ANGKOT_GT))
        assertFalse("Cannot afford $2200 SUV with $300", repo.unlockVehicle(VehicleCatalog.OBSIDIAN_V8_SUV))

        // First Bronze completion of Boulevard Sprint -> pays base $1000
        val sprint = MissionCatalog.byId("boulevard_sprint")
        val firstRun = repo.recordMissionComplete(sprint, elapsedTimeSec = 70f, driftScore = 0, distanceMeters = 500f)
        assertEquals(MedalTier.BRONZE, firstRun.medal)
        assertEquals(1000, firstRun.creditsEarned)
        assertFalse(firstRun.rewardAlreadyClaimedNote)

        // Replaying at same Bronze tier pays $0 base reward (anti-exploit)
        val repeatBronze = repo.recordMissionComplete(sprint, elapsedTimeSec = 68f, driftScore = 0, distanceMeters = 500f)
        assertEquals(0, repeatBronze.creditsEarned)
        assertTrue(repeatBronze.rewardAlreadyClaimedNote)

        // Upgrading to Gold pays only the difference (1.5x - 1.0x = $500)
        val goldUpgrade = repo.recordMissionComplete(sprint, elapsedTimeSec = 35f, driftScore = 0, distanceMeters = 500f)
        assertEquals(MedalTier.GOLD, goldUpgrade.medal)
        assertEquals(500, goldUpgrade.creditsEarned)

        // Upgrade supercar engine (Lv1 -> Lv2 costs $450)
        assertTrue(repo.upgradeStat(VehicleCatalog.APEX_GT_R8.id, UpgradeStat.ENGINE))
        val after = repo.careerStateFlow.first()
        assertEquals(2, after.vehicleUpgrades[VehicleCatalog.APEX_GT_R8.id]?.engineLevel)
    }

    @Test
    fun `procedural glb geometry builders produce valid little-endian gltf2 headers`() {
        val buffers = listOf(
            GlbProceduralGeometry.buildDiskPlinthGlb(),
            GlbProceduralGeometry.buildBeaconCylinderGlb(),
            GlbProceduralGeometry.buildGroundPlaneGlb(),
            GlbProceduralGeometry.buildWheelDiscGlb(),
            GlbProceduralGeometry.buildDaladalaSignboardGlb()
        )
        buffers.forEach { buf ->
            assertTrue(buf.remaining() > 20)
            assertEquals(0x46546C67, buf.getInt(0))
            assertEquals(2, buf.getInt(4))
        }
    }

    @Test
    fun `localization returns non-empty English and Kiswahili UI labels`() {
        val en = StringsL10n.forLang(AppLanguage.ENGLISH)
        val sw = StringsL10n.forLang(AppLanguage.KISWAHILI)
        assertEquals("Tap to start".uppercase(), en.tapToStart)
        assertEquals("GUSA KUANZA", sw.tapToStart)
        assertTrue(sw.garage.isNotBlank() && sw.missions.isNotBlank() && sw.settings.isNotBlank())
        assertTrue(en.exitCar.isNotBlank() && en.enterCar.isNotBlank())
        assertTrue(sw.exitCar.isNotBlank() && sw.enterCar.isNotBlank())
    }

    @Test
    fun `default game settings and mission sequence chain stay consistent`() {
        val defaults = com.example.data.local.GameSettings()
        assertEquals(0.0f, defaults.musicVolume, 0.001f)
        assertEquals(1.0f, defaults.steeringSensitivity, 0.001f)
        assertTrue(defaults.soundEnabled)
        assertTrue(defaults.showMinimap)

        val repo = CareerRepository(FakePdgDao())
        val first = MissionCatalog.missions.first()
        val next = repo.getNextMission(first.id)
        assertEquals(MissionCatalog.missions[1].id, next?.id)
        assertEquals(null, repo.getNextMission(MissionCatalog.missions.last().id))
    }
}
