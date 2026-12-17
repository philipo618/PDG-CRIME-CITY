package com.example.game.rendering

import android.opengl.Matrix
import android.util.Log
import com.example.data.local.GraphicsQuality
import com.example.data.local.TimeOfDay
import com.example.game.missions.MissionProgress
import com.example.game.missions.MissionType
import com.example.game.missions.StoryObjectiveType
import com.example.game.physics.VehiclePhysicsState
import com.example.game.police.PolicePursuitManager
import com.example.game.police.PolicePursuitState
import com.example.game.scene.SceneGraphManager
import com.example.game.vehicle.CharacterMaterialStyler
import com.example.game.vehicle.CharacterOutfit
import com.example.game.vehicle.PaintColorOption
import com.example.game.vehicle.PaintFinish
import com.example.game.vehicle.VehicleLampPods
import com.example.game.vehicle.VehicleSpec
import com.example.game.world.ArchitecturalBuildingPlacement
import com.example.game.world.CityWorldLayout
import com.example.game.world.PedestrianAgentState
import com.example.game.world.SurfacePatchPlacement
import com.example.game.world.TrafficAgentState
import com.example.game.world.TrafficSignalPhase
import com.example.game.world.WorldPoiType
import com.example.game.world.WorldPropPlacement
import com.example.utils.CityArchitectureGlbBuilder
import com.example.utils.GlbProceduralGeometry
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.nio.ByteBuffer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class MountedPedestrianAsset(
    val agentId: String,
    val asset: FilamentAsset,
    val usedFallback: Boolean
)

