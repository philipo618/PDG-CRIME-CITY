package com.example.utils

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

object GlbProceduralGeometry {

    fun buildDiskPlinthGlb(
        radius: Float = 2.8f,
        height: Float = 0.08f,
        r: Float = 0.0f,
        g: Float = 0.85f,
        b: Float = 1.0f,
        a: Float = 0.28f,
        sides: Int = 36
    ): ByteBuffer = buildBeaconCylinderGlb(
        radius = radius,
        height = height,
        r = r,
        g = g,
        b = b,
        a = a,
        sides = sides,
        includeTopCap = true
    )

    fun buildBeaconCylinderGlb(
        radius: Float = 4.6f,
        height: Float = 2.8f,
        r: Float = 0.0f,
        g: Float = 0.90f,
        b: Float = 1.0f,
        a: Float = 0.34f,
        sides: Int = 28,
        includeTopCap: Boolean = false
    ): ByteBuffer {
        val posList = ArrayList<Float>()
        val normList = ArrayList<Float>()
        val idxList = ArrayList<Short>()

        for (i in 0..sides) {
            val theta = (i.toFloat() / sides) * (Math.PI * 2.0)
            val nx = cos(theta).toFloat()
            val nz = sin(theta).toFloat()
            val px = nx * radius
            val pz = nz * radius
            posList.add(px); posList.add(0f); posList.add(pz)
            normList.add(nx); normList.add(0f); normList.add(nz)
            posList.add(px); posList.add(height); posList.add(pz)
            normList.add(nx); normList.add(0f); normList.add(nz)
        }
        for (i in 0 until sides) {
            val b0 = (i * 2).toShort()
            val t0 = (i * 2 + 1).toShort()
            val b1 = ((i + 1) * 2).toShort()
            val t1 = ((i + 1) * 2 + 1).toShort()
            idxList.add(b0); idxList.add(t0); idxList.add(b1)
            idxList.add(b1); idxList.add(t0); idxList.add(t1)
        }

        if (includeTopCap) {
            val centerIdx = (posList.size / 3).toShort()
            posList.add(0f); posList.add(height); posList.add(0f)
            normList.add(0f); normList.add(1f); normList.add(0f)
            val ringStart = (posList.size / 3)
            for (i in 0..sides) {
                val theta = (i.toFloat() / sides) * (Math.PI * 2.0)
                posList.add(cos(theta).toFloat() * radius); posList.add(height); posList.add(sin(theta).toFloat() * radius)
                normList.add(0f); normList.add(1f); normList.add(0f)
            }
            for (i in 0 until sides) {
                idxList.add(centerIdx)
                idxList.add((ringStart + i).toShort())
                idxList.add((ringStart + i + 1).toShort())
            }
        }

        return packGlb(
            positions = posList.toFloatArray(),
            normals = normList.toFloatArray(),
            indices = idxList.toShortArray(),
            minBound = floatArrayOf(-radius, 0f, -radius),
            maxBound = floatArrayOf(radius, height, radius),
            baseColor = floatArrayOf(r, g, b, a),
            emissiveColor = floatArrayOf(r * 0.85f, g * 0.85f, b * 0.85f),
            alphaBlend = true,
            metallic = 0.05f,
            roughness = 0.4f
        )
    }

