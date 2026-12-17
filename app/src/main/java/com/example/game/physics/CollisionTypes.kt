package com.example.game.physics

enum class CollisionLayer {
    PLAYER_VEHICLE,
    AI_VEHICLE,
    PEDESTRIAN,
    BUILDING,
    ROADSIDE_POLE,
    BARRIER,
    TERRAIN,
    MISSION_TRIGGER,
    NON_SOLID_VISUAL
}

enum class RoadSurfaceType(
    val labelEn: String,
    val labelSw: String,
    val gripMultiplier: Float,
    val rollingResistance: Float,
    val maxSpeedFactor: Float,
    val bumpAmplitudeDeg: Float,
    val producesDust: Boolean
) {
    ASPHALT(
        labelEn = "Asphalt",
        labelSw = "Lami",
        gripMultiplier = 1.0f,
        rollingResistance = 0.30f,
        maxSpeedFactor = 1.0f,
        bumpAmplitudeDeg = 0f,
        producesDust = false
    ),
    WET_ASPHALT(
        labelEn = "Wet Asphalt",
        labelSw = "Lami Mbichi",
        gripMultiplier = 0.74f,
        rollingResistance = 0.42f,
        maxSpeedFactor = 0.94f,
        bumpAmplitudeDeg = 0.08f,
        producesDust = false
    ),
    GRASS(
        labelEn = "City Verge",
        labelSw = "Nyasi",
        gripMultiplier = 0.62f,
        rollingResistance = 1.65f,
        maxSpeedFactor = 0.68f,
        bumpAmplitudeDeg = 0.65f,
        producesDust = true
    ),
    SAND_DIRT(
        labelEn = "Coastal Dirt",
        labelSw = "Mchanga",
        gripMultiplier = 0.56f,
        rollingResistance = 2.10f,
        maxSpeedFactor = 0.60f,
        bumpAmplitudeDeg = 0.95f,
        producesDust = true
    ),
    CURB_CONCRETE(
        labelEn = "Curb",
        labelSw = "Ukingo",
        gripMultiplier = 0.86f,
        rollingResistance = 0.75f,
        maxSpeedFactor = 0.88f,
        bumpAmplitudeDeg = 0.45f,
        producesDust = false
    )
}

enum class VehicleDamageTier {
    NONE,
    MINOR,
    MODERATE,
    HEAVY;

    val engineFactor: Float
        get() = when (this) {
            NONE -> 1.0f
            MINOR -> 1.0f
            MODERATE -> 0.84f
            HEAVY -> 0.64f
        }

    val handlingFactor: Float
        get() = when (this) {
            NONE -> 1.0f
            MINOR -> 1.0f
            MODERATE -> 0.88f
            HEAVY -> 0.74f
        }

    val topSpeedFactor: Float
        get() = when (this) {
            NONE -> 1.0f
            MINOR -> 1.0f
            MODERATE -> 0.88f
            HEAVY -> 0.70f
        }

    companion object {
        fun fromHealth(healthPercent: Float): VehicleDamageTier = when {
            healthPercent >= 92f -> NONE
            healthPercent >= 65f -> MINOR
            healthPercent >= 32f -> MODERATE
            else -> HEAVY
        }
    }
}

data class DamageZones(
    val front: Float = 0f,
    val rear: Float = 0f,
    val left: Float = 0f,
    val right: Float = 0f
) {
    fun maxZone(): Float = maxOf(front, rear, left, right)
}

sealed interface CollisionShape {
    val id: String
    val layer: CollisionLayer
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float
    val surfaceHardness: Float
}

data class ObbShape(
    override val id: String,
    override val layer: CollisionLayer,
    val centerX: Float,
    val centerZ: Float,
    val halfWidth: Float,
    val halfDepth: Float,
    val yawDeg: Float,
    override val surfaceHardness: Float = 1.0f
) : CollisionShape {
    private val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
    val axisRightX: Float = kotlin.math.cos(yawRad)
    val axisRightZ: Float = -kotlin.math.sin(yawRad)
    val axisFwdX: Float = kotlin.math.sin(yawRad)
    val axisFwdZ: Float = kotlin.math.cos(yawRad)

    private val boundHalfX: Float =
        kotlin.math.abs(axisRightX) * halfWidth + kotlin.math.abs(axisFwdX) * halfDepth
    private val boundHalfZ: Float =
        kotlin.math.abs(axisRightZ) * halfWidth + kotlin.math.abs(axisFwdZ) * halfDepth

    override val minX: Float = centerX - boundHalfX
    override val maxX: Float = centerX + boundHalfX
    override val minZ: Float = centerZ - boundHalfZ
    override val maxZ: Float = centerZ + boundHalfZ
}

data class CylinderShape(
    override val id: String,
    override val layer: CollisionLayer,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    override val surfaceHardness: Float = 0.95f
) : CollisionShape {
    override val minX: Float = centerX - radius
    override val maxX: Float = centerX + radius
    override val minZ: Float = centerZ - radius
    override val maxZ: Float = centerZ + radius
}

data class CapsuleShape(
    override val id: String,
    override val layer: CollisionLayer,
    val ax: Float,
    val az: Float,
    val bx: Float,
    val bz: Float,
    val radius: Float,
    override val surfaceHardness: Float = 0.35f
) : CollisionShape {
    override val minX: Float = kotlin.math.min(ax, bx) - radius
    override val maxX: Float = kotlin.math.max(ax, bx) + radius
    override val minZ: Float = kotlin.math.min(az, bz) - radius
    override val maxZ: Float = kotlin.math.max(az, bz) + radius
}

data class CollisionContact(
    val normalX: Float,
    val normalZ: Float,
    val penetration: Float,
    val layer: CollisionLayer,
    val surfaceHardness: Float,
    val hitX: Float,
    val hitZ: Float,
    val targetId: String
)
