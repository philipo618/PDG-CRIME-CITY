package com.example.utils

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Generates multi-material, UV-mapped, PBR-textured glTF 2.0 binary (.glb) architectural assets,
 * urban surfaces, and living street furniture mounted via Filament instancing (`createInstancedAsset`).
 *
 * All procedural window materials use consistent names (`arch_window_glass`, `arch_beacon_red`,
 * `arch_signage`) so `VehicleMaterialStyler.updateCityArchitectureLighting(...)` shifts city
 * lighting seamlessly across Daylight, Sunset, and Night.
 */
enum class BuildingArchetype(
    val id: String,
    val halfWidth: Float,
    val halfDepth: Float,
    val height: Float
) {
    SKYSCRAPER_GLASS("arch_skyscraper_glass", 5.2f, 5.2f, 38.0f),
    HIGHRISE_TOWER("arch_highrise_tower", 4.8f, 4.6f, 28.0f),
    OFFICE_MIDRISE("arch_office_midrise", 5.4f, 4.2f, 16.5f),
    APARTMENT_BLOCK("arch_apartment_block", 5.2f, 3.8f, 13.5f),
    RESIDENTIAL_HOUSE("arch_residential_house", 3.9f, 3.4f, 5.2f),
    SHOPPING_MALL("arch_shopping_mall", 6.8f, 5.2f, 10.4f),
    SUPERMARKET("arch_supermarket", 5.4f, 4.2f, 6.8f),
    HOTEL_TOWER("arch_hotel_tower", 5.6f, 4.4f, 22.0f),
    WAREHOUSE_PORT("arch_warehouse_port", 6.4f, 4.8f, 8.8f),
    RESTAURANT_BISTRO("arch_restaurant_bistro", 4.2f, 3.5f, 5.8f),
    COMMERCIAL_PLAZA("arch_commercial_plaza", 4.8f, 4.0f, 11.4f),
    PARKING_GARAGE("arch_parking_garage", 6.0f, 4.6f, 12.6f)
}

object CityArchitectureGlbBuilder {

    private enum class TexSlot(
        val key: String,
        val uvScaleMeters: Float
    ) {
        NONE("none", 4.0f),
        CURTAIN_GLASS("curtain_glass", 6.0f),
        BRICK_FACADE("brick_facade", 3.8f),
        OFFICE_CONCRETE("office_concrete", 4.5f),
        SHOPFRONT("shopfront", 5.5f),
        CORRUGATED("corrugated", 3.2f),
        SIDEWALK_PAVER("sidewalk_paver", 3.5f),
        ASPHALT("asphalt", 4.5f),
        SAND("sand", 6.0f),
        OCEAN("ocean", 14.0f)
    }

    private data class BoxMeshPart(
        val minX: Float,
        val maxX: Float,
        val minY: Float,
        val maxY: Float,
        val minZ: Float,
        val maxZ: Float,
        val materialName: String,
        val baseColor: FloatArray,
        val emissiveColor: FloatArray = floatArrayOf(0f, 0f, 0f),
        val metallic: Float = 0.05f,
        val roughness: Float = 0.72f,
        val alphaBlend: Boolean = false,
        val texSlot: TexSlot = TexSlot.NONE
    )

    fun buildArchetypeGlb(
        archetype: BuildingArchetype,
        paletteVariant: Int = 0,
        textures: Phase2Textures? = null
    ): ByteBuffer {
        val parts = when (archetype) {
            BuildingArchetype.SKYSCRAPER_GLASS -> buildSkyscraperParts(paletteVariant)
            BuildingArchetype.HIGHRISE_TOWER -> buildHighriseParts(paletteVariant)
            BuildingArchetype.OFFICE_MIDRISE -> buildOfficeMidriseParts(paletteVariant)
            BuildingArchetype.APARTMENT_BLOCK -> buildApartmentParts(paletteVariant)
            BuildingArchetype.RESIDENTIAL_HOUSE -> buildResidentialHouseParts(paletteVariant)
            BuildingArchetype.SHOPPING_MALL -> buildShoppingMallParts(paletteVariant)
            BuildingArchetype.SUPERMARKET -> buildSupermarketParts(paletteVariant)
            BuildingArchetype.HOTEL_TOWER -> buildHotelParts(paletteVariant)
            BuildingArchetype.WAREHOUSE_PORT -> buildWarehouseParts(paletteVariant)
            BuildingArchetype.RESTAURANT_BISTRO -> buildRestaurantParts(paletteVariant)
            BuildingArchetype.COMMERCIAL_PLAZA -> buildCommercialPlazaParts(paletteVariant)
            BuildingArchetype.PARKING_GARAGE -> buildParkingGarageParts()
        }
        return packMultiBoxGlb(parts, textures)
    }

    private fun glassColor(nightAccent: Boolean = false): FloatArray =
        if (nightAccent) floatArrayOf(0.84f, 0.92f, 0.98f, 1f)
        else floatArrayOf(0.76f, 0.86f, 0.95f, 1f)

