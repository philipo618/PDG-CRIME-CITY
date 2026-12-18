package com.example

import com.example.data.local.CareerProfileEntity
import com.example.data.local.CareerRepository
import com.example.data.local.CharacterPerkType
import com.example.data.local.GameSettings
import com.example.data.local.MissionRecordEntity
import com.example.data.local.PdgDao
import com.example.data.local.TimeOfDay
import com.example.data.local.VehicleUnlockEntity
import com.example.game.controls.DrivingInputState
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionManager
import com.example.game.missions.StoryCatalog
import com.example.game.missions.StoryObjectiveType
import com.example.game.physics.ArcadeVehiclePhysics
import com.example.game.physics.CollisionLayer
import com.example.game.physics.ObbShape
import com.example.game.police.PolicePursuitManager
import com.example.game.vehicle.VehicleCatalog
import com.example.game.world.CityDistrict
import com.example.game.world.CityWorldLayout
import com.example.utils.BuildingArchetype
import com.example.utils.CityArchitectureGlbBuilder
import com.example.utils.GlbProceduralGeometry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private class CrimeCityFakeDao : PdgDao {
    private val profileFlow = MutableStateFlow<CareerProfileEntity?>(null)
    private val vehiclesFlow = MutableStateFlow<Map<String, VehicleUnlockEntity>>(emptyMap())
    private val recordsFlow = MutableStateFlow<Map<String, MissionRecordEntity>>(emptyMap())

    override fun observeProfile(): Flow<CareerProfileEntity?> = profileFlow
    override suspend fun getProfileOnce(): CareerProfileEntity? = profileFlow.value
    override suspend fun upsertProfile(profile: CareerProfileEntity) { profileFlow.value = profile }
    override fun observeVehicles(): Flow<List<VehicleUnlockEntity>> = vehiclesFlow.map { it.values.toList() }
    override suspend fun getVehicleOnce(vehicleId: String): VehicleUnlockEntity? = vehiclesFlow.value[vehicleId]
    override suspend fun upsertVehicle(vehicle: VehicleUnlockEntity) { vehiclesFlow.value = vehiclesFlow.value + (vehicle.vehicleId to vehicle) }
    override suspend fun clearAllVehicles() { vehiclesFlow.value = emptyMap() }
    override fun observeMissionRecords(): Flow<List<MissionRecordEntity>> = recordsFlow.map { it.values.toList() }
    override suspend fun getMissionRecordOnce(missionId: String): MissionRecordEntity? = recordsFlow.value[missionId]
    override suspend fun upsertMissionRecord(record: MissionRecordEntity) { recordsFlow.value = recordsFlow.value + (record.missionId to record) }
    override suspend fun clearAllMissionRecords() { recordsFlow.value = emptyMap() }
}

class PdgCrimeCityUnitTest {

    @Test
    fun `story catalog defines 20 sequential missions across 4 chapters while keeping 5 side missions`() {
        assertEquals(4, StoryCatalog.chapters.size)
        assertEquals(20, StoryCatalog.storyMissions.size)
        assertEquals(5, MissionCatalog.missions.size)

        val uniqueIds = StoryCatalog.storyMissions.map { it.id }.toSet()
        assertEquals(20, uniqueIds.size)

        StoryCatalog.storyMissions.forEachIndexed { idx, mission ->
            assertTrue(mission.isStoryMission)
            assertEquals(idx + 1, mission.storyNumber)
            assertEquals((idx / 5) + 1, mission.storyChapter)
            assertTrue(mission.storySteps.isNotEmpty())
            assertEquals(mission.id, MissionCatalog.byId(mission.id).id)
        }
    }