class DrivingWorldScene(
    private val loader: GlbAssetLoader,
    private val sceneGraph: SceneGraphManager,
    private val engine: Engine
) {
    companion object {
        private const val TAG = "PDG_WORLD"
    }

    private val singleAssets = mutableListOf<FilamentAsset>()
    private val instancedAssets = mutableListOf<InstancedGlbResult>()
    private val architecturalAssets = mutableListOf<FilamentAsset>()
    private val playerAttachments = mutableListOf<FilamentAsset>()
    private val trafficRoofOverlays = mutableMapOf<String, FilamentAsset>()
    private val policeAssets = mutableListOf<FilamentAsset>()
    private val policeLightbars = mutableListOf<FilamentAsset>()
    private var streetLightInstancedAsset: FilamentAsset? = null
    private var trafficLightInstancedAsset: FilamentAsset? = null
    private var lastSignalPhase: TrafficSignalPhase? = null
    private var currentTimeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT

    val tireEffectsPool = TireEffectsPool(loader, sceneGraph)

    var playerAsset: FilamentAsset? = null
        private set

    var playerCharacterAsset: FilamentAsset? = null
        private set

    private var playerVehicleShadowAsset: FilamentAsset? = null
    private var playerCharacterShadowAsset: FilamentAsset? = null
    private var trafficShadowInstanced: InstancedGlbResult? = null
    private var policeShadowInstanced: InstancedGlbResult? = null
    private var tanzaniaBadgeAsset: FilamentAsset? = null
    private var checkpointBeacon: FilamentAsset? = null
    private var storyContactNpcAsset: FilamentAsset? = null
    private var storyPickupAsset: FilamentAsset? = null
    private var storyVehicleAsset: FilamentAsset? = null

    private val trafficAssets = mutableMapOf<String, FilamentAsset>()
    private val pedestrianAssets = mutableListOf<MountedPedestrianAsset>()
    private val failedAssetPaths = mutableSetOf<String>()
    private var activeCharacterOutfit: CharacterOutfit = CharacterOutfit.TANZANIA_PRIDE

    var pedestrianFallbackTriggered: Boolean = false
        private set

    suspend fun mountCityAndActors(
        quality: GraphicsQuality,
        playerSpec: VehicleSpec,
        characterOutfit: CharacterOutfit,
        trafficAgents: List<TrafficAgentState>,
        pedestrians: List<PedestrianAgentState>,
        initialTimeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT,
        onPlayerLoaded: (FilamentAsset, List<FilamentAsset>, FilamentAsset?, VehicleLampPods) -> Unit
    ) = coroutineScope {
        activeCharacterOutfit = characterOutfit
        currentTimeOfDay = initialTimeOfDay
        val uniquePaths = buildSet {
            add("game/models/04_INTERSECTIONS/road-intersection-4way.glb")
            add("game/models/03_ROADS/road-segment.glb")
            add("game/models/05_BUILDINGS/small-retail-shop-building.glb")
            add("game/models/13_PETROL_STATION/petrol-station.glb")
            add("game/models/08_BUS_STOPS/bus-stop-shelter.glb")
            add("game/models/09_TREES/palm-tree.glb")
            add("game/models/07_STREET_LIGHTS/street-light.glb")
            add("game/models/06_TRAFFIC_LIGHTS/traffic-light.glb")
            add("game/models/14_ROAD_SIGNS/traffic-sign-set.glb")
            add("game/models/02_CHARACTERS/casual-man.glb")
            add("game/models/11_SECOND_VEHICLE/black-suv.glb")
            add(playerSpec.assetRelativePath)
            trafficAgents.forEach { add(it.assetPath) }
            pedestrians.forEach {
                add(it.route.relativePath)
                add(it.route.fallbackPath)
            }
        }

        val buffersDeferred = uniquePaths.associateWith { path ->
            async { loader.readAssetBytesAsync(path).getOrNull() }
        }
        val buffers: Map<String, ByteBuffer> = buffersDeferred.mapValuesNotNull { (_, d) -> d.await() }

        // 1. Matte Tanzanian ground slab + Beachfront coastal sand + Indian Ocean water horizon
        loader.createAndUploadAsset(
            GlbProceduralGeometry.buildGroundPlaneGlb(halfSize = 136f, r = 0.14f, g = 0.16f, b = 0.15f),
            castShadows = false,
            receiveShadows = true,
            debugName = "ground_plane"
        ).getOrNull()?.let { ground ->
            singleAssets.add(ground)
            sceneGraph.attachAsset(ground)
        }

        loader.createAndUploadAsset(
            CityArchitectureGlbBuilder.buildBeachSandStripGlb(),
            castShadows = false,
            receiveShadows = true,
            debugName = "coco_beach_sand"
        ).getOrNull()?.let { sand ->
            singleAssets.add(sand)
            sceneGraph.attachAsset(sand)
            sceneGraph.setTransform(sand.root, -96.5f, -0.02f, 0f)
        }

        loader.createAndUploadAsset(
            CityArchitectureGlbBuilder.buildOceanWaterGlb(),
            castShadows = false,
            receiveShadows = false,
            debugName = "indian_ocean_water"
        ).getOrNull()?.let { ocean ->
            singleAssets.add(ocean)
            sceneGraph.attachAsset(ocean)
            sceneGraph.setTransform(ocean.root, -148f, -0.04f, 0f)
        }

        // 1b. Raised block sidewalk plinths, marked parking lots, and SE Airport tarmac strips
        mountSurfacePatchGroup(
            placements = CityWorldLayout.blockSidewalks,
            buffer = CityArchitectureGlbBuilder.buildBlockSidewalkPlinthGlb(),
            yOffset = 0f,
            debugName = "block_sidewalks"
        )
        mountSurfacePatchGroup(
            placements = CityWorldLayout.parkingLots,
            buffer = CityArchitectureGlbBuilder.buildParkingLotSurfaceGlb(),
            yOffset = 0f,
            debugName = "parking_lots"
        )
        mountSurfacePatchGroup(
            placements = CityWorldLayout.airportRunways,
            buffer = CityArchitectureGlbBuilder.buildAirportRunwayGlb(),
            yOffset = 0f,
            debugName = "airport_runways"
        )

        // 2. Modular 5x5 roads & intersections
        mountPropGroup(CityWorldLayout.intersections, buffers, castShadows = false, receiveShadows = true, quality = quality)
        mountPropGroup(CityWorldLayout.roadSegments, buffers, castShadows = false, receiveShadows = true, quality = quality)

        // 3. Dense city skyline, mid-rises, apartments, malls, supermarkets, warehouses, hotels & retail shops
        val buildingCast = quality != GraphicsQuality.LOW
        mountArchitecturalBuildings(
            placements = CityWorldLayout.architecturalBuildings,
            castShadows = buildingCast,
            quality = quality
        )
        mountTintedBuildings(
            placements = CityWorldLayout.buildings,
            buffers = buffers,
            castShadows = buildingCast,
            quality = quality
        )
        mountPropGroup(CityWorldLayout.busStops, buffers, castShadows = buildingCast, receiveShadows = true, quality = quality)
        mountPropGroup(CityWorldLayout.palmTrees, buffers, castShadows = buildingCast, receiveShadows = false, quality = quality)
        mountSurfacePatchGroup(
            placements = CityWorldLayout.shadeTrees,
            buffer = CityArchitectureGlbBuilder.buildUrbanShadeTreeGlb(),
            yOffset = 0.08f,
            castShadows = buildingCast,
            debugName = "urban_shade_trees"
        )
        streetLightInstancedAsset = mountPropGroup(
            CityWorldLayout.streetLights,
            buffers,
            castShadows = false,
            receiveShadows = false,
            quality = quality
        )
        trafficLightInstancedAsset = mountPropGroup(
            CityWorldLayout.trafficLights,
            buffers,
            castShadows = false,
            receiveShadows = false,
            quality = quality
        )
        if (quality != GraphicsQuality.LOW) {
            mountIsolatedTrafficSigns(CityWorldLayout.trafficSigns, buffers)
        }

        // 3b. Perimeter concrete Jersey barriers around 5x5 district bounds
        mountPerimeterBarriers()

        // 4. Fuel pads & color-coded City POI Landmark Beacons (Safe House, Garage, Weapon Shop, Gym, Stores, Police HQ)
        CityWorldLayout.fuelZones.forEachIndexed { idx, zone ->
            loader.createAndUploadAsset(
                GlbProceduralGeometry.buildBeaconCylinderGlb(
                    radius = zone.radius * 0.65f,
                    height = 0.22f,
                    r = 0.06f,
                    g = 0.85f,
                    b = 0.50f,
                    a = 0.36f,
                    includeTopCap = true
                ),
                debugName = "fuel_pad_$idx"
            ).getOrNull()?.let { pad ->
                singleAssets.add(pad)
                sceneGraph.attachAsset(pad)
                sceneGraph.setTransform(pad.root, zone.x, 0.03f, zone.z)
            }
        }
        CityWorldLayout.worldPois
            .filter { it.showBeacon && it.type != WorldPoiType.GAS_STATION }
            .forEach { poi ->
                loader.createAndUploadAsset(
                    GlbProceduralGeometry.buildLandmarkBeaconGlb(
                        r = poi.type.r,
                        g = poi.type.g,
                        b = poi.type.b,
                        radius = 1.45f,
                        height = 9.0f
                    ),
                    debugName = "poi_beacon_${poi.id}"
                ).getOrNull()?.let { beacon ->
                    singleAssets.add(beacon)
                    sceneGraph.attachAsset(beacon)
                    sceneGraph.setTransform(beacon.root, poi.x, 0.04f, poi.z)
                }
            }

        // 5. Glowing Cyan Active Objective / Waypoint Beacon
        loader.createAndUploadAsset(
            GlbProceduralGeometry.buildBeaconCylinderGlb(
                radius = 4.4f,
                height = 3.2f,
                r = 0.0f,
                g = 0.90f,
                b = 1.0f,
                a = 0.34f,
                includeTopCap = false
            ),
            debugName = "checkpoint_beacon"
        ).getOrNull()?.let { beacon ->
            checkpointBeacon = beacon
            sceneGraph.attachAsset(beacon)
            sceneGraph.setTransform(beacon.root, 0f, -40f, 0f)
        }

        // 6. Pooled skid marks, tire/dust/damage smoke & collision impact sparks
        tireEffectsPool.initPool()

        // 7. Player Vehicle + procedural wheel rims / Daladala overlay / dynamic lamp pods + grounded contact shadow
        buffers[playerSpec.assetRelativePath]?.let { buf ->
            loader.createAndUploadAsset(
                buf,
                castShadows = true,
                receiveShadows = true,
                debugName = playerSpec.id
            ).getOrNull()?.let { asset ->
                playerAsset = asset
                sceneGraph.attachAsset(asset)
                val (wheels, roofSign, lamps) = buildPlayerVehicleAttachments(playerSpec)
                onPlayerLoaded(asset, wheels, roofSign, lamps)
            }
        }
        loader.createAndUploadAsset(
            CityArchitectureGlbBuilder.buildContactShadowGlb(
                halfW = playerSpec.halfWidth * 1.08f,
                halfD = playerSpec.halfLength * 1.04f,
                alpha = 0.48f
            ),
            castShadows = false,
            receiveShadows = false,
            debugName = "player_vehicle_shadow"
        ).getOrNull()?.let { shadow ->
            playerVehicleShadowAsset = shadow
            sceneGraph.attachAsset(shadow)
            sceneGraph.setTransform(shadow.root, 0f, -40f, 0f)
        }

        // 8. Player On-Foot Character (casual-man.glb + Tanzanian outfit + chest emblem + contact shadow)
        buffers["game/models/02_CHARACTERS/casual-man.glb"]?.let { buf ->
            loader.createAndUploadAsset(
                buf,
                castShadows = buildingCast,
                receiveShadows = false,
                debugName = "player_character"
            ).getOrNull()?.let { charAsset ->
                playerCharacterAsset = charAsset
                CharacterMaterialStyler.applyOutfit(charAsset, activeCharacterOutfit)
                sceneGraph.attachAsset(charAsset)
                sceneGraph.setTransform(charAsset.root, 0f, -40f, 0f)
            }
            loader.createAndUploadAsset(
                CityArchitectureGlbBuilder.buildContactShadowGlb(halfW = 0.45f, halfD = 0.45f, alpha = 0.42f),
                castShadows = false,
                receiveShadows = false,
                debugName = "player_char_shadow"
            ).getOrNull()?.let { cShadow ->
                playerCharacterShadowAsset = cShadow
                sceneGraph.attachAsset(cShadow)
                sceneGraph.setTransform(cShadow.root, 0f, -40f, 0f)
            }
            loader.createAndUploadAsset(
                GlbProceduralGeometry.buildTanzaniaBadgeGlb(),
                castShadows = false,
                receiveShadows = false,
                debugName = "tanzania_chest_badge"
            ).getOrNull()?.let { badge ->
                tanzaniaBadgeAsset = badge
                sceneGraph.attachAsset(badge)
                sceneGraph.setTransform(badge.root, 0f, -40f, 0f)
            }

            // Story Contact NPC (reused for TALK_TO_NPC steps)
            loader.createAndUploadAsset(
                buf.duplicate(),
                castShadows = buildingCast,
                receiveShadows = false,
                debugName = "story_contact_npc"
            ).getOrNull()?.let { npc ->
                storyContactNpcAsset = npc
                CharacterMaterialStyler.applyNpcVariant(npc, "contact_broker")
                sceneGraph.attachAsset(npc)
                sceneGraph.setTransform(npc.root, 0f, -40f, 0f)
            }
        }

        // 8b. Story Briefcase Pickup & Story Target/Convoy Vehicle
        loader.createAndUploadAsset(
            GlbProceduralGeometry.buildBriefcasePickupGlb(),
            castShadows = false,
            receiveShadows = false,
            debugName = "story_pickup_briefcase"
        ).getOrNull()?.let { crate ->
            storyPickupAsset = crate
            sceneGraph.attachAsset(crate)
            sceneGraph.setTransform(crate.root, 0f, -40f, 0f)
        }

        buffers["game/models/11_SECOND_VEHICLE/black-suv.glb"]?.let { suvBuf ->
            loader.createAndUploadAsset(
                suvBuf.duplicate(),
                castShadows = buildingCast,
                receiveShadows = true,
                debugName = "story_target_vehicle"
            ).getOrNull()?.let { sv ->
                storyVehicleAsset = sv
                VehicleMaterialStyler.applyProceduralAccessoryPaint(
                    sv,
                    PaintColorOption("syndicate_gold", "Gold", "Dhahabu", 0.94f, 0.72f, 0.12f),
                    PaintFinish.METALLIC
                )
                sceneGraph.attachAsset(sv)
                sceneGraph.setTransform(sv.root, 0f, -40f, 0f, scale = 2.35f)
            }

            // 8c. Police Interceptor Pool (black-suv + flashing red/blue lightbars + contact shadows)
            val darkPolice = PaintColorOption("police_navy", "Police", "Polisi", 0.08f, 0.12f, 0.24f)
            repeat(PolicePursuitManager.MAX_UNITS) { idx ->
                loader.createAndUploadAsset(
                    suvBuf.duplicate(),
                    castShadows = buildingCast,
                    receiveShadows = true,
                    debugName = "police_suv_$idx"
                ).getOrNull()?.let { pAsset ->
                    policeAssets.add(pAsset)
                    VehicleMaterialStyler.applyProceduralAccessoryPaint(pAsset, darkPolice, PaintFinish.GLOSS)
                    sceneGraph.attachAsset(pAsset)
                    sceneGraph.setTransform(pAsset.root, 0f, -40f, 0f, scale = 2.3f)

                    loader.createAndUploadAsset(
                        GlbProceduralGeometry.buildPoliceLightbarGlb(),
                        castShadows = false,
                        receiveShadows = false,
                        debugName = "police_bar_$idx"
                    ).getOrNull()?.let { bar ->
                        policeLightbars.add(bar)
                        sceneGraph.attachAsset(bar)
                        sceneGraph.setTransform(bar.root, 0f, -40f, 0f)
                    }
                }
            }
            policeShadowInstanced = loader.createInstancedAsset(
                CityArchitectureGlbBuilder.buildContactShadowGlb(1.15f, 2.25f, 0.44f),
                count = PolicePursuitManager.MAX_UNITS,
                castShadows = false,
                receiveShadows = false,
                debugName = "police_shadows"
            ).getOrNull()?.also { res ->
                sceneGraph.attachInstancedAsset(res.asset, res.instances)
                res.instances.forEach { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
            }
        }

        // 9. AI Traffic Vehicles (+ varied PBR colors, Daladala roof route board, & instanced contact shadows)
        trafficAgents.forEach { agent ->
            buffers[agent.assetPath]?.let { buf ->
                loader.createAndUploadAsset(
                    buf,
                    castShadows = buildingCast,
                    receiveShadows = true,
                    debugName = agent.id
                ).getOrNull()?.let { asset ->
                    trafficAssets[agent.id] = asset
                    sceneGraph.attachAsset(asset)
                    sceneGraph.setTransform(asset.root, agent.x, agent.y, agent.z, agent.yawDeg, scale = agent.scale)
                    VehicleMaterialStyler.applyAiTrafficVariation(asset, agent.id)

                    if (agent.assetPath.contains("angkot-minivan")) {
                        loader.createAndUploadAsset(
                            GlbProceduralGeometry.buildDaladalaSignboardGlb(),
                            debugName = "${agent.id}_daladala_sign"
                        ).getOrNull()?.let { roofSign ->
                            trafficRoofOverlays[agent.id] = roofSign
                            sceneGraph.attachAsset(roofSign)
                        }
                    }
                }
            }
        }
        if (trafficAgents.isNotEmpty()) {
            trafficShadowInstanced = loader.createInstancedAsset(
                CityArchitectureGlbBuilder.buildContactShadowGlb(1.10f, 2.15f, 0.42f),
                count = trafficAgents.size,
                castShadows = false,
                receiveShadows = false,
                debugName = "traffic_shadows"
            ).getOrNull()?.also { res ->
                sceneGraph.attachInstancedAsset(res.asset, res.instances)
                res.instances.forEach { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
            }
        }

        // 10. Sidewalk Pedestrians
        pedestrians.forEach { ped ->
            var usedFallback = false
            var pedAsset: FilamentAsset? = null

            if (!failedAssetPaths.contains(ped.route.relativePath)) {
                pedAsset = buffers[ped.route.relativePath]?.let { buf ->
                    loader.createAndUploadAsset(
                        buf,
                        castShadows = false,
                        receiveShadows = false,
                        debugName = ped.route.relativePath
                    ).getOrNull()
                }
                if (pedAsset == null) {
                    failedAssetPaths.add(ped.route.relativePath)
                    Log.w(
                        TAG,
                        "Pedestrian GLB failed decoder (${ped.route.relativePath}); caching failure & falling back to ${ped.route.fallbackPath}"
                    )
                }
            }

            if (pedAsset == null) {
                usedFallback = true
                pedestrianFallbackTriggered = true
                pedAsset = buffers[ped.route.fallbackPath]?.let { fbBuf ->
                    loader.createAndUploadAsset(
                        fbBuf,
                        castShadows = false,
                        receiveShadows = false,
                        debugName = "${ped.id}_fallback"
                    ).getOrNull()
                }
            }

            if (pedAsset != null) {
                pedestrianAssets.add(MountedPedestrianAsset(ped.id, pedAsset, usedFallback))
                sceneGraph.attachAsset(pedAsset)
                sceneGraph.setTransform(pedAsset.root, ped.x, 0.05f, ped.z + ped.avoidShiftZ, ped.yawDeg, scale = ped.route.scale)
            }
        }

        applyTimeOfDay(initialTimeOfDay)
    }

    fun applyTimeOfDay(timeOfDay: TimeOfDay) {
        currentTimeOfDay = timeOfDay
        VehicleMaterialStyler.updateCityArchitectureLighting(architecturalAssets, timeOfDay)
        streetLightInstancedAsset?.let { sl ->
            VehicleMaterialStyler.updateStreetLightsGlow(sl, timeOfDay)
        }
    }

    fun applyCharacterOutfit(outfit: CharacterOutfit) {
        activeCharacterOutfit = outfit
        playerCharacterAsset?.let { CharacterMaterialStyler.applyOutfit(it, outfit) }
    }

    private fun mountSurfacePatchGroup(
        placements: List<SurfacePatchPlacement>,
        buffer: ByteBuffer,
        yOffset: Float,
        castShadows: Boolean = false,
        debugName: String
    ) {
        if (placements.isEmpty()) return
        loader.createInstancedAsset(
            buffer = buffer,
            count = placements.size,
            castShadows = castShadows,
            receiveShadows = true,
            debugName = debugName
        ).getOrNull()?.let { result ->
            instancedAssets.add(result)
            sceneGraph.attachInstancedAsset(result.asset, result.instances)
            result.instances.forEachIndexed { idx, inst ->
                val p = placements[idx]
                sceneGraph.setTransform(inst.root, p.x, yOffset, p.z, yawDeg = p.yawDeg, scale = p.scale)
            }
        }
    }

    private fun mountArchitecturalBuildings(
        placements: List<ArchitecturalBuildingPlacement>,
        castShadows: Boolean,
        quality: GraphicsQuality
    ) {
        val filtered = if (quality == GraphicsQuality.LOW) {
            placements.filterNot { it.isLowDetailOptional }
        } else {
            placements
        }
        filtered.groupBy { it.archetype to (it.variant % 4) }.forEach { (key, group) ->
            val (archetype, variant) = key
            val glb = CityArchitectureGlbBuilder.buildArchetypeGlb(archetype, variant)
            loader.createInstancedAsset(
                buffer = glb,
                count = group.size,
                castShadows = castShadows,
                receiveShadows = true,
                debugName = "${archetype.id}_v$variant"
            ).getOrNull()?.let { result ->
                instancedAssets.add(result)
                architecturalAssets.add(result.asset)
                sceneGraph.attachInstancedAsset(result.asset, result.instances)
                result.instances.forEachIndexed { idx, inst ->
                    val b = group[idx]
                    sceneGraph.setTransform(
                        entity = inst.root,
                        x = b.x,
                        y = 0.14f,
                        z = b.z,
                        yawDeg = b.yawDeg,
                        scale = b.scale
                    )
                }
            }
        }
    }

    private fun mountTintedBuildings(
        placements: List<WorldPropPlacement>,
        buffers: Map<String, ByteBuffer>,
        castShadows: Boolean,
        quality: GraphicsQuality
    ) {
        val active = if (quality == GraphicsQuality.LOW) {
            placements.filterNot { it.isLowDetailOptional }
        } else {
            placements
        }
        active.groupBy { p ->
            Triple(p.relativePath, p.tintR ?: -1f, (p.tintG ?: -1f) * 100f + (p.tintB ?: -1f))
        }.forEach { (key, group) ->
            val buf = buffers[key.first] ?: return@forEach
            loader.createInstancedAsset(
                buffer = buf,
                count = group.size,
                castShadows = castShadows,
                receiveShadows = true,
                debugName = "${key.first}_tinted"
            ).getOrNull()?.let { result ->
                instancedAssets.add(result)
                sceneGraph.attachInstancedAsset(result.asset, result.instances)
                val first = group.first()
                if (first.tintR != null && first.tintG != null && first.tintB != null) {
                    VehicleMaterialStyler.applyBuildingTint(result.asset, first.tintR, first.tintG, first.tintB)
                }
                result.instances.forEachIndexed { idx, inst ->
                    val p = group[idx]
                    sceneGraph.setTransform(
                        entity = inst.root,
                        x = p.x,
                        y = p.y,
                        z = p.z,
                        yawDeg = p.yawDeg,
                        scale = p.scale
                    )
                }
            }
        }
    }

    private fun mountPerimeterBarriers() {
        val placements = CityWorldLayout.perimeterBarriers
        if (placements.isEmpty()) return
        val barrierBuf = GlbProceduralGeometry.buildConcreteBarrierGlb()
        loader.createInstancedAsset(
            buffer = barrierBuf,
            count = placements.size,
            castShadows = false,
            receiveShadows = true,
            debugName = "perimeter_barriers"
        ).getOrNull()?.let { result ->
            instancedAssets.add(result)
            sceneGraph.attachInstancedAsset(result.asset, result.instances)
            result.instances.forEachIndexed { idx, inst ->
                val p = placements[idx]
                sceneGraph.setTransform(inst.root, p.x, 0f, p.z, yawDeg = p.yawDeg, scale = 1f)
            }
        }
    }

    private fun buildPlayerVehicleAttachments(
        spec: VehicleSpec
    ): Triple<List<FilamentAsset>, FilamentAsset?, VehicleLampPods> {
        playerAttachments.forEach {
            sceneGraph.detachAsset(it)
            loader.destroyAsset(it)
        }
        playerAttachments.clear()

        val wheels = if (!spec.hasRiggedWheels && spec.measuredWheelLayout != null) {
            val layout = spec.measuredWheelLayout
            val wheelBuf = GlbProceduralGeometry.buildWheelDiscGlb(
                radius = layout.wheelRadius,
                width = layout.wheelThickness
            )
            (0 until 4).mapNotNull { idx ->
                loader.createAndUploadAsset(wheelBuf, castShadows = false, receiveShadows = false, debugName = "wheel_cap_$idx")
                    .getOrNull()?.also {
                        playerAttachments.add(it)
                        sceneGraph.attachAsset(it)
                    }
            }
        } else emptyList()

        val roofSign = if (spec.isDaladalaLivery) {
            loader.createAndUploadAsset(
                GlbProceduralGeometry.buildDaladalaSignboardGlb(),
                castShadows = false,
                receiveShadows = false,
                debugName = "player_daladala_sign"
            ).getOrNull()?.also {
                playerAttachments.add(it)
                sceneGraph.attachAsset(it)
            }
        } else null

        fun attachPod(name: String, r: Float, g: Float, b: Float, hw: Float = 0.13f, hh: Float = 0.055f): FilamentAsset? {
            return loader.createAndUploadAsset(
                GlbProceduralGeometry.buildLampPodGlb(halfW = hw, halfH = hh, halfD = 0.05f, r = r, g = g, b = b, emissiveScale = 2.0f),
                castShadows = false,
                receiveShadows = false,
                debugName = name
            ).getOrNull()?.also {
                playerAttachments.add(it)
                sceneGraph.attachAsset(it)
                sceneGraph.setTransform(it.root, 0f, -45f, 0f)
            }
        }

        val lamps = VehicleLampPods(
            headLeft = attachPod("head_L", 1.0f, 0.96f, 0.86f, hw = 0.14f, hh = 0.06f),
            headRight = attachPod("head_R", 1.0f, 0.96f, 0.86f, hw = 0.14f, hh = 0.06f),
            brakeLeft = attachPod("brake_L", 0.98f, 0.10f, 0.10f, hw = 0.13f, hh = 0.055f),
            brakeRight = attachPod("brake_R", 0.98f, 0.10f, 0.10f, hw = 0.13f, hh = 0.055f),
            reverseLamp = attachPod("rev_L", 0.95f, 0.97f, 1.0f, hw = 0.10f, hh = 0.045f),
            indicatorLeft = attachPod("ind_L", 1.0f, 0.65f, 0.05f, hw = 0.09f, hh = 0.05f),
            indicatorRight = attachPod("ind_R", 1.0f, 0.65f, 0.05f, hw = 0.09f, hh = 0.05f)
        )

        return Triple(wheels, roofSign, lamps)
    }

    fun updateDynamicActors(
        dt: Float,
        missionProgress: MissionProgress,
        beaconSpinDeg: Float,
        trafficAgents: List<TrafficAgentState>,
        pedestrians: List<PedestrianAgentState>,
        policeState: PolicePursuitState,
        playerState: VehiclePhysicsState,
        playerSpec: VehicleSpec,
        signalPhase: TrafficSignalPhase,
        customWaypoint: Pair<Float, Float>? = null
    ) {
        if (lastSignalPhase != signalPhase) {
            lastSignalPhase = signalPhase
            trafficLightInstancedAsset?.let { asset ->
                VehicleMaterialStyler.updateTrafficSignalLens(asset, signalPhase)
            }
        }

        tireEffectsPool.update(dt, playerState, playerSpec)

        playerVehicleShadowAsset?.let { shadow ->
            sceneGraph.setTransform(
                entity = shadow.root,
                x = playerState.x,
                y = 0.02f,
                z = playerState.z,
                yawDeg = playerState.yawDeg,
                scale = 1.0f
            )
        }

        val mission = missionProgress.mission
        checkpointBeacon?.let { beacon ->
            val showStoryBeacon = mission.isStoryMission &&
                !missionProgress.completed &&
                !missionProgress.failed &&
                missionProgress.activeStepType != StoryObjectiveType.EVADE_POLICE &&
                missionProgress.activeStepType != StoryObjectiveType.MAKE_DECISION
            val showClassicBeacon = !mission.isStoryMission &&
                mission.type != MissionType.FREE_ROAM &&
                mission.checkpoints.getOrNull(missionProgress.checkpointIndex) != null

            when {
                showStoryBeacon -> {
                    sceneGraph.setTransform(
                        beacon.root,
                        missionProgress.activeTargetX,
                        0.04f,
                        missionProgress.activeTargetZ,
                        yawDeg = beaconSpinDeg
                    )
                }
                showClassicBeacon -> {
                    val cp = mission.checkpoints[missionProgress.checkpointIndex]
                    sceneGraph.setTransform(beacon.root, cp.x, 0.04f, cp.z, yawDeg = beaconSpinDeg)
                }
                customWaypoint != null -> {
                    sceneGraph.setTransform(beacon.root, customWaypoint.first, 0.04f, customWaypoint.second, yawDeg = beaconSpinDeg)
                }
                else -> {
                    sceneGraph.setTransform(beacon.root, 0f, -40f, 0f)
                }
            }
        }

        // Story Contact NPC, Pickup Briefcase & Target/Convoy Vehicle
        storyContactNpcAsset?.let { npc ->
            if (missionProgress.contactNpcActive && !missionProgress.completed) {
                val faceYaw = Math.toDegrees(
                    atan2(
                        (playerState.x - missionProgress.activeTargetX).toDouble(),
                        (playerState.z - missionProgress.activeTargetZ).toDouble()
                    )
                ).toFloat()
                sceneGraph.setTransform(npc.root, missionProgress.activeTargetX, 0.05f, missionProgress.activeTargetZ, yawDeg = faceYaw, scale = 1.0f)
                val anim = npc.instance.animator
                if (anim.animationCount > 0) {
                    val idx = (0 until anim.animationCount).firstOrNull { anim.getAnimationName(it).contains("idle", true) } ?: 0
                    val dur = anim.getAnimationDuration(idx).coerceAtLeast(0.5f)
                    anim.applyAnimation(idx, (beaconSpinDeg * 0.03f) % dur)
                    anim.updateBoneMatrices()
                }
            } else {
                sceneGraph.setTransform(npc.root, 0f, -40f, 0f)
            }
        }

        storyPickupAsset?.let { crate ->
            if (missionProgress.pickupCrateActive && !missionProgress.completed) {
                val bobY = 0.35f + sin(Math.toRadians((beaconSpinDeg * 3.0).toDouble())).toFloat() * 0.12f
                sceneGraph.setTransform(crate.root, missionProgress.activeTargetX, bobY, missionProgress.activeTargetZ, yawDeg = beaconSpinDeg * 2f, scale = 1.25f)
            } else {
                sceneGraph.setTransform(crate.root, 0f, -40f, 0f)
            }
        }

        storyVehicleAsset?.let { sv ->
            when {
                missionProgress.followVehicleActive && !missionProgress.completed -> {
                    sceneGraph.setTransform(
                        sv.root,
                        missionProgress.followTargetX,
                        0.98f,
                        missionProgress.followTargetZ,
                        yawDeg = missionProgress.followTargetYawDeg,
                        scale = 2.35f
                    )
                }
                missionProgress.targetVehicleActive && !missionProgress.completed -> {
                    sceneGraph.setTransform(
                        sv.root,
                        missionProgress.activeTargetX,
                        0.98f,
                        missionProgress.activeTargetZ,
                        yawDeg = 45f,
                        scale = 2.35f
                    )
                }
                else -> {
                    sceneGraph.setTransform(sv.root, 0f, -40f, 0f)
                }
            }
        }

        // Player Character + Tanzania Flag Chest Emblem + grounded shadow
        playerCharacterAsset?.let { charAsset ->
            if (!playerState.isOnFoot) {
                sceneGraph.setTransform(charAsset.root, 0f, -40f, 0f)
                tanzaniaBadgeAsset?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
                playerCharacterShadowAsset?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
            } else {
                val charScale = if (playerState.isCrouching) 0.78f else 1.0f
                sceneGraph.setTransform(
                    entity = charAsset.root,
                    x = playerState.charX,
                    y = playerState.charY,
                    z = playerState.charZ,
                    yawDeg = playerState.charYawDeg,
                    scale = charScale
                )
                playerCharacterShadowAsset?.let { cShadow ->
                    val jumpShrink = (1.0f - (playerState.charY - 0.05f).coerceAtLeast(0f) * 0.25f).coerceIn(0.45f, 1.0f)
                    sceneGraph.setTransform(
                        entity = cShadow.root,
                        x = playerState.charX,
                        y = 0.02f,
                        z = playerState.charZ,
                        yawDeg = playerState.charYawDeg,
                        scale = charScale * jumpShrink
                    )
                }
                tanzaniaBadgeAsset?.let { badge ->
                    if (activeCharacterOutfit.showsTanzaniaBadge) {
                        val yawRad = Math.toRadians(playerState.charYawDeg.toDouble()).toFloat()
                        val fwdOffset = 0.145f * charScale
                        val chestHeight = (if (playerState.isCrouching) 0.88f else 1.24f) + (playerState.charY - 0.05f)
                        sceneGraph.setTransform(
                            entity = badge.root,
                            x = playerState.charX + sin(yawRad) * fwdOffset,
                            y = chestHeight,
                            z = playerState.charZ + cos(yawRad) * fwdOffset,
                            yawDeg = playerState.charYawDeg,
                            scale = charScale
                        )
                    } else {
                        sceneGraph.setTransform(badge.root, 0f, -40f, 0f)
                    }
                }
                val animator = charAsset.instance.animator
                if (animator.animationCount > 0) {
                    val targetClip = when {
                        playerState.isJumping -> "run"
                        playerState.charSpeedMs > 3.2f -> "run"
                        playerState.charSpeedMs > 0.20f -> "walk"
                        else -> "idle"
                    }
                    val animIdx = (0 until animator.animationCount).firstOrNull { idx ->
                        animator.getAnimationName(idx).contains(targetClip, ignoreCase = true)
                    } ?: 0
                    val dur = animator.getAnimationDuration(animIdx).coerceAtLeast(0.5f)
                    val speedScale = when {
                        playerState.charSpeedMs > 3.2f -> (playerState.charSpeedMs / 6.2f).coerceIn(0.85f, 1.35f)
                        playerState.charSpeedMs > 0.20f -> (playerState.charSpeedMs / 2.8f).coerceIn(0.75f, 1.25f)
                        else -> 0.85f
                    }
                    animator.applyAnimation(animIdx, (playerState.charAnimTimeSec * speedScale) % dur)
                    animator.updateBoneMatrices()
                }
            }
        }

        // Police Pursuit Interceptors + Animated Flashing Red/Blue Lightbars + contact shadows
        for (i in policeAssets.indices) {
            val u = policeState.units.getOrNull(i)
            val pAsset = policeAssets[i]
            val barAsset = policeLightbars.getOrNull(i)
            val pShadow = policeShadowInstanced?.instances?.getOrNull(i)
            if (u != null && u.active) {
                sceneGraph.setTransform(
                    entity = pAsset.root,
                    x = u.x,
                    y = 0.98f,
                    z = u.z,
                    yawDeg = u.yawDeg,
                    scale = 2.3f
                )
                pShadow?.let { sh ->
                    sceneGraph.setTransform(sh.root, u.x, 0.02f, u.z, yawDeg = u.yawDeg, scale = 1.0f)
                }
                barAsset?.let { bar ->
                    val flashYaw = if (policeState.lightFlashRedSide) u.yawDeg else (u.yawDeg + 180f) % 360f
                    sceneGraph.setTransform(
                        entity = bar.root,
                        x = u.x,
                        y = 1.92f,
                        z = u.z,
                        yawDeg = flashYaw,
                        scale = 1.9f
                    )
                }
            } else {
                sceneGraph.setTransform(pAsset.root, 0f, -40f, 0f)
                pShadow?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
                barAsset?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
            }
        }

        // AI Traffic Vehicles + contact shadows
        trafficAgents.forEachIndexed { idx, agent ->
            trafficAssets[agent.id]?.let { asset ->
                sceneGraph.setTransform(
                    entity = asset.root,
                    x = agent.x,
                    y = agent.y,
                    z = agent.z,
                    yawDeg = agent.yawDeg,
                    scale = agent.scale
                )
            }
            trafficShadowInstanced?.instances?.getOrNull(idx)?.let { sh ->
                sceneGraph.setTransform(sh.root, agent.x, 0.02f, agent.z, yawDeg = agent.yawDeg, scale = 1.0f)
            }
            trafficRoofOverlays[agent.id]?.let { roof ->
                val yawRad = Math.toRadians(agent.yawDeg.toDouble()).toFloat()
                val fwd = 0.48f * agent.scale
                sceneGraph.setTransform(
                    entity = roof.root,
                    x = agent.x + sin(yawRad) * fwd,
                    y = agent.y + 0.49f * agent.scale,
                    z = agent.z + cos(yawRad) * fwd,
                    yawDeg = agent.yawDeg,
                    scale = agent.scale
                )
            }
        }

        // Sidewalk Pedestrians
        for (ped in pedestrians) {
            val mounted = pedestrianAssets.firstOrNull { it.agentId == ped.id } ?: continue
            sceneGraph.setTransform(
                entity = mounted.asset.root,
                x = ped.x,
                y = 0.05f,
                z = (ped.z + ped.avoidShiftZ).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT),
                yawDeg = ped.yawDeg,
                scale = ped.route.scale
            )
            val animator = mounted.asset.instance.animator
            if (animator.animationCount > 0) {
                val walkIdx = (0 until animator.animationCount).firstOrNull { idx ->
                    animator.getAnimationName(idx).contains("walk", ignoreCase = true)
                } ?: 0
                val dur = animator.getAnimationDuration(walkIdx).coerceAtLeast(0.6f)
                animator.applyAnimation(walkIdx, ped.animTimeSec % dur)
                animator.updateBoneMatrices()
            }
        }
    }

    private fun mountIsolatedTrafficSigns(
        signs: List<WorldPropPlacement>,
        buffers: Map<String, ByteBuffer>
    ) {
        val buf = buffers["game/models/14_ROAD_SIGNS/traffic-sign-set.glb"] ?: return
        val result = loader.createInstancedAsset(
            buffer = buf,
            count = signs.size,
            castShadows = false,
            receiveShadows = false,
            debugName = "traffic_signs"
        ).getOrNull() ?: return

        instancedAssets.add(result)
        sceneGraph.attachInstancedAsset(result.asset, result.instances)
        val tm = engine.transformManager

        result.instances.forEachIndexed { idx, instance ->
            val p = signs[idx]
            sceneGraph.setTransform(
                entity = instance.root,
                x = p.x,
                y = p.y,
                z = p.z,
                yawDeg = p.yawDeg,
                scale = p.scale
            )
            val keepPrefix = p.signNodePrefix
            if (keepPrefix != null) {
                hideAndCenterSignNodes(result.asset, instance, keepPrefix, p.signLocalOffsetX, tm)
            }
        }
    }

    private fun hideAndCenterSignNodes(
        asset: FilamentAsset,
        instance: FilamentInstance,
        keepPrefix: String,
        offsetX: Float,
        tm: com.google.android.filament.TransformManager
    ) {
        val entities = instance.entities
        for (entity in entities) {
            val name = asset.getName(entity) ?: continue
            if (!name.startsWith("traffic-sign-set_")) continue
            val inst = tm.getInstance(entity)
            if (inst == 0) continue

            val matches = name.startsWith("traffic-sign-set_${keepPrefix}")
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            if (matches) {
                Matrix.translateM(m, 0, offsetX, 0f, 0f)
            } else {
                Matrix.scaleM(m, 0, 0f, 0f, 0f)
            }
            tm.setTransform(inst, m)
        }
    }

    private fun mountPropGroup(
        placements: List<WorldPropPlacement>,
        buffers: Map<String, ByteBuffer>,
        castShadows: Boolean,
        receiveShadows: Boolean,
        quality: GraphicsQuality
    ): FilamentAsset? {
        var firstMounted: FilamentAsset? = null
        placements.groupBy { it.relativePath }.forEach { (path, group) ->
            val buf = buffers[path] ?: return@forEach
            val activePlacements = if (quality == GraphicsQuality.LOW) {
                group.filterNot { it.isLowDetailOptional }
            } else {
                group
            }
            if (activePlacements.isEmpty()) return@forEach

            loader.createInstancedAsset(
                buffer = buf,
                count = activePlacements.size,
                castShadows = castShadows,
                receiveShadows = receiveShadows,
                debugName = path
            ).getOrNull()?.let { result ->
                instancedAssets.add(result)
                if (firstMounted == null) firstMounted = result.asset
                sceneGraph.attachInstancedAsset(result.asset, result.instances)
                result.instances.forEachIndexed { idx, instance ->
                    val p = activePlacements[idx]
                    sceneGraph.setTransform(
                        entity = instance.root,
                        x = p.x,
                        y = p.y,
                        z = p.z,
                        yawDeg = p.yawDeg,
                        scale = p.scale
                    )
                }
            }
        }
        return firstMounted
    }

    fun release() {
        tireEffectsPool.release()

        checkpointBeacon?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        checkpointBeacon = null

        playerVehicleShadowAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerVehicleShadowAsset = null

        playerCharacterShadowAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerCharacterShadowAsset = null

        trafficShadowInstanced?.let {
            sceneGraph.detachInstancedAsset(it.asset, it.instances)
            loader.destroyAsset(it.asset)
        }
        trafficShadowInstanced = null

        policeShadowInstanced?.let {
            sceneGraph.detachInstancedAsset(it.asset, it.instances)
            loader.destroyAsset(it.asset)
        }
        policeShadowInstanced = null

        tanzaniaBadgeAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        tanzaniaBadgeAsset = null

        storyContactNpcAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        storyContactNpcAsset = null

        storyPickupAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        storyPickupAsset = null

        storyVehicleAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        storyVehicleAsset = null

        policeAssets.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        policeAssets.clear()

        policeLightbars.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        policeLightbars.clear()

        playerAttachments.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerAttachments.clear()

        playerAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerAsset = null

        playerCharacterAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerCharacterAsset = null

        trafficRoofOverlays.values.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        trafficRoofOverlays.clear()

        trafficAssets.values.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        trafficAssets.clear()

        pedestrianAssets.forEach { sceneGraph.detachAsset(it.asset); loader.destroyAsset(it.asset) }
        pedestrianAssets.clear()

        architecturalAssets.clear()
        instancedAssets.forEach { sceneGraph.detachInstancedAsset(it.asset, it.instances); loader.destroyAsset(it.asset) }
        instancedAssets.clear()

        singleAssets.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        singleAssets.clear()
        streetLightInstancedAsset = null
        trafficLightInstancedAsset = null
    }
}

private inline fun <K, V, R : Any> Map<K, V>.mapValuesNotNull(transform: (Map.Entry<K, V>) -> R?): Map<K, R> {
    val out = LinkedHashMap<K, R>()
    for (entry in this) {
        val v = transform(entry)
        if (v != null) out[entry.key] = v
    }
    return out
}
