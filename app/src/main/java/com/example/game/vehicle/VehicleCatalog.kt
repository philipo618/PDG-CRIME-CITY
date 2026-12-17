package com.example.game.vehicle

import androidx.compose.runtime.Immutable

@Immutable
data class VehicleSpec(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val assetRelativePath: String,
    val price: Int,
    val maxSpeedKmh: Float,
    val acceleration: Float,
    val handling: Float,
    val brakingPower: Float,
    val nitroPower: Float,
    val driftGrip: Float,
    val modelScale: Float,
    val pivotOffsetY: Float,
    val hasRiggedWheels: Boolean,
    val measuredWheelLayout: MeasuredWheelLayout? = null,
    val isDaladalaLivery: Boolean = false,
    val wheelLimitationNote: String,
    val massKg: Float = 1480f,
    val halfWidth: Float = 1.00f,
    val halfLength: Float = 2.18f,
    val frontLampX: Float = 0.70f,
    val frontLampY: Float = 0.62f,
    val frontLampZ: Float = 2.08f,
    val rearLampX: Float = 0.72f,
    val rearLampY: Float = 0.72f,
    val rearLampZ: Float = -2.06f,
    val defaultPaintColorId: String = "yellow",
    val defaultPaintFinishId: String = "GLOSS"
)

object VehicleCatalog {
    val APEX_GT_R8 = VehicleSpec(
        id = "mid_engine_supercar",
        name = "Apex GT-R8",
        category = "Mid-Engine Supercar",
        description = "Carbon-bodied flagship racer with clearcoat finish, functional spinning wheels, and razor-sharp apex handling.",
        assetRelativePath = "game/models/01_CARS/mid-engine-supercar.glb",
        price = 0,
        maxSpeedKmh = 220f,
        acceleration = 26f,
        handling = 2.95f,
        brakingPower = 36f,
        nitroPower = 1.48f,
        driftGrip = 0.88f,
        modelScale = 1.0f,
        pivotOffsetY = 0.0f,
        hasRiggedWheels = true,
        measuredWheelLayout = null,
        isDaladalaLivery = false,
        wheelLimitationNote = "Uses native Wheel_FL/FR/RL/RR and Steering_Wheel GLB nodes.",
        massKg = 1390f,
        halfWidth = 1.04f,
        halfLength = 2.20f,
        frontLampX = 0.74f,
        frontLampY = 0.56f,
        frontLampZ = 2.08f,
        rearLampX = 0.74f,
        rearLampY = 0.68f,
        rearLampZ = -2.10f,
        defaultPaintColorId = "racing_red",
        defaultPaintFinishId = "METALLIC"
    )

    val METRO_ANGKOT_GT = VehicleSpec(
        id = "angkot_minivan",
        name = "Metro Daladala GT",
        category = "Tanzanian Daladala Shuttle",
        description = "Dar es Salaam commuter shuttle adapted non-destructively with coastal Daladala route livery and procedural wheel spinners.",
        assetRelativePath = "game/models/10_PUBLIC_TRANSPORT/angkot-minivan.glb",
        price = 1200,
        maxSpeedKmh = 158f,
        acceleration = 19.5f,
        handling = 3.15f,
        brakingPower = 30f,
        nitroPower = 1.40f,
        driftGrip = 0.80f,
        modelScale = 2.15f,
        pivotOffsetY = 0.98f,
        hasRiggedWheels = false,
        measuredWheelLayout = MeasuredWheelLayout(
            frontZ = 0.511f,
            rearZ = -0.559f,
            trackHalfX = 0.415f,
            centerY = -0.285f,
            wheelRadius = 0.165f,
            wheelThickness = 0.045f
        ),
        isDaladalaLivery = true,
        wheelLimitationNote = "Single-mesh GLB (baked tires); procedural alloy wheel caps spin/steer at measured axle offsets + chassis pitch/roll.",
        massKg = 1650f,
        halfWidth = 0.92f,
        halfLength = 2.04f,
        frontLampX = 0.68f,
        frontLampY = 0.64f,
        frontLampZ = 2.02f,
        rearLampX = 0.70f,
        rearLampY = 0.74f,
        rearLampZ = -2.02f,
        defaultPaintColorId = "metallic_blue",
        defaultPaintFinishId = "GLOSS"
    )

    val OBSIDIAN_V8_SUV = VehicleSpec(
        id = "black_suv",
        name = "Obsidian V8 SUV",
        category = "Executive Cruiser",
        description = "High-torque tactical utility cruiser built for heavy intersection stability and rapid courier runs.",
        assetRelativePath = "game/models/11_SECOND_VEHICLE/black-suv.glb",
        price = 2200,
        maxSpeedKmh = 180f,
        acceleration = 21.5f,
        handling = 2.45f,
        brakingPower = 32f,
        nitroPower = 1.36f,
        driftGrip = 0.92f,
        modelScale = 2.35f,
        pivotOffsetY = 0.98f,
        hasRiggedWheels = false,
        measuredWheelLayout = MeasuredWheelLayout(
            frontZ = 0.582f,
            rearZ = -0.533f,
            trackHalfX = 0.425f,
            centerY = -0.256f,
            wheelRadius = 0.160f,
            wheelThickness = 0.045f
        ),
        isDaladalaLivery = false,
        wheelLimitationNote = "Single-mesh GLB (baked tires); procedural alloy wheel caps spin/steer at measured axle offsets + chassis pitch/roll.",
        massKg = 2180f,
        halfWidth = 1.03f,
        halfLength = 2.21f,
        frontLampX = 0.74f,
        frontLampY = 0.78f,
        frontLampZ = 2.16f,
        rearLampX = 0.74f,
        rearLampY = 0.88f,
        rearLampZ = -2.14f,
        defaultPaintColorId = "gloss_black",
        defaultPaintFinishId = "METALLIC"
    )

    val all: List<VehicleSpec> = listOf(APEX_GT_R8, METRO_ANGKOT_GT, OBSIDIAN_V8_SUV)

    fun byId(id: String): VehicleSpec = all.firstOrNull { it.id == id } ?: APEX_GT_R8
}