    /**
     * Procedural metallic wheel disc/spoke ring oriented along X-axis for single-mesh vehicles
     * without rigged wheel nodes in their original GLB.
     */
    fun buildWheelDiscGlb(
        radius: Float = 0.16f,
        width: Float = 0.045f,
        sides: Int = 18
    ): ByteBuffer {
        val posList = ArrayList<Float>()
        val normList = ArrayList<Float>()
        val idxList = ArrayList<Short>()
        val halfW = width * 0.5f

        for (i in 0..sides) {
            val theta = (i.toFloat() / sides) * (Math.PI * 2.0)
            val ny = cos(theta).toFloat()
            val nz = sin(theta).toFloat()
            val py = ny * radius
            val pz = nz * radius
            posList.add(-halfW); posList.add(py); posList.add(pz)
            normList.add(0f); normList.add(ny); normList.add(nz)
            posList.add(halfW); posList.add(py); posList.add(pz)
            normList.add(0f); normList.add(ny); normList.add(nz)
        }
        for (i in 0 until sides) {
            val l0 = (i * 2).toShort()
            val r0 = (i * 2 + 1).toShort()
            val l1 = ((i + 1) * 2).toShort()
            val r1 = ((i + 1) * 2 + 1).toShort()
            idxList.add(l0); idxList.add(r0); idxList.add(l1)
            idxList.add(l1); idxList.add(r0); idxList.add(r1)
        }

        // Left & right alloy hubcap discs with offset radial marker
        val addCap = { xPos: Float, nx: Float, flip: Boolean ->
            val center = (posList.size / 3).toShort()
            posList.add(xPos); posList.add(0f); posList.add(0f)
            normList.add(nx); normList.add(0f); normList.add(0f)
            val ringStart = posList.size / 3
            for (i in 0..sides) {
                val theta = (i.toFloat() / sides) * (Math.PI * 2.0)
                // Slight radial spoke notch every 3rd vertex makes rotation visible
                val spokeR = if (i % 3 == 0) radius * 0.96f else radius * 0.78f
                posList.add(xPos)
                posList.add(cos(theta).toFloat() * spokeR)
                posList.add(sin(theta).toFloat() * spokeR)
                normList.add(nx); normList.add(0f); normList.add(0f)
            }
            for (i in 0 until sides) {
                if (flip) {
                    idxList.add(center); idxList.add((ringStart + i + 1).toShort()); idxList.add((ringStart + i).toShort())
                } else {
                    idxList.add(center); idxList.add((ringStart + i).toShort()); idxList.add((ringStart + i + 1).toShort())
                }
            }
        }
        addCap(-halfW - 0.002f, -1f, true)
        addCap(halfW + 0.002f, 1f, false)

        return packGlb(
            positions = posList.toFloatArray(),
            normals = normList.toFloatArray(),
            indices = idxList.toShortArray(),
            minBound = floatArrayOf(-halfW - 0.002f, -radius, -radius),
            maxBound = floatArrayOf(halfW + 0.002f, radius, radius),
            baseColor = floatArrayOf(0.76f, 0.80f, 0.86f, 1.0f),
            emissiveColor = floatArrayOf(0.06f, 0.07f, 0.08f),
            alphaBlend = false,
            metallic = 0.75f,
            roughness = 0.28f
        )
    }

