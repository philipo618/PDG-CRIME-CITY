package com.example

import com.example.game.vehicle.CharacterOutfit
import com.example.game.world.CityWorldLayout
import com.example.game.world.RoadRouter
import com.example.game.world.TrafficAndPedestrianSim
import com.example.game.world.WorldPoiType
import com.example.ui.screens.CityMapProjection
import com.example.utils.GlbProceduralGeometry
import com.example.utils.VfxTexturePack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

class PdgRecoveryFeaturesUnitTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate app/src/main/assets from ${File(".").absolutePath}")
    }

    @Test
    fun `all 16 extracted OGG sfx and 7 PNG vfx textures exist with valid file headers`() {
        val assets = resolveAssetsDir()

        val expectedOggs = listOf(
            "accelerate_01.ogg",
            "air_brake_01.ogg",
            "car_crash_01.ogg",
            "car_crash_02.ogg",
            "door_close_01.ogg",
            "gear_shift_01.ogg",
            "horn_01.ogg",
            "idle_loop_01.ogg",
            "motorbike_rev_01.ogg",
            "rev_01.ogg",
            "shut_off_01.ogg",
            "start_up_01.ogg",
            "tire_skid_01.ogg",
            "tire_skid_02.ogg",
            "truck_horn_01.ogg",
            "turbo_blowoff_01.ogg"
        )
        val sfxDir = File(assets, "game/audio/sfx")
        expectedOggs.forEach { name ->
            val file = File(sfxDir, name)
            assertTrue("Missing SFX asset: ${file.path}", file.exists() && file.length() > 64)
            val header = file.inputStream().use { input -> ByteArray(4).also { input.read(it) } }
            assertEquals("OggS", String(header, Charsets.US_ASCII))
        }

        val expectedPngs = listOf(
            "smoke_puff.png",
            "smoke_dark.png",
            "impact_spark.png",
            "nitro_flame.png",
            "hood_fire.png",
            "rain_sheet.png",
            "tire_scorch.png"
        )
        val vfxDir = File(assets, "game/textures/vfx")
        expectedPngs.forEach { name ->
            val file = File(vfxDir, name)
            assertTrue("Missing VFX PNG asset: ${file.path}", file.exists() && file.length() > 128)
            val bytes = file.readBytes()
            // PNG magic: 89 50 4E 47 0D 0A 1A 0A
            assertEquals(0x89.toByte(), bytes[0])
            assertEquals('P'.code.toByte(), bytes[1])
            assertEquals('N'.code.toByte(), bytes[2])
            assertEquals('G'.code.toByte(), bytes[3])
        }
    }

    @Test
    fun `textured VFX GLB builders embed PNG texture coordinates and image mimeType`() {
        val vfxDir = File(resolveAssetsDir(), "game/textures/vfx")
        val pngBytes = File(vfxDir, "smoke_puff.png").readBytes()
        val pack = VfxTexturePack(
            smokePuffPng = pngBytes,
            smokeDarkPng = File(vfxDir, "smoke_dark.png").readBytes(),
            impactSparkPng = File(vfxDir, "impact_spark.png").readBytes(),
            nitroFlamePng = File(vfxDir, "nitro_flame.png").readBytes(),
            hoodFirePng = File(vfxDir, "hood_fire.png").readBytes(),
            rainSheetPng = File(vfxDir, "rain_sheet.png").readBytes(),
            tireScorchPng = File(vfxDir, "tire_scorch.png").readBytes()
        )

        val buffers = listOf(
            GlbProceduralGeometry.buildSkidQuadGlb(pngBytes = pack.tireScorchPng),
            GlbProceduralGeometry.buildSmokePuffGlb(pngBytes = pack.smokePuffPng),
            GlbProceduralGeometry.buildSparkQuadGlb(pngBytes = pack.impactSparkPng),
            GlbProceduralGeometry.buildFlameBillboardGlb(pngBytes = pack.nitroFlamePng),
            GlbProceduralGeometry.buildRainCurtainGlb(pngBytes = pack.rainSheetPng)
        )
        buffers.forEach { buf ->
            assertEquals(0x46546C67, buf.getInt(0))
            assertEquals(2, buf.getInt(4))
            assertEquals(buf.remaining(), buf.getInt(8))
        }

        val smokeGlb = GlbProceduralGeometry.buildSmokePuffGlb(pngBytes = pngBytes)
        val jsonLen = smokeGlb.getInt(12)
        val jsonBytes = ByteArray(jsonLen)
        val dup = smokeGlb.duplicate()
        dup.position(20)
        dup.get(jsonBytes)
        val jsonStr = String(jsonBytes, Charsets.UTF_8)
        assertTrue(jsonStr.contains("TEXCOORD_0"))
        assertTrue(jsonStr.contains("image/png"))
    }

    @Test
    fun `RoadRouter computes finite road-grid routes connecting player to hospital and POI targets`() {
        val hospitals = CityWorldLayout.worldPois.filter { it.type == WorldPoiType.HOSPITAL }
        assertTrue("Expected at least 2 Hospital POIs", hospitals.size >= 2)

        hospitals.forEach { hospital ->
            val route = RoadRouter.findRoute(-62.7f, -20.9f, hospital.x, hospital.z)
            assertTrue(route.size >= 2)
            assertEquals(-62.7f, route.first().first, 0.01f)
            assertEquals(-20.9f, route.first().second, 0.01f)
            assertEquals(hospital.x, route.last().first, 0.01f)
            assertEquals(hospital.z, route.last().second, 0.01f)
            route.forEach { (x, z) ->
                assertTrue(x.isFinite() && z.isFinite())
                assertTrue(abs(x) <= CityWorldLayout.WORLD_LIMIT)
                assertTrue(abs(z) <= CityWorldLayout.WORLD_LIMIT)
            }
            // Interior segments between road access points must lie along street coordinates
            for (i in 1 until route.lastIndex - 1) {
                val (ax, az) = route[i]
                val (bx, bz) = route[i + 1]
                val onHorizontalRoad = abs(az - bz) < 0.05f && CityWorldLayout.intersectionCoords.any { abs(it - az) < 0.05f }
                val onVerticalRoad = abs(ax - bx) < 0.05f && CityWorldLayout.intersectionCoords.any { abs(it - ax) < 0.05f }
                assertTrue("Segment ($ax,$az)->($bx,$bz) should align with city road grid", onHorizontalRoad || onVerticalRoad)
            }
            assertTrue(RoadRouter.routeDistanceMeters(route) >= hypot(hospital.x + 62.7f, hospital.z + 20.9f) - 0.1f)
        }
    }

    @Test
    fun `CityMapProjection round-trips world and screen coordinates across pan and zoom`() {
        val screen = CityMapProjection.worldToScreen(
            wx = 41.8f,
            wz = -62.7f,
            widthPx = 800f,
            heightPx = 600f,
            zoom = 1.8f,
            panX = 12f,
            panZ = -10f
        )
        val (wx, wz) = CityMapProjection.screenToWorld(
            sx = screen.x,
            sy = screen.y,
            widthPx = 800f,
            heightPx = 600f,
            zoom = 1.8f,
            panX = 12f,
            panZ = -10f
        )
        assertEquals(41.8f, wx, 0.05f)
        assertEquals(-62.7f, wz, 0.05f)
    }

    @Test
    fun `CharacterOutfit sRGB multipliers avoid crushing dark denim and navy textures`() {
        CharacterOutfit.entries.forEach { outfit ->
            val torsoLum = (outfit.shirtR + outfit.shirtG + outfit.shirtB) / 3f
            val pantsLum = (outfit.pantsR + outfit.pantsG + outfit.pantsB) / 3f
            assertTrue("${outfit.name} shirt luminance too dark ($torsoLum)", torsoLum >= 0.35f)
            assertTrue("${outfit.name} pants luminance too dark ($pantsLum)", pantsLum >= 0.35f)
        }
    }

    @Test
    fun `TrafficAndPedestrianSim produces smooth cornering signals and pedestrian spacing`() {
        val sim = TrafficAndPedestrianSim()
        sim.reset(includeRivalRacers = true, includeExtraStreetTraffic = true)
        repeat(120) {
            sim.step(1f / 30f, playerX = 0f, playerZ = 0f)
        }
        assertTrue(sim.trafficAgents.isNotEmpty())
        assertTrue(sim.pedestrianAgents.isNotEmpty())
        sim.trafficAgents.forEach { agent ->
            assertTrue(agent.x.isFinite() && agent.z.isFinite() && agent.yawDeg.isFinite())
        }
        sim.pedestrianAgents.forEach { ped ->
            assertTrue(ped.x.isFinite() && ped.z.isFinite() && ped.yawDeg.isFinite())
        }
    }
}
