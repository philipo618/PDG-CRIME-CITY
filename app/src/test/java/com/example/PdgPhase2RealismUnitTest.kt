package com.example

import com.example.game.controls.DrivingInputState
import com.example.game.physics.ArcadeVehiclePhysics
import com.example.game.physics.VehiclePhysicsState
import com.example.game.vehicle.CharacterAnimatorController
import com.example.game.vehicle.VehicleCatalog
import com.example.game.world.CityWorldLayout
import com.example.game.world.PedestrianBehaviorState
import com.example.game.world.TrafficAndPedestrianSim
import com.example.game.world.TrafficSignalPhase
import com.example.utils.BuildingArchetype
import com.example.utils.CityArchitectureGlbBuilder
import com.example.utils.Phase2Textures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class PdgPhase2RealismUnitTest {

    private fun resolveAssetsRoot(): File =
        listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.exists() }

    private fun parseGlbJson(bytes: ByteArray): String {
        assertTrue("GLB too small", bytes.size >= 24)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546C67, buf.getInt(0))
        assertEquals(2, buf.getInt(4))
        assertEquals(bytes.size, buf.getInt(8))
        val jsonLen = buf.getInt(12)
        assertEquals(0x4E4F534A, buf.getInt(16))
        val jsonBytes = ByteArray(jsonLen)
        buf.position(20)
        buf.get(jsonBytes)
        return String(jsonBytes, Charsets.UTF_8)
    }

    @Test
    fun `phase2 protagonist, pedestrian, and c2 prop glbs exist and contain valid gltf2 clips and textures`() {
        val assetsRoot = resolveAssetsRoot()
        val expectedGlbs = listOf(
            "game/models/phase2/player_protagonist.glb",
            "game/models/phase2/ped_male_urban.glb",
            "game/models/phase2/ped_male_coastal.glb",
            "game/models/phase2/ped_female_kitenge.glb",
            "game/models/phase2/ped_female_office.glb",
            "game/models/phase2/prop_ac_unit.glb",
            "game/models/phase2/prop_bollard.glb"
        )
        expectedGlbs.forEach { rel ->
            val file = File(assetsRoot, rel)
            assertTrue("Missing Phase 2 GLB: $rel", file.exists())
            val json = parseGlbJson(file.readBytes())
            assertTrue("$rel must declare glTF version 2.0", json.contains("\"2.0\""))
        }

        val heroJson = parseGlbJson(File(assetsRoot, "game/models/phase2/player_protagonist.glb").readBytes())
        val requiredClips = listOf(
            "Idle", "Walk", "Run", "Sprint", "Jump",
            "Crouch_Idle", "Crouch_Walk", "Interact", "Enter_Vehicle", "Drive_Seated"
        )
        requiredClips.forEach { clip ->
            assertTrue("Protagonist missing clip $clip", heroJson.contains("\"$clip\""))
        }
        assertTrue("Protagonist must embed textures", heroJson.contains("\"images\"") && heroJson.contains("\"textures\""))

        listOf(
            "game/models/phase2/ped_male_urban.glb",
            "game/models/phase2/ped_male_coastal.glb",
            "game/models/phase2/ped_female_kitenge.glb",
            "game/models/phase2/ped_female_office.glb"
        ).forEach { rel ->
            val pedJson = parseGlbJson(File(assetsRoot, rel).readBytes())
            listOf("Idle", "Walk", "Run", "Interact").forEach { clip ->
                assertTrue("$rel missing clip $clip", pedJson.contains("\"$clip\""))
            }
            assertTrue("$rel must embed textures", pedJson.contains("\"images\"") && pedJson.contains("\"textures\""))
        }
    }

    @Test
    fun `all 17 phase2 architectural and terrain textures exist on disk as valid jpegs`() {
        val assetsRoot = resolveAssetsRoot()
        val texDir = File(assetsRoot, "game/textures/phase2")
        assertTrue("Missing phase2 texture dir", texDir.exists())
        val requiredTex = listOf(
            "arch_curtain_glass_albedo.jpg", "arch_curtain_glass_normal.jpg", "arch_curtain_glass_rough.jpg",
            "arch_brick_facade_albedo.jpg", "arch_brick_facade_normal.jpg",
            "arch_office_concrete_albedo.jpg", "arch_office_concrete_normal.jpg",
            "arch_shopfront_albedo.jpg",
            "arch_corrugated_albedo.jpg", "arch_corrugated_normal.jpg",
            "arch_sidewalk_paver_albedo.jpg", "arch_sidewalk_paver_normal.jpg",
            "arch_asphalt_albedo.jpg", "arch_asphalt_normal.jpg",
            "arch_sand_albedo.jpg", "arch_sand_normal.jpg",
            "arch_ocean_normal.jpg"
        )
        requiredTex.forEach { name ->
            val f = File(texDir, name)
            assertTrue("Missing texture $name", f.exists())
            val b = f.readBytes()
            assertTrue("Texture $name empty", b.size > 128)
            assertEquals("Expected JPEG SOI header on $name", 0xFF.toByte(), b[0])
            assertEquals("Expected JPEG SOI marker on $name", 0xD8.toByte(), b[1])
        }
    }

    @Test
    fun `character physics and animator controller select phase2 clips and decay timers properly`() {
        val physics = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8)
        physics.reset(spawnX = 2.2f, spawnZ = -18f, yawDeg = 0f)
        assertTrue(physics.exitVehicle())

        physics.triggerInteractAnim(0.65f)
        assertTrue(physics.state.isInteracting)

        val controller = CharacterAnimatorController()
        assertEquals("Interact", controller.selectOnFootClip(physics.state).first)

        // Advance past interaction timer while sprinting + turning
        repeat(55) {
            physics.step(1f / 60f, DrivingInputState(moveX = 0.6f, moveY = 1.0f, sprint = true))
        }
        assertFalse("Interact timer should expire cleanly", physics.state.isInteracting)
        assertTrue("Sprinting flag should be active", physics.state.isSprinting)
        assertEquals("Sprint", controller.selectOnFootClip(physics.state).first)

        // Crouch walk clip check
        repeat(10) {
            physics.step(1f / 60f, DrivingInputState(moveX = 0f, moveY = 0.8f, crouch = true))
        }
        assertEquals("Crouch_Walk", controller.selectOnFootClip(physics.state).first)

        // Crouch idle check
        val crouchIdle = VehiclePhysicsState(isOnFoot = true, isCrouching = true, charSpeedMs = 0f)
        assertEquals("Crouch_Idle", controller.selectOnFootClip(crouchIdle).first)
        val enterCar = VehiclePhysicsState(isOnFoot = true, vehicleTransitionTimerSec = 0.25f)
        assertEquals("Enter_Vehicle", controller.selectOnFootClip(enterCar).first)
    }

    @Test
    fun `populated traffic includes boda-bodas and 22 interactive pedestrians flee, wait at red lights, and chat`() {
        val sim = TrafficAndPedestrianSim()
        sim.reset(includeRivalRacers = true, includeExtraStreetTraffic = true)
        assertEquals(7, sim.trafficAgents.size)
        assertEquals(2, sim.trafficAgents.count { it.isBodaBoda })
        assertEquals(22, sim.pedestrianAgents.size)

        // Step until ped 0 and ped 1 meet and chat, and crosswalk peds encounter GREEN_EW / YELLOW
        var sawChat = false
        var sawCrosswalkWait = false
        repeat(450) {
            sim.step(1f / 30f, playerX = 85f, playerZ = 85f, sirenActive = false)
            if (sim.pedestrianAgents.any { it.behaviorState == PedestrianBehaviorState.CHATTING }) {
                sawChat = true
            }
            if (sim.signalPhase != TrafficSignalPhase.GREEN_NS &&
                sim.pedestrianAgents.any { it.behaviorState == PedestrianBehaviorState.WAITING_CROSSWALK }
            ) {
                sawCrosswalkWait = true
            }
        }
        assertTrue("Paired pedestrians should enter CHATTING state", sawChat)
        assertTrue("Crosswalk pedestrians should wait on red light", sawCrosswalkWait)

        // Trigger siren right next to pedestrian 0 -> must enter FLEEING immediately
        val ped0 = sim.pedestrianAgents.first()
        sim.step(1f / 30f, playerX = ped0.x + 2f, playerZ = ped0.z + 2f, sirenActive = true)
        assertEquals(PedestrianBehaviorState.FLEEING, sim.pedestrianAgents.first().behaviorState)
    }

    @Test
    fun `textured architectural builder and living street glbs emit valid gltf2 buffers with texcoords`() {
        val fakeJpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        val mockTextures = Phase2Textures(
            curtainGlassAlbedo = fakeJpg,
            curtainGlassNormal = fakeJpg,
            curtainGlassRough = fakeJpg,
            brickFacadeAlbedo = fakeJpg,
            brickFacadeNormal = fakeJpg,
            officeConcreteAlbedo = fakeJpg,
            officeConcreteNormal = fakeJpg,
            shopfrontAlbedo = fakeJpg,
            corrugatedAlbedo = fakeJpg,
            corrugatedNormal = fakeJpg,
            sidewalkPaverAlbedo = fakeJpg,
            sidewalkPaverNormal = fakeJpg,
            asphaltAlbedo = fakeJpg,
            asphaltNormal = fakeJpg,
            sandAlbedo = fakeJpg,
            sandNormal = fakeJpg,
            oceanNormal = fakeJpg
        )

        BuildingArchetype.entries.forEach { arch ->
            val buf = CityArchitectureGlbBuilder.buildArchetypeGlb(arch, paletteVariant = 1, textures = mockTextures)
            val bytes = ByteArray(buf.remaining())
            buf.get(bytes)
            val json = parseGlbJson(bytes)
            assertTrue("${arch.id} missing TEXCOORD_0", json.contains("TEXCOORD_0"))
            assertTrue("${arch.id} missing embedded images", json.contains("\"images\""))
            assertTrue("${arch.id} missing embedded textures", json.contains("\"textures\""))
            assertTrue("${arch.id} missing arch_window_glass", json.contains("arch_window_glass"))
        }

        val streetProps = listOf(
            CityArchitectureGlbBuilder.buildBodaBodaGlb(),
            CityArchitectureGlbBuilder.buildParkedCarGlb(0),
            CityArchitectureGlbBuilder.buildStreetBenchGlb(),
            CityArchitectureGlbBuilder.buildWasteBinGlb(),
            CityArchitectureGlbBuilder.buildMarketDukaStallGlb(2),
            CityArchitectureGlbBuilder.buildPlanterBoxGlb(),
            CityArchitectureGlbBuilder.buildBillboardGlb(1),
            CityArchitectureGlbBuilder.buildBlockSidewalkPlinthGlb(mockTextures),
            CityArchitectureGlbBuilder.buildBeachSandStripGlb(mockTextures),
            CityArchitectureGlbBuilder.buildOceanWaterGlb(mockTextures)
        )
        streetProps.forEach { buf ->
            val bytes = ByteArray(buf.remaining())
            buf.get(bytes)
            val json = parseGlbJson(bytes)
            assertTrue("Street prop missing TEXCOORD_0", json.contains("TEXCOORD_0"))
        }
    }

    @Test
    fun `phase2 street furniture and parked cars remain within world limits and off central road lanes`() {
        val curbProps = CityWorldLayout.parkedCars +
            CityWorldLayout.streetBenches +
            CityWorldLayout.streetWasteBins +
            CityWorldLayout.marketStalls +
            CityWorldLayout.planterBoxes +
            CityWorldLayout.billboards

        assertTrue(CityWorldLayout.parkedCars.size >= 10)
        assertTrue(CityWorldLayout.streetBenches.size >= 8)
        assertTrue(CityWorldLayout.marketStalls.size >= 4)

        curbProps.forEach { p ->
            assertTrue("Prop out of world X bounds: (${p.x}, ${p.z})", abs(p.x) <= CityWorldLayout.WORLD_LIMIT)
            assertTrue("Prop out of world Z bounds: (${p.x}, ${p.z})", abs(p.z) <= CityWorldLayout.WORLD_LIMIT)
            for (roadCoord in CityWorldLayout.intersectionCoords) {
                assertTrue(
                    "Curb prop at (${p.x}, ${p.z}) encroaches road x=$roadCoord",
                    abs(p.x - roadCoord) >= 5.2f
                )
                assertTrue(
                    "Curb prop at (${p.x}, ${p.z}) encroaches road z=$roadCoord",
                    abs(p.z - roadCoord) >= 5.2f
                )
            }
        }
        CityWorldLayout.c2Bollards.forEach { b ->
            assertTrue(abs(b.x) <= CityWorldLayout.WORLD_LIMIT && abs(b.z) <= CityWorldLayout.WORLD_LIMIT)
        }
    }
}