    /**
     * Non-destructive Tanzanian Daladala roof route board & coastal gold-blue livery bar
     * attached over angkot-minivan.glb without mutating the original GLB asset.
     */
    fun buildDaladalaSignboardGlb(
        halfW: Float = 0.28f,
        halfH: Float = 0.055f,
        halfD: Float = 0.08f,
        r: Float = 1.0f,
        g: Float = 0.78f,
        b: Float = 0.14f
    ): ByteBuffer {
        val positions = floatArrayOf(
            // Front (+Z)
            -halfW, -halfH, halfD,  halfW, -halfH, halfD,  halfW, halfH, halfD,  -halfW, halfH, halfD,
            // Back (-Z)
            halfW, -halfH, -halfD, -halfW, -halfH, -halfD, -halfW, halfH, -halfD, halfW, halfH, -halfD,
            // Top (+Y)
            -halfW, halfH, halfD,   halfW, halfH, halfD,   halfW, halfH, -halfD, -halfW, halfH, -halfD,
            // Bottom (-Y)
            -halfW, -halfH, -halfD, halfW, -halfH, -halfD, halfW, -halfH, halfD, -halfW, -halfH, halfD,
            // Right (+X)
            halfW, -halfH, halfD,   halfW, -halfH, -halfD, halfW, halfH, -halfD, halfW, halfH, halfD,
            // Left (-X)
            -halfW, -halfH, -halfD, -halfW, -halfH, halfD, -halfW, halfH, halfD, -halfW, halfH, -halfD
        )
        val normals = floatArrayOf(
            0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
            0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f,
            0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f,
            1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f,
            -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f
        )
        val indices = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15,
            16, 17, 18, 16, 18, 19,
            20, 21, 22, 20, 22, 23
        )
        return packGlb(
            positions = positions,
            normals = normals,
            indices = indices,
            minBound = floatArrayOf(-halfW, -halfH, -halfD),
            maxBound = floatArrayOf(halfW, halfH, halfD),
            baseColor = floatArrayOf(r, g, b, 1.0f),
            emissiveColor = floatArrayOf(r * 0.45f, g * 0.45f, b * 0.45f),
            alphaBlend = false,
            metallic = 0.1f,
            roughness = 0.35f
        )
    }

    fun buildGroundPlaneGlb(
        halfSize: Float = 132f,
        r: Float = 0.16f,
        g: Float = 0.19f,
        b: Float = 0.17f
    ): ByteBuffer {
        val positions = floatArrayOf(
            -halfSize, -0.04f, -halfSize,
            halfSize, -0.04f, -halfSize,
            halfSize, -0.04f, halfSize,
            -halfSize, -0.04f, halfSize
        )
        val normals = floatArrayOf(
            0f, 1f, 0f,
            0f, 1f, 0f,
            0f, 1f, 0f,
            0f, 1f, 0f
        )
        val indices = shortArrayOf(0, 2, 1, 0, 3, 2)
        return packGlb(
            positions = positions,
            normals = normals,
            indices = indices,
            minBound = floatArrayOf(-halfSize, -0.04f, -halfSize),
            maxBound = floatArrayOf(halfSize, -0.04f, halfSize),
            baseColor = floatArrayOf(r, g, b, 1.0f),
            emissiveColor = floatArrayOf(0f, 0f, 0f),
            alphaBlend = false,
            metallic = 0.0f,
            roughness = 0.94f
        )
    }

    fun buildLampPodGlb(
        halfW: Float = 0.13f,
        halfH: Float = 0.06f,
        halfD: Float = 0.05f,
        r: Float = 1.0f,
        g: Float = 0.96f,
        b: Float = 0.85f,
        emissiveScale: Float = 1.6f
    ): ByteBuffer {
        val positions = floatArrayOf(
            -halfW, -halfH, halfD, halfW, -halfH, halfD, halfW, halfH, halfD, -halfW, halfH, halfD,
            halfW, -halfH, -halfD, -halfW, -halfH, -halfD, -halfW, halfH, -halfD, halfW, halfH, -halfD,
            -halfW, halfH, halfD, halfW, halfH, halfD, halfW, halfH, -halfD, -halfW, halfH, -halfD,
            -halfW, -halfH, -halfD, halfW, -halfH, -halfD, halfW, -halfH, halfD, -halfW, -halfH, halfD,
            halfW, -halfH, halfD, halfW, -halfH, -halfD, halfW, halfH, -halfD, halfW, halfH, halfD,
            -halfW, -halfH, -halfD, -halfW, -halfH, halfD, -halfW, halfH, halfD, -halfW, halfH, -halfD
        )
        val normals = floatArrayOf(
            0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
            0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f,
            0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f,
            1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f,
            -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f
        )
        val indices = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15,
            16, 17, 18, 16, 18, 19,
            20, 21, 22, 20, 22, 23
        )
        return packGlb(
            positions = positions,
            normals = normals,
            indices = indices,
            minBound = floatArrayOf(-halfW, -halfH, -halfD),
            maxBound = floatArrayOf(halfW, halfH, halfD),
            baseColor = floatArrayOf(r, g, b, 1.0f),
            emissiveColor = floatArrayOf(r * emissiveScale, g * emissiveScale, b * emissiveScale),
            alphaBlend = false,
            metallic = 0.05f,
            roughness = 0.22f
        )
    }

    fun buildConcreteBarrierGlb(
        halfW: Float = 5.2f,
        halfH: Float = 0.52f,
        halfD: Float = 0.36f
    ): ByteBuffer {
        val positions = floatArrayOf(
            -halfW, 0f, halfD, halfW, 0f, halfD, halfW * 0.96f, halfH * 2f, halfD * 0.58f, -halfW * 0.96f, halfH * 2f, halfD * 0.58f,
            halfW, 0f, -halfD, -halfW, 0f, -halfD, -halfW * 0.96f, halfH * 2f, -halfD * 0.58f, halfW * 0.96f, halfH * 2f, -halfD * 0.58f,
            -halfW * 0.96f, halfH * 2f, halfD * 0.58f, halfW * 0.96f, halfH * 2f, halfD * 0.58f, halfW * 0.96f, halfH * 2f, -halfD * 0.58f, -halfW * 0.96f, halfH * 2f, -halfD * 0.58f,
            halfW, 0f, halfD, halfW, 0f, -halfD, halfW * 0.96f, halfH * 2f, -halfD * 0.58f, halfW * 0.96f, halfH * 2f, halfD * 0.58f,
            -halfW, 0f, -halfD, -halfW, 0f, halfD, -halfW * 0.96f, halfH * 2f, halfD * 0.58f, -halfW * 0.96f, halfH * 2f, -halfD * 0.58f
        )
        val normals = floatArrayOf(
            0f, 0.2f, 0.98f, 0f, 0.2f, 0.98f, 0f, 0.2f, 0.98f, 0f, 0.2f, 0.98f,
            0f, 0.2f, -0.98f, 0f, 0.2f, -0.98f, 0f, 0.2f, -0.98f, 0f, 0.2f, -0.98f,
            0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f,
            1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f,
            -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f
        )
        val indices = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15,
            16, 17, 18, 16, 18, 19
        )
        return packGlb(
            positions = positions,
            normals = normals,
            indices = indices,
            minBound = floatArrayOf(-halfW, 0f, -halfD),
            maxBound = floatArrayOf(halfW, halfH * 2f, halfD),
            baseColor = floatArrayOf(0.58f, 0.60f, 0.62f, 1.0f),
            emissiveColor = floatArrayOf(0.06f, 0.05f, 0.02f),
            alphaBlend = false,
            metallic = 0.02f,
            roughness = 0.92f
        )
    }

    fun buildSkidQuadGlb(
        halfW: Float = 0.16f,
        halfD: Float = 0.42f,
        pngBytes: ByteArray? = null
    ): ByteBuffer {
        if (pngBytes != null) {
            return buildTexturedQuadGlb(
                halfW = halfW,
                halfH = halfD,
                isGroundDecal = true,
                yGround = 0.018f,
                baseColor = floatArrayOf(0.08f, 0.08f, 0.09f, 0.68f),
                emissiveColor = floatArrayOf(0f, 0f, 0f),
                metallic = 0.0f,
                roughness = 0.95f,
                pngBytes = pngBytes
            )
        }
        val positions = floatArrayOf(
            -halfW, 0.018f, -halfD,
            halfW, 0.018f, -halfD,
            halfW, 0.018f, halfD,
            -halfW, 0.018f, halfD
        )
        val normals = floatArrayOf(
            0f, 1f, 0f,
            0f, 1f, 0f,
            0f, 1f, 0f,
            0f, 1f, 0f
        )
        val indices = shortArrayOf(0, 2, 1, 0, 3, 2)
        return packGlb(
            positions = positions,
            normals = normals,
            indices = indices,
            minBound = floatArrayOf(-halfW, 0.018f, -halfD),
            maxBound = floatArrayOf(halfW, 0.018f, halfD),
            baseColor = floatArrayOf(0.06f, 0.06f, 0.07f, 0.56f),
            emissiveColor = floatArrayOf(0f, 0f, 0f),
            alphaBlend = true,
            metallic = 0.0f,
            roughness = 0.96f
        )
    }

    fun buildSmokePuffGlb(
        radius: Float = 0.34f,
        pngBytes: ByteArray? = null
    ): ByteBuffer = if (pngBytes != null) {
        buildTexturedQuadGlb(
            halfW = radius * 1.45f,
            halfH = radius * 1.45f,
            isGroundDecal = false,
            baseColor = floatArrayOf(0.86f, 0.87f, 0.90f, 0.58f),
            emissiveColor = floatArrayOf(0.08f, 0.08f, 0.09f),
            metallic = 0.0f,
            roughness = 0.92f,
            pngBytes = pngBytes
        )
    } else {
        buildBeaconCylinderGlb(
            radius = radius,
            height = radius * 1.1f,
            r = 0.72f,
            g = 0.73f,
            b = 0.75f,
            a = 0.32f,
            sides = 10,
            includeTopCap = true
        )
    }

    fun buildSparkQuadGlb(
        halfW: Float = 0.045f,
        halfH: Float = 0.14f,
        pngBytes: ByteArray? = null
    ): ByteBuffer {
        if (pngBytes != null) {
            return buildTexturedQuadGlb(
                halfW = halfW * 3.2f,
                halfH = halfH * 1.8f,
                isGroundDecal = false,
                baseColor = floatArrayOf(1.0f, 0.84f, 0.28f, 0.96f),
                emissiveColor = floatArrayOf(2.6f, 1.65f, 0.28f),
                metallic = 0.0f,
                roughness = 0.25f,
                pngBytes = pngBytes
            )
        }
        val positions = floatArrayOf(
            -halfW, -halfH, 0f,
            halfW, -halfH, 0f,
            halfW, halfH, 0f,
            -halfW, halfH, 0f
        )
        val normals = floatArrayOf(
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f
        )
        val indices = shortArrayOf(0, 1, 2, 0, 2, 3)
        return packGlb(
            positions = positions,
            normals = normals,
            indices = indices,
            minBound = floatArrayOf(-halfW, -halfH, 0f),
            maxBound = floatArrayOf(halfW, halfH, 0f),
            baseColor = floatArrayOf(1.0f, 0.78f, 0.18f, 0.95f),
            emissiveColor = floatArrayOf(2.4f, 1.45f, 0.20f),
            alphaBlend = true,
            metallic = 0.1f,
            roughness = 0.2f
        )
    }

    fun buildFlameBillboardGlb(
        halfW: Float = 0.24f,
        halfH: Float = 0.36f,
        baseColor: FloatArray = floatArrayOf(0.42f, 0.88f, 1.0f, 0.94f),
        emissiveColor: FloatArray = floatArrayOf(1.2f, 2.2f, 3.0f),
        pngBytes: ByteArray? = null
    ): ByteBuffer = buildTexturedQuadGlb(
        halfW = halfW,
        halfH = halfH,
        isGroundDecal = false,
        baseColor = baseColor,
        emissiveColor = emissiveColor,
        metallic = 0.0f,
        roughness = 0.30f,
        pngBytes = pngBytes
    )

    fun buildRainCurtainGlb(
        halfW: Float = 1.6f,
        halfH: Float = 3.2f,
        pngBytes: ByteArray? = null
    ): ByteBuffer = buildTexturedQuadGlb(
        halfW = halfW,
        halfH = halfH,
        isGroundDecal = false,
        baseColor = floatArrayOf(0.76f, 0.86f, 0.98f, 0.42f),
        emissiveColor = floatArrayOf(0.18f, 0.24f, 0.32f),
        metallic = 0.0f,
        roughness = 0.4f,
        pngBytes = pngBytes,
        u1 = if (pngBytes != null) 1f / 6f else 1f,
        v1 = if (pngBytes != null) 1f / 6f else 1f
    )

    fun buildTexturedQuadGlb(
        halfW: Float,
        halfH: Float,
        isGroundDecal: Boolean,
        yGround: Float = 0.02f,
        baseColor: FloatArray,
        emissiveColor: FloatArray,
        metallic: Float,
        roughness: Float,
        pngBytes: ByteArray?,
        u0: Float = 0f,
        v0: Float = 0f,
        u1: Float = 1f,
        v1: Float = 1f
    ): ByteBuffer {
        val positions = if (isGroundDecal) {
            floatArrayOf(
                -halfW, yGround, -halfH,
                halfW, yGround, -halfH,
                halfW, yGround, halfH,
                -halfW, yGround, halfH
            )
        } else {
            floatArrayOf(
                -halfW, -halfH, 0f,
                halfW, -halfH, 0f,
                halfW, halfH, 0f,
                -halfW, halfH, 0f
            )
        }
        val normals = if (isGroundDecal) {
            floatArrayOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f)
        } else {
            floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f)
        }
        val minB = if (isGroundDecal) floatArrayOf(-halfW, yGround, -halfH) else floatArrayOf(-halfW, -halfH, 0f)
        val maxB = if (isGroundDecal) floatArrayOf(halfW, yGround, halfH) else floatArrayOf(halfW, halfH, 0f)
        val indices = if (isGroundDecal) shortArrayOf(0, 2, 1, 0, 3, 2) else shortArrayOf(0, 1, 2, 0, 2, 3)

        if (pngBytes == null) {
            return packGlb(
                positions = positions,
                normals = normals,
                indices = indices,
                minBound = minB,
                maxBound = maxB,
                baseColor = baseColor,
                emissiveColor = emissiveColor,
                alphaBlend = true,
                metallic = metallic,
                roughness = roughness
            )
        }

        val uvs = floatArrayOf(
            u0, v1,
            u1, v1,
            u1, v0,
            u0, v0
        )
        val imgLen = pngBytes.size
        val imgPad = (4 - (imgLen % 4)) % 4
        val posOff = imgLen + imgPad
        val posBytes = positions.size * 4
        val normOff = posOff + posBytes
        val normBytes = normals.size * 4
        val uvOff = normOff + normBytes
        val uvBytes = uvs.size * 4
        val idxOff = uvOff + uvBytes
        val idxBytes = indices.size * 2
        val rawBinLen = idxOff + idxBytes
        val binPad = (4 - (rawBinLen % 4)) % 4
        val binChunkLen = rawBinLen + binPad

        val json = """
            {
              "asset":{"version":"2.0"},
              "scene":0,
              "scenes":[{"nodes":[0]}],
              "nodes":[{"mesh":0}],
              "meshes":[{"primitives":[{"attributes":{"POSITION":0,"NORMAL":1,"TEXCOORD_0":2},"indices":3,"material":0}]}],
              "materials":[{
                "alphaMode":"BLEND",
                "doubleSided":true,
                "emissiveFactor":[${emissiveColor[0]},${emissiveColor[1]},${emissiveColor[2]}],
                "pbrMetallicRoughness":{
                  "baseColorFactor":[${baseColor[0]},${baseColor[1]},${baseColor[2]},${baseColor[3]}],
                  "baseColorTexture":{"index":0},
                  "metallicFactor":$metallic,
                  "roughnessFactor":$roughness
                }
              }],
              "samplers":[{"magFilter":9729,"minFilter":9987,"wrapS":33071,"wrapT":33071}],
              "images":[{"bufferView":0,"mimeType":"image/png"}],
              "textures":[{"sampler":0,"source":0}],
              "buffers":[{"byteLength":$rawBinLen}],
              "bufferViews":[
                {"buffer":0,"byteOffset":0,"byteLength":$imgLen},
                {"buffer":0,"byteOffset":$posOff,"byteLength":$posBytes,"target":34962},
                {"buffer":0,"byteOffset":$normOff,"byteLength":$normBytes,"target":34962},
                {"buffer":0,"byteOffset":$uvOff,"byteLength":$uvBytes,"target":34962},
                {"buffer":0,"byteOffset":$idxOff,"byteLength":$idxBytes,"target":34963}
              ],
              "accessors":[
                {"bufferView":1,"componentType":5126,"count":4,"type":"VEC3","min":[${minB[0]},${minB[1]},${minB[2]}],"max":[${maxB[0]},${maxB[1]},${maxB[2]}]},
                {"bufferView":2,"componentType":5126,"count":4,"type":"VEC3"},
                {"bufferView":3,"componentType":5126,"count":4,"type":"VEC2"},
                {"bufferView":4,"componentType":5123,"count":6,"type":"SCALAR"}
              ]
            }
        """.trimIndent()

        val rawJsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJsonBytes.size % 4)) % 4
        val jsonChunkLen = rawJsonBytes.size + jsonPad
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
        buf.put(pngBytes)
        repeat(imgPad) { buf.put(0.toByte()) }
        positions.forEach { buf.putFloat(it) }
        normals.forEach { buf.putFloat(it) }
        uvs.forEach { buf.putFloat(it) }
        indices.forEach { buf.putShort(it) }
        repeat(binPad) { buf.put(0.toByte()) }
        buf.flip()
        return buf
    }

    /**
     * Multi-band Tanzanian flag chest emblem attached non-destructively to casual-man.glb.
     */
    fun buildTanzaniaBadgeGlb(
        halfW: Float = 0.095f,
        halfH: Float = 0.064f
    ): ByteBuffer {
        val z = 0.005f
        val d = 0.008f
        // Upper-left green band, thin gold border, black diagonal sash, lower-right coastal blue
        val parts = listOf(
            ProceduralBoxPart(
                minX = -halfW, maxX = halfW, minY = halfH * 0.25f, maxY = halfH, minZ = -d, maxZ = z,
                baseColor = floatArrayOf(0.12f, 0.71f, 0.23f, 1f),
                emissiveColor = floatArrayOf(0.02f, 0.12f, 0.04f),
                metallic = 0.05f, roughness = 0.55f
            ),
            ProceduralBoxPart(
                minX = -halfW, maxX = halfW, minY = -halfH * 0.25f, maxY = halfH * 0.25f, minZ = -d, maxZ = z + 0.002f,
                baseColor = floatArrayOf(0.06f, 0.06f, 0.07f, 1f),
                emissiveColor = floatArrayOf(0f, 0f, 0f),
                metallic = 0.10f, roughness = 0.45f
            ),
            ProceduralBoxPart(
                minX = -halfW, maxX = halfW, minY = halfH * 0.18f, maxY = halfH * 0.28f, minZ = -d, maxZ = z + 0.003f,
                baseColor = floatArrayOf(0.99f, 0.82f, 0.09f, 1f),
                emissiveColor = floatArrayOf(0.20f, 0.16f, 0.01f),
                metallic = 0.15f, roughness = 0.40f
            ),
            ProceduralBoxPart(
                minX = -halfW, maxX = halfW, minY = -halfH * 0.28f, maxY = -halfH * 0.18f, minZ = -d, maxZ = z + 0.003f,
                baseColor = floatArrayOf(0.99f, 0.82f, 0.09f, 1f),
                emissiveColor = floatArrayOf(0.20f, 0.16f, 0.01f),
                metallic = 0.15f, roughness = 0.40f
            ),
            ProceduralBoxPart(
                minX = -halfW, maxX = halfW, minY = -halfH, maxY = -halfH * 0.25f, minZ = -d, maxZ = z,
                baseColor = floatArrayOf(0.0f, 0.64f, 0.87f, 1f),
                emissiveColor = floatArrayOf(0.0f, 0.10f, 0.16f),
                metallic = 0.05f, roughness = 0.55f
            )
        )
        return packMultiBoxGlb(parts)
    }

    /**
     * Police Interceptor dual red/blue roof lightbar for pursuit SUVs.
     */
    fun buildPoliceLightbarGlb(): ByteBuffer {
        val parts = listOf(
            // Dark aluminum center mount bar
            ProceduralBoxPart(
                minX = -0.22f, maxX = 0.22f, minY = -0.025f, maxY = 0.025f, minZ = -0.055f, maxZ = 0.055f,
                baseColor = floatArrayOf(0.14f, 0.16f, 0.20f, 1f),
                emissiveColor = floatArrayOf(0f, 0f, 0f),
                metallic = 0.7f, roughness = 0.35f
            ),
            // Left red flash pod
            ProceduralBoxPart(
                minX = -0.24f, maxX = -0.04f, minY = -0.022f, maxY = 0.032f, minZ = -0.06f, maxZ = 0.06f,
                baseColor = floatArrayOf(1.0f, 0.12f, 0.14f, 1f),
                emissiveColor = floatArrayOf(2.2f, 0.15f, 0.15f),
                metallic = 0.1f, roughness = 0.2f
            ),
            // Right blue flash pod
            ProceduralBoxPart(
                minX = 0.04f, maxX = 0.24f, minY = -0.022f, maxY = 0.032f, minZ = -0.06f, maxZ = 0.06f,
                baseColor = floatArrayOf(0.12f, 0.45f, 1.0f, 1f),
                emissiveColor = floatArrayOf(0.15f, 0.65f, 2.4f),
                metallic = 0.1f, roughness = 0.2f
            )
        )
        return packMultiBoxGlb(parts)
    }

    /**
     * Glowing briefcase/supply pickup prop used in Story Mode collection & heist steps.
     */
    fun buildBriefcasePickupGlb(): ByteBuffer {
        val parts = listOf(
            ProceduralBoxPart(
                minX = -0.34f, maxX = 0.34f, minY = 0f, maxY = 0.42f, minZ = -0.18f, maxZ = 0.18f,
                baseColor = floatArrayOf(0.14f, 0.16f, 0.20f, 1f),
                emissiveColor = floatArrayOf(0.08f, 0.14f, 0.18f),
                metallic = 0.65f, roughness = 0.35f
            ),
            ProceduralBoxPart(
                minX = -0.36f, maxX = 0.36f, minY = 0.18f, maxY = 0.25f, minZ = -0.20f, maxZ = 0.20f,
                baseColor = floatArrayOf(1.0f, 0.80f, 0.14f, 1f),
                emissiveColor = floatArrayOf(1.1f, 0.85f, 0.12f),
                metallic = 0.85f, roughness = 0.22f
            )
        )
        return packMultiBoxGlb(parts)
    }

    fun buildLandmarkBeaconGlb(
        r: Float,
        g: Float,
        b: Float,
        radius: Float = 1.6f,
        height: Float = 10.5f
    ): ByteBuffer = buildBeaconCylinderGlb(
        radius = radius,
        height = height,
        r = r,
        g = g,
        b = b,
        a = 0.26f,
        sides = 16,
        includeTopCap = false
    )

    private data class ProceduralBoxPart(
        val minX: Float,
        val maxX: Float,
        val minY: Float,
        val maxY: Float,
        val minZ: Float,
        val maxZ: Float,
        val baseColor: FloatArray,
        val emissiveColor: FloatArray,
        val metallic: Float,
        val roughness: Float
    )

    private fun packMultiBoxGlb(parts: List<ProceduralBoxPart>): ByteBuffer {
        val posList = ArrayList<Float>(parts.size * 72)
        val normList = ArrayList<Float>(parts.size * 72)
        val idxList = ArrayList<Short>(parts.size * 36)
        val primitivesJson = StringBuilder()
        val materialsJson = StringBuilder()
        val bufferViewsJson = StringBuilder()
        val accessorsJson = StringBuilder()

        var byteOffset = 0
        var viewIndex = 0
        var accessorIndex = 0

        parts.forEachIndexed { idx, p ->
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
            boxIdx.forEach { idxList.add(it) }

            val posBytes = boxPos.size * 4
            val normBytes = boxNorm.size * 4
            val idxBytes = boxIdx.size * 2

            val posView = viewIndex++
            val normView = viewIndex++
            val idxView = viewIndex++

            val posAcc = accessorIndex++
            val normAcc = accessorIndex++
            val idxAcc = accessorIndex++

            if (idx > 0) {
                primitivesJson.append(',')
                materialsJson.append(',')
                bufferViewsJson.append(',')
                accessorsJson.append(',')
            }
            primitivesJson.append(
                """{"attributes":{"POSITION":$posAcc,"NORMAL":$normAcc},"indices":$idxAcc,"material":$idx}"""
            )
            materialsJson.append(
                """{"doubleSided":true,"emissiveFactor":[${p.emissiveColor[0]},${p.emissiveColor[1]},${p.emissiveColor[2]}],"pbrMetallicRoughness":{"baseColorFactor":[${p.baseColor[0]},${p.baseColor[1]},${p.baseColor[2]},${p.baseColor[3]}],"metallicFactor":${p.metallic},"roughnessFactor":${p.roughness}}}"""
            )
            bufferViewsJson.append(
                """{"buffer":0,"byteOffset":$byteOffset,"byteLength":$posBytes,"target":34962},""" +
                    """{"buffer":0,"byteOffset":${byteOffset + posBytes},"byteLength":$normBytes,"target":34962},""" +
                    """{"buffer":0,"byteOffset":${byteOffset + posBytes + normBytes},"byteLength":$idxBytes,"target":34963}"""
            )
            accessorsJson.append(
                """{"bufferView":$posView,"componentType":5126,"count":24,"type":"VEC3","min":[${p.minX},${p.minY},${p.minZ}],"max":[${p.maxX},${p.maxY},${p.maxZ}]},""" +
                    """{"bufferView":$normView,"componentType":5126,"count":24,"type":"VEC3"},""" +
                    """{"bufferView":$idxView,"componentType":5123,"count":36,"type":"SCALAR"}"""
            )
            byteOffset += posBytes + normBytes + idxBytes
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
              "accessors":[$accessorsJson]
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
        // Interleave strictly matching bufferViews order per part (72 floats pos, 72 floats norm, 36 shorts idx)
        for (pIdx in parts.indices) {
            val fStart = pIdx * 72
            for (k in fStart until fStart + 72) buf.putFloat(posList[k])
            for (k in fStart until fStart + 72) buf.putFloat(normList[k])
            val iStart = pIdx * 36
            for (k in iStart until iStart + 36) buf.putShort(idxList[k])
        }
        repeat(binPad) { buf.put(0.toByte()) }
        buf.flip()
        return buf
    }

    private fun packGlb(
        positions: FloatArray,
        normals: FloatArray,
        indices: ShortArray,
        minBound: FloatArray,
        maxBound: FloatArray,
        baseColor: FloatArray,
        emissiveColor: FloatArray,
        alphaBlend: Boolean,
        metallic: Float,
        roughness: Float
    ): ByteBuffer {
        val posBytes = positions.size * 4
        val normBytes = normals.size * 4
        val idxBytes = indices.size * 2
        val totalBin = posBytes + normBytes + idxBytes
        val vCount = positions.size / 3
        val alphaModeLine = if (alphaBlend) "\"alphaMode\":\"BLEND\"," else ""

        val json = """
            {
              "asset":{"version":"2.0"},
              "scene":0,
              "scenes":[{"nodes":[0]}],
              "nodes":[{"mesh":0}],
              "meshes":[{"primitives":[{"attributes":{"POSITION":0,"NORMAL":1},"indices":2,"material":0}]}],
              "materials":[{
                $alphaModeLine
                "doubleSided":true,
                "emissiveFactor":[${emissiveColor[0]},${emissiveColor[1]},${emissiveColor[2]}],
                "pbrMetallicRoughness":{
                  "baseColorFactor":[${baseColor[0]},${baseColor[1]},${baseColor[2]},${baseColor[3]}],
                  "metallicFactor":$metallic,
                  "roughnessFactor":$roughness
                }
              }],
              "buffers":[{"byteLength":$totalBin}],
              "bufferViews":[
                {"buffer":0,"byteOffset":0,"byteLength":$posBytes,"target":34962},
                {"buffer":0,"byteOffset":$posBytes,"byteLength":$normBytes,"target":34962},
                {"buffer":0,"byteOffset":${posBytes + normBytes},"byteLength":$idxBytes,"target":34963}
              ],
              "accessors":[
                {"bufferView":0,"componentType":5126,"count":$vCount,"type":"VEC3","min":[${minBound[0]},${minBound[1]},${minBound[2]}],"max":[${maxBound[0]},${maxBound[1]},${maxBound[2]}]},
                {"bufferView":1,"componentType":5126,"count":$vCount,"type":"VEC3"},
                {"bufferView":2,"componentType":5123,"count":${indices.size},"type":"SCALAR"}
              ]
            }
        """.trimIndent()

        val rawJsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJsonBytes.size % 4)) % 4
        val jsonChunkLen = rawJsonBytes.size + jsonPad
        val rawBinLen = posBytes + normBytes + idxBytes
        val binPad = (4 - (rawBinLen % 4)) % 4
        val binChunkLen = rawBinLen + binPad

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
}