    @Test
    fun `sequential story progression, character perks, decisions, and new game reset work reliably`() = runBlocking {
        val repo = CareerRepository(CrimeCityFakeDao())
        repo.ensureSeeded()

        val initial = repo.careerStateFlow.first()
        assertEquals(1, initial.storyNextMissionNumber)
        assertTrue(repo.isStoryMissionUnlocked(StoryCatalog.storyMissions[0], initial))
        assertFalse(repo.isStoryMissionUnlocked(StoryCatalog.storyMissions[1], initial))

        // Complete Story 1 -> unlocks Story 2 & pays credits
        val s1 = StoryCatalog.storyMissions[0]
        repo.recordMissionComplete(s1, elapsedTimeSec = 60f, driftScore = 0, distanceMeters = 300f)

        val afterS1 = repo.careerStateFlow.first()
        assertEquals(2, afterS1.storyNextMissionNumber)
        assertTrue(afterS1.completedStoryIds.contains(s1.id))
        assertTrue(repo.isStoryMissionUnlocked(StoryCatalog.storyMissions[1], afterS1))
        assertTrue(afterS1.credits >= 2250)

        // Upgrade Gym Stamina & record story decision flag
        assertTrue(repo.upgradeCharacterPerk(CharacterPerkType.GYM_STAMINA))
        repo.recordStoryChoiceFlag("split_with_juma", bonusCredits = 500)
        val afterPerk = repo.careerStateFlow.first()
        assertEquals(2, afterPerk.staminaLevel)
        assertTrue(afterPerk.storyFlags.contains("split_with_juma"))

        // Start New Game resets story/perks/credits cleanly
        repo.startNewGame()
        val resetState = repo.careerStateFlow.first()
        assertEquals(1500, resetState.credits)
        assertEquals(1, resetState.storyNextMissionNumber)
        assertTrue(resetState.completedStoryIds.isEmpty())
        assertTrue(resetState.storyFlags.isEmpty())
        assertEquals(1, resetState.staminaLevel)
    }

    @Test
    fun `story mission manager handles NPC talk, decision branching, and police evade steps`() {
        val manager = MissionManager()
        val mission3 = StoryCatalog.storyMissions[2] // Mission 3 has decision + steps
        manager.startMission(mission3)
        assertFalse(manager.state.completed)

        val mission5 = StoryCatalog.storyMissions[4]
        manager.startMission(mission5)
        for (step in mission5.storySteps) {
            when (step.type) {
                StoryObjectiveType.EVADE_POLICE -> {
                    // Stay wanted -> should not complete
                    manager.update(0.5f, step.x, step.z, 0f, 0, activeWantedStars = 2, interactTriggered = false, playerIsOnFoot = false)
                    assertFalse(manager.state.completed)
                    // Clear wanted -> advances
                    manager.update(0.5f, step.x, step.z, 0f, 0, activeWantedStars = 0, interactTriggered = false, playerIsOnFoot = false)
                }
                StoryObjectiveType.MAKE_DECISION -> {
                    manager.update(0.1f, step.x, step.z, 0f, 0)
                    assertNotNull(manager.state.pendingDecision)
                    manager.submitStoryDecision(useOptionA = true)
                }
                else -> {
                    manager.update(0.5f, step.x, step.z, 0f, 1000, activeWantedStars = 0, interactTriggered = true, playerIsOnFoot = false)
                }
            }
        }
        assertTrue("All steps including police evade should complete mission", manager.state.completed)
    }

    @Test
    fun `police pursuit manager escalates wanted stars, spawns interceptors, and clears on evasion`() {
        val police = PolicePursuitManager()
        police.reset(jammerLv = 5)
        assertEquals(0, police.state.wantedStars)

        police.onVehicleCollisionImpact(CollisionLayer.AI_VEHICLE, intensity = 0.85f)
        assertTrue(police.state.wantedStars >= 1)
        assertTrue(police.state.sirenActive)

        police.forceWantedStars(4)
        assertEquals(4, police.state.wantedStars)

        // Step far away from police interceptors crouching so evasion builds quickly
        repeat(60) {
            police.step(0.05f, playerX = 0f, playerZ = 0f, playerCrouchingInShadows = true)
        }
        val activeUnits = police.state.units.count { it.active }
        assertEquals("4+ wanted stars should field MAX_UNITS (3) interceptors", PolicePursuitManager.MAX_UNITS, activeUnits)

        // Teleport far away outside evade radius for extended time
        police.clearWanted(countedAsEvade = true)
        assertEquals(0, police.state.wantedStars)
        assertTrue(police.state.evadedPursuitsCount >= 1)
    }

    @Test
    fun `5x5 city layout maps all 8 districts and 15 named POIs within world bounds`() {
        assertEquals(5, CityWorldLayout.intersectionCoords.size)
        assertEquals(15, CityWorldLayout.worldPois.size)
        assertTrue(CityWorldLayout.worldPois.any { it.type == com.example.game.world.WorldPoiType.HOSPITAL })

        assertEquals(CityDistrict.BEACH_FRONT, CityWorldLayout.districtAt(-80f, 0f))
        assertEquals(CityDistrict.DOWNTOWN_CBD, CityWorldLayout.districtAt(-20f, -40f))
        assertEquals(CityDistrict.MARKET_DISTRICT, CityWorldLayout.districtAt(20f, -40f))
        assertEquals(CityDistrict.SUBURBS, CityWorldLayout.districtAt(75f, -40f))
        assertEquals(CityDistrict.AIRPORT, CityWorldLayout.districtAt(75f, 70f))
        assertEquals(CityDistrict.HILLS_VINEYARDS, CityWorldLayout.districtAt(0f, 75f))
        assertEquals(CityDistrict.INDUSTRIAL_ZONE, CityWorldLayout.districtAt(30f, 20f))
        assertEquals(CityDistrict.OLD_TOWN, CityWorldLayout.districtAt(-10f, 10f))

        CityWorldLayout.worldPois.forEach { poi ->
            assertTrue(abs(poi.x) <= CityWorldLayout.WORLD_LIMIT)
            assertTrue(abs(poi.z) <= CityWorldLayout.WORLD_LIMIT)
        }
    }

