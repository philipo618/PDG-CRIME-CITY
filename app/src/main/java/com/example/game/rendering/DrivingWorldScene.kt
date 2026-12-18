package com.example.game.rendering

import android.content.Context
import android.opengl.Matrix
import android.util.Log
import com.example.data.local.CameraViewMode
import com.example.data.local.GraphicsQuality
import com.example.data.local.TimeOfDay
import com.example.data.local.WeatherMode
import com.example.game.missions.MissionProgress
import com.example.game.missions.MissionType
import com.example.game.missions.StoryObjectiveType
import com.example.game.physics.VehiclePhysicsState
import com.example.game.police.PolicePursuitManager
import com.example.game.police.PolicePursuitState
import com.example.game.scene.SceneGraphManager
import com.example.game.vehicle.CharacterAnimatorController
import com.example.game.vehicle.CharacterMaterialStyler
import com.example.game.vehicle.CharacterOutfit
import com.example.game.vehicle.PaintColorOption
import com.example.game.vehicle.PaintFinish
import com.example.game.vehicle.VehicleLampPods
import com.example.game.vehicle.VehicleSpec
import com.example.game.world.ArchitecturalBuildingPlacement
import com.example.game.world.CityWorldLayout
import com.example.game.world.PedestrianAgentState
import com.example.game.world.PedestrianBehaviorState
import com.example.game.world.SurfacePatchPlacement
import com.example.game.world.TrafficAgentState
import com.example.game.world.TrafficSignalPhase
import com.example.game.world.WorldPoiType
import com.example.game.world.WorldPropPlacement
import com.example.utils.CityArchitectureGlbBuilder
import com.example.utils.GlbProceduralGeometry
import com.example.utils.Phase2TextureAtlas
import com.example.utils.Phase2Textures
import com.example.utils.VfxTexturePack
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.yield
import java.nio.ByteBuffer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class MountedPedestrianAsset(
    val agentId: String,
    val instance: FilamentInstance,
    val usedFallback: Boolean,
    val idleClipIdx: Int,
    val walkClipIdx: Int,
    val runClipIdx: Int,
    val interactClipIdx: Int
)

