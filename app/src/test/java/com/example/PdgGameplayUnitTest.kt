package com.example

import com.example.data.local.VehicleUnlockEntity
import com.example.game.controls.DrivingInputState
import com.example.game.missions.MissionCatalog
import com.example.game.missions.MissionManager
import com.example.game.physics.ArcadeVehiclePhysics
import com.example.game.vehicle.VehicleCatalog
import com.example.game.world.CityWorldLayout
import com.example.game.world.TrafficAndPedestrianSim
import com.example.game.world.WorldEnvironmentManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdgGameplayUnitTest {

    @Test
    fun `physics accelerates, brakes, reverses, and applies engine upgrades`() {
        val stock = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8, VehicleUnlockEntity("mid_engine_supercar", true, engineLevel = 1))
        val tuned = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8, VehicleUnlockEntity("mid_engine_supercar", true, engineLevel = 5))

        stock.reset(spawnX = -2.2f, spawnZ = -18f, yawDeg = 0f)
        tuned.reset(spawnX = -2.2f, spawnZ = -18f, yawDeg = 0f)

        repeat(90) {
            stock.step(1f / 60f, DrivingInputState(throttle = 1f))
            tuned.step(1f / 60f, DrivingInputState(throttle = 1f))
        }
        assertTrue("Stock car should accelerate above 40 km/h", stock.state.speedKmh > 40f)
        assertTrue("Upgraded car should be faster than stock", tuned.state.speedKmh > stock.state.speedKmh)

        val peakSpeed = stock.state.speedKmh
        repeat(90) {
            stock.step(1f / 60f, DrivingInputState(brake = 1f))
        }
        assertTrue("Braking should significantly reduce forward speed", stock.state.speedKmh < peakSpeed * 0.4f)

        // Reverse from rest
        stock.reset(spawnX = -2.2f, spawnZ = 0f, yawDeg = 0f)
        repeat(60) {
            stock.step(1f / 60f, DrivingInputState(brake = 1f))
        }
        assertEquals("R", stock.state.gearLabel)
    }

    @Test
    fun `nitro boost drains nitro and handbrake accumulates drift score`() {
        val physics = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8)
        physics.reset(spawnX = 0f, spawnZ = -39.6f, yawDeg = 90f)
        repeat(100) {
            physics.step(1f / 60f, DrivingInputState(throttle = 1f, nitro = true))
        }
        assertTrue("Nitro should drain when active", physics.state.nitroPercent < 95f)

        repeat(70) {
            physics.step(1f / 60f, DrivingInputState(throttle = 0.8f, steer = 1f, handbrake = true))
        }
        assertTrue("Handbrake cornering should award drift score", physics.state.driftScore > 0)
    }

    @Test
    fun `petrol bay refuels car and resetToNearestRoad recovers off-road car`() {
        val physics = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8)
        val zone = CityWorldLayout.fuelZones.first()
        physics.reset(spawnX = zone.x, spawnZ = zone.z, yawDeg = 0f)
        // Burn fuel away first
        physics.reset(spawnX = -2.2f, spawnZ = 0f, yawDeg = 0f)
        repeat(300) {
            physics.step(1f / 60f, DrivingInputState(throttle = 1f, nitro = true))
        }
        val burnedFuel = physics.state.fuelPercent
        assertTrue("Fuel should decrease during driving", burnedFuel < 100f)

        // Move into petrol bay and confirm refuel flag
        physics.reset(spawnX = zone.x, spawnZ = zone.z, yawDeg = 0f)
        physics.step(1f / 60f, DrivingInputState())
        assertTrue("Car in petrol bay should report isRefueling", physics.state.isRefueling)

        // Off-road recovery
        physics.reset(spawnX = 27f, spawnZ = 27f, yawDeg = 135f)
        physics.resetToNearestRoad()
        assertTrue(
            "Reset should snap vehicle onto a road axis",
            kotlin.math.abs(physics.state.x) < 46f && kotlin.math.abs(physics.state.z) < 46f
        )
        assertEquals(0f, physics.state.speedKmh, 0.01f)
    }

    @Test
    fun `mission manager tracks checkpoints, drift gate, and timeout failure`() {
        val manager = MissionManager()
        val sprint = MissionCatalog.byId("boulevard_sprint")
        manager.startMission(sprint)

        for (cp in sprint.checkpoints) {
            manager.update(1.0f, cp.x, cp.z, 0f, 0)
        }
        assertTrue("Clearing all checkpoints should complete sprint", manager.state.completed)

        // Timeout check
        manager.startMission(sprint)
        manager.update(sprint.timeLimitSec + 1f, sprint.spawnX, sprint.spawnZ, 0f, 0)
        assertTrue("Exceeding time limit should fail mission", manager.state.failed)

        // Drift mission score gate check
        val driftMission = MissionCatalog.byId("intersection_drift_showdown")
        manager.startMission(driftMission)
        driftMission.checkpoints.dropLast(1).forEach { cp ->
            manager.update(1.0f, cp.x, cp.z, 0f, 100)
        }
        val last = driftMission.checkpoints.last()
        manager.update(1.0f, last.x, last.z, 0f, 100)
        assertFalse("Should not complete drift mission below target score", manager.state.completed)

        manager.update(1.0f, last.x, last.z, 0f, driftMission.targetScore)
        assertTrue("Should complete drift mission once score reaches target", manager.state.completed)
    }

    @Test
    fun `traffic and pedestrian simulation stay bounded and yield near player`() {
        val sim = TrafficAndPedestrianSim()
        sim.reset(includeRivalRacers = true)
        assertEquals(4, sim.trafficAgents.size)
        assertEquals(CityWorldLayout.pedestrianRoutes.size, sim.pedestrianAgents.size)

        repeat(120) {
            sim.step(1f / 30f, playerX = 0f, playerZ = 0f)
        }
        assertTrue(
            sim.trafficAgents.all {
                kotlin.math.abs(it.x) <= CityWorldLayout.WORLD_LIMIT &&
                    kotlin.math.abs(it.z) <= CityWorldLayout.WORLD_LIMIT
            }
        )
        assertTrue(
            sim.pedestrianAgents.all {
                kotlin.math.abs(it.x) <= CityWorldLayout.WORLD_LIMIT &&
                    kotlin.math.abs(it.z) <= CityWorldLayout.WORLD_LIMIT
            }
        )
        assertTrue(WorldEnvironmentManager.LEFT_HAND_LANE_OFFSET_METERS < 0f)
        assertEquals(3, VehicleCatalog.all.size)
        assertEquals(5, MissionCatalog.missions.size)
    }

    @Test
    fun `wheel pose calculator anchors procedural wheels across rotated chassis`() {
        val daladala = VehicleCatalog.METRO_ANGKOT_GT
        val layout = daladala.measuredWheelLayout!!
        val chassis = com.example.game.physics.VehiclePhysicsState(
            x = 12.5f,
            z = -18.0f,
            yawDeg = 37f,
            wheelSpinRad = 1.25f,
            steerVisualDeg = -18f
        )

        val poses = com.example.game.vehicle.WheelPoseCalculator.computeWheelPoses(chassis, daladala, layout)
        assertEquals(4, poses.size)

        val front = poses.filter { it.isFront }
        val rear = poses.filterNot { it.isFront }
        assertEquals(2, front.size)
        assertEquals(2, rear.size)

        front.forEach { w ->
            assertEquals(chassis.yawDeg + chassis.steerVisualDeg, w.yawDeg, 0.001f)
            val dist = kotlin.math.hypot(w.x - chassis.x, w.z - chassis.z)
            val expectedDist = kotlin.math.hypot(layout.trackHalfX * daladala.modelScale, layout.frontZ * daladala.modelScale)
            assertEquals(expectedDist, dist, 0.01f)
            assertEquals(daladala.pivotOffsetY + layout.centerY * daladala.modelScale, w.y, 0.001f)
        }
        rear.forEach { w ->
            assertEquals(chassis.yawDeg, w.yawDeg, 0.001f)
            val dist = kotlin.math.hypot(w.x - chassis.x, w.z - chassis.z)
            val expectedDist = kotlin.math.hypot(layout.trackHalfX * daladala.modelScale, layout.rearZ * daladala.modelScale)
            assertEquals(expectedDist, dist, 0.01f)
        }
    }

    @Test
    fun `character exit and entry obey speed and proximity limits`() {
        val physics = ArcadeVehiclePhysics(VehicleCatalog.APEX_GT_R8)
        physics.reset(spawnX = 2.2f, spawnZ = -18f, yawDeg = 0f)

        // Accelerate above 5 km/h -> exit must be blocked
        repeat(45) {
            physics.step(1f / 60f, DrivingInputState(throttle = 1f))
        }
        assertTrue(physics.state.speedKmh > 5f)
        assertFalse("Should not exit moving car", physics.exitVehicle())

        // Reset stationary -> exit succeeds
        physics.reset(spawnX = 2.2f, spawnZ = -18f, yawDeg = 0f)
        assertTrue("Should exit stationary car", physics.exitVehicle())
        assertTrue(physics.state.isOnFoot)
        assertTrue(physics.state.isNearParkedVehicle)

        // Walk straight forward out of 4.8m re-entry radius
        repeat(120) {
            physics.step(1f / 30f, DrivingInputState(throttle = 1f, nitro = true))
        }
        assertFalse("Should not be near car after walking away", physics.state.isNearParkedVehicle)
        assertFalse("Should not enter car from > 4.8m away", physics.enterVehicle())

        // Walk backward toward car until back within re-entry radius
        repeat(120) {
            physics.step(1f / 30f, DrivingInputState(brake = 1f))
        }
        if (physics.state.isNearParkedVehicle) {
            assertTrue("Should re-enter once near vehicle", physics.enterVehicle())
            assertFalse(physics.state.isOnFoot)
        }
    }

    @Test
    fun `input controller clamps out of range values and resets cleanly`() {
        val controller = com.example.game.controls.InputController()
        controller.update(throttle = 2.5f, brake = -0.4f, steer = -3.0f, handbrake = true, nitro = true)
        assertEquals(1.0f, controller.currentInput.throttle, 0.001f)
        assertEquals(0.0f, controller.currentInput.brake, 0.001f)
        assertEquals(-1.0f, controller.currentInput.steer, 0.001f)
        assertTrue(controller.currentInput.handbrake)
        assertTrue(controller.currentInput.nitro)

        controller.reset()
        assertEquals(0f, controller.currentInput.throttle, 0.001f)
        assertEquals(0f, controller.currentInput.brake, 0.001f)
        assertEquals(0f, controller.currentInput.steer, 0.001f)
        assertFalse(controller.currentInput.handbrake)
        assertFalse(controller.currentInput.nitro)
    }

    @Test
    fun `roadside signs use isolated prefixes and left hand inner loop starts on left lane`() {
        assertTrue(CityWorldLayout.trafficSigns.isNotEmpty())
        assertTrue(CityWorldLayout.trafficSigns.all { !it.signNodePrefix.isNullOrBlank() })
        assertEquals(2.2f, CityWorldLayout.leftHandInnerLoop.first().x, 0.01f)
    }
}