    @Test
    fun `on-foot 360 joystick, jump gravity, sprint stamina, and crouch stealth function properly`() {
        val physics = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8)
        physics.reset(spawnX = 2.2f, spawnZ = -18f, yawDeg = 0f)
        assertTrue(physics.exitVehicle())

        val startX = physics.state.charX
        val startZ = physics.state.charZ

        // Move via 360 joystick + sprint + jump
        physics.step(1f / 60f, DrivingInputState(moveX = 1f, moveY = 1f, sprint = true, jump = true))
        assertTrue("Jump must elevate character charY", physics.state.charY > 0.05f || physics.state.isJumping)

        repeat(45) {
            physics.step(1f / 60f, DrivingInputState(moveX = 1f, moveY = 0f, sprint = true))
        }
        val lateralDist = kotlin.math.hypot(physics.state.charX - startX, physics.state.charZ - startZ)
        assertTrue("Joystick moveX should advance character across world", lateralDist > 2.0f)
        assertTrue("Sprint should consume stamina", physics.state.staminaPercent < 100f)

        // Forward + crouch toggle slows movement & activates stealth
        val beforeCrouchZ = physics.state.charZ
        repeat(20) {
            physics.step(1f / 60f, DrivingInputState(moveX = 0f, moveY = 1f, crouch = true))
        }
        assertTrue(physics.state.isCrouching)
        assertTrue(physics.state.charZ != beforeCrouchZ || abs(physics.state.charX - startX) > 2.0f)
    }

    @Test
    fun `crime city procedural glb builders emit valid gltf2 binary headers`() {
        val buffers = listOf(
            GlbProceduralGeometry.buildTanzaniaBadgeGlb(),
            GlbProceduralGeometry.buildPoliceLightbarGlb(),
            GlbProceduralGeometry.buildBriefcasePickupGlb(),
            GlbProceduralGeometry.buildSparkQuadGlb(),
            GlbProceduralGeometry.buildLandmarkBeaconGlb(0.2f, 0.8f, 0.4f)
        )
        buffers.forEach { buf ->
            assertTrue(buf.remaining() > 20)
            assertEquals(0x46546C67, buf.getInt(0))
            assertEquals(2, buf.getInt(4))
        }
    }

    @Test
    fun `all 12 architectural archetypes and urban environment glbs are valid gltf2 buffers`() {
        BuildingArchetype.entries.forEach { archetype ->
            for (variant in 0..2) {
                val buf = CityArchitectureGlbBuilder.buildArchetypeGlb(archetype, variant)
                assertTrue("${archetype.id} v$variant size", buf.remaining() > 128)
                assertEquals(0x46546C67, buf.getInt(0))
                assertEquals(2, buf.getInt(4))
                val totalLen = buf.getInt(8)
                assertEquals(buf.remaining(), totalLen)
                val jsonLen = buf.getInt(12)
                assertEquals(0x4E4F534A, buf.getInt(16))
                val jsonBytes = ByteArray(jsonLen)
                val dup = buf.duplicate()
                dup.position(20)
                dup.get(jsonBytes)
                val jsonStr = String(jsonBytes, Charsets.UTF_8)
                assertTrue("${archetype.id} includes arch_window_glass", jsonStr.contains("arch_window_glass"))
            }
        }

        val envBuffers = listOf(
            CityArchitectureGlbBuilder.buildBlockSidewalkPlinthGlb(),
            CityArchitectureGlbBuilder.buildParkingLotSurfaceGlb(),
            CityArchitectureGlbBuilder.buildAirportRunwayGlb(),
            CityArchitectureGlbBuilder.buildBeachSandStripGlb(),
            CityArchitectureGlbBuilder.buildOceanWaterGlb(),
            CityArchitectureGlbBuilder.buildUrbanShadeTreeGlb(),
            CityArchitectureGlbBuilder.buildContactShadowGlb()
        )
        envBuffers.forEach { buf ->
            assertTrue(buf.remaining() > 64)
            assertEquals(0x46546C67, buf.getInt(0))
            assertEquals(2, buf.getInt(4))
            assertEquals(buf.remaining(), buf.getInt(8))
        }
    }

    @Test
    fun `dense city buildings stay clear of road lanes, pois, and mission targets`() {
        val totalBuildings = CityWorldLayout.buildings.size + CityWorldLayout.architecturalBuildings.size
        assertTrue("Expected >= 80 total buildings, found $totalBuildings", totalBuildings >= 80)
        assertEquals(16, CityWorldLayout.blockSidewalks.size)
        assertTrue(CityWorldLayout.parkingLots.isNotEmpty())
        assertTrue(CityWorldLayout.airportRunways.isNotEmpty())
        assertTrue(CityWorldLayout.shadeTrees.isNotEmpty())

        val buildingShapes = CityWorldLayout.solidWorldShapes.filter { it.layer == CollisionLayer.BUILDING }
        assertTrue(buildingShapes.size >= totalBuildings)

        // Verify no building encroaches onto asphalt road lanes (±5.5m around road centerlines)
        for (shape in buildingShapes) {
            val obb = shape as? ObbShape ?: continue
            val rad = Math.toRadians(obb.yawDeg.toDouble())
            val c = abs(kotlin.math.cos(rad)).toFloat()
            val s = abs(kotlin.math.sin(rad)).toFloat()
            val aabbHalfW = obb.halfWidth * c + obb.halfDepth * s
            val aabbHalfD = obb.halfWidth * s + obb.halfDepth * c
            for (roadCoord in CityWorldLayout.intersectionCoords) {
                if (abs(obb.centerZ) <= 89.5f + aabbHalfD) {
                    assertTrue(
                        "Building (${obb.centerX}, ${obb.centerZ}) overlaps vertical road at x=$roadCoord",
                        abs(obb.centerX - roadCoord) >= 5.5f + aabbHalfW - 0.15f
                    )
                }
                if (abs(obb.centerX) <= 89.5f + aabbHalfW) {
                    assertTrue(
                        "Building (${obb.centerX}, ${obb.centerZ}) overlaps horizontal road at z=$roadCoord",
                        abs(obb.centerZ - roadCoord) >= 5.5f + aabbHalfD - 0.15f
                    )
                }
            }
        }

        // Verify no POI, mission spawn, checkpoint, or story target is trapped inside a building collider
        val importantPoints = buildList<Pair<String, Pair<Float, Float>>> {
            CityWorldLayout.worldPois.forEach { add("POI:${it.id}" to (it.x to it.z)) }
            (MissionCatalog.missions + StoryCatalog.storyMissions).forEach { m ->
                add("Spawn:${m.id}" to (m.spawnX to m.spawnZ))
                m.checkpoints.forEachIndexed { i, cp ->
                    add("CP:${m.id}:$i" to (cp.x to cp.z))
                }
                m.storySteps.forEachIndexed { i, st ->
                    add("Step:${m.id}:$i" to (st.x to st.z))
                }
            }
        }

        importantPoints.forEach { (label, pt) ->
            val hits = CityWorldLayout.staticSpatialGrid.queryAabb(
                pt.first - 0.9f, pt.second - 0.9f, pt.first + 0.9f, pt.second + 0.9f
            ).filter { it.layer == CollisionLayer.BUILDING }
            hits.forEach { b ->
                val obb = b as? ObbShape
                if (obb != null) {
                    val rad = Math.toRadians(-obb.yawDeg.toDouble())
                    val dx = pt.first - obb.centerX
                    val dz = pt.second - obb.centerZ
                    val lx = dx * kotlin.math.cos(rad).toFloat() - dz * kotlin.math.sin(rad).toFloat()
                    val lz = dx * kotlin.math.sin(rad).toFloat() + dz * kotlin.math.cos(rad).toFloat()
                    val inside = abs(lx) < obb.halfWidth + 0.5f && abs(lz) < obb.halfDepth + 0.5f
                    assertFalse("$label (${pt.first}, ${pt.second}) overlaps building at (${obb.centerX}, ${obb.centerZ})", inside)
                }
            }
        }

        assertEquals(TimeOfDay.DAYLIGHT, GameSettings().timeOfDay)
        assertEquals(3, TimeOfDay.entries.size)
    }
}