class DrivingWorldScene(
    private val loader: GlbAssetLoader,
    private val sceneGraph: SceneGraphManager,
    private val engine: Engine,
    private val appContext: Context? = null
) {
    companion object {
        private const val TAG = "PDG_WORLD"
        private const val PLAYER_HERO_PATH = "game/models/phase2/player_protagonist.glb"
        private const val PLAYER_FALLBACK_PATH = "game/models/02_CHARACTERS/casual-man.glb"
    }

    @Volatile
    private var isReleased = false

    private val singleAssets = mutableListOf<FilamentAsset>()
    private val instancedAssets = mutableListOf<InstancedGlbResult>()
    private val architecturalInstances = mutableListOf<FilamentInstance>()
    private val playerAttachments = mutableListOf<FilamentAsset>()
    private val trafficRoofOverlays = mutableMapOf<String, FilamentInstance>()
    private var policeSuvInstanced: InstancedGlbResult? = null
    private var policeLightbarInstanced: InstancedGlbResult? = null
    private var streetLightInstancedResult: InstancedGlbResult? = null
    private var trafficLightInstancedResult: InstancedGlbResult? = null
    private var lastSignalPhase: TrafficSignalPhase? = null
    private var currentTimeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT
    private var lodFrameCounter = 0

    val tireEffectsPool = TireEffectsPool(loader, sceneGraph)
    private val charAnimatorController = CharacterAnimatorController()

    var playerAsset: FilamentAsset? = null
        private set

    var playerCharacterAsset: FilamentAsset? = null
        private set
    private var playerUsesPhase2Model: Boolean = false

    private var playerVehicleShadowAsset: FilamentAsset? = null
    private var playerCharacterShadowAsset: FilamentAsset? = null
    private var trafficShadowInstanced: InstancedGlbResult? = null
    private var policeShadowInstanced: InstancedGlbResult? = null
    private var tanzaniaBadgeAsset: FilamentAsset? = null
    private var checkpointBeacon: FilamentAsset? = null
    private var storyContactNpcAsset: FilamentAsset? = null
    private var storyPickupAsset: FilamentAsset? = null
    private var storyVehicleAsset: FilamentAsset? = null

    private val trafficAssets = mutableMapOf<String, FilamentInstance>()
    private val pedestrianAssets = mutableListOf<MountedPedestrianAsset>()
    private val failedAssetPaths = mutableSetOf<String>()
    private var activeCharacterOutfit: CharacterOutfit = CharacterOutfit.TANZANIA_PRIDE

    var pedestrianFallbackTriggered: Boolean = false
        private set

    private suspend fun yieldIfActive(): Boolean {
        yield()
        return !isReleased && currentCoroutineContext().isActive
    }

    suspend fun mountCityAndActors(
        quality: GraphicsQuality,
        playerSpec: VehicleSpec,
        characterOutfit: CharacterOutfit,
        trafficAgents: List<TrafficAgentState>,
        pedestrians: List<PedestrianAgentState>,
        initialTimeOfDay: TimeOfDay = TimeOfDay.DAYLIGHT,
        onPlayerLoaded: (FilamentAsset, List<FilamentAsset>, FilamentAsset?, VehicleLampPods) -> Unit
    ) = coroutineScope {
        if (isReleased || !currentCoroutineContext().isActive) return@coroutineScope
        activeCharacterOutfit = characterOutfit
        currentTimeOfDay = initialTimeOfDay

        val phase2TexturesDeferred = async {
            appContext?.let { Phase2TextureAtlas.loadAsync(it) }
        }
        val vfxTexturesDeferred = async {
            appContext?.let { VfxTexturePack.loadAsync(it) }
        }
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
            add(PLAYER_HERO_PATH)
            add(PLAYER_FALLBACK_PATH)
            add("game/models/11_SECOND_VEHICLE/black-suv.glb")
            add("game/models/phase2/prop_bollard.glb")
            add("game/models/phase2/prop_ac_unit.glb")
            add(playerSpec.assetRelativePath)
            trafficAgents.filterNot { it.assetPath.startsWith("procedural://") }.forEach { add(it.assetPath) }
            pedestrians.forEach {
                add(it.route.relativePath)
                add(it.route.fallbackPath)
            }
        }

        val buffersDeferred = uniquePaths.associateWith { path ->
            async { loader.readAssetBytesAsync(path).getOrNull() }
        }
        val buffers: Map<String, ByteBuffer> = buffersDeferred.mapValuesNotNull { (_, d) -> d.await() }
        val phase2Textures: Phase2Textures? = phase2TexturesDeferred.await()
        val vfxTextures: VfxTexturePack? = vfxTexturesDeferred.await()
        if (isReleased || !currentCoroutineContext().isActive) return@coroutineScope

        // 1. Matte Tanzanian ground slab + Textured Beachfront coastal sand + Indian Ocean water horizon
        loader.createAndUploadAsset(
            GlbProceduralGeometry.buildGroundPlaneGlb(halfSize = 136f, r = 0.16f, g = 0.21f, b = 0.15f),
            castShadows = false,
            receiveShadows = true,
            debugName = "ground_plane"
        ).getOrNull()?.let { ground ->
            singleAssets.add(ground)
            sceneGraph.attachAsset(ground)
        }

        loader.createAndUploadAsset(
            CityArchitectureGlbBuilder.buildBeachSandStripGlb(phase2Textures),
            castShadows = false,
            receiveShadows = true,
            debugName = "coco_beach_sand"
        ).getOrNull()?.let { sand ->
            singleAssets.add(sand)
            sceneGraph.attachAsset(sand)
            sceneGraph.setTransform(sand.root, -96.5f, -0.02f, 0f)
        }

        loader.createAndUploadAsset(
            CityArchitectureGlbBuilder.buildOceanWaterGlb(phase2Textures),
            castShadows = false,
            receiveShadows = false,
            debugName = "indian_ocean_water"
        ).getOrNull()?.let { ocean ->
            singleAssets.add(ocean)
            sceneGraph.attachAsset(ocean)
            sceneGraph.setTransform(ocean.root, -148f, -0.04f, 0f)
        }

        // 1b. Raised block sidewalk plinths, marked parking lots, and SE Airport tarmac strips (with PBR textures)
        mountSurfacePatchGroup(
            placements = CityWorldLayout.blockSidewalks,
            buffer = CityArchitectureGlbBuilder.buildBlockSidewalkPlinthGlb(phase2Textures),
            yOffset = 0f,
            debugName = "block_sidewalks"
        )
        mountSurfacePatchGroup(
            placements = CityWorldLayout.parkingLots,
            buffer = CityArchitectureGlbBuilder.buildParkingLotSurfaceGlb(phase2Textures),
            yOffset = 0f,
            debugName = "parking_lots"
        )
        mountSurfacePatchGroup(
            placements = CityWorldLayout.airportRunways,
            buffer = CityArchitectureGlbBuilder.buildAirportRunwayGlb(phase2Textures),
            yOffset = 0f,
            debugName = "airport_runways"
        )

        if (!yieldIfActive()) return@coroutineScope

        // 2. Modular 5x5 roads & intersections
        mountPropGroup(CityWorldLayout.intersections, buffers, castShadows = false, receiveShadows = true, quality = quality)
        mountPropGroup(CityWorldLayout.roadSegments, buffers, castShadows = false, receiveShadows = true, quality = quality)
        if (!yieldIfActive()) return@coroutineScope

        // 3. Textured dense city skyline, mid-rises, apartments, malls, supermarkets, warehouses, hotels & retail shops
        val buildingCast = quality != GraphicsQuality.LOW
        mountArchitecturalBuildings(
            placements = CityWorldLayout.architecturalBuildings,
            castShadows = buildingCast,
            quality = quality,
            textures = phase2Textures
        )
        if (!yieldIfActive()) return@coroutineScope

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
        streetLightInstancedResult = mountPropGroup(
            CityWorldLayout.streetLights,
            buffers,
            castShadows = false,
            receiveShadows = false,
            quality = quality
        )
        trafficLightInstancedResult = mountPropGroup(
            CityWorldLayout.trafficLights,
            buffers,
            castShadows = false,
            receiveShadows = false,
            quality = quality
        )
        if (quality != GraphicsQuality.LOW) {
            mountIsolatedTrafficSigns(CityWorldLayout.trafficSigns, buffers)
            mountPropGroup(CityWorldLayout.c2Bollards, buffers, castShadows = false, receiveShadows = true, quality = quality)
            mountPropGroup(CityWorldLayout.c2AcUnits, buffers, castShadows = false, receiveShadows = true, quality = quality)
        }
        if (!yieldIfActive()) return@coroutineScope

        // 3b. Perimeter barriers & living street environment (parked cars, benches, waste bins, duka stalls, planters, billboards)
        mountPerimeterBarriers()
        mountLivingStreetProps(buildingCast, quality)
        if (!yieldIfActive()) return@coroutineScope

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

        if (!yieldIfActive()) return@coroutineScope

        // 6. Pooled skid marks, tire/dust/damage smoke, collision sparks, nitro flames, hood fire & rain
        tireEffectsPool.initPool(vfxTextures)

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
        if (!yieldIfActive()) return@coroutineScope

        // 8. Player On-Foot Character (Phase 2 East African protagonist + smooth animations + chest emblem + shadow)
        val heroBuf = buffers[PLAYER_HERO_PATH] ?: buffers[PLAYER_FALLBACK_PATH]
        playerUsesPhase2Model = buffers[PLAYER_HERO_PATH] != null
        heroBuf?.let { buf ->
            loader.createAndUploadAsset(
                buf,
                castShadows = buildingCast,
                receiveShadows = false,
                debugName = "player_character"
            ).getOrNull()?.let { charAsset ->
                playerCharacterAsset = charAsset
                CharacterMaterialStyler.applyOutfit(charAsset, activeCharacterOutfit, playerUsesPhase2Model)
                charAnimatorController.bindAsset(charAsset)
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
            val contactBuf = buffers["game/models/phase2/ped_male_urban.glb"] ?: buf
            loader.createAndUploadAsset(
                contactBuf.duplicate(),
                castShadows = buildingCast,
                receiveShadows = false,
                debugName = "story_contact_npc"
            ).getOrNull()?.let { npc ->
                storyContactNpcAsset = npc
                CharacterMaterialStyler.applyNpcVariant(npc, "contact_broker", isPhase2Model = buffers["game/models/phase2/ped_male_urban.glb"] != null)
                sceneGraph.attachAsset(npc)
                sceneGraph.setTransform(npc.root, 0f, -40f, 0f)
            }
        }
        if (!yieldIfActive()) return@coroutineScope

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

            // 8c. Police Interceptor Pool (instanced black-suv + flashing lightbars + contact shadows)
            val darkPolice = PaintColorOption("police_navy", "Police", "Polisi", 0.08f, 0.12f, 0.24f)
            policeSuvInstanced = loader.createInstancedAsset(
                buffer = suvBuf.duplicate(),
                count = PolicePursuitManager.MAX_UNITS,
                castShadows = buildingCast,
                receiveShadows = true,
                debugName = "police_suvs"
            ).getOrNull()?.also { res ->
                sceneGraph.attachInstancedAsset(res.asset, res.instances)
                res.instances.forEach { inst ->
                    VehicleMaterialStyler.applyProceduralAccessoryPaint(inst, darkPolice, PaintFinish.GLOSS)
                    sceneGraph.setTransform(inst.root, 0f, -40f, 0f, scale = 2.3f)
                }
            }
            policeLightbarInstanced = loader.createInstancedAsset(
                buffer = GlbProceduralGeometry.buildPoliceLightbarGlb(),
                count = PolicePursuitManager.MAX_UNITS,
                castShadows = false,
                receiveShadows = false,
                debugName = "police_lightbars"
            ).getOrNull()?.also { res ->
                sceneGraph.attachInstancedAsset(res.asset, res.instances)
                res.instances.forEach { inst ->
                    sceneGraph.setTransform(inst.root, 0f, -40f, 0f)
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
        if (!yieldIfActive()) return@coroutineScope

        // 9. AI Traffic Vehicles (shared instanced GLBs + per-instance paint + Daladala roof boards + shadows)
        val indexedTraffic = trafficAgents.mapIndexed { idx, agent ->
            val groupKey = if (agent.assetPath.startsWith("procedural://boda_boda")) {
                "boda_${idx % 2}"
            } else {
                agent.assetPath
            }
            groupKey to agent
        }
        indexedTraffic.groupBy({ it.first }, { it.second }).forEach { (groupKey, groupAgents) ->
            val buf = when (groupKey) {
                "boda_0" -> CityArchitectureGlbBuilder.buildBodaBodaGlb(0.92f, 0.46f, 0.08f)
                "boda_1" -> CityArchitectureGlbBuilder.buildBodaBodaGlb(0.10f, 0.54f, 0.80f)
                else -> buffers[groupKey]?.duplicate()
            } ?: return@forEach

            loader.createInstancedAsset(
                buffer = buf,
                count = groupAgents.size,
                castShadows = buildingCast,
                receiveShadows = true,
                debugName = "traffic_${groupKey.substringAfterLast('/')}"
            ).getOrNull()?.let { res ->
                instancedAssets.add(res)
                sceneGraph.attachInstancedAsset(res.asset, res.instances)
                res.instances.forEachIndexed { i, inst ->
                    val agent = groupAgents[i]
                    trafficAssets[agent.id] = inst
                    sceneGraph.setTransform(inst.root, agent.x, agent.y, agent.z, agent.yawDeg, scale = agent.scale)
                    if (!agent.isBodaBoda) {
                        VehicleMaterialStyler.applyAiTrafficVariation(inst, agent.id)
                    }
                }
            }
        }
        val daladalas = trafficAgents.filter { it.assetPath.contains("angkot-minivan") }
        if (daladalas.isNotEmpty()) {
            loader.createInstancedAsset(
                buffer = GlbProceduralGeometry.buildDaladalaSignboardGlb(),
                count = daladalas.size,
                castShadows = false,
                receiveShadows = false,
                debugName = "traffic_daladala_signs"
            ).getOrNull()?.let { res ->
                instancedAssets.add(res)
                sceneGraph.attachInstancedAsset(res.asset, res.instances)
                res.instances.forEachIndexed { i, inst ->
                    val agent = daladalas[i]
                    trafficRoofOverlays[agent.id] = inst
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
        if (!yieldIfActive()) return@coroutineScope

        // 10. Sidewalk Pedestrians (instanced per unique model to cut GPU texture memory by >80%)
        val mountedPedById = LinkedHashMap<String, MountedPedestrianAsset>(pedestrians.size)
        val fallbackQueue = mutableListOf<PedestrianAgentState>()

        fun registerPedestrianInstances(
            group: List<PedestrianAgentState>,
            res: InstancedGlbResult,
            usedFallback: Boolean,
            modelPath: String
        ) {
            instancedAssets.add(res)
            sceneGraph.attachInstancedAsset(res.asset, res.instances)
            val isPhase2 = !usedFallback && modelPath.contains("phase2/")
            res.instances.forEachIndexed { i, inst ->
                val ped = group[i]
                CharacterMaterialStyler.applyNpcVariant(
                    instance = inst,
                    npcId = "${ped.id}_${ped.route.relativePath}",
                    isPhase2Model = isPhase2
                )
                val anim = inst.animator
                fun findClip(name: String, alt: String = "walk"): Int {
                    val count = anim.animationCount
                    if (count <= 0) return 0
                    for (cIdx in 0 until count) {
                        if (anim.getAnimationName(cIdx).equals(name, ignoreCase = true)) return cIdx
                    }
                    for (cIdx in 0 until count) {
                        if (anim.getAnimationName(cIdx).contains(alt, ignoreCase = true)) return cIdx
                    }
                    return 0
                }
                mountedPedById[ped.id] = MountedPedestrianAsset(
                    agentId = ped.id,
                    instance = inst,
                    usedFallback = usedFallback,
                    idleClipIdx = findClip("Idle", "idle"),
                    walkClipIdx = findClip("Walk", "walk"),
                    runClipIdx = findClip("Run", "walk"),
                    interactClipIdx = findClip("Interact", "idle")
                )
                sceneGraph.setTransform(inst.root, ped.x, 0.05f, ped.z + ped.avoidShiftZ, ped.yawDeg, scale = ped.route.scale)
            }
        }

        pedestrians.groupBy { it.route.relativePath }.forEach { (path, group) ->
            val buf = if (!failedAssetPaths.contains(path)) buffers[path] else null
            val res = buf?.let {
                loader.createInstancedAsset(
                    buffer = it.duplicate(),
                    count = group.size,
                    castShadows = false,
                    receiveShadows = false,
                    debugName = "peds_${path.substringAfterLast('/')}"
                ).getOrNull()
            }
            if (res != null) {
                registerPedestrianInstances(group, res, usedFallback = false, modelPath = path)
            } else {
                failedAssetPaths.add(path)
                Log.w(TAG, "Pedestrian GLB failed decoder ($path); queueing fallback")
                fallbackQueue.addAll(group)
            }
        }

        if (fallbackQueue.isNotEmpty()) {
            pedestrianFallbackTriggered = true
            fallbackQueue.groupBy { it.route.fallbackPath }.forEach { (fbPath, group) ->
                val fbBuf = buffers[fbPath] ?: return@forEach
                loader.createInstancedAsset(
                    buffer = fbBuf.duplicate(),
                    count = group.size,
                    castShadows = false,
                    receiveShadows = false,
                    debugName = "peds_fallback_${fbPath.substringAfterLast('/')}"
                ).getOrNull()?.let { res ->
                    registerPedestrianInstances(group, res, usedFallback = true, modelPath = fbPath)
                }
            }
        }

        for (ped in pedestrians) {
            mountedPedById[ped.id]?.let { pedestrianAssets.add(it) }
        }
        if (!yieldIfActive()) return@coroutineScope

        applyTimeOfDay(initialTimeOfDay)
    }

    fun applyTimeOfDay(timeOfDay: TimeOfDay) {
        currentTimeOfDay = timeOfDay
        VehicleMaterialStyler.updateCityArchitectureLightingInstances(architecturalInstances, timeOfDay)
        streetLightInstancedResult?.let { sl ->
            VehicleMaterialStyler.updateStreetLightsGlow(sl.instances, timeOfDay)
        }
    }

    fun applyCharacterOutfit(outfit: CharacterOutfit) {
        activeCharacterOutfit = outfit
        playerCharacterAsset?.let {
            CharacterMaterialStyler.applyOutfit(it, outfit, playerUsesPhase2Model)
        }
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

    private fun mountLivingStreetProps(castShadows: Boolean, quality: GraphicsQuality) {
        // Parked cars grouped into 5 vivid paint variants
        CityWorldLayout.parkedCars
            .mapIndexed { idx, p -> (idx % 5) to p }
            .groupBy({ it.first }, { it.second })
            .forEach { (variant, group) ->
                mountSurfacePatchGroup(
                    placements = group,
                    buffer = CityArchitectureGlbBuilder.buildParkedCarGlb(variant),
                    yOffset = 0.02f,
                    castShadows = castShadows,
                    debugName = "parked_cars_v$variant"
                )
            }
        mountSurfacePatchGroup(
            placements = CityWorldLayout.streetBenches,
            buffer = CityArchitectureGlbBuilder.buildStreetBenchGlb(),
            yOffset = 0.14f,
            castShadows = false,
            debugName = "street_benches"
        )
        mountSurfacePatchGroup(
            placements = CityWorldLayout.streetWasteBins,
            buffer = CityArchitectureGlbBuilder.buildWasteBinGlb(),
            yOffset = 0.14f,
            castShadows = false,
            debugName = "waste_bins"
        )
        CityWorldLayout.marketStalls
            .mapIndexed { idx, p -> (idx % 3) to p }
            .groupBy({ it.first }, { it.second })
            .forEach { (variant, group) ->
                mountSurfacePatchGroup(
                    placements = group,
                    buffer = CityArchitectureGlbBuilder.buildMarketDukaStallGlb(variant),
                    yOffset = 0.14f,
                    castShadows = castShadows,
                    debugName = "duka_stalls_v$variant"
                )
            }
        if (quality != GraphicsQuality.LOW) {
            mountSurfacePatchGroup(
                placements = CityWorldLayout.planterBoxes,
                buffer = CityArchitectureGlbBuilder.buildPlanterBoxGlb(),
                yOffset = 0.14f,
                castShadows = false,
                debugName = "planter_boxes"
            )
            CityWorldLayout.billboards
                .mapIndexed { idx, p -> (idx % 2) to p }
                .groupBy({ it.first }, { it.second })
                .forEach { (variant, group) ->
                    mountSurfacePatchGroup(
                        placements = group,
                        buffer = CityArchitectureGlbBuilder.buildBillboardGlb(variant),
                        yOffset = 0.12f,
                        castShadows = castShadows,
                        debugName = "billboards_v$variant"
                    )
                }
        }
    }

    private fun mountArchitecturalBuildings(
        placements: List<ArchitecturalBuildingPlacement>,
        castShadows: Boolean,
        quality: GraphicsQuality,
        textures: Phase2Textures? = null
    ) {
        val filtered = if (quality == GraphicsQuality.LOW) {
            placements.filterNot { it.isLowDetailOptional }
        } else {
            placements
        }
        filtered.groupBy { it.archetype }.forEach { (archetype, group) ->
            val glb = CityArchitectureGlbBuilder.buildArchetypeGlb(archetype, 0, textures)
            loader.createInstancedAsset(
                buffer = glb,
                count = group.size,
                castShadows = castShadows,
                receiveShadows = true,
                debugName = archetype.id
            ).getOrNull()?.let { result ->
                instancedAssets.add(result)
                architecturalInstances.addAll(result.instances)
                sceneGraph.attachInstancedAsset(result.asset, result.instances)
                result.instances.forEachIndexed { idx, inst ->
                    val b = group[idx]
                    VehicleMaterialStyler.applyArchitectureVariantTint(inst, archetype, b.variant)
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
                    VehicleMaterialStyler.applyBuildingTint(result.instances, first.tintR, first.tintG, first.tintB)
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
        customWaypoint: Pair<Float, Float>? = null,
        cameraMode: CameraViewMode = CameraViewMode.CHASE,
        weatherMode: WeatherMode = WeatherMode.CLEAR
    ) {
        lodFrameCounter++
        if (lastSignalPhase != signalPhase) {
            lastSignalPhase = signalPhase
            trafficLightInstancedResult?.let { res ->
                VehicleMaterialStyler.updateTrafficSignalLens(res.instances, signalPhase)
            }
        }

        tireEffectsPool.update(dt, playerState, playerSpec, weatherMode)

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

        // Player Character (On-Foot smooth crossfades + Seated inside open-glass Supercar + Chest Badge)
        playerCharacterAsset?.let { charAsset ->
            if (!playerState.isOnFoot) {
                tanzaniaBadgeAsset?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
                playerCharacterShadowAsset?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
                val showSeatedDriver = playerSpec.id == "mid_engine_supercar" && cameraMode != CameraViewMode.HOOD
                if (showSeatedDriver) {
                    val yawRad = Math.toRadians(playerState.yawDeg.toDouble()).toFloat()
                    val rightX = cos(yawRad)
                    val rightZ = -sin(yawRad)
                    val fwdX = sin(yawRad)
                    val fwdZ = cos(yawRad)
                    // Seat sits on left side (+X) behind steering wheel (-Z slightly from cockpit center)
                    val seatWorldX = playerState.x + rightX * 0.34f - fwdX * 0.02f
                    val seatWorldZ = playerState.z + rightZ * 0.34f - fwdZ * 0.02f
                    val seatWorldY = (playerState.y - 0.14f)
                    sceneGraph.setTransform(
                        entity = charAsset.root,
                        x = seatWorldX,
                        y = seatWorldY,
                        z = seatWorldZ,
                        yawDeg = playerState.yawDeg,
                        scale = 0.72f
                    )
                    charAnimatorController.updateSeatedDriverAnimation(
                        engine = engine,
                        asset = charAsset,
                        dt = dt,
                        steerVisualDeg = playerState.steerVisualDeg
                    )
                } else {
                    sceneGraph.setTransform(charAsset.root, 0f, -40f, 0f)
                }
            } else {
                sceneGraph.setTransform(
                    entity = charAsset.root,
                    x = playerState.charX,
                    y = playerState.charY,
                    z = playerState.charZ,
                    yawDeg = playerState.charYawDeg,
                    scale = 1.0f
                )
                playerCharacterShadowAsset?.let { cShadow ->
                    val jumpShrink = (1.0f - (playerState.charY - 0.05f).coerceAtLeast(0f) * 0.25f).coerceIn(0.45f, 1.0f)
                    sceneGraph.setTransform(
                        entity = cShadow.root,
                        x = playerState.charX,
                        y = 0.02f,
                        z = playerState.charZ,
                        yawDeg = playerState.charYawDeg,
                        scale = jumpShrink
                    )
                }
                tanzaniaBadgeAsset?.let { badge ->
                    if (activeCharacterOutfit.showsTanzaniaBadge) {
                        val yawRad = Math.toRadians(playerState.charYawDeg.toDouble()).toFloat()
                        val fwdOffset = if (playerState.isCrouching) 0.19f else 0.145f
                        val chestHeight = (if (playerState.isCrouching) 0.86f else 1.24f) + (playerState.charY - 0.05f)
                        sceneGraph.setTransform(
                            entity = badge.root,
                            x = playerState.charX + sin(yawRad) * fwdOffset,
                            y = chestHeight,
                            z = playerState.charZ + cos(yawRad) * fwdOffset,
                            yawDeg = playerState.charYawDeg,
                            scale = 1.0f
                        )
                    } else {
                        sceneGraph.setTransform(badge.root, 0f, -40f, 0f)
                    }
                }
                charAnimatorController.updateOnFootAnimation(
                    engine = engine,
                    asset = charAsset,
                    dt = dt,
                    state = playerState,
                    isDialogueActive = missionProgress.activeDialogueSpeaker != null
                )
            }
        }

        // Police Pursuit Interceptors + Animated Flashing Red/Blue Lightbars + contact shadows
        for (i in 0 until PolicePursuitManager.MAX_UNITS) {
            val u = policeState.units.getOrNull(i)
            val pInst = policeSuvInstanced?.instances?.getOrNull(i)
            val barInst = policeLightbarInstanced?.instances?.getOrNull(i)
            val pShadow = policeShadowInstanced?.instances?.getOrNull(i)
            if (u != null && u.active) {
                pInst?.let {
                    sceneGraph.setTransform(
                        entity = it.root,
                        x = u.x,
                        y = 0.98f,
                        z = u.z,
                        yawDeg = u.yawDeg,
                        scale = 2.3f
                    )
                }
                pShadow?.let { sh ->
                    sceneGraph.setTransform(sh.root, u.x, 0.02f, u.z, yawDeg = u.yawDeg, scale = 1.0f)
                }
                barInst?.let { bar ->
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
                pInst?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
                pShadow?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
                barInst?.let { sceneGraph.setTransform(it.root, 0f, -40f, 0f) }
            }
        }

        // AI Traffic Vehicles + contact shadows + braking/indicator lamps
        val aiHeadlightsOn = currentTimeOfDay != TimeOfDay.DAYLIGHT
        val blinkOn = ((lodFrameCounter / 18) % 2) == 0
        trafficAgents.forEachIndexed { idx, agent ->
            trafficAssets[agent.id]?.let { inst ->
                sceneGraph.setTransform(
                    entity = inst.root,
                    x = agent.x,
                    y = agent.y,
                    z = agent.z,
                    yawDeg = agent.yawDeg,
                    scale = agent.scale
                )
                if ((lodFrameCounter + idx) % 4 == 0) {
                    VehicleMaterialStyler.updateVehicleEmissiveLamps(
                        instance = inst,
                        headlightsOn = aiHeadlightsOn,
                        braking = agent.isBraking,
                        reversing = false,
                        leftSignalBlinkOn = agent.isTurningLeft && blinkOn,
                        rightSignalBlinkOn = agent.isTurningRight && blinkOn
                    )
                }
            }
            trafficShadowInstanced?.instances?.getOrNull(idx)?.let { sh ->
                sceneGraph.setTransform(
                    sh.root,
                    agent.x,
                    0.02f,
                    agent.z,
                    yawDeg = agent.yawDeg,
                    scale = if (agent.isBodaBoda) 0.45f else 1.0f
                )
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

        // Sidewalk Pedestrians with Distance LOD + Interactive State Clips
        val focusX = if (playerState.isOnFoot) playerState.charX else playerState.x
        val focusZ = if (playerState.isOnFoot) playerState.charZ else playerState.z

        for (pedIdx in pedestrians.indices) {
            val ped = pedestrians[pedIdx]
            val mounted = pedestrianAssets.getOrNull(pedIdx) ?: continue
            val dxFocus = ped.x - focusX
            val dzFocus = ped.z - focusZ
            val distSq = dxFocus * dxFocus + dzFocus * dzFocus

            // Beyond 115m: park off-screen & skip bone updates
            if (distSq > 115f * 115f) {
                sceneGraph.setTransform(mounted.instance.root, 0f, -40f, 0f)
                continue
            }

            sceneGraph.setTransform(
                entity = mounted.instance.root,
                x = ped.x,
                y = 0.05f,
                z = (ped.z + ped.avoidShiftZ).coerceIn(-CityWorldLayout.WORLD_LIMIT, CityWorldLayout.WORLD_LIMIT),
                yawDeg = ped.yawDeg,
                scale = ped.route.scale
            )

            // Throttle distant skeletal updates (40m..115m -> every 3rd frame)
            if (distSq > 40f * 40f && (lodFrameCounter + pedIdx) % 3 != 0) {
                continue
            }

            val animator = mounted.instance.animator
            if (animator.animationCount > 0) {
                val clipIdx = when (ped.behaviorState) {
                    PedestrianBehaviorState.FLEEING -> mounted.runClipIdx
                    PedestrianBehaviorState.CHATTING -> mounted.interactClipIdx
                    PedestrianBehaviorState.WAITING_CROSSWALK -> mounted.idleClipIdx
                    PedestrianBehaviorState.WALKING, PedestrianBehaviorState.AVOIDING -> mounted.walkClipIdx
                }
                val safeIdx = clipIdx.coerceIn(0, animator.animationCount - 1)
                val dur = animator.getAnimationDuration(safeIdx).coerceAtLeast(0.55f)
                animator.applyAnimation(safeIdx, ped.animTimeSec % dur)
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
    ): InstancedGlbResult? {
        var firstMounted: InstancedGlbResult? = null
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
                if (firstMounted == null) firstMounted = result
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
        isReleased = true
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

        policeSuvInstanced?.let {
            sceneGraph.detachInstancedAsset(it.asset, it.instances)
            loader.destroyAsset(it.asset)
        }
        policeSuvInstanced = null

        policeLightbarInstanced?.let {
            sceneGraph.detachInstancedAsset(it.asset, it.instances)
            loader.destroyAsset(it.asset)
        }
        policeLightbarInstanced = null

        tanzaniaBadgeAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        tanzaniaBadgeAsset = null

        storyContactNpcAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        storyContactNpcAsset = null

        storyPickupAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        storyPickupAsset = null

        storyVehicleAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        storyVehicleAsset = null

        playerAttachments.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerAttachments.clear()

        playerAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerAsset = null

        playerCharacterAsset?.let { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        playerCharacterAsset = null

        trafficRoofOverlays.clear()
        trafficAssets.clear()
        pedestrianAssets.clear()
        architecturalInstances.clear()

        instancedAssets.forEach { sceneGraph.detachInstancedAsset(it.asset, it.instances); loader.destroyAsset(it.asset) }
        instancedAssets.clear()

        singleAssets.forEach { sceneGraph.detachAsset(it); loader.destroyAsset(it) }
        singleAssets.clear()
        streetLightInstancedResult = null
        trafficLightInstancedResult = null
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
