package com.example

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.PdgDatabase
import com.example.data.local.WeatherMode
import com.example.game.controls.DrivingInputState
import com.example.game.physics.ArcadeVehiclePhysics
import com.example.game.physics.CapsuleShape
import com.example.game.physics.CollisionDetector
import com.example.game.physics.CollisionLayer
import com.example.game.physics.CylinderShape
import com.example.game.physics.ObbShape
import com.example.game.physics.RoadSurfaceType
import com.example.game.physics.SpatialHashGrid
import com.example.game.physics.SurfaceMap
import com.example.game.physics.TrafficCollider
import com.example.game.physics.VehicleDamageTier
import com.example.game.vehicle.PaintFinish
import com.example.game.vehicle.VehicleCatalog
import com.example.game.vehicle.VehicleCustomizationCatalog
import com.example.game.world.CityWorldLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PdgCollisionAndOverhaulUnitTest {

    @Test
    fun `sat collision detector resolves obb, cylinder, and capsule intersections`() {
        val car = ObbShape(
            id = "player",
            layer = CollisionLayer.PLAYER_VEHICLE,
            centerX = 0f,
            centerZ = 0f,
            halfWidth = 1.0f,
            halfDepth = 2.2f,
            yawDeg = 0f
        )
        val wall = ObbShape(
            id = "wall",
            layer = CollisionLayer.BUILDING,
            centerX = 1.5f,
            centerZ = 0f,
            halfWidth = 1.0f,
            halfDepth = 2.0f,
            yawDeg = 0f
        )
        val hitWall = CollisionDetector.detect(car, wall)
        assertNotNull("Overlapping OBBs must register SAT contact", hitWall)
        assertTrue(hitWall!!.penetration > 0.4f)

        val farWall = wall.copy(centerX = 8f)
        assertNull("Separated OBBs should not collide", CollisionDetector.detect(car, farWall))

        val pole = CylinderShape(
            id = "palm",
            layer = CollisionLayer.ROADSIDE_POLE,
            centerX = 0.8f,
            centerZ = 1.0f,
            radius = 0.6f
        )
        val hitPole = CollisionDetector.detect(car, pole)
        assertNotNull("Car overlapping cylinder pole must collide", hitPole)

        val ped = CapsuleShape(
            id = "ped",
            layer = CollisionLayer.PEDESTRIAN,
            ax = 0.2f,
            az = 0f,
            bx = 0.2f,
            bz = 0.4f,
            radius = 0.4f
        )
        assertNotNull("Car overlapping pedestrian capsule must collide", CollisionDetector.detect(car, ped))
    }

    @Test
    fun `spatial hash grid retrieves nearby shapes for 5x5 world`() {
        val grid = CityWorldLayout.staticSpatialGrid
        val results = grid.queryAabb(-30f, -30f, 30f, 30f)
        assertTrue("Downtown spatial query should return buildings/poles", results.isNotEmpty())
        assertTrue(grid.shapeCount() > 20)
    }

    @Test
    fun `surface map distinguishes road asphalt, wet rain road, coastal sand, and airport tarmac`() {
        assertEquals(RoadSurfaceType.ASPHALT, SurfaceMap.sampleSurface(0f, 0f, WeatherMode.CLEAR))
        assertEquals(RoadSurfaceType.WET_ASPHALT, SurfaceMap.sampleSurface(0f, 0f, WeatherMode.LIGHT_RAIN))
        assertEquals(RoadSurfaceType.SAND_DIRT, SurfaceMap.sampleSurface(-75.5f, -15f, WeatherMode.CLEAR))
        assertEquals(RoadSurfaceType.ASPHALT, SurfaceMap.sampleSurface(70f, 70f, WeatherMode.CLEAR))
        assertEquals(RoadSurfaceType.GRASS, SurfaceMap.sampleSurface(-25f, -25f, WeatherMode.CLEAR))
    }

    @Test
    fun `high speed impact reduces vehicle health and escalates damage tier`() {
        val physics = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8)
        physics.reset(spawnX = 2.2f, spawnZ = -18f, yawDeg = 0f)
        val oncomingTraffic = listOf(
            TrafficCollider(x = 2.2f, z = -10f, yawDeg = 0f, id = "ai_blocker")
        )

        repeat(90) {
            physics.step(
                dtRaw = 1f / 60f,
                input = DrivingInputState(throttle = 1f, nitro = true),
                trafficColliders = oncomingTraffic
            )
        }
        assertTrue("Collision should lower vehicle healthPercent", physics.state.healthPercent < 100f)
        assertTrue("Impact layer should be recorded", physics.state.lastImpactLayer != null || physics.state.damageTier != VehicleDamageTier.NONE)
    }

    @Test
    fun `vehicle customization catalog offers 11 paints and 4 pbr finishes`() {
        assertEquals(11, VehicleCustomizationCatalog.paintColors.size)
        assertEquals(4, PaintFinish.entries.size)
        assertEquals("racing_red", VehicleCustomizationCatalog.colorById("non_existent").id)
        assertEquals(PaintFinish.GLOSS, PaintFinish.byId("unknown"))
    }

    @Test
    fun `room migrations 2 to 3 and 3 to 4 execute non-destructive alter table sql`() {
        val executedSql = mutableListOf<String>()
        val fakeDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql.add(args[0].toString())
            }
            when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase

        PdgDatabase.MIGRATION_2_3.migrate(fakeDb)
        PdgDatabase.MIGRATION_3_4.migrate(fakeDb)

        assertTrue(executedSql.any { it.contains("paintColorId") })
        assertTrue(executedSql.any { it.contains("paintFinishId") })
        assertTrue(executedSql.any { it.contains("storyNextMissionNumber") })
        assertTrue(executedSql.any { it.contains("activeOutfitId") })
        assertTrue(executedSql.any { it.contains("customWaypointX") })
        assertTrue("Should use ALTER TABLE non-destructive statements only", executedSql.none { it.contains("DROP TABLE") })
    }
}