    private fun buildSkyscraperParts(variant: Int): List<BoxMeshPart> {
        val towerTint = when (variant % 3) {
            0 -> floatArrayOf(0.56f, 0.62f, 0.69f, 1f)
            1 -> floatArrayOf(0.42f, 0.49f, 0.58f, 1f)
            else -> floatArrayOf(0.72f, 0.66f, 0.58f, 1f)
        }
        val trimColor = floatArrayOf(0.22f, 0.25f, 0.30f, 1f)
        val parts = mutableListOf(
            BoxMeshPart(-5.2f, 5.2f, 0f, 4.6f, -5.2f, 5.2f, "arch_podium", floatArrayOf(0.32f, 0.34f, 0.38f, 1f), metallic = 0.22f, roughness = 0.54f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-4.2f, 4.2f, 0.4f, 3.6f, -5.24f, 5.24f, "arch_shopfront_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), emissiveColor = floatArrayOf(0.08f, 0.08f, 0.08f), metallic = 0.45f, roughness = 0.22f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-3.2f, 3.2f, 3.5f, 4.05f, 5.1f, 6.25f, "arch_canopy", floatArrayOf(0.10f, 0.58f, 0.78f, 1f), metallic = 0.45f, roughness = 0.32f),
            BoxMeshPart(-4.4f, 4.4f, 4.6f, 24.5f, -4.4f, 4.4f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.05f, 0.08f, 0.12f), metallic = 0.72f, roughness = 0.18f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-3.5f, 3.5f, 24.5f, 34.5f, -3.5f, 3.5f, "arch_window_glass", glassColor(true), emissiveColor = floatArrayOf(0.06f, 0.09f, 0.14f), metallic = 0.74f, roughness = 0.16f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-4.65f, -3.95f, 4.6f, 25.0f, -4.65f, -3.95f, "arch_facade", towerTint, metallic = 0.25f, roughness = 0.52f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(3.95f, 4.65f, 4.6f, 25.0f, -4.65f, -3.95f, "arch_facade", towerTint, metallic = 0.25f, roughness = 0.52f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-4.65f, -3.95f, 4.6f, 25.0f, 3.95f, 4.65f, "arch_facade", towerTint, metallic = 0.25f, roughness = 0.52f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(3.95f, 4.65f, 4.6f, 25.0f, 3.95f, 4.65f, "arch_facade", towerTint, metallic = 0.25f, roughness = 0.52f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-3.8f, 3.8f, 34.2f, 35.1f, -3.8f, 3.8f, "arch_facade", towerTint, metallic = 0.35f, roughness = 0.45f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-1.9f, 1.9f, 35.1f, 36.8f, -1.9f, 1.9f, "arch_roof", trimColor, metallic = 0.32f, roughness = 0.55f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-3.2f, -2.1f, 35.1f, 36.1f, -2.8f, -1.6f, "arch_steel", floatArrayOf(0.55f, 0.58f, 0.62f, 1f), metallic = 0.6f, roughness = 0.42f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-0.14f, 0.14f, 36.8f, 39.8f, -0.14f, 0.14f, "arch_steel", floatArrayOf(0.8f, 0.84f, 0.88f, 1f), metallic = 0.8f, roughness = 0.25f),
            BoxMeshPart(-0.28f, 0.28f, 39.6f, 40.2f, -0.28f, 0.28f, "arch_beacon_red", floatArrayOf(1f, 0.16f, 0.16f, 1f), emissiveColor = floatArrayOf(1.8f, 0.2f, 0.2f), metallic = 0.1f, roughness = 0.2f)
        )
        for (h in listOf(8.8f, 13.0f, 17.2f, 21.4f)) {
            parts.add(BoxMeshPart(-4.58f, 4.58f, h, h + 0.55f, -4.58f, 4.58f, "arch_facade", towerTint, metallic = 0.2f, roughness = 0.54f, texSlot = TexSlot.OFFICE_CONCRETE))
        }
        for (h in listOf(28.0f, 31.4f)) {
            parts.add(BoxMeshPart(-3.68f, 3.68f, h, h + 0.5f, -3.68f, 3.68f, "arch_facade", towerTint, metallic = 0.2f, roughness = 0.54f, texSlot = TexSlot.OFFICE_CONCRETE))
        }
        return parts
    }

    private fun buildHighriseParts(variant: Int): List<BoxMeshPart> {
        val facade = when (variant % 3) {
            0 -> floatArrayOf(0.76f, 0.66f, 0.54f, 1f) // Warm sandstone
            1 -> floatArrayOf(0.50f, 0.56f, 0.64f, 1f) // Slate corporate
            else -> floatArrayOf(0.72f, 0.50f, 0.36f, 1f) // Terracotta granite
        }
        val parts = mutableListOf(
            BoxMeshPart(-4.8f, 4.8f, 0f, 3.8f, -4.6f, 4.6f, "arch_podium", floatArrayOf(0.28f, 0.29f, 0.33f, 1f), metallic = 0.14f, roughness = 0.68f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-3.8f, 3.8f, 0.3f, 3.4f, -4.64f, 4.64f, "arch_shopfront_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), emissiveColor = floatArrayOf(0.06f, 0.06f, 0.06f), roughness = 0.24f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-4.5f, 4.5f, 3.8f, 25.5f, -4.3f, 4.3f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.05f, 0.08f, 0.11f), metallic = 0.68f, roughness = 0.18f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-4.75f, -3.4f, 0f, 26.8f, -4.55f, 4.55f, "arch_facade", facade, roughness = 0.66f, texSlot = TexSlot.BRICK_FACADE),
            BoxMeshPart(3.4f, 4.75f, 0f, 26.8f, -4.55f, 4.55f, "arch_facade", facade, roughness = 0.66f, texSlot = TexSlot.BRICK_FACADE),
            BoxMeshPart(-3.4f, 3.4f, 25.5f, 27.2f, -4.45f, 4.45f, "arch_facade", facade, roughness = 0.62f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-2.2f, 2.2f, 27.2f, 28.6f, -2.0f, 2.0f, "arch_roof", floatArrayOf(0.28f, 0.30f, 0.34f, 1f), roughness = 0.7f, texSlot = TexSlot.CORRUGATED),
            // Blue coastal roof water tank + HVAC
            BoxMeshPart(1.8f, 3.2f, 27.2f, 28.7f, -3.2f, -1.8f, "arch_simtank", floatArrayOf(0.08f, 0.42f, 0.76f, 1f), roughness = 0.38f)
        )
        for (y in listOf(7.2f, 10.8f, 14.4f, 18.0f, 21.6f)) {
            parts.add(BoxMeshPart(-4.6f, 4.6f, y, y + 0.65f, -4.42f, 4.42f, "arch_facade", facade, roughness = 0.64f, texSlot = TexSlot.OFFICE_CONCRETE))
        }
        return parts
    }

    private fun buildOfficeMidriseParts(variant: Int): List<BoxMeshPart> {
        val facade = when (variant % 3) {
            0 -> floatArrayOf(0.76f, 0.72f, 0.64f, 1f)
            1 -> floatArrayOf(0.58f, 0.66f, 0.74f, 1f)
            else -> floatArrayOf(0.74f, 0.58f, 0.44f, 1f)
        }
        val parts = mutableListOf(
            BoxMeshPart(-5.4f, 5.4f, 0f, 15.8f, -4.2f, 4.2f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.04f, 0.07f, 0.11f), metallic = 0.65f, roughness = 0.18f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-5.55f, 5.55f, 0f, 1.2f, -4.35f, 4.35f, "arch_plinth", floatArrayOf(0.28f, 0.29f, 0.32f, 1f), roughness = 0.8f, texSlot = TexSlot.SIDEWALK_PAVER),
            BoxMeshPart(-4.4f, 4.4f, 0.2f, 3.3f, 4.22f, 4.30f, "arch_shopfront_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), roughness = 0.24f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-5.55f, 5.55f, 15.6f, 16.5f, -4.35f, 4.35f, "arch_facade", facade, roughness = 0.62f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-5.55f, -4.65f, 0f, 16.0f, -4.35f, 4.35f, "arch_facade", facade, roughness = 0.64f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-0.55f, 0.55f, 0f, 16.0f, -4.35f, 4.35f, "arch_facade", facade, roughness = 0.64f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(4.65f, 5.55f, 0f, 16.0f, -4.35f, 4.35f, "arch_facade", facade, roughness = 0.64f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-2.6f, 2.6f, 2.9f, 3.45f, 4.2f, 5.25f, "arch_canopy", floatArrayOf(0.10f, 0.45f, 0.68f, 1f), metallic = 0.35f, roughness = 0.38f),
            // Rooftop HVAC housing
            BoxMeshPart(-3.6f, -1.6f, 16.5f, 17.6f, -1.8f, 1.8f, "arch_steel", floatArrayOf(0.48f, 0.52f, 0.56f, 1f), metallic = 0.5f, roughness = 0.46f, texSlot = TexSlot.CORRUGATED)
        )
        for (h in listOf(3.8f, 6.8f, 9.8f, 12.8f)) {
            parts.add(BoxMeshPart(-5.55f, 5.55f, h, h + 0.72f, -4.32f, 4.32f, "arch_facade", facade, roughness = 0.64f, texSlot = TexSlot.OFFICE_CONCRETE))
        }
        return parts
    }

    private fun buildApartmentParts(variant: Int): List<BoxMeshPart> {
        val stucco = when (variant % 4) {
            0 -> floatArrayOf(0.84f, 0.65f, 0.46f, 1f) // Warm Dar terracotta-sand
            1 -> floatArrayOf(0.82f, 0.46f, 0.34f, 1f) // Coral ochre
            2 -> floatArrayOf(0.76f, 0.71f, 0.60f, 1f) // Warm stone
            else -> floatArrayOf(0.54f, 0.70f, 0.64f, 1f) // Coastal teal-sage
        }
        val parts = mutableListOf(
            BoxMeshPart(-5.1f, 5.1f, 0f, 12.8f, -3.7f, 3.7f, "arch_facade", stucco, roughness = 0.80f, texSlot = TexSlot.BRICK_FACADE),
            BoxMeshPart(-5.25f, 5.25f, 0f, 0.85f, -3.85f, 3.85f, "arch_plinth", floatArrayOf(0.32f, 0.31f, 0.30f, 1f), roughness = 0.86f, texSlot = TexSlot.SIDEWALK_PAVER),
            BoxMeshPart(-4.2f, 4.2f, 0.3f, 2.8f, -3.76f, 3.76f, "arch_shopfront_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), roughness = 0.25f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-3.6f, 3.6f, 2.85f, 3.25f, 3.7f, 4.55f, "arch_canopy", floatArrayOf(0.14f, 0.46f, 0.54f, 1f), roughness = 0.48f),
            BoxMeshPart(-4.2f, 4.2f, 3.2f, 11.8f, -3.78f, 3.78f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.05f, 0.06f, 0.08f), metallic = 0.55f, roughness = 0.20f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-5.18f, -4.55f, 0f, 13.0f, -3.84f, 3.84f, "arch_facade", stucco, roughness = 0.78f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(4.55f, 5.18f, 0f, 13.0f, -3.84f, 3.84f, "arch_facade", stucco, roughness = 0.78f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-1.7f, -1.0f, 0f, 12.8f, -3.86f, 3.86f, "arch_facade", stucco, roughness = 0.78f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(1.0f, 1.7f, 0f, 12.8f, -3.86f, 3.86f, "arch_facade", stucco, roughness = 0.78f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-5.3f, 5.3f, 12.6f, 13.4f, -3.9f, 3.9f, "arch_trim", floatArrayOf(0.32f, 0.29f, 0.26f, 1f), roughness = 0.8f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-1.6f, 1.6f, 13.4f, 14.3f, -1.2f, 1.2f, "arch_roof", floatArrayOf(0.34f, 0.36f, 0.40f, 1f), roughness = 0.75f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(2.2f, 3.4f, 13.4f, 14.7f, -1.8f, -0.6f, "arch_simtank", floatArrayOf(0.08f, 0.44f, 0.78f, 1f), roughness = 0.36f)
        )
        for (h in listOf(3.4f, 6.4f, 9.4f)) {
            parts.add(BoxMeshPart(-4.8f, 4.8f, h, h + 0.38f, -4.35f, 4.35f, "arch_balcony", floatArrayOf(0.64f, 0.63f, 0.60f, 1f), roughness = 0.74f, texSlot = TexSlot.SIDEWALK_PAVER))
            parts.add(BoxMeshPart(-4.7f, 4.7f, h + 0.38f, h + 0.86f, 4.22f, 4.34f, "arch_steel", floatArrayOf(0.24f, 0.26f, 0.30f, 1f), metallic = 0.65f, roughness = 0.42f))
        }
        return parts
    }

    private fun buildResidentialHouseParts(variant: Int): List<BoxMeshPart> {
        val wall = when (variant % 4) {
            0 -> floatArrayOf(0.84f, 0.73f, 0.56f, 1f)
            1 -> floatArrayOf(0.68f, 0.78f, 0.72f, 1f)
            2 -> floatArrayOf(0.82f, 0.64f, 0.52f, 1f)
            else -> floatArrayOf(0.80f, 0.76f, 0.68f, 1f)
        }
        val roof = when (variant % 3) {
            0 -> floatArrayOf(0.68f, 0.28f, 0.19f, 1f)
            1 -> floatArrayOf(0.18f, 0.44f, 0.34f, 1f)
            else -> floatArrayOf(0.22f, 0.34f, 0.50f, 1f)
        }
        val trim = floatArrayOf(0.32f, 0.28f, 0.24f, 1f)
        return listOf(
            BoxMeshPart(-3.9f, 3.9f, 0f, 0.45f, -3.4f, 3.4f, "arch_plinth", floatArrayOf(0.45f, 0.44f, 0.42f, 1f), roughness = 0.85f, texSlot = TexSlot.SIDEWALK_PAVER),
            BoxMeshPart(-3.6f, 3.6f, 0.45f, 3.6f, -3.0f, 2.8f, "arch_facade", wall, roughness = 0.82f, texSlot = TexSlot.BRICK_FACADE),
            // Front & side glazed windows + mullions
            BoxMeshPart(-2.7f, -1.2f, 1.3f, 2.6f, 2.75f, 2.88f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.05f, 0.06f, 0.07f), metallic = 0.5f, roughness = 0.18f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-2.85f, -1.05f, 1.15f, 1.32f, 2.75f, 3.04f, "arch_trim", trim, roughness = 0.78f),
            BoxMeshPart(1.2f, 2.7f, 1.3f, 2.6f, 2.75f, 2.88f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.05f, 0.06f, 0.07f), metallic = 0.5f, roughness = 0.18f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(1.05f, 2.85f, 1.15f, 1.32f, 2.75f, 3.04f, "arch_trim", trim, roughness = 0.78f),
            BoxMeshPart(-3.66f, 3.66f, 1.35f, 2.55f, -1.4f, 0.8f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.04f, 0.05f, 0.07f), metallic = 0.48f, roughness = 0.20f, texSlot = TexSlot.CURTAIN_GLASS),
            // Veranda doorway & columns
            BoxMeshPart(-0.55f, 0.55f, 0.45f, 2.55f, 2.74f, 2.86f, "arch_door", floatArrayOf(0.32f, 0.18f, 0.10f, 1f), roughness = 0.65f),
            BoxMeshPart(-3.55f, -3.28f, 0.35f, 3.6f, 3.28f, 3.55f, "arch_trim", trim, roughness = 0.72f),
            BoxMeshPart(3.28f, 3.55f, 0.35f, 3.6f, 3.28f, 3.55f, "arch_trim", trim, roughness = 0.72f),
            BoxMeshPart(-3.7f, 3.7f, 0f, 0.35f, 2.8f, 3.6f, "arch_veranda", floatArrayOf(0.56f, 0.54f, 0.52f, 1f), roughness = 0.85f, texSlot = TexSlot.SIDEWALK_PAVER),
            BoxMeshPart(-4.2f, 4.2f, 3.50f, 3.65f, -3.5f, 3.65f, "arch_trim", trim, roughness = 0.72f),
            BoxMeshPart(-4.15f, 4.15f, 3.6f, 4.35f, -3.45f, 3.55f, "arch_roof", roof, metallic = 0.28f, roughness = 0.52f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-3.0f, 3.0f, 4.35f, 5.15f, -2.35f, 2.35f, "arch_roof", roof, metallic = 0.28f, roughness = 0.52f, texSlot = TexSlot.CORRUGATED)
        )
    }

    private fun buildShoppingMallParts(variant: Int): List<BoxMeshPart> {
        val bannerColor = when (variant % 3) {
            0 -> floatArrayOf(0.88f, 0.28f, 0.18f, 1f)
            1 -> floatArrayOf(0.08f, 0.54f, 0.76f, 1f)
            else -> floatArrayOf(0.86f, 0.64f, 0.12f, 1f)
        }
        return listOf(
            BoxMeshPart(-6.8f, 6.8f, 0f, 9.6f, -5.2f, 5.2f, "arch_facade", floatArrayOf(0.72f, 0.70f, 0.66f, 1f), roughness = 0.72f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-4.6f, 4.6f, 0.4f, 7.6f, -5.28f, 5.32f, "arch_window_glass", glassColor(true), emissiveColor = floatArrayOf(0.10f, 0.12f, 0.16f), metallic = 0.7f, roughness = 0.16f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-5.8f, 5.8f, 0.2f, 3.6f, 5.26f, 5.36f, "arch_shopfront_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), roughness = 0.24f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-7.0f, 7.0f, 7.8f, 9.8f, -5.4f, 5.4f, "arch_signage", bannerColor, emissiveColor = floatArrayOf(bannerColor[0] * 0.16f, bannerColor[1] * 0.16f, bannerColor[2] * 0.16f), roughness = 0.38f),
            BoxMeshPart(-5.2f, 5.2f, 3.8f, 4.3f, 5.2f, 6.5f, "arch_canopy", floatArrayOf(0.20f, 0.22f, 0.26f, 1f), metallic = 0.4f, roughness = 0.38f),
            BoxMeshPart(-3.6f, 3.6f, 9.6f, 10.6f, -2.2f, 2.2f, "arch_window_glass", glassColor(), metallic = 0.65f, roughness = 0.15f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-5.8f, -4.5f, 9.6f, 10.4f, -3.0f, -1.5f, "arch_steel", floatArrayOf(0.55f, 0.58f, 0.60f, 1f), metallic = 0.5f, roughness = 0.45f, texSlot = TexSlot.CORRUGATED)
        )
    }

    private fun buildSupermarketParts(variant: Int): List<BoxMeshPart> {
        val accent = if (variant % 2 == 0) floatArrayOf(0.10f, 0.58f, 0.32f, 1f) else floatArrayOf(0.84f, 0.50f, 0.10f, 1f)
        return listOf(
            BoxMeshPart(-5.4f, 5.4f, 0f, 6.2f, -4.2f, 4.2f, "arch_facade", floatArrayOf(0.76f, 0.72f, 0.65f, 1f), roughness = 0.74f, texSlot = TexSlot.BRICK_FACADE),
            BoxMeshPart(-4.5f, 4.5f, 0.2f, 3.8f, 4.16f, 4.28f, "arch_window_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), emissiveColor = floatArrayOf(0.08f, 0.10f, 0.12f), metallic = 0.52f, roughness = 0.20f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-5.6f, 5.6f, 4.2f, 6.5f, -4.35f, 4.55f, "arch_signage", accent, emissiveColor = floatArrayOf(accent[0] * 0.14f, accent[1] * 0.14f, accent[2] * 0.14f), roughness = 0.42f),
            BoxMeshPart(-3.8f, 3.8f, 3.6f, 4.05f, 4.35f, 5.3f, "arch_canopy", accent, roughness = 0.45f),
            BoxMeshPart(-5.4f, 5.4f, 6.5f, 6.9f, -4.2f, 4.2f, "arch_roof", floatArrayOf(0.28f, 0.30f, 0.32f, 1f), roughness = 0.75f, texSlot = TexSlot.CORRUGATED)
        )
    }

    private fun buildHotelParts(variant: Int): List<BoxMeshPart> {
        val accent = if (variant % 2 == 0) floatArrayOf(0.0f, 0.58f, 0.70f, 1f) else floatArrayOf(0.82f, 0.60f, 0.18f, 1f)
        val wallColor = if (variant % 2 == 0) floatArrayOf(0.78f, 0.73f, 0.64f, 1f) else floatArrayOf(0.72f, 0.66f, 0.58f, 1f)
        val parts = mutableListOf(
            BoxMeshPart(-5.6f, 5.6f, 0f, 4.2f, -4.4f, 4.4f, "arch_podium", floatArrayOf(0.56f, 0.54f, 0.50f, 1f), roughness = 0.68f, texSlot = TexSlot.SIDEWALK_PAVER),
            BoxMeshPart(-5.2f, 5.2f, 4.2f, 20.6f, -4.0f, 4.0f, "arch_facade", wallColor, roughness = 0.62f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-4.4f, 4.4f, 4.6f, 19.8f, -4.08f, 4.08f, "arch_window_glass", glassColor(true), emissiveColor = floatArrayOf(0.08f, 0.08f, 0.10f), metallic = 0.68f, roughness = 0.16f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-3.4f, 3.4f, 3.6f, 4.2f, 4.4f, 6.0f, "arch_canopy", accent, metallic = 0.25f, roughness = 0.36f),
            BoxMeshPart(-5.5f, 5.5f, 20.6f, 22.0f, -4.3f, 4.3f, "arch_trim", accent, roughness = 0.4f),
            BoxMeshPart(2.2f, 3.8f, 22.0f, 23.4f, -2.2f, -0.8f, "arch_simtank", floatArrayOf(0.08f, 0.42f, 0.76f, 1f), roughness = 0.38f)
        )
        for (h in listOf(7.4f, 10.6f, 13.8f, 17.0f)) {
            parts.add(BoxMeshPart(-5.4f, 5.4f, h, h + 0.36f, -4.55f, 4.55f, "arch_balcony", floatArrayOf(0.68f, 0.68f, 0.66f, 1f), roughness = 0.62f, texSlot = TexSlot.SIDEWALK_PAVER))
            parts.add(BoxMeshPart(-5.3f, 5.3f, h + 0.36f, h + 0.82f, 4.42f, 4.54f, "arch_steel", accent, metallic = 0.55f, roughness = 0.40f))
        }
        return parts
    }

    private fun buildWarehouseParts(variant: Int): List<BoxMeshPart> {
        val steel = if (variant % 2 == 0) floatArrayOf(0.38f, 0.45f, 0.52f, 1f) else floatArrayOf(0.50f, 0.42f, 0.35f, 1f)
        return listOf(
            BoxMeshPart(-6.4f, 6.4f, 0f, 7.6f, -4.8f, 4.8f, "arch_steel", steel, metallic = 0.55f, roughness = 0.48f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-6.6f, 6.6f, 7.6f, 8.3f, -5.0f, 5.0f, "arch_roof", floatArrayOf(0.24f, 0.27f, 0.30f, 1f), metallic = 0.5f, roughness = 0.52f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-4.2f, 4.2f, 8.3f, 8.9f, -2.8f, 2.8f, "arch_roof", floatArrayOf(0.28f, 0.31f, 0.35f, 1f), metallic = 0.5f, roughness = 0.52f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-4.5f, -1.3f, 0f, 4.8f, 4.75f, 4.92f, "arch_door", floatArrayOf(0.22f, 0.24f, 0.26f, 1f), metallic = 0.65f, roughness = 0.42f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(1.3f, 4.5f, 0f, 4.8f, 4.75f, 4.92f, "arch_door", floatArrayOf(0.22f, 0.24f, 0.26f, 1f), metallic = 0.65f, roughness = 0.42f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-6.48f, 6.48f, 5.2f, 5.7f, -4.88f, 4.88f, "arch_trim", floatArrayOf(0.92f, 0.64f, 0.10f, 1f), roughness = 0.45f),
            BoxMeshPart(-5.2f, 5.2f, 6.1f, 7.1f, -4.86f, 4.86f, "arch_window_glass", glassColor(), metallic = 0.5f, roughness = 0.22f, texSlot = TexSlot.CURTAIN_GLASS)
        )
    }

    private fun buildRestaurantParts(variant: Int): List<BoxMeshPart> {
        val awning = if (variant % 2 == 0) floatArrayOf(0.84f, 0.22f, 0.18f, 1f) else floatArrayOf(0.12f, 0.56f, 0.36f, 1f)
        return listOf(
            BoxMeshPart(-4.2f, 4.2f, 0f, 5.0f, -3.4f, 3.4f, "arch_facade", floatArrayOf(0.82f, 0.68f, 0.52f, 1f), roughness = 0.78f, texSlot = TexSlot.BRICK_FACADE),
            BoxMeshPart(-3.5f, 3.5f, 0.3f, 3.1f, 3.36f, 3.48f, "arch_window_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), emissiveColor = floatArrayOf(0.12f, 0.10f, 0.06f), metallic = 0.48f, roughness = 0.20f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-4.4f, 4.4f, 3.0f, 3.7f, 3.4f, 4.7f, "arch_canopy", awning, roughness = 0.52f),
            BoxMeshPart(-4.4f, 4.4f, 5.0f, 5.8f, -3.6f, 3.6f, "arch_roof", floatArrayOf(0.32f, 0.26f, 0.22f, 1f), roughness = 0.78f, texSlot = TexSlot.CORRUGATED),
            BoxMeshPart(-4.2f, 4.2f, 0f, 0.22f, 3.4f, 4.9f, "arch_plinth", floatArrayOf(0.56f, 0.46f, 0.36f, 1f), roughness = 0.82f, texSlot = TexSlot.SIDEWALK_PAVER)
        )
    }

    private fun buildCommercialPlazaParts(variant: Int): List<BoxMeshPart> {
        val facade = if (variant % 2 == 0) floatArrayOf(0.72f, 0.66f, 0.58f, 1f) else floatArrayOf(0.56f, 0.63f, 0.70f, 1f)
        val trim = floatArrayOf(0.24f, 0.26f, 0.30f, 1f)
        return listOf(
            BoxMeshPart(-4.8f, 4.8f, 0f, 3.8f, -4.0f, 4.0f, "arch_window_glass", floatArrayOf(0.95f, 0.95f, 0.95f, 1f), emissiveColor = floatArrayOf(0.08f, 0.09f, 0.10f), metallic = 0.55f, roughness = 0.20f, texSlot = TexSlot.SHOPFRONT),
            BoxMeshPart(-4.8f, 4.8f, 3.8f, 10.8f, -4.0f, 4.0f, "arch_facade", facade, roughness = 0.72f, texSlot = TexSlot.BRICK_FACADE),
            BoxMeshPart(-3.9f, 3.9f, 4.6f, 10.0f, -4.08f, 4.08f, "arch_window_glass", glassColor(), emissiveColor = floatArrayOf(0.04f, 0.06f, 0.09f), metallic = 0.62f, roughness = 0.16f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-4.9f, -4.3f, 0f, 10.8f, -4.15f, 4.15f, "arch_facade", facade, roughness = 0.68f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(4.3f, 4.9f, 0f, 10.8f, -4.15f, 4.15f, "arch_facade", facade, roughness = 0.68f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-0.35f, 0.35f, 3.8f, 10.8f, -4.15f, 4.15f, "arch_trim", trim, roughness = 0.58f),
            BoxMeshPart(-5.0f, 5.0f, 3.5f, 4.15f, -4.5f, 4.5f, "arch_canopy", floatArrayOf(0.24f, 0.28f, 0.34f, 1f), roughness = 0.48f),
            BoxMeshPart(-5.0f, 5.0f, 10.8f, 11.5f, -4.2f, 4.2f, "arch_roof", floatArrayOf(0.28f, 0.30f, 0.33f, 1f), roughness = 0.72f, texSlot = TexSlot.CORRUGATED)
        )
    }

    private fun buildParkingGarageParts(): List<BoxMeshPart> {
        val concrete = floatArrayOf(0.56f, 0.57f, 0.59f, 1f)
        val parts = mutableListOf(
            BoxMeshPart(-5.2f, 5.2f, 0f, 11.6f, -3.8f, 3.8f, "arch_interior", floatArrayOf(0.14f, 0.15f, 0.17f, 1f), roughness = 0.90f),
            BoxMeshPart(-6.1f, -3.8f, 0f, 13.0f, 2.4f, 4.7f, "arch_facade", floatArrayOf(0.46f, 0.48f, 0.52f, 1f), roughness = 0.72f, texSlot = TexSlot.OFFICE_CONCRETE),
            BoxMeshPart(-5.6f, -4.3f, 1.8f, 9.2f, 4.66f, 4.80f, "arch_window_glass", glassColor(true), emissiveColor = floatArrayOf(0.05f, 0.08f, 0.12f), metallic = 0.65f, roughness = 0.14f, texSlot = TexSlot.CURTAIN_GLASS),
            BoxMeshPart(-5.8f, -4.1f, 9.6f, 11.6f, 4.65f, 4.82f, "arch_signage", floatArrayOf(0.08f, 0.55f, 0.92f, 1f), emissiveColor = floatArrayOf(0.04f, 0.22f, 0.42f), roughness = 0.35f)
        )
        for (h in listOf(0.0f, 3.2f, 6.4f, 9.6f, 12.2f)) {
            parts.add(BoxMeshPart(-6.0f, 6.0f, h, h + 0.85f, -4.6f, 4.6f, "arch_concrete", concrete, roughness = 0.84f, texSlot = TexSlot.OFFICE_CONCRETE))
        }
        for (px in listOf(-5.9f, 0f, 5.9f)) {
            parts.add(BoxMeshPart(px - 0.32f, px + 0.32f, 0f, 12.5f, -4.62f, -4.0f, "arch_concrete", concrete, roughness = 0.84f, texSlot = TexSlot.OFFICE_CONCRETE))
            parts.add(BoxMeshPart(px - 0.32f, px + 0.32f, 0f, 12.5f, 4.0f, 4.62f, "arch_concrete", concrete, roughness = 0.84f, texSlot = TexSlot.OFFICE_CONCRETE))
        }
        return parts
    }

    fun buildBlockSidewalkPlinthGlb(textures: Phase2Textures? = null): ByteBuffer {
        val parts = listOf(
            BoxMeshPart(-14.7f, 14.7f, 0f, 0.14f, -14.7f, 14.7f, "arch_curb", floatArrayOf(0.56f, 0.57f, 0.59f, 1f), roughness = 0.90f, texSlot = TexSlot.SIDEWALK_PAVER),
            BoxMeshPart(-13.8f, 13.8f, 0.11f, 0.16f, -13.8f, 13.8f, "arch_paving", floatArrayOf(0.76f, 0.78f, 0.80f, 1f), roughness = 0.88f, texSlot = TexSlot.SIDEWALK_PAVER)
        )
        return packMultiBoxGlb(parts, textures)
    }

    fun buildParkingLotSurfaceGlb(textures: Phase2Textures? = null): ByteBuffer {
        val parts = mutableListOf(
            BoxMeshPart(-6.5f, 6.5f, 0.15f, 0.19f, -5.0f, 5.0f, "arch_asphalt", floatArrayOf(0.78f, 0.80f, 0.84f, 1f), roughness = 0.90f, texSlot = TexSlot.ASPHALT)
        )
        for (x in listOf(-4.5f, -1.5f, 1.5f, 4.5f)) {
            parts.add(BoxMeshPart(x - 0.08f, x + 0.08f, 0.17f, 0.21f, -4.4f, -1.2f, "arch_paint", floatArrayOf(0.88f, 0.88f, 0.86f, 1f), roughness = 0.65f))
            parts.add(BoxMeshPart(x - 0.08f, x + 0.08f, 0.17f, 0.21f, 1.2f, 4.4f, "arch_paint", floatArrayOf(0.88f, 0.88f, 0.86f, 1f), roughness = 0.65f))
        }
        return packMultiBoxGlb(parts, textures)
    }

    fun buildAirportRunwayGlb(textures: Phase2Textures? = null): ByteBuffer {
        val parts = mutableListOf(
            BoxMeshPart(-13.5f, 13.5f, 0.15f, 0.20f, -5.5f, 5.5f, "arch_tarmac", floatArrayOf(0.82f, 0.84f, 0.88f, 1f), roughness = 0.86f, texSlot = TexSlot.ASPHALT)
        )
        for (dx in listOf(-10f, -5f, 0f, 5f, 10f)) {
            parts.add(BoxMeshPart(dx - 1.4f, dx + 1.4f, 0.18f, 0.22f, -0.25f, 0.25f, "arch_paint", floatArrayOf(0.92f, 0.84f, 0.20f, 1f), roughness = 0.55f))
        }
        return packMultiBoxGlb(parts, textures)
    }

    fun buildBeachSandStripGlb(textures: Phase2Textures? = null): ByteBuffer {
        return packMultiBoxGlb(
            listOf(
                // Golden Dar coastline beach sand
                BoxMeshPart(-10.5f, 9.2f, -0.02f, 0.07f, -112f, 112f, "arch_sand", floatArrayOf(0.94f, 0.87f, 0.72f, 1f), roughness = 0.94f, texSlot = TexSlot.SAND),
                // Wet shoreline sand transition next to surf
                BoxMeshPart(-12.2f, -10.3f, -0.04f, 0.03f, -112f, 112f, "arch_wet_sand", floatArrayOf(0.68f, 0.60f, 0.46f, 1f), roughness = 0.46f, texSlot = TexSlot.SAND),
                // Coco Beach stone boardwalk & seawall coping beside coastal road
                BoxMeshPart(9.0f, 11.4f, 0.02f, 0.24f, -110f, 110f, "arch_seawall_walk", floatArrayOf(0.70f, 0.68f, 0.64f, 1f), roughness = 0.82f, texSlot = TexSlot.SIDEWALK_PAVER),
                BoxMeshPart(8.8f, 9.3f, 0.20f, 0.62f, -110f, 110f, "arch_seawall_curb", floatArrayOf(0.56f, 0.55f, 0.52f, 1f), roughness = 0.80f, texSlot = TexSlot.OFFICE_CONCRETE)
            ),
            textures
        )
    }

    fun buildOceanWaterGlb(textures: Phase2Textures? = null): ByteBuffer {
        return packMultiBoxGlb(
            listOf(
                // Deep Indian Ocean horizon
                BoxMeshPart(-45f, 41.5f, -0.10f, -0.01f, -155f, 155f, "arch_ocean", floatArrayOf(0.04f, 0.40f, 0.62f, 0.94f), emissiveColor = floatArrayOf(0.01f, 0.06f, 0.10f), metallic = 0.38f, roughness = 0.10f, texSlot = TexSlot.OCEAN),
                // Bright turquoise shallow tide & surf foam ribbon
                BoxMeshPart(41.2f, 45.2f, -0.06f, 0.015f, -148f, 148f, "arch_surf", floatArrayOf(0.62f, 0.90f, 0.95f, 0.86f), emissiveColor = floatArrayOf(0.10f, 0.18f, 0.22f), metallic = 0.12f, roughness = 0.24f, alphaBlend = true)
            ),
            textures
        )
    }

    fun buildUrbanShadeTreeGlb(): ByteBuffer {
        val parts = listOf(
            BoxMeshPart(-0.24f, 0.24f, 0f, 2.8f, -0.24f, 0.24f, "arch_bark", floatArrayOf(0.36f, 0.25f, 0.16f, 1f), roughness = 0.92f),
            BoxMeshPart(-1.9f, 1.9f, 2.5f, 4.4f, -1.9f, 1.9f, "arch_foliage_dark", floatArrayOf(0.14f, 0.42f, 0.18f, 1f), roughness = 0.85f),
            BoxMeshPart(-1.4f, 1.4f, 4.2f, 5.7f, -1.4f, 1.4f, "arch_foliage_bright", floatArrayOf(0.18f, 0.52f, 0.22f, 1f), roughness = 0.82f)
        )
        return packMultiBoxGlb(parts)
    }

    /**
     * Compact parked urban sedan (mounted statically in parking bays & curb shoulders).
     */
    fun buildParkedCarGlb(variant: Int = 0): ByteBuffer {
        val paint = when (variant % 5) {
            0 -> floatArrayOf(0.16f, 0.42f, 0.72f, 1f) // Cobalt blue
            1 -> floatArrayOf(0.76f, 0.78f, 0.82f, 1f) // Silver mist
            2 -> floatArrayOf(0.72f, 0.18f, 0.20f, 1f) // Ruby red
            3 -> floatArrayOf(0.14f, 0.48f, 0.34f, 1f) // Emerald
            else -> floatArrayOf(0.84f, 0.64f, 0.16f, 1f) // Taxi gold
        }
        val trim = floatArrayOf(0.12f, 0.13f, 0.15f, 1f)
        val glass = floatArrayOf(0.14f, 0.22f, 0.28f, 1f)
        val tire = floatArrayOf(0.08f, 0.08f, 0.09f, 1f)
        val rim = floatArrayOf(0.72f, 0.75f, 0.78f, 1f)
        val parts = listOf(
            // Chassis body
            BoxMeshPart(-0.90f, 0.90f, 0.28f, 0.86f, -2.02f, 2.02f, "parked_body", paint, metallic = 0.55f, roughness = 0.26f),
            // Cabin & glass greenhouse
            BoxMeshPart(-0.78f, 0.78f, 0.86f, 1.38f, -1.05f, 0.85f, "parked_glass", glass, metallic = 0.70f, roughness = 0.10f),
            // Roof panel
            BoxMeshPart(-0.76f, 0.76f, 1.35f, 1.42f, -0.95f, 0.72f, "parked_roof", paint, metallic = 0.55f, roughness = 0.26f),
            // Bumpers
            BoxMeshPart(-0.92f, 0.92f, 0.20f, 0.42f, 1.94f, 2.10f, "parked_bumper", trim, roughness = 0.65f),
            BoxMeshPart(-0.92f, 0.92f, 0.20f, 0.42f, -2.10f, -1.94f, "parked_bumper", trim, roughness = 0.65f),
            // Wheels & metallic hubs
            BoxMeshPart(-0.95f, -0.75f, 0f, 0.58f, 0.98f, 1.56f, "parked_tire", tire, roughness = 0.88f),
            BoxMeshPart(0.75f, 0.95f, 0f, 0.58f, 0.98f, 1.56f, "parked_tire", tire, roughness = 0.88f),
            BoxMeshPart(-0.95f, -0.75f, 0f, 0.58f, -1.56f, -0.98f, "parked_tire", tire, roughness = 0.88f),
            BoxMeshPart(0.75f, 0.95f, 0f, 0.58f, -1.56f, -0.98f, "parked_tire", tire, roughness = 0.88f),
            BoxMeshPart(-0.96f, -0.74f, 0.14f, 0.44f, 1.12f, 1.42f, "parked_rim", rim, metallic = 0.8f, roughness = 0.25f),
            BoxMeshPart(0.74f, 0.96f, 0.14f, 0.44f, 1.12f, 1.42f, "parked_rim", rim, metallic = 0.8f, roughness = 0.25f),
            // Headlamps & tail lamps
            BoxMeshPart(-0.80f, -0.46f, 0.48f, 0.68f, 2.01f, 2.06f, "parked_headlamp", floatArrayOf(0.95f, 0.96f, 1f, 1f), roughness = 0.15f),
            BoxMeshPart(0.46f, 0.80f, 0.48f, 0.68f, 2.01f, 2.06f, "parked_headlamp", floatArrayOf(0.95f, 0.96f, 1f, 1f), roughness = 0.15f),
            BoxMeshPart(-0.80f, -0.44f, 0.50f, 0.70f, -2.06f, -2.01f, "parked_taillamp", floatArrayOf(0.82f, 0.12f, 0.12f, 1f), roughness = 0.2f),
            BoxMeshPart(0.44f, 0.80f, 0.50f, 0.70f, -2.06f, -2.01f, "parked_taillamp", floatArrayOf(0.82f, 0.12f, 0.12f, 1f), roughness = 0.2f)
        )
        return packMultiBoxGlb(parts)
    }

    /**
     * Dar es Salaam Boda-Boda motorcycle + helmeted rider for agile moving street traffic.
     */
    fun buildBodaBodaGlb(riderAccentR: Float = 0.92f, riderAccentG: Float = 0.46f, riderAccentB: Float = 0.08f): ByteBuffer {
        val frame = floatArrayOf(0.76f, 0.14f, 0.16f, 1f)
        val tire = floatArrayOf(0.08f, 0.08f, 0.09f, 1f)
        val steel = floatArrayOf(0.68f, 0.72f, 0.76f, 1f)
        val jacket = floatArrayOf(riderAccentR, riderAccentG, riderAccentB, 1f)
        val jeans = floatArrayOf(0.14f, 0.20f, 0.34f, 1f)
        val helmet = floatArrayOf(0.96f, 0.80f, 0.12f, 1f)
        val parts = listOf(
            // Front & rear tires
            BoxMeshPart(-0.08f, 0.08f, 0f, 0.58f, 0.45f, 1.02f, "boda_tire", tire, roughness = 0.88f),
            BoxMeshPart(-0.08f, 0.08f, 0f, 0.58f, -1.02f, -0.45f, "boda_tire", tire, roughness = 0.88f),
            // Engine, frame & fuel tank
            BoxMeshPart(-0.16f, 0.16f, 0.32f, 0.72f, -0.42f, 0.46f, "boda_engine", steel, metallic = 0.72f, roughness = 0.34f),
            BoxMeshPart(-0.14f, 0.14f, 0.68f, 0.92f, 0.12f, 0.62f, "boda_tank", frame, metallic = 0.5f, roughness = 0.28f),
            BoxMeshPart(-0.15f, 0.15f, 0.64f, 0.82f, -0.68f, 0.14f, "boda_seat", floatArrayOf(0.12f, 0.12f, 0.14f, 1f), roughness = 0.82f),
            // Handlebars + headlamp + taillight
            BoxMeshPart(-0.36f, 0.36f, 0.96f, 1.04f, 0.52f, 0.64f, "boda_bar", steel, metallic = 0.7f, roughness = 0.3f),
            BoxMeshPart(-0.09f, 0.09f, 0.80f, 0.96f, 0.64f, 0.74f, "boda_headlamp", floatArrayOf(1f, 0.96f, 0.86f, 1f), emissiveColor = floatArrayOf(1.6f, 1.4f, 1.1f), roughness = 0.15f),
            BoxMeshPart(-0.08f, 0.08f, 0.68f, 0.80f, -0.96f, -0.88f, "boda_tail", floatArrayOf(0.95f, 0.12f, 0.12f, 1f), emissiveColor = floatArrayOf(1.4f, 0.1f, 0.1f), roughness = 0.2f),
            // Rider legs, reflector vest torso, arms & safety helmet
            BoxMeshPart(-0.22f, -0.10f, 0.38f, 0.82f, -0.20f, 0.18f, "boda_legs", jeans, roughness = 0.82f),
            BoxMeshPart(0.10f, 0.22f, 0.38f, 0.82f, -0.20f, 0.18f, "boda_legs", jeans, roughness = 0.82f),
            BoxMeshPart(-0.18f, 0.18f, 0.82f, 1.38f, -0.34f, -0.02f, "boda_rider_vest", jacket, roughness = 0.65f),
            BoxMeshPart(-0.28f, -0.16f, 0.96f, 1.28f, -0.04f, 0.52f, "boda_arms", jacket, roughness = 0.7f),
            BoxMeshPart(0.16f, 0.28f, 0.96f, 1.28f, -0.04f, 0.52f, "boda_arms", jacket, roughness = 0.7f),
            BoxMeshPart(-0.12f, 0.12f, 1.38f, 1.64f, -0.24f, 0.04f, "boda_helmet", helmet, metallic = 0.3f, roughness = 0.28f)
        )
        return packMultiBoxGlb(parts)
    }

    fun buildStreetBenchGlb(): ByteBuffer {
        val wood = floatArrayOf(0.46f, 0.28f, 0.14f, 1f)
        val iron = floatArrayOf(0.15f, 0.16f, 0.18f, 1f)
        return packMultiBoxGlb(
            listOf(
                BoxMeshPart(-0.82f, -0.70f, 0f, 0.44f, -0.28f, 0.28f, "bench_iron", iron, metallic = 0.7f, roughness = 0.45f),
                BoxMeshPart(0.70f, 0.82f, 0f, 0.44f, -0.28f, 0.28f, "bench_iron", iron, metallic = 0.7f, roughness = 0.45f),
                BoxMeshPart(-0.90f, 0.90f, 0.42f, 0.50f, -0.30f, 0.30f, "bench_wood", wood, roughness = 0.76f),
                BoxMeshPart(-0.90f, 0.90f, 0.54f, 0.92f, -0.32f, -0.22f, "bench_wood", wood, roughness = 0.76f)
            )
        )
    }

    fun buildWasteBinGlb(): ByteBuffer {
        return packMultiBoxGlb(
            listOf(
                BoxMeshPart(-0.24f, 0.24f, 0f, 0.82f, -0.24f, 0.24f, "bin_body", floatArrayOf(0.12f, 0.46f, 0.28f, 1f), metallic = 0.35f, roughness = 0.55f),
                BoxMeshPart(-0.27f, 0.27f, 0.82f, 0.92f, -0.27f, 0.27f, "bin_lid", floatArrayOf(0.22f, 0.24f, 0.27f, 1f), metallic = 0.55f, roughness = 0.42f)
            )
        )
    }

    fun buildMarketDukaStallGlb(variant: Int = 0): ByteBuffer {
        val awning = when (variant % 3) {
            0 -> floatArrayOf(0.92f, 0.34f, 0.14f, 1f)
            1 -> floatArrayOf(0.08f, 0.58f, 0.44f, 1f)
            else -> floatArrayOf(0.90f, 0.70f, 0.12f, 1f)
        }
        val wood = floatArrayOf(0.48f, 0.32f, 0.18f, 1f)
        val crate = floatArrayOf(0.68f, 0.50f, 0.26f, 1f)
        return packMultiBoxGlb(
            listOf(
                BoxMeshPart(-1.35f, 1.35f, 0f, 0.95f, -0.65f, 0.65f, "stall_counter", wood, roughness = 0.82f),
                BoxMeshPart(-1.30f, -1.18f, 0.95f, 2.35f, -0.60f, -0.48f, "stall_post", wood, roughness = 0.82f),
                BoxMeshPart(1.18f, 1.30f, 0.95f, 2.35f, -0.60f, -0.48f, "stall_post", wood, roughness = 0.82f),
                BoxMeshPart(-1.50f, 1.50f, 2.25f, 2.52f, -0.80f, 0.95f, "stall_awning", awning, roughness = 0.68f),
                BoxMeshPart(-1.05f, -0.35f, 0.95f, 1.28f, -0.42f, 0.35f, "stall_crate", crate, roughness = 0.80f),
                BoxMeshPart(0.15f, 0.95f, 0.95f, 1.24f, -0.42f, 0.35f, "stall_produce", floatArrayOf(0.24f, 0.66f, 0.24f, 1f), roughness = 0.78f)
            )
        )
    }

    fun buildPlanterBoxGlb(): ByteBuffer {
        return packMultiBoxGlb(
            listOf(
                BoxMeshPart(-0.95f, 0.95f, 0f, 0.48f, -0.48f, 0.48f, "planter_stone", floatArrayOf(0.46f, 0.45f, 0.42f, 1f), roughness = 0.88f),
                BoxMeshPart(-0.82f, 0.82f, 0.46f, 0.54f, -0.36f, 0.36f, "planter_soil", floatArrayOf(0.24f, 0.18f, 0.12f, 1f), roughness = 0.95f),
                BoxMeshPart(-0.76f, 0.76f, 0.54f, 1.15f, -0.34f, 0.34f, "planter_shrub", floatArrayOf(0.14f, 0.48f, 0.19f, 1f), roughness = 0.82f)
            )
        )
    }

    fun buildBillboardGlb(variant: Int = 0): ByteBuffer {
        val boardColor = if (variant % 2 == 0) {
            floatArrayOf(0.10f, 0.48f, 0.78f, 1f)
        } else {
            floatArrayOf(0.86f, 0.24f, 0.18f, 1f)
        }
        return packMultiBoxGlb(
            listOf(
                BoxMeshPart(-0.22f, 0.22f, 0f, 4.2f, -0.22f, 0.22f, "bb_post", floatArrayOf(0.26f, 0.28f, 0.32f, 1f), metallic = 0.72f, roughness = 0.38f),
                BoxMeshPart(-3.1f, 3.1f, 3.6f, 6.2f, -0.18f, 0.18f, "arch_signage", boardColor, emissiveColor = floatArrayOf(boardColor[0] * 0.28f, boardColor[1] * 0.28f, boardColor[2] * 0.28f), roughness = 0.35f),
                BoxMeshPart(-3.2f, 3.2f, 3.45f, 3.6f, -0.24f, 0.24f, "bb_frame", floatArrayOf(0.18f, 0.20f, 0.24f, 1f), metallic = 0.6f, roughness = 0.42f)
            )
        )
    }

    fun buildContactShadowGlb(
        halfW: Float = 1.18f,
        halfD: Float = 2.25f,
        alpha: Float = 0.46f
    ): ByteBuffer {
        val sides = 16
        val posList = ArrayList<Float>()
        val normList = ArrayList<Float>()
        val idxList = ArrayList<Short>()

        posList.add(0f); posList.add(0.015f); posList.add(0f)
        normList.add(0f); normList.add(1f); normList.add(0f)

        for (i in 0..sides) {
            val theta = (i.toFloat() / sides) * (Math.PI * 2.0)
            posList.add(cos(theta).toFloat() * halfW)
            posList.add(0.015f)
            posList.add(sin(theta).toFloat() * halfD)
            normList.add(0f); normList.add(1f); normList.add(0f)
        }
        for (i in 1..sides) {
            idxList.add(0)
            idxList.add((i + 1).toShort())
            idxList.add(i.toShort())
        }

        val positions = posList.toFloatArray()
        val normals = normList.toFloatArray()
        val indices = idxList.toShortArray()
        val posBytes = positions.size * 4
        val normBytes = normals.size * 4
        val idxBytes = indices.size * 2
        val totalBin = posBytes + normBytes + idxBytes
        val vCount = positions.size / 3

        val json = """
            {
              "asset":{"version":"2.0"},
              "scene":0,
              "scenes":[{"nodes":[0]}],
              "nodes":[{"mesh":0}],
              "meshes":[{"primitives":[{"attributes":{"POSITION":0,"NORMAL":1},"indices":2,"material":0}]}],
              "materials":[{
                "name":"contact_shadow",
                "alphaMode":"BLEND",
                "doubleSided":true,
                "pbrMetallicRoughness":{
                  "baseColorFactor":[0.02,0.02,0.03,$alpha],
                  "metallicFactor":0.0,
                  "roughnessFactor":0.98
                }
              }],
              "buffers":[{"byteLength":$totalBin}],
              "bufferViews":[
                {"buffer":0,"byteOffset":0,"byteLength":$posBytes,"target":34962},
                {"buffer":0,"byteOffset":$posBytes,"byteLength":$normBytes,"target":34962},
                {"buffer":0,"byteOffset":${posBytes + normBytes},"byteLength":$idxBytes,"target":34963}
              ],
              "accessors":[
                {"bufferView":0,"componentType":5126,"count":$vCount,"type":"VEC3","min":[${-halfW},0.015,${-halfD}],"max":[$halfW,0.015,$halfD]},
                {"bufferView":1,"componentType":5126,"count":$vCount,"type":"VEC3"},
                {"bufferView":2,"componentType":5123,"count":${indices.size},"type":"SCALAR"}
              ]
            }
        """.trimIndent()

        val rawJsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJsonBytes.size % 4)) % 4
        val jsonChunkLen = rawJsonBytes.size + jsonPad
        val binPad = (4 - (totalBin % 4)) % 4
        val binChunkLen = totalBin + binPad
        val totalLen = 12 + 8 + jsonChunkLen + 8 + binChunkLen
        val buf = ByteBuffer.allocateDirect(totalLen).order(ByteOrder.LITTLE_ENDIAN)

        buf.putInt(0x46546C67)
        buf.putInt(2)
        buf.putInt(totalLen)
        buf.putInt(jsonChunkLen)
        buf.putInt(0x4E4F534A)
        buf.put(rawJsonBytes)
        repeat(jsonPad) { buf.put(0x20.toByte()) }
        buf.putInt(binChunkLen)
        buf.putInt(0x004E4942)
        positions.forEach { buf.putFloat(it) }
        normals.forEach { buf.putFloat(it) }
        indices.forEach { buf.putShort(it) }
        repeat(binPad) { buf.put(0.toByte()) }
        buf.flip()
        return buf
    }

    private fun packMultiBoxGlb(
        parts: List<BoxMeshPart>,
        textures: Phase2Textures? = null
    ): ByteBuffer {
        val posList = ArrayList<Float>(parts.size * 72)
        val normList = ArrayList<Float>(parts.size * 72)
        val uvList = ArrayList<Float>(parts.size * 48)
        val idxList = ArrayList<Short>(parts.size * 36)
        val primitivesJson = StringBuilder()
        val materialsJson = StringBuilder()
        val bufferViewsJson = StringBuilder()
        val accessorsJson = StringBuilder()
        val imagesJson = StringBuilder()
        val texturesJson = StringBuilder()

        var byteOffset = 0
        var viewIndex = 0
        var accessorIndex = 0

        val embeddedTexIndices = LinkedHashMap<String, Int>()
        val extraBinChunks = ArrayList<ByteArray>()

        fun ensureTexture(texKey: String, bytes: ByteArray?): Int? {
            if (bytes == null || bytes.isEmpty()) return null
            embeddedTexIndices[texKey]?.let { return it }
            val pad = (4 - (byteOffset % 4)) % 4
            if (pad > 0) {
                extraBinChunks.add(ByteArray(pad))
                byteOffset += pad
            }
            val bvIdx = viewIndex++
            if (bufferViewsJson.isNotEmpty()) bufferViewsJson.append(',')
            bufferViewsJson.append("""{"buffer":0,"byteOffset":$byteOffset,"byteLength":${bytes.size}}""")
            extraBinChunks.add(bytes)
            byteOffset += bytes.size

            val imgIdx = embeddedTexIndices.size
            if (imagesJson.isNotEmpty()) imagesJson.append(',')
            imagesJson.append("""{"name":"$texKey","mimeType":"image/jpeg","bufferView":$bvIdx}""")
            if (texturesJson.isNotEmpty()) texturesJson.append(',')
            texturesJson.append("""{"name":"$texKey","sampler":0,"source":$imgIdx}""")
            embeddedTexIndices[texKey] = imgIdx
            return imgIdx
        }

        data class MatTexRefs(val baseIdx: Int?, val normalIdx: Int?, val roughIdx: Int?)

        fun resolveSlotTextures(slot: TexSlot): MatTexRefs {
            if (textures == null || slot == TexSlot.NONE) return MatTexRefs(null, null, null)
            return when (slot) {
                TexSlot.CURTAIN_GLASS -> MatTexRefs(
                    ensureTexture("glass_a", textures.curtainGlassAlbedo),
                    ensureTexture("glass_n", textures.curtainGlassNormal),
                    ensureTexture("glass_r", textures.curtainGlassRough)
                )
                TexSlot.BRICK_FACADE -> MatTexRefs(
                    ensureTexture("brick_a", textures.brickFacadeAlbedo),
                    ensureTexture("brick_n", textures.brickFacadeNormal),
                    null
                )
                TexSlot.OFFICE_CONCRETE -> MatTexRefs(
                    ensureTexture("conc_a", textures.officeConcreteAlbedo),
                    ensureTexture("conc_n", textures.officeConcreteNormal),
                    null
                )
                TexSlot.SHOPFRONT -> MatTexRefs(
                    ensureTexture("shop_a", textures.shopfrontAlbedo),
                    null,
                    null
                )
                TexSlot.CORRUGATED -> MatTexRefs(
                    ensureTexture("corr_a", textures.corrugatedAlbedo),
                    ensureTexture("corr_n", textures.corrugatedNormal),
                    null
                )
                TexSlot.SIDEWALK_PAVER -> MatTexRefs(
                    ensureTexture("paver_a", textures.sidewalkPaverAlbedo),
                    ensureTexture("paver_n", textures.sidewalkPaverNormal),
                    null
                )
                TexSlot.ASPHALT -> MatTexRefs(
                    ensureTexture("asphalt_a", textures.asphaltAlbedo),
                    ensureTexture("asphalt_n", textures.asphaltNormal),
                    null
                )
                TexSlot.SAND -> MatTexRefs(
                    ensureTexture("sand_a", textures.sandAlbedo),
                    ensureTexture("sand_n", textures.sandNormal),
                    null
                )
                TexSlot.OCEAN -> MatTexRefs(
                    null,
                    ensureTexture("ocean_n", textures.oceanNormal),
                    null
                )
                TexSlot.NONE -> MatTexRefs(null, null, null)
            }
        }

        val partRefs = parts.map { resolveSlotTextures(it.texSlot) }

        parts.forEachIndexed { idx, p ->
            val dx = max(0.25f, p.maxX - p.minX)
            val dy = max(0.25f, p.maxY - p.minY)
            val dz = max(0.25f, p.maxZ - p.minZ)
            val tile = p.texSlot.uvScaleMeters.coerceAtLeast(1.0f)
            val uX = dx / tile
            val vY = dy / tile
            val uZ = dz / tile

            val boxPos = floatArrayOf(
                p.minX, p.minY, p.maxZ, p.maxX, p.minY, p.maxZ, p.maxX, p.maxY, p.maxZ, p.minX, p.maxY, p.maxZ,
                p.maxX, p.minY, p.minZ, p.minX, p.minY, p.minZ, p.minX, p.maxY, p.minZ, p.maxX, p.maxY, p.minZ,
                p.minX, p.maxY, p.maxZ, p.maxX, p.maxY, p.maxZ, p.maxX, p.maxY, p.minZ, p.minX, p.maxY, p.minZ,
                p.minX, p.minY, p.minZ, p.maxX, p.minY, p.minZ, p.maxX, p.minY, p.maxZ, p.minX, p.minY, p.maxZ,
                p.maxX, p.minY, p.maxZ, p.maxX, p.minY, p.minZ, p.maxX, p.maxY, p.minZ, p.maxX, p.maxY, p.maxZ,
                p.minX, p.minY, p.minZ, p.minX, p.minY, p.maxZ, p.minX, p.maxY, p.maxZ, p.minX, p.maxY, p.minZ
            )
            val boxNorm = floatArrayOf(
                0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
                0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
                0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f,
                0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f,
                1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f,
                -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f
            )
            // World-proportional UVs per face (+Z, -Z, +Y, -Y, +X, -X)
            val boxUv = floatArrayOf(
                0f, vY, uX, vY, uX, 0f, 0f, 0f,
                0f, vY, uX, vY, uX, 0f, 0f, 0f,
                0f, uZ, uX, uZ, uX, 0f, 0f, 0f,
                0f, uZ, uX, uZ, uX, 0f, 0f, 0f,
                0f, vY, uZ, vY, uZ, 0f, 0f, 0f,
                0f, vY, uZ, vY, uZ, 0f, 0f, 0f
            )
            val boxIdx = shortArrayOf(
                0, 1, 2, 0, 2, 3,
                4, 5, 6, 4, 6, 7,
                8, 9, 10, 8, 10, 11,
                12, 13, 14, 12, 14, 15,
                16, 17, 18, 16, 18, 19,
                20, 21, 22, 20, 22, 23
            )
            boxPos.forEach { posList.add(it) }
            boxNorm.forEach { normList.add(it) }
            boxUv.forEach { uvList.add(it) }
            boxIdx.forEach { idxList.add(it) }

            val pad = (4 - (byteOffset % 4)) % 4
            if (pad > 0) {
                byteOffset += pad
            }

            val posBytes = boxPos.size * 4
            val normBytes = boxNorm.size * 4
            val uvBytes = boxUv.size * 4
            val idxBytes = boxIdx.size * 2

            val posView = viewIndex++
            val normView = viewIndex++
            val uvView = viewIndex++
            val idxView = viewIndex++

            val posAcc = accessorIndex++
            val normAcc = accessorIndex++
            val uvAcc = accessorIndex++
            val idxAcc = accessorIndex++

            if (idx > 0) {
                primitivesJson.append(',')
                materialsJson.append(',')
                accessorsJson.append(',')
            }
            if (bufferViewsJson.isNotEmpty()) bufferViewsJson.append(',')

            primitivesJson.append(
                """{"attributes":{"POSITION":$posAcc,"NORMAL":$normAcc,"TEXCOORD_0":$uvAcc},"indices":$idxAcc,"material":$idx}"""
            )
            val refs = partRefs[idx]
            val alphaStr = if (p.alphaBlend) "\"alphaMode\":\"BLEND\"," else ""
            val normalTexJson = if (refs.normalIdx != null) """"normalTexture":{"index":${refs.normalIdx},"scale":0.85},""" else ""
            val baseTexJson = if (refs.baseIdx != null) ""","baseColorTexture":{"index":${refs.baseIdx}}""" else ""
            val roughTexJson = if (refs.roughIdx != null) ""","metallicRoughnessTexture":{"index":${refs.roughIdx}}""" else ""
            materialsJson.append(
                """{"name":"${p.materialName}",$alphaStr$normalTexJson"doubleSided":true,"emissiveFactor":[${p.emissiveColor[0]},${p.emissiveColor[1]},${p.emissiveColor[2]}],"pbrMetallicRoughness":{"baseColorFactor":[${p.baseColor[0]},${p.baseColor[1]},${p.baseColor[2]},${p.baseColor[3]}]$baseTexJson,"metallicFactor":${p.metallic},"roughnessFactor":${p.roughness}$roughTexJson}}"""
            )
            bufferViewsJson.append(
                """{"buffer":0,"byteOffset":$byteOffset,"byteLength":$posBytes,"target":34962},""" +
                    """{"buffer":0,"byteOffset":${byteOffset + posBytes},"byteLength":$normBytes,"target":34962},""" +
                    """{"buffer":0,"byteOffset":${byteOffset + posBytes + normBytes},"byteLength":$uvBytes,"target":34962},""" +
                    """{"buffer":0,"byteOffset":${byteOffset + posBytes + normBytes + uvBytes},"byteLength":$idxBytes,"target":34963}"""
            )
            accessorsJson.append(
                """{"bufferView":$posView,"componentType":5126,"count":24,"type":"VEC3","min":[${p.minX},${p.minY},${p.minZ}],"max":[${p.maxX},${p.maxY},${p.maxZ}]},""" +
                    """{"bufferView":$normView,"componentType":5126,"count":24,"type":"VEC3"},""" +
                    """{"bufferView":$uvView,"componentType":5126,"count":24,"type":"VEC2"},""" +
                    """{"bufferView":$idxView,"componentType":5123,"count":36,"type":"SCALAR"}"""
            )
            byteOffset += posBytes + normBytes + uvBytes + idxBytes
        }

        val texJsonBlock = if (embeddedTexIndices.isNotEmpty()) {
            ""","samplers":[{"magFilter":9729,"minFilter":9987,"wrapS":10497,"wrapT":10497}],"images":[$imagesJson],"textures":[$texturesJson]"""
        } else {
            ""
        }

        val json = """
            {
              "asset":{"version":"2.0"},
              "scene":0,
              "scenes":[{"nodes":[0]}],
              "nodes":[{"mesh":0}],
              "meshes":[{"primitives":[$primitivesJson]}],
              "materials":[$materialsJson],
              "buffers":[{"byteLength":$byteOffset}],
              "bufferViews":[$bufferViewsJson],
              "accessors":[$accessorsJson]$texJsonBlock
            }
        """.trimIndent()

        val rawJsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJsonBytes.size % 4)) % 4
        val jsonChunkLen = rawJsonBytes.size + jsonPad
        val binPad = (4 - (byteOffset % 4)) % 4
        val binChunkLen = byteOffset + binPad
        val totalLen = 12 + 8 + jsonChunkLen + 8 + binChunkLen
        val buf = ByteBuffer.allocateDirect(totalLen).order(ByteOrder.LITTLE_ENDIAN)

        buf.putInt(0x46546C67)
        buf.putInt(2)
        buf.putInt(totalLen)
        buf.putInt(jsonChunkLen)
        buf.putInt(0x4E4F534A)
        buf.put(rawJsonBytes)
        repeat(jsonPad) { buf.put(0x20.toByte()) }
        buf.putInt(binChunkLen)
        buf.putInt(0x004E4942)
        for (chunk in extraBinChunks) {
            buf.put(chunk)
        }
        val geomStartOffset = totalWrittenSize(extraBinChunks)
        val alignPadAfterImages = (4 - (geomStartOffset % 4)) % 4
        repeat(alignPadAfterImages) { buf.put(0.toByte()) }

        var curPosOffset = geomStartOffset + alignPadAfterImages
        for (pIdx in parts.indices) {
            val geomPad = (4 - (curPosOffset % 4)) % 4
            repeat(geomPad) { buf.put(0.toByte()) }
            curPosOffset += geomPad

            val fStart = pIdx * 72
            for (k in fStart until fStart + 72) buf.putFloat(posList[k])
            for (k in fStart until fStart + 72) buf.putFloat(normList[k])
            val uvStart = pIdx * 48
            for (k in uvStart until uvStart + 48) buf.putFloat(uvList[k])
            val iStart = pIdx * 36
            for (k in iStart until iStart + 36) buf.putShort(idxList[k])

            curPosOffset += 72 * 4 + 72 * 4 + 48 * 4 + 36 * 2
        }
        repeat(binPad) { buf.put(0.toByte()) }
        buf.flip()
        return buf
    }

    private fun totalWrittenSize(chunks: List<ByteArray>): Int {
        var total = 0
        for (c in chunks) total += c.size
        return total
    }
}
